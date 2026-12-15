'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const {
  parseOpenWeatherMapPayload,
  organizeDailyUpdatePayload,
} = require('./data_parser');
const {
  BALASORE_NEWS_SOURCES,
  NEWS_SECTIONS,
  classifyBalasoreNewsSection,
  curateRegionalBalasoreNews,
  normalizeNewsSectionKey,
  summarizeSectionCounts,
} = require('./news_scraper');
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
 * Daily automatic update & regional Balasore news curation service.
 * Fetches local Balasore news from reliable regional Odisha sources (Sambad, Pragativadi,
 * OrissaPOST, OdishaBytes, OdishaTV, KalingaTV, Google News Balasore) and weather telemetry
 * via cron schedule (`0 6 * * *` IST), curates and scores the regional content, and stores
 * both the curated articles in MongoDB (`NewsArticles`) and the daily digest snapshot in
 * MongoDB (`DailyNewsWeatherUpdates`).
 */
function createDailyUpdateService({
  dbPath = ':memory:',
  weatherFetcher,
  newsFetcher,
  mongoStore = null,
  weatherAlertService = null,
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

    CREATE TABLE IF NOT EXISTS aggregated_news_articles (
      id TEXT PRIMARY KEY,
      title TEXT NOT NULL,
      summary TEXT NOT NULL DEFAULT '',
      source TEXT NOT NULL DEFAULT 'Balasore News Desk',
      category TEXT NOT NULL,
      section_key TEXT NOT NULL,
      region TEXT NOT NULL DEFAULT 'BALASORE_DISTRICT',
      article_url TEXT NOT NULL DEFAULT '',
      image_url TEXT,
      published_at TEXT NOT NULL,
      fetched_at TEXT NOT NULL,
      date_key TEXT NOT NULL,
      is_breaking INTEGER NOT NULL DEFAULT 0,
      curation_score INTEGER NOT NULL DEFAULT 60
    );
    CREATE INDEX IF NOT EXISTS idx_agg_news_section_pub
      ON aggregated_news_articles (section_key, published_at DESC);
    CREATE INDEX IF NOT EXISTS idx_agg_news_date_pub
      ON aggregated_news_articles (date_key, published_at DESC);

    CREATE TABLE IF NOT EXISTS cron_job_runs (
      run_id TEXT PRIMARY KEY,
      trigger_source TEXT NOT NULL,
      cron_expression TEXT NOT NULL,
      date_key TEXT NOT NULL,
      started_at TEXT NOT NULL,
      completed_at TEXT NOT NULL,
      duration_ms INTEGER NOT NULL DEFAULT 0,
      status TEXT NOT NULL,
      weather_provider TEXT NOT NULL DEFAULT '',
      news_provider TEXT NOT NULL DEFAULT '',
      news_count INTEGER NOT NULL DEFAULT 0,
      severe_alert_dispatched INTEGER NOT NULL DEFAULT 0,
      error_summary TEXT NOT NULL DEFAULT ''
    );
    CREATE INDEX IF NOT EXISTS idx_cron_job_runs_started_at
      ON cron_job_runs (started_at DESC);
  `);

  const upsertStmt = db.prepare(`
    INSERT OR REPLACE INTO daily_updates (
      date_key, generated_at, trigger_source, weather_provider, news_count, payload_json
    ) VALUES (?, ?, ?, ?, ?, ?)
  `);
  const upsertAggregatedNewsStmt = db.prepare(`
    INSERT OR REPLACE INTO aggregated_news_articles (
      id, title, summary, source, category, section_key, region,
      article_url, image_url, published_at, fetched_at, date_key,
      is_breaking, curation_score
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const countAggregatedNewsStmt = db.prepare(`
    SELECT COUNT(*) AS cnt FROM aggregated_news_articles
  `);
  const listAggregatedNewsAllStmt = db.prepare(`
    SELECT * FROM aggregated_news_articles
    ORDER BY is_breaking DESC, published_at DESC, curation_score DESC
    LIMIT ?
  `);
  const listAggregatedNewsBySectionStmt = db.prepare(`
    SELECT * FROM aggregated_news_articles
    WHERE section_key = ?
    ORDER BY is_breaking DESC, published_at DESC, curation_score DESC
    LIMIT ?
  `);
  const sectionCountsAggregatedStmt = db.prepare(`
    SELECT section_key, COUNT(*) AS cnt
    FROM aggregated_news_articles
    GROUP BY section_key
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
  const insertCronRunStmt = db.prepare(`
    INSERT OR REPLACE INTO cron_job_runs (
      run_id, trigger_source, cron_expression, date_key, started_at, completed_at,
      duration_ms, status, weather_provider, news_provider, news_count,
      severe_alert_dispatched, error_summary
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const listCronRunsStmt = db.prepare(`
    SELECT * FROM cron_job_runs
    ORDER BY started_at DESC
    LIMIT ?
  `);
  const countCronRunsStmt = db.prepare(`
    SELECT COUNT(*) AS cnt FROM cron_job_runs
  `);

  let schedulerTimer = null;
  let activeNodeCronTask = null;
  let schedulerEngine = 'idle';
  let schedulerRunning = false;
  let nextRunIso = null;
  const persistedRunRow = listCronRunsStmt.get(1);
  let lastRunStatus = persistedRunRow
    ? {
        ok: persistedRunRow.status === 'SUCCESS' || persistedRunRow.status === 'PARTIAL',
        runId: persistedRunRow.run_id,
        trigger: persistedRunRow.trigger_source,
        dateKey: persistedRunRow.date_key,
        ranAt: persistedRunRow.completed_at,
        newsCount: persistedRunRow.news_count,
        weatherProvider: persistedRunRow.weather_provider,
        newsProvider: persistedRunRow.news_provider,
        partialErrors: persistedRunRow.error_summary ? [{ message: persistedRunRow.error_summary }] : [],
      }
    : null;
  let lastCuratedBatch = null;
  let lastWeatherAlertCheck = null;
  let totalRuns = Number(countCronRunsStmt.get()?.cnt || 0);

  function recordCronRun({
    trigger,
    dateKey,
    startedAtMs,
    status,
    weatherProvider = '',
    newsProvider = '',
    newsCount = 0,
    severeAlertDispatched = false,
    errorSummary = '',
  }) {
    const completedAtMs = Date.now();
    const runId = `cron_${startedAtMs}_${Math.random().toString(36).slice(2, 8)}`;
    insertCronRunStmt.run(
      runId,
      String(trigger || 'SCHEDULED_DAILY'),
      resolvedCronExpression,
      String(dateKey || getIstDateKey()),
      new Date(startedAtMs).toISOString(),
      new Date(completedAtMs).toISOString(),
      Math.max(0, completedAtMs - startedAtMs),
      String(status || 'SUCCESS'),
      String(weatherProvider || ''),
      String(newsProvider || ''),
      Math.max(0, Math.round(Number(newsCount) || 0)),
      severeAlertDispatched ? 1 : 0,
      String(errorSummary || '').slice(0, 400)
    );
    return runId;
  }

  function getCronRunHistory(limit = 15) {
    const safeLimit = Math.max(1, Math.min(50, Math.round(Number(limit) || 15)));
    return listCronRunsStmt.all(safeLimit).map((row) => ({
      runId: row.run_id,
      trigger: row.trigger_source,
      cronExpression: row.cron_expression,
      dateKey: row.date_key,
      startedAt: row.started_at,
      completedAt: row.completed_at,
      durationMs: row.duration_ms,
      status: row.status,
      weatherProvider: row.weather_provider,
      newsProvider: row.news_provider,
      newsCount: row.news_count,
      severeAlertDispatched: Boolean(row.severe_alert_dispatched),
      errorSummary: row.error_summary || null,
    }));
  }

  function persistAggregatedNewsToSqlite(articles = [], { dateKey, fetchedAt }) {
    let upserted = 0;
    for (const art of Array.isArray(articles) ? articles : []) {
      if (!art || !art.title) continue;
      const category = art.category && NEWS_SECTIONS.includes(art.category)
        ? art.category
        : classifyBalasoreNewsSection(art.title, art.summary || '');
      const sectionKey = normalizeNewsSectionKey(category);
      const id = String(art.id || `agg_${Date.now()}_${upserted}`);
      upsertAggregatedNewsStmt.run(
        id,
        String(art.title).trim(),
        String(art.summary || art.title).trim().slice(0, 320),
        String(art.source || 'Balasore News Desk').trim(),
        category,
        sectionKey,
        String(art.region || 'BALASORE_DISTRICT'),
        String(art.url || '').trim(),
        art.imageUrl || null,
        String(art.publishedAt || fetchedAt),
        String(fetchedAt),
        String(dateKey),
        art.isBreaking ? 1 : 0,
        Number.isFinite(Number(art.curationScore)) ? Math.round(Number(art.curationScore)) : 65
      );
      upserted += 1;
    }
    const totalStored = Number(countAggregatedNewsStmt.get()?.cnt || 0);
    return { upsertedCount: upserted, totalStored };
  }

  function detectDailySevereWeatherChange(previousDaily, currentWeather) {
    if (!currentWeather) {
      return { changed: false, escalated: false, summary: 'No current weather available' };
    }
    const prevWeather = previousDaily?.weather || null;
    const prevLevel = String(prevWeather?.alert?.level || 'NORMAL').toUpperCase();
    const currLevel = String(currentWeather?.alert?.level || 'NORMAL').toUpperCase();
    const rank = { NORMAL: 0, ADVISORY: 1, WARNING: 2, URGENT: 3, CRITICAL: 4, CYCLONE_ALERT: 4, SEVERE: 4 };
    const prevRank = rank[prevLevel] ?? 0;
    const currRank = rank[currLevel] ?? 0;
    const tempDelta = prevWeather && Number.isFinite(Number(prevWeather.temperatureC)) && Number.isFinite(Number(currentWeather.temperatureC))
      ? Number((Number(currentWeather.temperatureC) - Number(prevWeather.temperatureC)).toFixed(1))
      : 0;
    const windDelta = prevWeather && Number.isFinite(Number(prevWeather.windSpeedKmh)) && Number.isFinite(Number(currentWeather.windSpeedKmh))
      ? Number((Number(currentWeather.windSpeedKmh) - Number(prevWeather.windSpeedKmh)).toFixed(1))
      : 0;
    const escalated = currRank > prevRank && currRank >= 2;
    const severeActive = Boolean(currentWeather?.alert?.isSevere) || currRank >= 2;
    return {
      changed: escalated || Math.abs(tempDelta) >= 4 || Math.abs(windDelta) >= 15,
      escalated,
      severeActive,
      previousLevel: prevLevel,
      currentLevel: currLevel,
      temperatureDeltaC: tempDelta,
      windSpeedDeltaKmh: windDelta,
      summary: severeActive
        ? `Severe weather change (${prevLevel} -> ${currLevel}): ${currentWeather?.alert?.title || currentWeather?.condition || 'Alert active'}`
        : `Normal coastal trend (ΔT ${tempDelta >= 0 ? '+' : ''}${tempDelta}°C, ΔWind ${windDelta >= 0 ? '+' : ''}${windDelta} km/h)`,
    };
  }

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

  /**
   * Scrapes/fetches regional Balasore news, runs curation scoring & block tagging,
   * and persists the curated content directly into the MongoDB `NewsArticles` collection.
   */
  async function runDailyCuratedNewsJob({
    trigger = 'SCHEDULED_DAILY_CURATION',
    nowDate = new Date(),
    bypassCache = true,
  } = {}) {
    if (typeof newsFetcher !== 'function') {
      throw new Error('newsFetcher must be configured for daily regional news curation');
    }
    const safeNow = nowDate instanceof Date && !Number.isNaN(nowDate.getTime()) ? nowDate : new Date();
    const dateKey = getIstDateKey(safeNow);
    const nextSchedule = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, safeNow);

    const newsResult = await newsFetcher({ bypassCache });
    const rawArticles = Array.isArray(newsResult?.articles) ? newsResult.articles : [];
    const curatedArticles = curateRegionalBalasoreNews(rawArticles, { maxArticles: 30 });

    const sqliteNewsResult = persistAggregatedNewsToSqlite(curatedArticles, {
      dateKey,
      fetchedAt: newsResult?.fetchedAt || safeNow.toISOString(),
    });

    let mongoResult = {
      upsertedCount: curatedArticles.length,
      totalStored: curatedArticles.length,
      collection: 'NewsArticles',
    };
    if (mongoStore && typeof mongoStore.upsertNewsArticles === 'function') {
      mongoResult = await mongoStore.upsertNewsArticles(curatedArticles, {
        fetchedAt: newsResult?.fetchedAt || safeNow.toISOString(),
      });
    }

    const regionBreakdown = {};
    for (const art of curatedArticles) {
      const reg = art.region || 'BALASORE_DISTRICT';
      regionBreakdown[reg] = (regionBreakdown[reg] || 0) + 1;
    }

    lastCuratedBatch = {
      dateKey,
      generatedAt: safeNow.toISOString(),
      trigger,
      provider: newsResult?.provider || 'Balasore Regional RSS & Web Scraper',
      collection: 'NewsArticles',
      sqliteTable: 'aggregated_news_articles',
      sqliteUpsertedCount: sqliteNewsResult.upsertedCount,
      sqliteTotalStored: sqliteNewsResult.totalStored,
      upsertedCount: mongoResult.upsertedCount,
      totalStoredInMongo: mongoResult.totalStored,
      curatedCount: curatedArticles.length,
      breakingCount: curatedArticles.filter((a) => a.isBreaking).length,
      sectionCounts: summarizeSectionCounts(curatedArticles),
      regionBreakdown,
      sources: Array.isArray(newsResult?.sources) ? newsResult.sources : BALASORE_NEWS_SOURCES,
      nextScheduledAt: nextSchedule.nextRunIso,
      articles: curatedArticles,
    };

    return lastCuratedBatch;
  }

  /**
   * Dedicated daily severe weather change check worker.
   * Compares live Balasore weather with the previous stored snapshot and triggers
   * automated push notifications via weatherAlertService when severe weather alerts are issued.
   */
  async function runDailySevereWeatherCheck({
    trigger = 'DAILY_WEATHER_CHANGE_WORKER',
    weatherOverride = null,
    forceNotify = false,
  } = {}) {
    const previousDaily = getLatestDailyUpdate();
    const weather = weatherOverride || (typeof weatherFetcher === 'function' ? await weatherFetcher({ bypassCache: true }) : null);
    if (!weather) {
      throw new Error('weatherFetcher is not configured for daily severe weather checks');
    }
    const changeAnalysis = detectDailySevereWeatherChange(previousDaily, weather);
    let dispatchResult = null;
    if (weatherAlertService && typeof weatherAlertService.evaluateAndDispatch === 'function') {
      dispatchResult = await weatherAlertService.evaluateAndDispatch({
        weatherOverride: weather,
        forceNotify: Boolean(forceNotify || changeAnalysis.escalated),
      });
      if (dispatchResult?.alert && mongoStore && typeof mongoStore.upsertWeatherAlert === 'function') {
        await mongoStore.upsertWeatherAlert(dispatchResult.alert).catch(() => {});
      }
    }
    lastWeatherAlertCheck = {
      trigger,
      checkedAt: new Date().toISOString(),
      location: weather.location || 'Balasore, Odisha',
      provider: weather.provider || 'OpenWeatherMap Live API',
      changeAnalysis,
      pushNotificationDispatched: Boolean(dispatchResult?.dispatched),
      dispatchResult,
    };
    return lastWeatherAlertCheck;
  }

  function queryAggregatedNews({ section = 'ALL', query = '', limit = 30 } = {}) {
    const safeLimit = Math.max(1, Math.min(100, Math.round(Number(limit) || 30)));
    const normalizedSection = normalizeNewsSectionKey(section);
    const q = String(query || '').trim().toLowerCase();
    const rawRows = normalizedSection === 'ALL'
      ? listAggregatedNewsAllStmt.all(q ? 100 : safeLimit)
      : listAggregatedNewsBySectionStmt.all(normalizedSection, q ? 100 : safeLimit);

    const mapped = rawRows.map((row) => ({
      id: row.id,
      title: row.title,
      summary: row.summary,
      source: row.source,
      category: row.category,
      sectionKey: row.section_key,
      region: row.region,
      url: row.article_url,
      imageUrl: row.image_url,
      publishedAt: row.published_at,
      fetchedAt: row.fetched_at,
      dateKey: row.date_key,
      isBreaking: Boolean(row.is_breaking),
      curationScore: row.curation_score,
    }));

    const filtered = q
      ? mapped.filter((art) =>
          `${art.title} ${art.summary} ${art.source} ${art.category} ${art.region}`.toLowerCase().includes(q)
        ).slice(0, safeLimit)
      : mapped;

    const counts = {
      ALL: Number(countAggregatedNewsStmt.get()?.cnt || 0),
      LOCAL: 0,
      POLITICS: 0,
      EVENTS: 0,
      COMMUNITY: 0,
      WEATHER: 0,
      SPORTS: 0,
      TOURISM: 0,
    };
    for (const r of sectionCountsAggregatedStmt.all()) {
      if (Object.prototype.hasOwnProperty.call(counts, r.section_key)) {
        counts[r.section_key] = Number(r.cnt || 0);
      }
    }

    return {
      section: normalizedSection,
      query: q,
      sections: NEWS_SECTIONS,
      sectionCounts: counts,
      totalStored: counts.ALL,
      count: filtered.length,
      articles: filtered,
    };
  }

  async function runDailySync({
    trigger = 'SCHEDULED_DAILY',
    nowDate = new Date(),
    bypassCache = true,
    maxRetries = 1,
  } = {}) {
    if (typeof weatherFetcher !== 'function' || typeof newsFetcher !== 'function') {
      throw new Error('Both weatherFetcher and newsFetcher must be configured for daily updates');
    }

    const startedAtMs = Date.now();
    const safeNow = nowDate instanceof Date && !Number.isNaN(nowDate.getTime()) ? nowDate : new Date();
    const dateKey = getIstDateKey(safeNow);
    const nextSchedule = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, safeNow);
    const errors = [];

    const fetchWithRetry = async (label, fn) => {
      const attempts = Math.max(1, Math.min(3, Math.floor(Number(maxRetries) || 1) + 1));
      let lastErr = null;
      for (let attempt = 1; attempt <= attempts; attempt += 1) {
        try {
          return await fn();
        } catch (err) {
          lastErr = err;
          if (attempt < attempts) {
            await new Promise((resolve) => setTimeout(resolve, 150 * attempt));
          }
        }
      }
      errors.push({ source: label, message: lastErr ? lastErr.message : 'Upstream unavailable' });
      return null;
    };

    const [weatherResult, newsResult] = await Promise.all([
      fetchWithRetry('weather', () => weatherFetcher({ bypassCache })),
      fetchWithRetry('news_rss', () => newsFetcher({ bypassCache })),
    ]);

    if (!weatherResult && !newsResult) {
      lastRunStatus = {
        ok: false,
        trigger,
        dateKey,
        ranAt: safeNow.toISOString(),
        errors,
      };
      recordCronRun({
        trigger,
        dateKey,
        startedAtMs,
        status: 'FAILED',
        errorSummary: errors.map((e) => `${e.source}: ${e.message}`).join('; '),
      });
      throw new Error('Daily sync failed: both weather and RSS news feeds were unreachable');
    }

    const previousDaily = getLatestDailyUpdate();
    const parsedWeather = weatherResult ? parseOpenWeatherMapPayload(weatherResult) : null;
    const rawArticles = Array.isArray(newsResult?.articles) ? newsResult.articles : [];
    const curatedArticles = curateRegionalBalasoreNews(rawArticles, { maxArticles: 30 });

    const sqliteNewsSaved = curatedArticles.length > 0
      ? persistAggregatedNewsToSqlite(curatedArticles, {
          dateKey,
          fetchedAt: newsResult?.fetchedAt || safeNow.toISOString(),
        })
      : { upsertedCount: 0, totalStored: Number(countAggregatedNewsStmt.get()?.cnt || 0) };

    let mongoNewsUpserted = 0;
    let mongoNewsTotalStored = 0;
    if (mongoStore && typeof mongoStore.upsertNewsArticles === 'function' && curatedArticles.length > 0) {
      const savedNews = await mongoStore.upsertNewsArticles(curatedArticles, {
        fetchedAt: newsResult?.fetchedAt || safeNow.toISOString(),
      });
      mongoNewsUpserted = savedNews.upsertedCount || 0;
      mongoNewsTotalStored = savedNews.totalStored || 0;
    }

    // Evaluate severe weather changes on every daily sync and dispatch push alerts automatically
    const weatherChangeAnalysis = detectDailySevereWeatherChange(previousDaily, weatherResult);
    let dailySeverePushDispatch = null;
    if (weatherResult && weatherAlertService && typeof weatherAlertService.evaluateAndDispatch === 'function') {
      try {
        dailySeverePushDispatch = await weatherAlertService.evaluateAndDispatch({
          weatherOverride: weatherResult,
          forceNotify: weatherChangeAnalysis.escalated,
        });
        if (dailySeverePushDispatch?.alert && mongoStore && typeof mongoStore.upsertWeatherAlert === 'function') {
          await mongoStore.upsertWeatherAlert(dailySeverePushDispatch.alert).catch(() => {});
        }
        lastWeatherAlertCheck = {
          trigger,
          checkedAt: safeNow.toISOString(),
          location: weatherResult.location || 'Balasore, Odisha',
          provider: weatherResult.provider || 'OpenWeatherMap Live API',
          changeAnalysis: weatherChangeAnalysis,
          pushNotificationDispatched: Boolean(dailySeverePushDispatch?.dispatched),
          dispatchResult: dailySeverePushDispatch,
        };
      } catch (err) {
        errors.push({ source: 'weather_alert_dispatch', message: err.message });
      }
    }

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
              count: curatedArticles.length,
            },
          ]),
    ];

    const organized = organizeDailyUpdatePayload({
      dateKey,
      weather: parsedWeather,
      articles: curatedArticles,
      sources: sourceAudit,
      nextScheduledAt: nextSchedule.nextRunIso,
      trigger,
      generatedAt: safeNow.toISOString(),
    });

    organized.severeWeatherWorker = {
      changeAnalysis: weatherChangeAnalysis,
      pushNotificationDispatched: Boolean(dailySeverePushDispatch?.dispatched),
      dispatchReason: dailySeverePushDispatch?.reason || (dailySeverePushDispatch?.dispatched ? 'DISPATCHED' : 'NO_ALERT_SERVICE'),
      recipientsNotified: dailySeverePushDispatch?.recipientsNotified || 0,
    };

    organized.sqliteNewsPersistence = {
      table: 'aggregated_news_articles',
      upsertedCount: sqliteNewsSaved.upsertedCount,
      totalStored: sqliteNewsSaved.totalStored,
    };

    organized.mongoPersistence = {
      collectionsUpdated: ['DailyNewsWeatherUpdates', 'NewsArticles'],
      newsUpsertedCount: mongoNewsUpserted,
      totalStoredNewsInMongo: mongoNewsTotalStored,
    };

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

    if (mongoStore && typeof mongoStore.upsertDailyNewsWeatherSnapshot === 'function') {
      await mongoStore.upsertDailyNewsWeatherSnapshot(organized).catch(() => {});
    }

    lastCuratedBatch = {
      dateKey: organized.dateKey,
      generatedAt: organized.generatedAt,
      trigger,
      provider: newsResult?.provider || 'Balasore Regional RSS & Web Scraper',
      collection: 'NewsArticles',
      upsertedCount: mongoNewsUpserted,
      totalStoredInMongo: mongoNewsTotalStored,
      curatedCount: organized.news.totalCount,
      breakingCount: organized.news.breakingCount,
      sectionCounts: organized.news.sectionCounts,
      regionBreakdown: organized.news.regionCounts || {},
      sources: sourceAudit.filter((s) => s.type !== 'WEATHER'),
      nextScheduledAt: nextSchedule.nextRunIso,
      articles: organized.news.articles,
    };

    totalRuns += 1;
    const runId = recordCronRun({
      trigger,
      dateKey: organized.dateKey,
      startedAtMs,
      status: errors.length > 0 ? 'PARTIAL' : 'SUCCESS',
      weatherProvider: parsedWeather ? parsedWeather.provider : 'Unavailable',
      newsProvider: newsResult?.provider || 'Balasore Regional RSS & Web Scraper',
      newsCount: organized.news.totalCount,
      severeAlertDispatched: Boolean(dailySeverePushDispatch?.dispatched),
      errorSummary: errors.map((e) => `${e.source}: ${e.message}`).join('; '),
    });
    lastRunStatus = {
      ok: true,
      runId,
      trigger,
      dateKey: organized.dateKey,
      ranAt: organized.generatedAt,
      newsCount: organized.news.totalCount,
      mongoNewsUpserted,
      mongoNewsTotalStored,
      weatherProvider: parsedWeather ? parsedWeather.provider : 'Unavailable',
      newsProvider: newsResult?.provider || 'Balasore Regional RSS & Web Scraper',
      partialErrors: errors,
    };

    return organized;
  }

  function getLatestDailyUpdate() {
    return hydrateRow(getLatestStmt.get());
  }

  function getLatestCuratedNewsBatch() {
    if (lastCuratedBatch) {
      return lastCuratedBatch;
    }
    const latest = getLatestDailyUpdate();
    if (!latest || !latest.news) return null;
    return {
      dateKey: latest.dateKey,
      generatedAt: latest.generatedAt,
      trigger: latest.trigger,
      provider: 'Balasore Regional RSS & Web Scraper',
      collection: 'NewsArticles',
      curatedCount: latest.news.totalCount,
      breakingCount: latest.news.breakingCount,
      sectionCounts: latest.news.sectionCounts,
      regionBreakdown: latest.news.regionCounts || {},
      articles: latest.news.articles || [],
    };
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
    stopDailyScheduler();
    schedulerRunning = true;
    const next = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, new Date());
    nextRunIso = next.nextRunIso;

    let startedViaNodeCron = false;
    try {
      // Optional node-cron support when installed; falls back cleanly to precision IST timer
      // eslint-disable-next-line global-require
      const nodeCron = require('node-cron');
      if (nodeCron && typeof nodeCron.schedule === 'function') {
        activeNodeCronTask = nodeCron.schedule(
          resolvedCronExpression,
          () => {
            runDailySync({ trigger: 'NODE_CRON_DAILY' })
              .catch(() => {})
              .finally(() => {
                nextRunIso = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, new Date()).nextRunIso;
              });
          },
          { timezone: 'Asia/Kolkata' }
        );
        schedulerEngine = 'node-cron';
        startedViaNodeCron = true;
      }
    } catch (_) {
      startedViaNodeCron = false;
    }

    if (!startedViaNodeCron) {
      schedulerEngine = 'native-ist-cron-timer';
      scheduleNextTick();
    }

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
    schedulerEngine = 'idle';
    if (activeNodeCronTask && typeof activeNodeCronTask.stop === 'function') {
      activeNodeCronTask.stop();
      activeNodeCronTask = null;
    }
    if (schedulerTimer) {
      clearTimeout(schedulerTimer);
      schedulerTimer = null;
    }
  }

  function getSchedulerStatus() {
    const next = computeNextDailyRunIso(resolvedHourIst, resolvedMinuteIst, new Date());
    return {
      schedulerRunning,
      schedulerEngine,
      cronExpression: resolvedCronExpression,
      timezone: 'Asia/Kolkata',
      collection: 'DailyNewsWeatherUpdates',
      targetCollections: ['NewsArticles', 'DailyNewsWeatherUpdates'],
      regionalSourcesCount: BALASORE_NEWS_SOURCES.length,
      scheduleLabel: next.scheduleLabel,
      nextScheduledAt: schedulerRunning ? (nextRunIso || next.nextRunIso) : next.nextRunIso,
      totalRuns,
      lastRunStatus,
      lastWeatherAlertCheck,
      sqliteAggregatedNewsCount: Number(countAggregatedNewsStmt.get()?.cnt || 0),
    };
  }

  function close() {
    stopDailyScheduler();
    db.close();
  }

  return {
    runDailySync,
    runDailyCuratedNewsJob,
    runDailySevereWeatherCheck,
    queryAggregatedNews,
    getLatestDailyUpdate,
    getLatestCuratedNewsBatch,
    getDailyUpdateByDate,
    getDailyHistory,
    getCronRunHistory,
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
