'use strict';

const crypto = require('node:crypto');
const { DEFAULT_HOURLY_INTERVAL_MS, DEFAULT_HOURLY_CRON_EXPRESSION } = require('./mongodb_architecture');

/**
 * Automated Hourly Data Pipeline for Baleshwar 360.
 * Fetches real-time Balasore news (NewsAPI.org + Multi-Source RSS) and live weather alerts
 * (OpenWeatherMap Current/Forecast 2.5 + One Call 3.0 Official IMD Alerts) and upserts them
 * into MongoDB (`NewsArticles`, `WeatherAlerts`, `DailyNewsWeatherUpdates`, `HourlyPipelineLogs`)
 * every hour (default 3,600,000 ms / `0 * * * *`).
 */
function createHourlyDataPipeline({
  weatherFetcher,
  newsFetcher,
  mongoStore,
  weatherAlertService = null,
  dailyUpdateService = null,
  intervalMs = Number(process.env.HOURLY_PIPELINE_INTERVAL_MS || DEFAULT_HOURLY_INTERVAL_MS),
  cronExpression = process.env.HOURLY_CRON_SCHEDULE || DEFAULT_HOURLY_CRON_EXPRESSION,
} = {}) {
  const safeIntervalMs = Math.max(10 * 1000, Number.isFinite(intervalMs) ? intervalMs : DEFAULT_HOURLY_INTERVAL_MS);
  let timer = null;
  let isRunning = false;
  let totalRuns = 0;
  let lastRunResult = null;
  let nextRunAt = null;
  const recentRuns = [];

  async function runHourlyUpdate({ trigger = 'HOURLY_SCHEDULER', bypassCache = true } = {}) {
    if (typeof weatherFetcher !== 'function' || typeof newsFetcher !== 'function') {
      throw new Error('Hourly data pipeline requires both weatherFetcher and newsFetcher');
    }

    const now = new Date();
    const runId = `hourly_${now.getTime()}_${crypto.randomBytes(3).toString('hex')}`;
    const nextIso = new Date(now.getTime() + safeIntervalMs).toISOString();
    const errors = [];

    const [weatherPayload, newsPayload] = await Promise.all([
      Promise.resolve()
        .then(() => weatherFetcher({ bypassCache }))
        .catch((err) => {
          errors.push({ source: 'openweathermap', message: err.message });
          return null;
        }),
      Promise.resolve()
        .then(() => newsFetcher({ bypassCache }))
        .catch((err) => {
          errors.push({ source: 'news_api_rss', message: err.message });
          return null;
        }),
    ]);

    let newsUpserted = 0;
    let totalStoredNews = 0;
    if (newsPayload && Array.isArray(newsPayload.articles) && mongoStore) {
      const savedNews = await mongoStore.upsertNewsArticles(newsPayload.articles, {
        fetchedAt: newsPayload.fetchedAt || now.toISOString(),
      });
      newsUpserted = savedNews.upsertedCount || 0;
      totalStoredNews = savedNews.totalStored || 0;
    }

    let alertsUpserted = 0;
    let totalStoredAlerts = 0;
    let activeAlertLevel = 'NORMAL';
    if (weatherPayload && mongoStore) {
      const alertObj = weatherPayload.alert || {};
      activeAlertLevel = alertObj.level || 'NORMAL';
      if (alertObj.isSevere || (Array.isArray(alertObj.officialAlerts) && alertObj.officialAlerts.length > 0)) {
        await mongoStore.upsertWeatherAlert({
          id: `walt_${Date.now()}`,
          fingerprint: `${alertObj.category || 'WEATHER'}:${alertObj.level || 'WARNING'}:${(alertObj.title || '').slice(0, 48)}`,
          location: weatherPayload.location || 'Balasore, Odisha',
          severity: alertObj.level || 'WARNING',
          category: alertObj.category || 'WEATHER_ALERT',
          title: alertObj.title || 'Balasore Weather Alert',
          message: alertObj.advisory || weatherPayload.condition || '',
          sourceType: 'THRESHOLD_ENGINE',
          senderName: weatherPayload.provider || 'OpenWeatherMap Live API',
          temperatureC: weatherPayload.temperatureC ?? null,
          rainfall1hMm: weatherPayload.rainfall1hMm ?? null,
          windSpeedKmh: weatherPayload.windSpeedKmh ?? null,
          provider: weatherPayload.provider || 'OpenWeatherMap Live API',
          active: true,
          triggeredAt: weatherPayload.fetchedAt || now.toISOString(),
        });
        alertsUpserted += 1;

        for (const official of alertObj.officialAlerts || []) {
          await mongoStore.upsertWeatherAlert({
            ...official,
            location: weatherPayload.location || 'Balasore, Odisha',
            temperatureC: weatherPayload.temperatureC ?? null,
            rainfall1hMm: weatherPayload.rainfall1hMm ?? null,
            windSpeedKmh: weatherPayload.windSpeedKmh ?? null,
            provider: weatherPayload.provider || 'OpenWeatherMap OneCall 3.0',
          });
          alertsUpserted += 1;
        }
      }
      totalStoredAlerts = mongoStore.listStoredWeatherAlerts({ limit: 50 }).totalStored || 0;
    }

    if (weatherAlertService && typeof weatherAlertService.evaluateAndDispatch === 'function') {
      await weatherAlertService.evaluateAndDispatch({ forceNotify: false }).catch(() => {});
    }

    if (dailyUpdateService && typeof dailyUpdateService.runDailySync === 'function') {
      await dailyUpdateService.runDailySync({ trigger: `HOURLY_PIPELINE_${trigger}`, nowDate: now, bypassCache: false }).catch(() => {});
    }

    const status =
      errors.length === 0
        ? 'SUCCESS'
        : weatherPayload || newsPayload
        ? 'PARTIAL'
        : 'FAILED';

    const runSummary = {
      runId,
      ranAt: now.toISOString(),
      trigger,
      status,
      cronExpression,
      intervalMs: safeIntervalMs,
      intervalMinutes: Math.round(safeIntervalMs / 60000),
      newsUpserted,
      totalStoredNews,
      alertsUpserted,
      totalStoredAlerts,
      weatherCondition: weatherPayload?.condition || 'Unavailable',
      temperatureC: weatherPayload?.temperatureC ?? null,
      alertLevel: activeAlertLevel,
      nextRunAt: nextIso,
      errors,
    };

    totalRuns += 1;
    lastRunResult = runSummary;
    nextRunAt = nextIso;
    recentRuns.unshift(runSummary);
    if (recentRuns.length > 24) {
      recentRuns.length = 24;
    }

    return runSummary;
  }

  function startHourlyPipeline({ runImmediately = false } = {}) {
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
    isRunning = true;
    nextRunAt = new Date(Date.now() + safeIntervalMs).toISOString();
    timer = setInterval(() => {
      runHourlyUpdate({ trigger: 'HOURLY_SCHEDULER' }).catch(() => {});
    }, safeIntervalMs);
    if (typeof timer.unref === 'function') {
      timer.unref();
    }
    if (runImmediately) {
      runHourlyUpdate({ trigger: 'STARTUP_HOURLY_SYNC' }).catch(() => {});
    }
    return getPipelineStatus();
  }

  function stopHourlyPipeline() {
    isRunning = false;
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
  }

  function getPipelineStatus() {
    return {
      pipeline: 'balasore-hourly-mongodb-sync-pipeline',
      running: isRunning,
      cronExpression,
      intervalMs: safeIntervalMs,
      intervalMinutes: Math.round(safeIntervalMs / 60000),
      timezone: 'Asia/Kolkata',
      targetCollections: ['NewsArticles', 'WeatherAlerts', 'DailyNewsWeatherUpdates', 'HourlyPipelineLogs'],
      totalRuns,
      nextRunAt: nextRunAt || new Date(Date.now() + safeIntervalMs).toISOString(),
      lastRun: lastRunResult,
      recentRuns: recentRuns.slice(0, 10),
    };
  }

  return {
    runHourlyUpdate,
    startHourlyPipeline,
    stopHourlyPipeline,
    getPipelineStatus,
  };
}

module.exports = {
  createHourlyDataPipeline,
};
