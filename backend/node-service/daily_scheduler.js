'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const {
  parseOpenWeatherMapPayload,
  organizeDailyUpdatePayload,
} = require('./data_parser');
const {
  DEFAULT_DAILY_CRON_EXPRESSION,
  parseCronScheduleExpression,
} = require('./mongodb_architecture');

const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;

function getIstDateKey(date = new Date()) {
  const safeDate = date instanceof Date && !Number.isNaN(date.getTime()) ? date : new Date();
  const ist = new Date(safeDate.getTime() + IST_OFFSET_MS);
  const year = ist.getUTCFullYear();
  const month = String(ist.getUTCMonth() + 1).padStart(2, '0');
  const day = String(ist.getUTCDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

/**
 * Computes the next scheduled daily update timestamp for a given IST hour & minute.
 */
function computeNextDailyRunIso(hourIst = 6, minuteIst = 0, nowDate = new Date()) {
  const safeHour = Math.max(0, Math.min(23, Math.floor(Number(hourIst) || 0)));
  const safeMinute = Math.max(0, Math.min(59, Math.floor(Number(minuteIst) || 0)));
  const now = nowDate instanceof Date && !Number.isNaN(nowDate.getTime()) ? nowDate : new Date();

  const istNow = new Date(now.getTime() + IST_OFFSET_MS);
  const targetIstUtcMs = Date.UTC(
    istNow.getUTCFullYear(),
    istNow.getUTCMonth(),
    istNow.getUTCDate(),
    safeHour,
    safeMinute,
    0,
    0
  );
  let targetEpochMs = targetIstUtcMs - IST_OFFSET_MS;
  if (targetEpochMs <= now.getTime()) {
    targetEpochMs += DAY_MS;
  }

  return {
    nextRunIso: new Date(targetEpochMs).toISOString(),
    delayMs: Math.max(1000, targetEpochMs - now.getTime()),
    cronExpression: `${safeMinute} ${safeHour} * * *`,
    scheduleLabel: `Daily at ${String(safeHour).padStart(2, '0')}:${String(safeMinute).padStart(2, '0')} IST`,
  };
}

/**
 * Daily automatic update service (MongoDB-compatible document store with SQLite persistence)
 * that fetches local Balasore RSS feeds and weather telemetry via cron schedule (`0 6 * * *` IST),
 * organizes them through the Data Parsing Layer, and stores daily snapshots for frontend retrieval.
 */
function createDailyUpdateService({
  dbPath = ':memory:',
  weatherFetcher,
  newsFetcher,
  cronExpression = process.env.DAILY_CRON_SCHEDULE || DEFAULT_DAILY_CRON_EXPRESSION,
  dailyHourIst = process.env.DAILY_UPDATE_HOUR_IST !== undefined ? Number(process.env.DAILY_UPDATE_HOUR_IST) : null,
  dailyMinuteIst = process.env.DAILY_UPDATE_MINUTE_IST !== undefined ? Number(process.env.DAILY_UPDATE_MINUTE_IST) : null,
} = {}) {
  const parsedCron = parseCronScheduleExpression(cronExpression, 6, 0);
  const resolvedHourIst = Number.isFinite(dailyHourIst) ? dailyHourIst : parsedCron.hourIst;
  const resolvedMinuteIst = Number.isFinite(dailyMinuteIst) ? dailyMinuteIst : parsedCron.minuteIst;
  const resolvedCronExpression = `${Math.max(0, Math.min(59, Math.floor(resolvedMinuteIst)))} ${Math.max(0, Math.min(23, Math.floor(resolvedHourIst)))} * * *`;
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE IF NOT EXISTS daily_updates (
      date_key TEXT PRIMARY KEY,
      generated_at TEXT NOT NULL,
      trigger_source TEXT NOT NULL,
      weather_provider TEXT NOT NULL,
      news_count INTEGER NOT NULL DEFAULT 0,
      payload_json TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_daily_updates_generated_at
      ON daily_updates (generated_at DESC);
  `);

  const upsertStmt = db.prepare(`
    INSERT OR REPLACE INTO daily_updates (
      date_key, generated_at, trigger_source, weather_provider, news_count, payload_json
    ) VALUES (?, ?, ?, ?, ?, ?)
  `);
  const getByDateStmt = db.prepare(`
    SELECT * FROM daily_updates WHERE date_key = ? LIMIT 1
  `);
  const getLatestStmt = db.prepare(`
    SELECT * FROM daily_updates ORDER BY date_key DESC, generated_at DESC LIMIT 1
  `);
  const getHistoryStmt = db.prepare(`
    SELECT date_key, generated_at, trigger_source, weather_provider, news_count, payload_json
    FROM daily_updates
    ORDER BY date_key DESC, generated_at DESC
    LIMIT ?
  `);

  let schedulerTimer = null;
  let schedulerRunning = false;
  let nextRunIso = null;
  let lastRunStatus = null;
  let totalRuns = 0;

  function hydrateRow(row) {
    if (!row) return null;
    try {
      const parsed = JSON.parse(row.payload_json);
      return {
        ...parsed,
        storedDateKey: row.date_key,
        storedAt: row.generated_at,
      };
    } catch (_) {
      return null;
    }
  }

  async function runDailySync({
    trigger = 'SCHEDULED_DAILY',
    nowDate = new Date(),
    bypassCache = true,
  } = {}) {
    if (typeof weatherFetcher !== 'function' || typeof newsFetcher !== 'function') {
      throw new Error('Both weatherFetcher and newsFetcher must be configured for daily updates');
    }

    const safeNow = nowDate instanceof Date && !Number.isNaN(nowDate.getTime()) ? nowDate : new Date();
    const dateKey = getIstDateKey(safeNow);
    const nextSchedule = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, safeNow);
    const errors = [];

    const [weatherResult, newsResult] = await Promise.all([
      Promise.resolve()
        .then(() => weatherFetcher({ bypassCache }))
        .catch((err) => {
          errors.push({ source: 'weather', message: err.message });
          return null;
        }),
      Promise.resolve()
        .then(() => newsFetcher({ bypassCache }))
        .catch((err) => {
          errors.push({ source: 'news_rss', message: err.message });
          return null;
        }),
    ]);

    if (!weatherResult && !newsResult) {
      lastRunStatus = {
        ok: false,
        trigger,
        dateKey,
        ranAt: safeNow.toISOString(),
        errors,
      };
      throw new Error('Daily sync failed: both weather and RSS news feeds were unreachable');
    }

    const parsedWeather = weatherResult ? parseOpenWeatherMapPayload(weatherResult) : null;
    const rawArticles = Array.isArray(newsResult?.articles) ? newsResult.articles : [];
    const sourceAudit = [
      {
        id: 'weather_api',
        name: parsedWeather ? parsedWeather.provider : 'Weather API',
        type: 'WEATHER',
        ok: Boolean(parsedWeather),
      },
      ...(Array.isArray(newsResult?.sources)
        ? newsResult.sources
        : [
            {
              id: 'balasore_rss_aggregator',
              name: newsResult?.provider || 'Balasore Local RSS Feeds',
              type: 'RSS',
              ok: Boolean(newsResult),
              count: rawArticles.length,
            },
          ]),
    ];

    const organized = organizeDailyUpdatePayload({
      dateKey,
      weather: parsedWeather,
      articles: rawArticles,
      sources: sourceAudit,
      nextScheduledAt: nextSchedule.nextRunIso,
      trigger,
      generatedAt: safeNow.toISOString(),
    });

    if (errors.length > 0) {
      organized.partialErrors = errors;
    }

    upsertStmt.run(
      organized.dateKey,
      organized.generatedAt,
      trigger,
      parsedWeather ? parsedWeather.provider : 'Unavailable',
      organized.news.totalCount,
      JSON.stringify(organized)
    );

    totalRuns += 1;
    lastRunStatus = {
      ok: true,
      trigger,
      dateKey: organized.dateKey,
      ranAt: organized.generatedAt,
      newsCount: organized.news.totalCount,
      weatherProvider: parsedWeather ? parsedWeather.provider : 'Unavailable',
      partialErrors: errors,
    };

    return organized;
  }

  function getLatestDailyUpdate() {
    return hydrateRow(getLatestStmt.get());
  }

  function getDailyUpdateByDate(dateKey) {
    return hydrateRow(getByDateStmt.get(String(dateKey || '').trim()));
  }

  function getDailyHistory(limit = 14) {
    const capped = Math.max(1, Math.min(30, Math.round(Number(limit) || 14)));
    return getHistoryStmt.all(capped).map((row) => {
      const payload = hydrateRow(row);
      return {
        dateKey: row.date_key,
        generatedAt: row.generated_at,
        trigger: row.trigger_source,
        weatherProvider: row.weather_provider,
        newsCount: row.news_count,
        digestHeadline: payload?.digestHeadline || '',
        temperatureC: payload?.weather?.temperatureC ?? null,
        condition: payload?.weather?.condition ?? null,
        breakingCount: payload?.news?.breakingCount ?? 0,
      };
    });
  }

  function scheduleNextTick() {
    if (!schedulerRunning) return;
    if (schedulerTimer) {
      clearTimeout(schedulerTimer);
      schedulerTimer = null;
    }
    const next = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, new Date());
    nextRunIso = next.nextRunIso;
    schedulerTimer = setTimeout(() => {
      runDailySync({ trigger: 'SCHEDULED_DAILY' })
        .catch(() => {})
        .finally(() => {
          scheduleNextTick();
        });
    }, next.delayMs);
    if (typeof schedulerTimer.unref === 'function') {
      schedulerTimer.unref();
    }
  }

  function startDailyScheduler({ runOnStartIfMissing = true } = {}) {
    schedulerRunning = true;
    scheduleNextTick();
    if (runOnStartIfMissing) {
      const todayKey = getIstDateKey(new Date());
      const existing = getDailyUpdateByDate(todayKey);
      if (!existing) {
        runDailySync({ trigger: 'STARTUP_INITIAL_SYNC' }).catch(() => {});
      }
    }
    return getSchedulerStatus();
  }

  function stopDailyScheduler() {
    schedulerRunning = false;
    if (schedulerTimer) {
      clearTimeout(schedulerTimer);
      schedulerTimer = null;
    }
  }

  function getSchedulerStatus() {
    const next = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, new Date());
    return {
      schedulerRunning,
      cronExpression: resolvedCronExpression,
      timezone: 'Asia/Kolkata',
      collection: 'DailyNewsWeatherUpdates',
      scheduleLabel: next.scheduleLabel,
      nextScheduledAt: schedulerRunning ? (nextRunIso || next.nextRunIso) : next.nextRunIso,
      totalRuns,
      lastRunStatus,
    };
  }

  function close() {
    stopDailyScheduler();
    db.close();
  }

  return {
    runDailySync,
    getLatestDailyUpdate,
    getDailyUpdateByDate,
    getDailyHistory,
    startDailyScheduler,
    stopDailyScheduler,
    getSchedulerStatus,
    close,
  };
}

module.exports = {
  getIstDateKey,
  computeNextDailyRunIso,
  createDailyUpdateService,
};
