'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');

const FOUR_HOURS_MS = 4 * 60 * 60 * 1000; // 14,400,000 ms (4 hours)
const FOUR_HOUR_CRON_EXPRESSION = '0 */4 * * *';
const UPDATES_SCHEMA_PATH = path.join(__dirname, 'schema', 'news_and_weather_updates.sql');

function computeArticleFingerprint(article = {}) {
  const normalizedUrl = String(article.url || article.link || '').trim().toLowerCase();
  const normalizedTitle = String(article.title || '').trim().toLowerCase();
  const key = normalizedUrl || normalizedTitle || crypto.randomUUID();
  return crypto.createHash('sha256').update(key).digest('hex').slice(0, 32);
}

/**
 * SQLite/SQL relational persistence store for Balasore News (RSS/NewsAPI) and
 * Weather Updates (OpenWeatherMap), backed by `schema/news_and_weather_updates.sql`.
 */
function createNewsAndWeatherDbStore({ dbPath = ':memory:' } = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  const schemaSql = fs.readFileSync(UPDATES_SCHEMA_PATH, 'utf8');
  db.exec(schemaSql);

  const upsertNewsStmt = db.prepare(`
    INSERT INTO balasore_news_articles (
      id, fingerprint, title, summary, source, category, section,
      article_url, image_url, published_at, fetched_at, is_breaking
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(fingerprint) DO UPDATE SET
      title = excluded.title,
      summary = excluded.summary,
      source = excluded.source,
      category = excluded.category,
      section = excluded.section,
      article_url = excluded.article_url,
      image_url = CASE WHEN excluded.image_url != '' THEN excluded.image_url ELSE balasore_news_articles.image_url END,
      published_at = excluded.published_at,
      fetched_at = excluded.fetched_at,
      is_breaking = excluded.is_breaking
  `);

  const insertWeatherStmt = db.prepare(`
    INSERT INTO balasore_weather_snapshots (
      id, location, provider, temperature_c, feels_like_c, humidity_percent,
      wind_speed_kmh, wind_direction_cardinal, rainfall_1h_mm,
      condition_label, alert_level, alert_headline, forecast_json, fetched_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);

  const insertRunLogStmt = db.prepare(`
    INSERT INTO balasore_sync_task_runs (
      run_id, trigger_source, cron_expression, interval_minutes, status,
      news_upserted, weather_saved, error_summary, ran_at, next_run_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);

  function upsertNewsArticles(articles = [], { fetchedAt = new Date().toISOString() } = {}) {
    let upsertedCount = 0;
    for (const item of articles) {
      if (!item || !item.title) continue;
      const fingerprint = computeArticleFingerprint(item);
      const id = String(item.id || `news_${fingerprint.slice(0, 14)}`);
      upsertNewsStmt.run(
        id,
        fingerprint,
        String(item.title).trim(),
        String(item.summary || item.description || '').trim(),
        String(item.source || 'Balasore News Desk').trim(),
        String(item.category || 'Local News').trim(),
        String(item.section || 'LOCAL_NEWS').trim(),
        String(item.url || item.link || '').trim(),
        String(item.imageUrl || '').trim(),
        String(item.publishedAt || fetchedAt),
        String(fetchedAt),
        item.isBreaking ? 1 : 0
      );
      upsertedCount += 1;
    }
    const countRow = db.prepare('SELECT COUNT(*) AS cnt FROM balasore_news_articles').get();
    return {
      upsertedCount,
      totalStored: Number(countRow?.cnt || 0),
    };
  }

  function saveWeatherSnapshot(weather = {}, { fetchedAt = new Date().toISOString() } = {}) {
    if (!weather || typeof weather !== 'object') return null;
    const id = `wx_${Date.now()}_${crypto.randomBytes(3).toString('hex')}`;
    const alertObj = weather.alert || weather.severeAlert || {};
    const validLevels = new Set(['NORMAL', 'ADVISORY', 'WARNING', 'URGENT', 'CRITICAL']);
    const rawLevel = String(alertObj.level || 'NORMAL').toUpperCase();
    const alertLevel = validLevels.has(rawLevel) ? rawLevel : 'NORMAL';

    insertWeatherStmt.run(
      id,
      String(weather.location || 'Balasore, Odisha'),
      String(weather.source || weather.provider || 'OpenWeatherMap / Open-Meteo'),
      Number(weather.temperatureC ?? 29.0),
      weather.feelsLikeC != null ? Number(weather.feelsLikeC) : null,
      weather.humidityPercent != null ? Math.round(Number(weather.humidityPercent)) : null,
      weather.windSpeedKmh != null ? Number(weather.windSpeedKmh) : null,
      String(weather.windDirectionCardinal || 'SE'),
      Number(weather.rainfall1hMm ?? 0),
      String(weather.condition || 'Partly Cloudy'),
      alertLevel,
      String(alertObj.title || alertObj.headline || ''),
      JSON.stringify(Array.isArray(weather.dailyForecast) ? weather.dailyForecast.slice(0, 7) : []),
      String(weather.fetchedAt || fetchedAt)
    );
    const countRow = db.prepare('SELECT COUNT(*) AS cnt FROM balasore_weather_snapshots').get();
    return {
      id,
      totalStored: Number(countRow?.cnt || 0),
    };
  }

  function recordTaskRun(runSummary) {
    insertRunLogStmt.run(
      String(runSummary.runId),
      String(runSummary.trigger || 'FOUR_HOUR_RUNNER'),
      String(runSummary.cronExpression || FOUR_HOUR_CRON_EXPRESSION),
      Math.round(Number(runSummary.intervalMinutes || 240)),
      String(runSummary.status || 'SUCCESS'),
      Number(runSummary.newsUpserted || 0),
      Number(runSummary.weatherSaved || 0),
      JSON.stringify(runSummary.errors || []),
      String(runSummary.ranAt || new Date().toISOString()),
      String(runSummary.nextRunAt || new Date(Date.now() + FOUR_HOURS_MS).toISOString())
    );
  }

  function listStoredNews({ category = 'ALL', limit = 25 } = {}) {
    const safeLimit = Math.max(1, Math.min(100, Number(limit) || 25));
    const cat = String(category || 'ALL').trim();
    const rows =
      cat && cat.toUpperCase() !== 'ALL'
        ? db
            .prepare(
              'SELECT * FROM balasore_news_articles WHERE LOWER(category) = LOWER(?) ORDER BY fetched_at DESC LIMIT ?'
            )
            .all(cat, safeLimit)
        : db.prepare('SELECT * FROM balasore_news_articles ORDER BY fetched_at DESC LIMIT ?').all(safeLimit);

    return rows.map((row) => ({
      id: row.id,
      title: row.title,
      summary: row.summary,
      source: row.source,
      category: row.category,
      section: row.section,
      url: row.article_url,
      imageUrl: row.image_url,
      publishedAt: row.published_at,
      fetchedAt: row.fetched_at,
      isBreaking: Boolean(row.is_breaking),
    }));
  }

  function listStoredWeatherSnapshots({ limit = 10 } = {}) {
    const safeLimit = Math.max(1, Math.min(50, Number(limit) || 10));
    const rows = db
      .prepare('SELECT * FROM balasore_weather_snapshots ORDER BY fetched_at DESC, rowid DESC LIMIT ?')
      .all(safeLimit);

    return rows.map((row) => {
      let dailyForecast = [];
      try {
        dailyForecast = JSON.parse(row.forecast_json || '[]');
      } catch (_) {}
      return {
        id: row.id,
        location: row.location,
        provider: row.provider,
        temperatureC: row.temperature_c,
        feelsLikeC: row.feels_like_c,
        humidityPercent: row.humidity_percent,
        windSpeedKmh: row.wind_speed_kmh,
        windDirectionCardinal: row.wind_direction_cardinal,
        rainfall1hMm: row.rainfall_1h_mm,
        condition: row.condition_label,
        alertLevel: row.alert_level,
        alertHeadline: row.alert_headline,
        dailyForecast,
        fetchedAt: row.fetched_at,
      };
    });
  }

  function listTaskRuns({ limit = 15 } = {}) {
    const safeLimit = Math.max(1, Math.min(50, Number(limit) || 15));
    return db
      .prepare('SELECT * FROM balasore_sync_task_runs ORDER BY ran_at DESC, rowid DESC LIMIT ?')
      .all(safeLimit)
      .map((row) => ({
        runId: row.run_id,
        trigger: row.trigger_source,
        cronExpression: row.cron_expression,
        intervalMinutes: row.interval_minutes,
        status: row.status,
        newsUpserted: row.news_upserted,
        weatherSaved: row.weather_saved,
        ranAt: row.ran_at,
        nextRunAt: row.next_run_at,
      }));
  }

  function getStats() {
    const newsCount = Number(db.prepare('SELECT COUNT(*) AS cnt FROM balasore_news_articles').get()?.cnt || 0);
    const weatherCount = Number(
      db.prepare('SELECT COUNT(*) AS cnt FROM balasore_weather_snapshots').get()?.cnt || 0
    );
    const runCount = Number(db.prepare('SELECT COUNT(*) AS cnt FROM balasore_sync_task_runs').get()?.cnt || 0);
    return {
      newsCount,
      weatherCount,
      runCount,
      schemaTables: ['balasore_news_articles', 'balasore_weather_snapshots', 'balasore_sync_task_runs'],
    };
  }

  function close() {
    db.close();
  }

  return {
    upsertNewsArticles,
    saveWeatherSnapshot,
    recordTaskRun,
    listStoredNews,
    listStoredWeatherSnapshots,
    listTaskRuns,
    getStats,
    close,
  };
}

/**
 * Automated 4-Hour Task Runner for Balasore News (RSS/NewsAPI) and OpenWeatherMap updates.
 * Refreshes both upstream feeds every 4 hours (14,400,000 ms) and persists
 * updates into SQLite (`balasore_news_articles`, `balasore_weather_snapshots`) and MongoDB if connected.
 */
function createFourHourTaskRunner({
  weatherFetcher,
  newsFetcher,
  dbStore = null,
  mongoStore = null,
  weatherAlertService = null,
  intervalMs = Number(process.env.FOUR_HOUR_REFRESH_INTERVAL_MS || FOUR_HOURS_MS),
  cronExpression = process.env.FOUR_HOUR_CRON_SCHEDULE || FOUR_HOUR_CRON_EXPRESSION,
} = {}) {
  const store = dbStore || createNewsAndWeatherDbStore({ dbPath: ':memory:' });
  const ownsStore = !dbStore;
  const safeIntervalMs = Math.max(
    10 * 1000,
    Number.isFinite(intervalMs) ? intervalMs : FOUR_HOURS_MS
  );
  const intervalHours = Number((safeIntervalMs / 3600000).toFixed(2));

  let timer = null;
  let running = false;
  let totalRuns = 0;
  let lastRun = null;
  let nextRunAt = null;

  async function runRefreshCycle({ trigger = 'FOUR_HOUR_SCHEDULER', bypassCache = true } = {}) {
    if (typeof weatherFetcher !== 'function' || typeof newsFetcher !== 'function') {
      throw new Error('4-hour task runner requires both weatherFetcher and newsFetcher');
    }

    const now = new Date();
    const ranAt = now.toISOString();
    const nextIso = new Date(now.getTime() + safeIntervalMs).toISOString();
    const runId = `sync4h_${now.getTime()}_${crypto.randomBytes(3).toString('hex')}`;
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
          errors.push({ source: 'rss_newsapi', message: err.message });
          return null;
        }),
    ]);

    let newsUpserted = 0;
    if (newsPayload && Array.isArray(newsPayload.articles)) {
      const sqlNewsRes = store.upsertNewsArticles(newsPayload.articles, { fetchedAt: ranAt });
      newsUpserted = sqlNewsRes.upsertedCount;
      if (mongoStore && typeof mongoStore.upsertNewsArticles === 'function') {
        await mongoStore.upsertNewsArticles(newsPayload.articles, { fetchedAt: ranAt }).catch(() => {});
      }
    }

    let weatherSaved = 0;
    if (weatherPayload) {
      const savedWx = store.saveWeatherSnapshot(weatherPayload, { fetchedAt: ranAt });
      if (savedWx) weatherSaved = 1;
      if (weatherAlertService && typeof weatherAlertService.evaluateAndDispatch === 'function') {
        await weatherAlertService.evaluateAndDispatch({ forceNotify: false }).catch(() => {});
      }
    }

    const status =
      errors.length === 0 ? 'SUCCESS' : weatherPayload || newsPayload ? 'PARTIAL' : 'FAILED';

    const runSummary = {
      runId,
      trigger,
      status,
      cronExpression,
      intervalMs: safeIntervalMs,
      intervalMinutes: Math.round(safeIntervalMs / 60000),
      intervalHours,
      newsUpserted,
      weatherSaved,
      errors,
      ranAt,
      nextRunAt: nextIso,
      storageStats: store.getStats(),
    };

    store.recordTaskRun(runSummary);
    totalRuns += 1;
    lastRun = runSummary;
    nextRunAt = nextIso;
    return runSummary;
  }

  function start({ runImmediately = false } = {}) {
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
    running = true;
    nextRunAt = new Date(Date.now() + safeIntervalMs).toISOString();
    timer = setInterval(() => {
      runRefreshCycle({ trigger: 'FOUR_HOUR_SCHEDULER' }).catch(() => {});
    }, safeIntervalMs);
    if (typeof timer.unref === 'function') {
      timer.unref();
    }
    if (runImmediately) {
      runRefreshCycle({ trigger: 'STARTUP_FOUR_HOUR_SYNC' }).catch(() => {});
    }
    return getStatus();
  }

  function stop() {
    running = false;
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
  }

  function close() {
    stop();
    if (ownsStore) {
      try {
        store.close();
      } catch (_) {}
    }
  }

  function getStatus() {
    return {
      runner: 'balasore-4hour-news-weather-runner',
      running,
      cronExpression,
      intervalMs: safeIntervalMs,
      intervalMinutes: Math.round(safeIntervalMs / 60000),
      intervalHours,
      totalRuns,
      nextRunAt: nextRunAt || new Date(Date.now() + safeIntervalMs).toISOString(),
      lastRun,
      storageStats: store.getStats(),
      recentRuns: store.listTaskRuns({ limit: 8 }),
    };
  }

  function getLatestStoredUpdates({ category = 'ALL', newsLimit = 25, weatherLimit = 10 } = {}) {
    return {
      schemaVersion: '1.0.0',
      runner: getStatus(),
      newsArticles: store.listStoredNews({ category, limit: newsLimit }),
      weatherSnapshots: store.listStoredWeatherSnapshots({ limit: weatherLimit }),
      taskRuns: store.listTaskRuns({ limit: 10 }),
    };
  }

  return {
    runRefreshCycle,
    start,
    stop,
    close,
    getStatus,
    getLatestStoredUpdates,
    store,
  };
}

module.exports = {
  FOUR_HOURS_MS,
  FOUR_HOUR_CRON_EXPRESSION,
  createNewsAndWeatherDbStore,
  createFourHourTaskRunner,
};
