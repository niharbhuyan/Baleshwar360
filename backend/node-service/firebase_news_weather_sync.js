'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');

const FIREBASE_PROJECT_ID = 'gen-lang-client-0068979333';
const FIREBASE_DATABASE_ID = 'ai-studio-android-balasore-011eecca-ad37-48d7-9ed9-0ca2c072c765';
const FCM_WEATHER_TOPIC = 'balasore_severe_weather';
const FCM_WEATHER_ALERTS_TOPIC = 'balasore_weather_alerts';
const FCM_DAILY_UPDATES_TOPIC = 'balasore_daily_updates';
const DEFAULT_FIREBASE_SYNC_INTERVAL_MS = 15 * 60 * 1000; // 15 minutes
const DEFAULT_FIREBASE_CRON = '*/15 * * * *';

const VALID_WEATHER_EVENT_TYPES = new Set([
  'CYCLONE',
  'FLOOD',
  'HEATWAVE',
  'HEAVY_RAIN',
  'THUNDERSTORM',
  'HIGH_TIDE',
  'COASTAL_WIND',
  'ADVISORY',
]);

const VALID_ALERT_SEVERITIES = new Set([
  'INFO',
  'ADVISORY',
  'WATCH',
  'WARNING',
  'EMERGENCY',
]);

function sanitizeSafeId(rawId, prefix = 'doc') {
  const cleaned = String(rawId || '')
    .trim()
    .replace(/[^a-zA-Z0-9_\-.]/g, '_')
    .slice(0, 120);
  if (cleaned) return cleaned;
  return `${prefix}_${crypto.randomBytes(6).toString('hex')}`;
}

function sanitizeHttpUrl(rawUrl) {
  const candidate = String(rawUrl || '').trim();
  if (!candidate) return null;
  try {
    const parsed = new URL(candidate);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      return parsed.toString().slice(0, 1000);
    }
    return null;
  } catch (_) {
    return null;
  }
}

function mapCategoryToFirestoreEventType(category = '', title = '') {
  const hay = `${category} ${title}`.toUpperCase();
  if (hay.includes('CYCLONE')) return 'CYCLONE';
  if (hay.includes('FLOOD') || hay.includes('SUBARNAREKHA') || hay.includes('BUDHABALANGA')) return 'FLOOD';
  if (hay.includes('HEAT')) return 'HEATWAVE';
  if (hay.includes('THUNDER') || hay.includes('LIGHTNING') || hay.includes('SQUALL')) return 'THUNDERSTORM';
  if (hay.includes('TIDE') || hay.includes('SEA')) return 'HIGH_TIDE';
  if (hay.includes('WIND') || hay.includes('GUST') || hay.includes('GALE')) return 'COASTAL_WIND';
  if (hay.includes('RAIN')) return 'HEAVY_RAIN';
  return 'ADVISORY';
}

function mapSeverityToFirestore(level = '') {
  const upper = String(level || '').trim().toUpperCase();
  if (upper === 'CRITICAL' || upper === 'EMERGENCY') return 'EMERGENCY';
  if (upper === 'URGENT' || upper === 'WARNING') return 'WARNING';
  if (upper === 'WATCH') return 'WATCH';
  if (upper === 'ADVISORY' || upper === 'INFO') return upper;
  return 'ADVISORY';
}

/**
 * Formats a normalized Balasore news article to strictly satisfy `isValidNews` in firestore.rules.
 */
function formatNewsForFirestore(article, nowMs = Date.now()) {
  if (!article || !article.title) return null;
  const title = String(article.title).trim().slice(0, 300);
  if (!title) return null;
  const id = sanitizeSafeId(
    article.id || `bls_news_${crypto.createHash('sha1').update(`${article.source || ''}:${title}`).digest('hex').slice(0, 14)}`,
    'news'
  );
  const parsedTs = Date.parse(String(article.publishedAt || ''));
  const timestamp = Number.isFinite(parsedTs) ? parsedTs : nowMs;
  const safeImageUrl = sanitizeHttpUrl(article.imageUrl);
  const summary = String(article.summary || article.description || title).trim().slice(0, 600);
  const content = String(article.content || summary || title).trim().slice(0, 10000);

  return {
    id,
    title,
    titleOr: article.titleOr ? String(article.titleOr).trim().slice(0, 300) : null,
    summary,
    content,
    category: String(article.category || 'Local News').trim().slice(0, 50),
    imageUrl: safeImageUrl,
    source: String(article.source || 'Balasore News Desk').trim().slice(0, 100),
    isBreaking: Boolean(article.isBreaking),
    timestamp,
    author: String(article.author || article.source || 'Baleshwar 360 Sync').trim().slice(0, 100),
    priority: Number.isFinite(Number(article.priorityScore))
      ? Math.max(0, Math.round(Number(article.priorityScore)))
      : (article.isBreaking ? 95 : 60),
  };
}

/**
 * Formats live OpenWeatherMap weather telemetry to strictly satisfy `isValidWeatherSnapshot` in firestore.rules.
 */
function formatWeatherSnapshotForFirestore(weatherPayload, nowMs = Date.now()) {
  if (!weatherPayload || typeof weatherPayload !== 'object') return null;
  const windKmh = Math.max(0, Number(weatherPayload.windSpeedKmh ?? 0));
  const rain3h = Math.max(0, Number(weatherPayload.rainfall3hMm ?? (Number(weatherPayload.rainfall1hMm ?? 0) * 2.5)));
  const alertLevel = String(weatherPayload.alert?.level || '').toUpperCase();

  let floodRiskLevel = 'NORMAL';
  if (alertLevel === 'CRITICAL' || rain3h >= 60 || windKmh >= 65) {
    floodRiskLevel = 'DANGER';
  } else if (alertLevel === 'WARNING' || alertLevel === 'URGENT' || rain3h >= 30 || windKmh >= 45) {
    floodRiskLevel = 'WARNING';
  } else if (rain3h >= 12 || windKmh >= 30) {
    floodRiskLevel = 'WATCH';
  }

  return {
    regionCode: 'BALASORE_ODISHA',
    provider: String(weatherPayload.provider || 'OpenWeatherMap API').slice(0, 60),
    temperatureC: Number((Number(weatherPayload.temperatureC ?? 29)).toFixed(1)),
    feelsLikeC: Number((Number(weatherPayload.feelsLikeC ?? weatherPayload.temperatureC ?? 31)).toFixed(1)),
    humidityPct: Math.max(0, Math.min(100, Math.round(Number(weatherPayload.humidityPercent ?? 76)))),
    windSpeedKmh: Number(windKmh.toFixed(1)),
    rainMm3h: Number(rain3h.toFixed(1)),
    weatherCode: String(weatherPayload.weatherCode ?? weatherPayload.iconKey ?? '800').slice(0, 40),
    conditionSummary: String(weatherPayload.condition || 'Coastal Breeze').slice(0, 200),
    floodRiskLevel,
    tideAdvisory: weatherPayload.alert?.advisory
      ? String(weatherPayload.alert.advisory).slice(0, 300)
      : 'Check Chandipur 30-min Low/High Tide markers before seabed walks.',
    observedAtMs: nowMs,
  };
}

/**
 * Formats OpenWeatherMap severe alerts to strictly satisfy `isValidWeatherAlert` in firestore.rules.
 */
function formatWeatherAlertsForFirestore(weatherPayload, nowMs = Date.now()) {
  if (!weatherPayload || typeof weatherPayload !== 'object') return [];
  const results = [];
  const evalAlert = weatherPayload.alert || {};
  const expiresMs = nowMs + 6 * 3600 * 1000;

  if (evalAlert.isSevere || (evalAlert.level && evalAlert.level !== 'NORMAL')) {
    const eventType = mapCategoryToFirestoreEventType(evalAlert.category, evalAlert.title || evalAlert.headline);
    const severity = mapSeverityToFirestore(evalAlert.level);
    const alertId = sanitizeSafeId(
      `owm_${eventType.toLowerCase()}_${Math.floor(nowMs / (30 * 60 * 1000))}`,
      'walt'
    );
    results.push({
      alertId,
      regionCode: 'BALASORE_ODISHA',
      eventType: VALID_WEATHER_EVENT_TYPES.has(eventType) ? eventType : 'ADVISORY',
      severity: VALID_ALERT_SEVERITIES.has(severity) ? severity : 'WARNING',
      headline: String(evalAlert.title || evalAlert.headline || 'Balasore Weather Warning').slice(0, 240),
      headlineOr: null,
      description: String(
        evalAlert.advisory || evalAlert.message || 'Monitor OpenWeatherMap & IMD coastal advisories for Balasore.'
      ).slice(0, 2000),
      affectedBlocks: ['Balasore Sadar', 'Chandipur', 'Remuna', 'Nilagiri', 'Baliapal', 'Bhograi'],
      source: String(weatherPayload.provider || 'OpenWeatherMap API').slice(0, 100),
      startsAtMs: nowMs,
      expiresAtMs: expiresMs,
      isActive: true,
      updatedAtMs: nowMs,
    });
  }

  for (const [idx, official] of (evalAlert.officialAlerts || []).entries()) {
    const eventType = mapCategoryToFirestoreEventType(official.event || official.category, official.title || '');
    const severity = mapSeverityToFirestore(official.severity || 'WARNING');
    const alertId = sanitizeSafeId(official.id || `owm_official_${idx}_${nowMs}`, 'owm');
    results.push({
      alertId,
      regionCode: 'BALASORE_ODISHA',
      eventType: VALID_WEATHER_EVENT_TYPES.has(eventType) ? eventType : 'ADVISORY',
      severity: VALID_ALERT_SEVERITIES.has(severity) ? severity : 'WARNING',
      headline: String(official.title || official.event || 'IMD / OpenWeatherMap Official Alert').slice(0, 240),
      headlineOr: null,
      description: String(official.message || official.description || 'Official weather bulletin for Balasore.').slice(0, 2000),
      affectedBlocks: ['Balasore District', 'Chandipur Coast', 'Subarnarekha Basin'],
      source: String(official.senderName || 'OpenWeatherMap OneCall 3.0').slice(0, 100),
      startsAtMs: Number(Date.parse(String(official.startsAt || '')) || nowMs),
      expiresAtMs: Number(Date.parse(String(official.endsAt || '')) || expiresMs),
      isActive: true,
      updatedAtMs: nowMs,
    });
  }

  return results;
}

function resolveFirebaseAdminAdapters() {
  const serviceAccountPath = (
    process.env.FIREBASE_SERVICE_ACCOUNT_PATH ||
    process.env.GOOGLE_APPLICATION_CREDENTIALS ||
    path.resolve(__dirname, '..', '..', 'serviceAccountKey.json')
  ).trim();

  const hasCredentialsFile = Boolean(serviceAccountPath && fs.existsSync(serviceAccountPath));
  if (!hasCredentialsFile) {
    return {
      mode: 'AUDIT_QUEUE_WITHOUT_CREDENTIALS',
      credentialsConfigured: false,
      firestoreClient: null,
      messagingClient: null,
      reason: 'Service account credentials not mounted; staging validated Firestore payloads locally.',
    };
  }

  try {
    const { admin, initializeFirebaseAdmin } = require('../../firebase-admin-init');
    const app = initializeFirebaseAdmin();
    const { getFirestore } = require('firebase-admin/firestore');
    const db = getFirestore(app, FIREBASE_DATABASE_ID);
    const messaging = admin.messaging(app);
    return {
      mode: 'FIREBASE_ADMIN_SDK_LIVE',
      credentialsConfigured: true,
      firestoreClient: db,
      messagingClient: messaging,
      reason: 'Connected via Firebase Admin SDK',
    };
  } catch (err) {
    return {
      mode: 'AUDIT_QUEUE_FALLBACK',
      credentialsConfigured: hasCredentialsFile,
      firestoreClient: null,
      messagingClient: null,
      reason: err.message,
    };
  }
}

/**
 * Node.js + Firebase Auto-Sync Service for Balasore, Odisha.
 * Coordinates NewsAPI / Balasore Scrapers + OpenWeatherMap API -> MongoDB + Firebase Firestore + FCM.
 */
function createFirebaseNewsWeatherSyncService({
  dbPath = ':memory:',
  newsFetcher,
  weatherFetcher,
  mongoStore = null,
  firestoreClient = null,
  messagingClient = null,
  intervalMs = Number(process.env.FIREBASE_SYNC_INTERVAL_MS || DEFAULT_FIREBASE_SYNC_INTERVAL_MS),
  cronExpression = process.env.FIREBASE_SYNC_CRON || DEFAULT_FIREBASE_CRON,
} = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }

  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE IF NOT EXISTS firebase_synced_news (
      id TEXT PRIMARY KEY,
      title TEXT NOT NULL,
      category TEXT NOT NULL,
      source TEXT NOT NULL,
      timestamp_ms INTEGER NOT NULL,
      doc_json TEXT NOT NULL,
      remote_synced INTEGER NOT NULL DEFAULT 0,
      synced_at TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_fb_news_ts ON firebase_synced_news (timestamp_ms DESC);

    CREATE TABLE IF NOT EXISTS firebase_synced_alerts (
      alert_id TEXT PRIMARY KEY,
      severity TEXT NOT NULL,
      event_type TEXT NOT NULL,
      headline TEXT NOT NULL,
      is_active INTEGER NOT NULL DEFAULT 1,
      doc_json TEXT NOT NULL,
      remote_synced INTEGER NOT NULL DEFAULT 0,
      synced_at TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_fb_alerts_sev ON firebase_synced_alerts (severity, synced_at DESC);

    CREATE TABLE IF NOT EXISTS firebase_synced_snapshots (
      region_code TEXT PRIMARY KEY,
      provider TEXT NOT NULL,
      flood_risk_level TEXT NOT NULL,
      doc_json TEXT NOT NULL,
      remote_synced INTEGER NOT NULL DEFAULT 0,
      synced_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS firebase_sync_runs (
      run_id TEXT PRIMARY KEY,
      ran_at TEXT NOT NULL,
      trigger_source TEXT NOT NULL,
      status TEXT NOT NULL,
      news_count INTEGER NOT NULL DEFAULT 0,
      alerts_count INTEGER NOT NULL DEFAULT 0,
      fcm_sent INTEGER NOT NULL DEFAULT 0,
      mode TEXT NOT NULL,
      summary_json TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_fb_runs_at ON firebase_sync_runs (ran_at DESC);
  `);

  const upsertNewsStmt = db.prepare(`
    INSERT OR REPLACE INTO firebase_synced_news (
      id, title, category, source, timestamp_ms, doc_json, remote_synced, synced_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const upsertAlertStmt = db.prepare(`
    INSERT OR REPLACE INTO firebase_synced_alerts (
      alert_id, severity, event_type, headline, is_active, doc_json, remote_synced, synced_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const upsertSnapshotStmt = db.prepare(`
    INSERT OR REPLACE INTO firebase_synced_snapshots (
      region_code, provider, flood_risk_level, doc_json, remote_synced, synced_at
    ) VALUES (?, ?, ?, ?, ?, ?)
  `);
  const insertRunStmt = db.prepare(`
    INSERT INTO firebase_sync_runs (
      run_id, ran_at, trigger_source, status, news_count, alerts_count, fcm_sent, mode, summary_json
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);

  const safeIntervalMs = Math.max(15 * 1000, Number.isFinite(intervalMs) ? intervalMs : DEFAULT_FIREBASE_SYNC_INTERVAL_MS);
  let timer = null;
  let running = false;
  let nextRunAt = null;

  function resolveAdapters() {
    if (firestoreClient || messagingClient) {
      return {
        mode: 'FIREBASE_INJECTED_ADAPTER',
        credentialsConfigured: true,
        firestoreClient,
        messagingClient,
        reason: 'Using injected Firebase Firestore / Messaging adapter',
      };
    }
    return resolveFirebaseAdminAdapters();
  }

  async function writeFirestoreDocument(fsClient, collectionName, docId, payload) {
    if (!fsClient || typeof fsClient.collection !== 'function') return false;
    const col = fsClient.collection(collectionName);
    if (!col || typeof col.doc !== 'function') return false;
    await col.doc(docId).set(payload, { merge: true });
    return true;
  }

  async function runSyncCycle({
    trigger = 'AUTO_FIREBASE_SYNC',
    bypassCache = true,
    sendDailyDigestPush = false,
  } = {}) {
    if (typeof newsFetcher !== 'function' || typeof weatherFetcher !== 'function') {
      throw new Error('Firebase sync service requires both newsFetcher and weatherFetcher');
    }

    const now = new Date();
    const nowMs = now.getTime();
    const nowIso = now.toISOString();
    const runId = `fbsync_${nowMs}_${crypto.randomBytes(3).toString('hex')}`;
    const adapters = resolveAdapters();
    const errors = [];

    const [newsPayload, weatherPayload] = await Promise.all([
      Promise.resolve()
        .then(() => newsFetcher({ bypassCache }))
        .catch((err) => {
          errors.push({ source: 'news_pipeline', message: err.message });
          return null;
        }),
      Promise.resolve()
        .then(() => weatherFetcher({ bypassCache }))
        .catch((err) => {
          errors.push({ source: 'openweathermap', message: err.message });
          return null;
        }),
    ]);

    // 1. Sync to MongoDB first if configured
    if (mongoStore && newsPayload && Array.isArray(newsPayload.articles)) {
      await mongoStore.upsertNewsArticles(newsPayload.articles, { fetchedAt: nowIso }).catch(() => {});
    }
    if (mongoStore && weatherPayload?.alert?.isSevere) {
      await mongoStore
        .upsertWeatherAlert({
          ...weatherPayload.alert,
          location: weatherPayload.location || 'Balasore, Odisha',
          temperatureC: weatherPayload.temperatureC,
          windSpeedKmh: weatherPayload.windSpeedKmh,
          rainfall1hMm: weatherPayload.rainfall1hMm,
          provider: weatherPayload.provider || 'OpenWeatherMap API',
          triggeredAt: nowIso,
        })
        .catch(() => {});
    }

    // 2. Transform and sync Balasore News to Firestore `news` collection
    const formattedNews = (Array.isArray(newsPayload?.articles) ? newsPayload.articles : [])
      .slice(0, 30)
      .map((item) => formatNewsForFirestore(item, nowMs))
      .filter(Boolean);

    let newsRemoteWrites = 0;
    for (const doc of formattedNews) {
      let wroteRemote = false;
      if (adapters.firestoreClient) {
        try {
          wroteRemote = await writeFirestoreDocument(adapters.firestoreClient, 'news', doc.id, doc);
          if (wroteRemote) newsRemoteWrites += 1;
        } catch (err) {
          errors.push({ source: 'firestore_news', message: err.message });
        }
      }
      upsertNewsStmt.run(
        doc.id,
        doc.title,
        doc.category,
        doc.source,
        doc.timestamp,
        JSON.stringify(doc),
        wroteRemote ? 1 : 0,
        nowIso
      );
    }

    // 3. Transform and sync OpenWeatherMap telemetry to Firestore `weather_snapshots`
    const formattedSnapshot = formatWeatherSnapshotForFirestore(weatherPayload, nowMs);
    let snapshotRemoteWrote = false;
    if (formattedSnapshot) {
      if (adapters.firestoreClient) {
        try {
          snapshotRemoteWrote = await writeFirestoreDocument(
            adapters.firestoreClient,
            'weather_snapshots',
            formattedSnapshot.regionCode,
            formattedSnapshot
          );
        } catch (err) {
          errors.push({ source: 'firestore_weather_snapshot', message: err.message });
        }
      }
      upsertSnapshotStmt.run(
        formattedSnapshot.regionCode,
        formattedSnapshot.provider,
        formattedSnapshot.floodRiskLevel,
        JSON.stringify(formattedSnapshot),
        snapshotRemoteWrote ? 1 : 0,
        nowIso
      );
    }

    // 4. Transform and sync severe alerts to Firestore `weather_alerts` + FCM Topic Broadcast
    const formattedAlerts = formatWeatherAlertsForFirestore(weatherPayload, nowMs);
    let alertsRemoteWrites = 0;
    let fcmBroadcastSent = false;
    let fcmMessageId = null;

    for (const alertDoc of formattedAlerts) {
      let wroteRemote = false;
      if (adapters.firestoreClient) {
        try {
          wroteRemote = await writeFirestoreDocument(
            adapters.firestoreClient,
            'weather_alerts',
            alertDoc.alertId,
            alertDoc
          );
          if (wroteRemote) alertsRemoteWrites += 1;
        } catch (err) {
          errors.push({ source: 'firestore_weather_alerts', message: err.message });
        }
      }
      upsertAlertStmt.run(
        alertDoc.alertId,
        alertDoc.severity,
        alertDoc.eventType,
        alertDoc.headline,
        alertDoc.isActive ? 1 : 0,
        JSON.stringify(alertDoc),
        wroteRemote ? 1 : 0,
        nowIso
      );
    }

    const severeTrigger = formattedAlerts.find((a) => ['WARNING', 'EMERGENCY'].includes(a.severity));
    let dailyDigestSent = false;
    let dailyDigestMessageId = null;

    if (severeTrigger && adapters.messagingClient && typeof adapters.messagingClient.send === 'function') {
      for (const topic of [FCM_WEATHER_TOPIC, FCM_WEATHER_ALERTS_TOPIC]) {
        try {
          const msgId = await adapters.messagingClient.send({
            topic,
            notification: {
              title: severeTrigger.headline,
              body: severeTrigger.description.slice(0, 180),
            },
            data: {
              type: 'SEVERE_WEATHER',
              channel: 'weather',
              regionCode: 'BALASORE_ODISHA',
              severity: severeTrigger.severity,
              eventType: severeTrigger.eventType,
              alertId: severeTrigger.alertId,
            },
          });
          if (!fcmMessageId) fcmMessageId = msgId;
          fcmBroadcastSent = true;
        } catch (err) {
          errors.push({ source: `fcm_messaging_${topic}`, message: err.message });
        }
      }
    }

    if (
      sendDailyDigestPush &&
      (formattedNews.length > 0 || formattedSnapshot) &&
      adapters.messagingClient &&
      typeof adapters.messagingClient.send === 'function'
    ) {
      try {
        const topHeadline = formattedNews[0]?.title || 'Daily Baleshwar civic & coastal briefing is ready.';
        const tempSummary = formattedSnapshot
          ? `${formattedSnapshot.temperatureC.toFixed(0)}°C ${formattedSnapshot.conditionSummary}`
          : 'Weather updated';
        dailyDigestMessageId = await adapters.messagingClient.send({
          topic: FCM_DAILY_UPDATES_TOPIC,
          notification: {
            title: 'Daily Baleshwar Briefing',
            body: `${tempSummary} • ${topHeadline}`.slice(0, 200),
          },
          data: {
            type: 'DAILY_UPDATE',
            channel: 'daily_updates',
            regionCode: 'BALASORE_ODISHA',
            headline: topHeadline.slice(0, 160),
            articlesCount: String(formattedNews.length),
            temperatureC: formattedSnapshot ? String(formattedSnapshot.temperatureC) : '',
          },
        });
        dailyDigestSent = true;
      } catch (err) {
        errors.push({ source: 'fcm_daily_digest', message: err.message });
      }
    }

    const status =
      errors.length === 0
        ? 'SUCCESS'
        : formattedNews.length > 0 || formattedSnapshot
        ? 'PARTIAL'
        : 'FAILED';

    const summary = {
      runId,
      ranAt: nowIso,
      trigger,
      status,
      mode: adapters.mode,
      firebaseProjectId: FIREBASE_PROJECT_ID,
      firestoreDatabaseId: FIREBASE_DATABASE_ID,
      fcmTopic: FCM_WEATHER_TOPIC,
      fcmWeatherAlertsTopic: FCM_WEATHER_ALERTS_TOPIC,
      fcmDailyUpdatesTopic: FCM_DAILY_UPDATES_TOPIC,
      newsSyncedCount: formattedNews.length,
      newsRemoteWrites,
      snapshotSynced: Boolean(formattedSnapshot),
      snapshotRemoteWrote,
      alertsSyncedCount: formattedAlerts.length,
      alertsRemoteWrites,
      fcmBroadcastSent,
      fcmMessageId,
      dailyDigestSent,
      dailyDigestMessageId,
      nextRunAt: new Date(nowMs + safeIntervalMs).toISOString(),
      errors,
    };

    nextRunAt = summary.nextRunAt;
    insertRunStmt.run(
      runId,
      nowIso,
      trigger,
      status,
      formattedNews.length,
      formattedAlerts.length,
      fcmBroadcastSent ? 1 : 0,
      adapters.mode,
      JSON.stringify(summary)
    );

    return summary;
  }

  function getSyncedData({ newsLimit = 20, alertLimit = 10 } = {}) {
    const safeNewsLimit = Math.max(1, Math.min(100, Math.round(Number(newsLimit) || 20)));
    const safeAlertLimit = Math.max(1, Math.min(50, Math.round(Number(alertLimit) || 10)));

    const newsRows = db
      .prepare(`SELECT doc_json FROM firebase_synced_news ORDER BY timestamp_ms DESC LIMIT ?`)
      .all(safeNewsLimit);
    const alertRows = db
      .prepare(`SELECT doc_json FROM firebase_synced_alerts ORDER BY synced_at DESC LIMIT ?`)
      .all(safeAlertLimit);
    const snapshotRow = db
      .prepare(`SELECT doc_json FROM firebase_synced_snapshots WHERE region_code = ?`)
      .get('BALASORE_ODISHA');

    const parseJson = (row) => {
      try {
        return JSON.parse(row.doc_json);
      } catch (_) {
        return null;
      }
    };

    return {
      firebaseProjectId: FIREBASE_PROJECT_ID,
      firestoreDatabaseId: FIREBASE_DATABASE_ID,
      collections: {
        news: newsRows.map(parseJson).filter(Boolean),
        weatherAlerts: alertRows.map(parseJson).filter(Boolean),
        weatherSnapshot: snapshotRow ? parseJson(snapshotRow) : null,
      },
    };
  }

  function getStatus() {
    const adapters = resolveAdapters();
    const recentRows = db
      .prepare(`SELECT summary_json FROM firebase_sync_runs ORDER BY ran_at DESC LIMIT 10`)
      .all();
    const recentRuns = recentRows
      .map((r) => {
        try {
          return JSON.parse(r.summary_json);
        } catch (_) {
          return null;
        }
      })
      .filter(Boolean);

    const newsCount = Number(db.prepare(`SELECT COUNT(*) AS cnt FROM firebase_synced_news`).get().cnt || 0);
    const alertsCount = Number(db.prepare(`SELECT COUNT(*) AS cnt FROM firebase_synced_alerts`).get().cnt || 0);
    const totalRuns = Number(db.prepare(`SELECT COUNT(*) AS cnt FROM firebase_sync_runs`).get().cnt || 0);

    return {
      service: 'balasore-nodejs-firebase-sync',
      firebaseProjectId: FIREBASE_PROJECT_ID,
      firestoreDatabaseId: FIREBASE_DATABASE_ID,
      fcmTopic: FCM_WEATHER_TOPIC,
      mode: adapters.mode,
      credentialsConfigured: adapters.credentialsConfigured,
      adapterNote: adapters.reason,
      scheduler: {
        running,
        cronExpression,
        intervalMs: safeIntervalMs,
        intervalMinutes: Math.round(safeIntervalMs / 60000),
        nextRunAt: nextRunAt || new Date(Date.now() + safeIntervalMs).toISOString(),
        totalRuns,
      },
      storedCounts: {
        newsDocuments: newsCount,
        weatherAlertDocuments: alertsCount,
      },
      collections: ['news', 'weather_snapshots', 'weather_alerts', 'tourism_hotspots'],
      lastRun: recentRuns[0] || null,
      recentRuns,
    };
  }

  function startScheduler({ runImmediately = false } = {}) {
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
    running = true;
    nextRunAt = new Date(Date.now() + safeIntervalMs).toISOString();
    timer = setInterval(() => {
      runSyncCycle({ trigger: 'SCHEDULED_FIREBASE_SYNC' }).catch(() => {});
    }, safeIntervalMs);
    if (typeof timer.unref === 'function') {
      timer.unref();
    }
    if (runImmediately) {
      runSyncCycle({ trigger: 'STARTUP_FIREBASE_SYNC' }).catch(() => {});
    }
    return getStatus();
  }

  function stopScheduler() {
    running = false;
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
  }

  function close() {
    stopScheduler();
    try {
      db.close();
    } catch (_) {}
  }

  return {
    runSyncCycle,
    getSyncedData,
    getStatus,
    startScheduler,
    stopScheduler,
    close,
  };
}

module.exports = {
  FIREBASE_PROJECT_ID,
  FIREBASE_DATABASE_ID,
  FCM_WEATHER_TOPIC,
  FCM_WEATHER_ALERTS_TOPIC,
  FCM_DAILY_UPDATES_TOPIC,
  DEFAULT_FIREBASE_SYNC_INTERVAL_MS,
  DEFAULT_FIREBASE_CRON,
  sanitizeSafeId,
  sanitizeHttpUrl,
  formatNewsForFirestore,
  formatWeatherSnapshotForFirestore,
  formatWeatherAlertsForFirestore,
  createFirebaseNewsWeatherSyncService,
};
