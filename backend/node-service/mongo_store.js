'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const {
  classifyBalasoreNewsSection,
  computeRegionalCurationMetadata,
  normalizeNewsSectionKey,
  summarizeSectionCounts,
} = require('./news_scraper');
const {
  TOURISM_CATEGORY_TAXONOMY,
  TOURISM_HOTSPOTS_MONGO_SCHEMA,
  NEWS_ARTICLES_MONGO_SCHEMA,
  WEATHER_ALERTS_MONGO_SCHEMA,
  DAILY_NEWS_WEATHER_MONGO_SCHEMA,
  registerMongooseModels,
} = require('./mongodb_architecture');

function isValidMongoUri(uri) {
  const trimmed = String(uri || '').trim();
  if (!trimmed) return false;
  if (/YOUR_|PLACEHOLDER|REPLACE_ME/i.test(trimmed)) return false;
  return /^mongodb(\+srv)?:\/\//i.test(trimmed);
}

/**
 * MongoDB-backed persistence repository for Baleshwar 360 Node.js service.
 * Collections managed:
 *  - `NewsArticles`: Deduplicated, curated regional Balasore RSS/Web/NewsAPI headlines
 *  - `WeatherAlerts`: OpenWeatherMap live weather warnings & IMD official bulletins
 *  - `DailyNewsWeatherUpdates`: Daily scheduled curated Balasore news & weather snapshots
 *  - `TourismHotspots`: Categorized Balasore tourism spots with descriptions, GeoJSON & image URLs
 *
 * Uses official `mongoose` / `mongodb` driver automatically when `MONGODB_URI` is provided and
 * the driver package is present, and seamlessly falls back to a local SQLite document store
 * (`node:sqlite`) so development and automated tests work with zero manual DB setup.
 */
function createMongoDataStore({
  dbPath = ':memory:',
  mongoUri = process.env.MONGODB_URI || '',
  mongooseDriver = null,
} = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }

  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE IF NOT EXISTS mongo_news_articles (
      id TEXT PRIMARY KEY,
      title TEXT NOT NULL,
      summary TEXT NOT NULL DEFAULT '',
      source TEXT NOT NULL,
      source_id TEXT NOT NULL DEFAULT 'rss',
      url TEXT NOT NULL DEFAULT '',
      image_url TEXT,
      category TEXT NOT NULL,
      region TEXT NOT NULL DEFAULT 'BALASORE_DISTRICT',
      is_breaking INTEGER NOT NULL DEFAULT 0,
      priority_score INTEGER NOT NULL DEFAULT 50,
      curation_score INTEGER NOT NULL DEFAULT 60,
      reliability_tier TEXT NOT NULL DEFAULT 'AGGREGATOR_VERIFIED',
      is_curated INTEGER NOT NULL DEFAULT 1,
      ingestion_method TEXT NOT NULL DEFAULT 'RSS',
      published_at TEXT NOT NULL,
      fetched_at TEXT NOT NULL,
      doc_json TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_mongo_news_cat_pub
      ON mongo_news_articles (category, published_at DESC);
    CREATE INDEX IF NOT EXISTS idx_mongo_news_pub
      ON mongo_news_articles (published_at DESC);

    CREATE TABLE IF NOT EXISTS mongo_weather_alerts (
      id TEXT PRIMARY KEY,
      fingerprint TEXT NOT NULL,
      location TEXT NOT NULL,
      severity TEXT NOT NULL,
      category TEXT NOT NULL,
      title TEXT NOT NULL,
      message TEXT NOT NULL,
      source_type TEXT NOT NULL DEFAULT 'THRESHOLD_ENGINE',
      sender_name TEXT NOT NULL DEFAULT 'OpenWeatherMap',
      temperature_c REAL,
      rainfall_1h_mm REAL,
      wind_speed_kmh REAL,
      provider TEXT NOT NULL DEFAULT 'OpenWeatherMap Live API',
      active INTEGER NOT NULL DEFAULT 1,
      triggered_at TEXT NOT NULL,
      doc_json TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_mongo_alerts_triggered
      ON mongo_weather_alerts (triggered_at DESC);
    CREATE INDEX IF NOT EXISTS idx_mongo_alerts_sev_active
      ON mongo_weather_alerts (severity, active);

    CREATE TABLE IF NOT EXISTS mongo_daily_news_weather_updates (
      date_key TEXT PRIMARY KEY,
      generated_at TEXT NOT NULL,
      trigger_source TEXT NOT NULL,
      news_count INTEGER NOT NULL DEFAULT 0,
      doc_json TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_mongo_daily_generated_at
      ON mongo_daily_news_weather_updates (generated_at DESC);
  `);

  const upsertNewsStmt = db.prepare(`
    INSERT OR REPLACE INTO mongo_news_articles (
      id, title, summary, source, source_id, url, image_url, category, region,
      is_breaking, priority_score, curation_score, reliability_tier, is_curated,
      ingestion_method, published_at, fetched_at, doc_json
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const listNewsStmt = db.prepare(`
    SELECT doc_json FROM mongo_news_articles
    ORDER BY is_breaking DESC, curation_score DESC, published_at DESC, priority_score DESC
    LIMIT ?
  `);
  const countNewsStmt = db.prepare(`SELECT COUNT(*) AS cnt FROM mongo_news_articles`);

  const upsertAlertStmt = db.prepare(`
    INSERT OR REPLACE INTO mongo_weather_alerts (
      id, fingerprint, location, severity, category, title, message,
      source_type, sender_name, temperature_c, rainfall_1h_mm, wind_speed_kmh,
      provider, active, triggered_at, doc_json
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const listAlertsStmt = db.prepare(`
    SELECT doc_json FROM mongo_weather_alerts
    ORDER BY triggered_at DESC
    LIMIT ?
  `);
  const countAlertsStmt = db.prepare(`SELECT COUNT(*) AS cnt FROM mongo_weather_alerts`);

  const upsertDailySnapshotStmt = db.prepare(`
    INSERT OR REPLACE INTO mongo_daily_news_weather_updates (
      date_key, generated_at, trigger_source, news_count, doc_json
    ) VALUES (?, ?, ?, ?, ?)
  `);
  const countDailySnapshotStmt = db.prepare(`SELECT COUNT(*) AS cnt FROM mongo_daily_news_weather_updates`);

  let remoteModels = null;
  let remoteConnected = false;
  let remoteConnectionError = null;
  let connectPromise = null;

  async function ensureMongoConnection() {
    if (!isValidMongoUri(mongoUri)) {
      return null;
    }
    if (remoteModels && remoteConnected) {
      return remoteModels;
    }
    if (connectPromise) {
      return connectPromise;
    }

    connectPromise = (async () => {
      try {
        const driver = mongooseDriver || require('mongoose');
        if (driver.connection && driver.connection.readyState === 0) {
          await driver.connect(mongoUri, { serverSelectionTimeoutMS: 5000 });
        }
        remoteModels = registerMongooseModels(driver);
        remoteConnected = true;
        remoteConnectionError = null;
        return remoteModels;
      } catch (err) {
        remoteConnectionError = err.message;
        return null;
      } finally {
        connectPromise = null;
      }
    })();

    return connectPromise;
  }

  function normalizeNewsDocument(article, fetchedAt = new Date().toISOString()) {
    if (!article || !article.title) return null;
    const title = String(article.title).trim();
    const summary = String(article.summary || title).trim().slice(0, 300);
    const category = article.category || classifyBalasoreNewsSection(title, summary);
    const id =
      String(article.id || '').trim() ||
      `news_${crypto.createHash('sha1').update(`${article.source || 'rss'}:${title}`).digest('hex').slice(0, 12)}`;
    const curationMeta = computeRegionalCurationMetadata({
      ...article,
      title,
      summary,
    });
    const curationScore = Number.isFinite(Number(article.curationScore))
      ? Number(article.curationScore)
      : curationMeta.curationScore;
    const priorityScore = Number.isFinite(Number(article.priorityScore))
      ? Number(article.priorityScore)
      : curationMeta.priorityScore;

    return {
      _id: id,
      id,
      collection: 'NewsArticles',
      title,
      summary,
      source: String(article.source || 'Balasore RSS').trim(),
      sourceId: String(article.sourceId || article.ingestionMethod || 'rss').trim(),
      url: String(article.url || '').trim(),
      imageUrl: article.imageUrl || null,
      category,
      region: String(article.region || curationMeta.region || 'BALASORE_DISTRICT'),
      isBreaking: Boolean(article.isBreaking ?? curationMeta.isBreaking),
      priorityScore,
      curationScore,
      reliabilityTier: String(article.reliabilityTier || curationMeta.reliabilityTier || 'AGGREGATOR_VERIFIED'),
      isCurated: article.isCurated !== false,
      ingestionMethod: ['RSS', 'NEWS_API', 'WEB_SCRAPER'].includes(article.ingestionMethod)
        ? article.ingestionMethod
        : 'RSS',
      publishedAt: String(article.publishedAt || fetchedAt),
      fetchedAt: String(article.fetchedAt || fetchedAt),
    };
  }

  async function upsertNewsArticles(articles = [], { fetchedAt = new Date().toISOString() } = {}) {
    const docs = [];
    for (const raw of Array.isArray(articles) ? articles : []) {
      const doc = normalizeNewsDocument(raw, fetchedAt);
      if (!doc) continue;
      docs.push(doc);
      upsertNewsStmt.run(
        doc.id,
        doc.title,
        doc.summary,
        doc.source,
        doc.sourceId,
        doc.url,
        doc.imageUrl,
        doc.category,
        doc.region,
        doc.isBreaking ? 1 : 0,
        doc.priorityScore,
        doc.curationScore,
        doc.reliabilityTier,
        doc.isCurated ? 1 : 0,
        doc.ingestionMethod,
        doc.publishedAt,
        doc.fetchedAt,
        JSON.stringify(doc)
      );
    }

    const models = await ensureMongoConnection();
    if (models && models.NewsArticle && docs.length > 0) {
      await Promise.all(
        docs.map((doc) =>
          models.NewsArticle.updateOne(
            { id: doc.id },
            { $set: doc },
            { upsert: true }
          ).catch(() => null)
        )
      );
    }

    return {
      upsertedCount: docs.length,
      totalStored: Number(countNewsStmt.get().cnt || 0),
      collection: 'NewsArticles',
      articles: docs,
    };
  }

  function queryStoredNews({ category = 'ALL', q = '', source = '', region = '', limit = 40 } = {}) {
    const capped = Math.max(1, Math.min(200, Math.round(Number(limit) || 40)));
    const allDocs = listNewsStmt
      .all(200)
      .map((row) => {
        try {
          return JSON.parse(row.doc_json);
        } catch (_) {
          return null;
        }
      })
      .filter(Boolean);

    const targetCat = normalizeNewsSectionKey(category);
    const search = String(q || '').trim().toLowerCase();
    const srcFilter = String(source || '').trim().toLowerCase();
    const regFilter = String(region || '').trim().toUpperCase();

    const filtered = allDocs.filter((art) => {
      if (targetCat !== 'ALL' && normalizeNewsSectionKey(art.category) !== targetCat) return false;
      if (srcFilter && !String(art.source || '').toLowerCase().includes(srcFilter)) return false;
      if (regFilter && regFilter !== 'ALL' && String(art.region || '').toUpperCase() !== regFilter) return false;
      if (search) {
        const hay = `${art.title} ${art.summary} ${art.source} ${art.category} ${art.region}`.toLowerCase();
        if (!hay.includes(search)) return false;
      }
      return true;
    });

    return {
      collection: 'NewsArticles',
      databaseEngine: getEngineInfo().databaseEngine,
      totalCount: allDocs.length,
      count: Math.min(filtered.length, capped),
      sectionCounts: summarizeSectionCounts(allDocs),
      articles: filtered.slice(0, capped),
    };
  }

  function normalizeWeatherAlertDocument(alertInput) {
    if (!alertInput || typeof alertInput !== 'object') return null;
    const triggeredAt = String(alertInput.triggeredAt || new Date().toISOString());
    const category = String(alertInput.category || 'ADVISORY');
    const severity = String(alertInput.severity || alertInput.level || 'WARNING').toUpperCase();
    const title = String(alertInput.title || 'Balasore Weather Advisory');
    const fingerprint = String(
      alertInput.fingerprint || `${category}:${severity}:${title.toLowerCase().slice(0, 32)}`
    );
    const id =
      String(alertInput.id || '').trim() ||
      `walt_${crypto.createHash('sha1').update(`${fingerprint}:${triggeredAt}`).digest('hex').slice(0, 12)}`;

    return {
      _id: id,
      id,
      collection: 'WeatherAlerts',
      fingerprint,
      location: String(alertInput.location || 'Balasore, Odisha'),
      severity: ['NORMAL', 'WARNING', 'URGENT', 'CRITICAL'].includes(severity) ? severity : 'WARNING',
      category,
      title,
      message: String(alertInput.message || alertInput.advisory || title),
      sourceType: alertInput.sourceType === 'OWM_OFFICIAL_ALERT' ? 'OWM_OFFICIAL_ALERT' : 'THRESHOLD_ENGINE',
      senderName: String(alertInput.senderName || alertInput.provider || 'OpenWeatherMap'),
      temperatureC: alertInput.temperatureC != null ? Number(alertInput.temperatureC) : null,
      rainfall1hMm: alertInput.rainfall1hMm != null ? Number(alertInput.rainfall1hMm) : null,
      windSpeedKmh: alertInput.windSpeedKmh != null ? Number(alertInput.windSpeedKmh) : null,
      provider: String(alertInput.provider || 'OpenWeatherMap Live API'),
      active: alertInput.active !== false,
      startsAt: alertInput.startsAt || null,
      endsAt: alertInput.endsAt || null,
      triggeredAt,
    };
  }

  async function upsertWeatherAlert(alertInput) {
    const doc = normalizeWeatherAlertDocument(alertInput);
    if (!doc) return null;

    upsertAlertStmt.run(
      doc.id,
      doc.fingerprint,
      doc.location,
      doc.severity,
      doc.category,
      doc.title,
      doc.message,
      doc.sourceType,
      doc.senderName,
      doc.temperatureC,
      doc.rainfall1hMm,
      doc.windSpeedKmh,
      doc.provider,
      doc.active ? 1 : 0,
      doc.triggeredAt,
      JSON.stringify(doc)
    );

    const models = await ensureMongoConnection();
    if (models && models.WeatherAlert) {
      await models.WeatherAlert.updateOne(
        { id: doc.id },
        { $set: doc },
        { upsert: true }
      ).catch(() => null);
    }

    return doc;
  }

  function listStoredWeatherAlerts({ severity = 'ALL', activeOnly = false, limit = 25 } = {}) {
    const capped = Math.max(1, Math.min(100, Math.round(Number(limit) || 25)));
    const rows = listAlertsStmt.all(100);
    const docs = rows
      .map((r) => {
        try {
          return JSON.parse(r.doc_json);
        } catch (_) {
          return null;
        }
      })
      .filter(Boolean);

    const sev = String(severity || 'ALL').trim().toUpperCase();
    const filtered = docs.filter((item) => {
      if (activeOnly && !item.active) return false;
      if (sev !== 'ALL' && item.severity !== sev) return false;
      return true;
    });

    return {
      collection: 'WeatherAlerts',
      totalStored: Number(countAlertsStmt.get().cnt || 0),
      count: Math.min(filtered.length, capped),
      alerts: filtered.slice(0, capped),
    };
  }

  async function upsertDailyNewsWeatherSnapshot(snapshot) {
    if (!snapshot || !snapshot.dateKey) return null;
    const dateKey = String(snapshot.dateKey).trim();
    const generatedAt = String(snapshot.generatedAt || new Date().toISOString());
    const trigger = String(snapshot.trigger || 'SCHEDULED_DAILY');
    const newsCount = Number(snapshot?.news?.totalCount ?? snapshot?.newsCount ?? 0);
    const doc = {
      _id: dateKey,
      collection: 'DailyNewsWeatherUpdates',
      ...snapshot,
      dateKey,
      generatedAt,
      trigger,
    };

    upsertDailySnapshotStmt.run(
      dateKey,
      generatedAt,
      trigger,
      newsCount,
      JSON.stringify(doc)
    );

    const models = await ensureMongoConnection();
    if (models && models.DailyNewsWeatherUpdate) {
      await models.DailyNewsWeatherUpdate.updateOne(
        { dateKey },
        { $set: doc },
        { upsert: true }
      ).catch(() => null);
    }

    return doc;
  }

  function getEngineInfo() {
    const uriSet = isValidMongoUri(mongoUri);
    return {
      mongoUriConfigured: uriSet,
      remoteMongoConnected: remoteConnected,
      remoteConnectionError,
      databaseEngine: remoteConnected
        ? 'MongoDB (Mongoose Connected)'
        : uriSet
        ? 'MongoDB Configured (Local SQLite Document Cache Active)'
        : 'MongoDB-Compatible Document Store (SQLite Backing)',
      collections: {
        NewsArticles: NEWS_ARTICLES_MONGO_SCHEMA.collectionName,
        WeatherAlerts: WEATHER_ALERTS_MONGO_SCHEMA.collectionName,
        TourismHotspots: TOURISM_HOTSPOTS_MONGO_SCHEMA.collectionName,
        DailyNewsWeatherUpdates: DAILY_NEWS_WEATHER_MONGO_SCHEMA.collectionName,
      },
      storedCounts: {
        newsArticles: Number(countNewsStmt.get().cnt || 0),
        weatherAlerts: Number(countAlertsStmt.get().cnt || 0),
        dailyUpdates: Number(countDailySnapshotStmt.get().cnt || 0),
      },
      tourismCategories: TOURISM_CATEGORY_TAXONOMY.length,
    };
  }

  function close() {
    try {
      db.close();
    } catch (_) {}
  }

  return {
    ensureMongoConnection,
    upsertNewsArticles,
    queryStoredNews,
    upsertWeatherAlert,
    listStoredWeatherAlerts,
    upsertDailyNewsWeatherSnapshot,
    getEngineInfo,
    close,
  };
}

module.exports = {
  isValidMongoUri,
  createMongoDataStore,
};
