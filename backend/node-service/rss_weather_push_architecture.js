'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { URL } = require('node:url');
const { DatabaseSync } = require('node:sqlite');

const {
  BALASORE_NEWS_SOURCES,
  parseRssFeedXml,
  curateRegionalBalasoreNews,
  filterNewsBySection,
  summarizeSectionCounts,
} = require('./news_scraper');

const {
  VALID_SEVERITIES,
  validateSafeWebhookUrl,
  evaluateBalasoreWeatherWarnings,
  fetchOpenWeatherMapBalasore,
} = require('./weather_alerts');

const ALLOWED_RSS_HOSTS = Object.freeze([
  'news.google.com',
  'sambadenglish.com',
  'pragativadi.com',
  'www.orissapost.com',
  'orissapost.com',
  'odishabytes.com',
]);

const BALASORE_RSS_FEEDS = Object.freeze(
  BALASORE_NEWS_SOURCES.filter((src) => src.type === 'RSS')
);

const VALID_PUSH_PLATFORMS = Object.freeze(['EXPO', 'FCM', 'WEBHOOK']);
const ALLOWED_REGION_BLOCKS = Object.freeze([
  'BALASORE_DISTRICT',
  'BALASORE_TOWN',
  'CHANDIPUR',
  'REMUNA',
  'NILAGIRI',
  'BHOGRAI',
  'JALESWAR',
  'SORO',
  'BASTA',
  'BAHANAGA',
  'KHAIRA',
]);

const SEVERITY_RANK = Object.freeze({
  NORMAL: 0,
  WARNING: 1,
  URGENT: 2,
  CRITICAL: 3,
});

const EXPO_PUSH_TOKEN_REGEX = /^(ExponentPushToken|ExpoPushToken)\[[A-Za-z0-9._-]{8,128}\]$/;
const FCM_TOKEN_REGEX = /^[A-Za-z0-9_.:-]{24,512}$/;

const EXPO_PUSH_ENDPOINT = 'https://exp.host/--/api/v2/push/send';
const FCM_LEGACY_ENDPOINT = 'https://fcm.googleapis.com/fcm/send';

/**
 * Verifies that an RSS feed URL uses HTTPS and matches the strict Odisha/Balasore host allowlist.
 */
function validateAllowlistedRssFeedUrl(rawUrl) {
  let parsed;
  try {
    parsed = new URL(String(rawUrl || '').trim());
  } catch (_) {
    return { ok: false, error: 'Invalid RSS feed URL' };
  }
  if (parsed.protocol !== 'https:') {
    return { ok: false, error: 'RSS feeds must use https://' };
  }
  if (!ALLOWED_RSS_HOSTS.includes(parsed.hostname.toLowerCase())) {
    return { ok: false, error: `Host ${parsed.hostname} is not on the Balasore RSS allowlist` };
  }
  return { ok: true, url: parsed.href };
}

/**
 * Validates mobile push device registration input for Expo Push, FCM, or HTTPS Webhooks.
 */
function validatePushDeviceRegistration(input) {
  const errors = [];
  const raw = input && typeof input === 'object' ? input : {};
  const platform = String(raw.platform || 'EXPO').trim().toUpperCase();
  if (!VALID_PUSH_PLATFORMS.includes(platform)) {
    errors.push(`platform must be one of: ${VALID_PUSH_PLATFORMS.join(', ')}`);
  }

  const deviceLabel =
    String(raw.deviceLabel || raw.subscriberName || 'Balasore Mobile User')
      .trim()
      .slice(0, 80) || 'Balasore Mobile User';

  const regionBlock = String(raw.regionBlock || 'BALASORE_DISTRICT').trim().toUpperCase();
  if (!ALLOWED_REGION_BLOCKS.includes(regionBlock)) {
    errors.push(`regionBlock must be one of: ${ALLOWED_REGION_BLOCKS.join(', ')}`);
  }

  const minSeverity = String(raw.minSeverity || 'WARNING').trim().toUpperCase();
  if (!VALID_SEVERITIES.includes(minSeverity)) {
    errors.push(`minSeverity must be one of: ${VALID_SEVERITIES.join(', ')}`);
  }

  const rainThresholdMmH =
    raw.rainThresholdMmH == null || raw.rainThresholdMmH === ''
      ? 15.0
      : Number(raw.rainThresholdMmH);
  if (!Number.isFinite(rainThresholdMmH) || rainThresholdMmH < 1 || rainThresholdMmH > 250) {
    errors.push('rainThresholdMmH must be a number between 1 and 250');
  }

  let pushToken = '';
  let webhookUrl = '';
  if (platform === 'EXPO') {
    pushToken = String(raw.pushToken || raw.deviceToken || '').trim();
    if (!EXPO_PUSH_TOKEN_REGEX.test(pushToken)) {
      errors.push('pushToken must be a valid Expo push token (ExponentPushToken[...] or ExpoPushToken[...])');
    }
  } else if (platform === 'FCM') {
    pushToken = String(raw.pushToken || raw.deviceToken || '').trim();
    if (!FCM_TOKEN_REGEX.test(pushToken)) {
      errors.push('pushToken must be a valid FCM registration token (24-512 chars)');
    }
  } else if (platform === 'WEBHOOK') {
    const check = validateSafeWebhookUrl(raw.webhookUrl);
    if (!check.ok) {
      errors.push(check.error);
    } else {
      webhookUrl = check.url;
    }
  }

  if (errors.length > 0) {
    return { ok: false, errors };
  }

  return {
    ok: true,
    data: {
      deviceLabel,
      platform,
      pushToken,
      webhookUrl,
      regionBlock,
      minSeverity,
      rainThresholdMmH: Number(rainThresholdMmH.toFixed(1)),
    },
  };
}

function redactPushDevice(row) {
  let targetPreview = 'Configured';
  if (row.platform === 'EXPO' || row.platform === 'FCM') {
    const t = String(row.push_token || '');
    targetPreview = t.length > 12 ? `${t.slice(0, 10)}…${t.slice(-4)}` : '***';
  } else if (row.platform === 'WEBHOOK') {
    try {
      const u = new URL(row.webhook_url);
      targetPreview = `${u.origin}${u.pathname.slice(0, 24)}`;
    } catch (_) {
      targetPreview = 'https://***';
    }
  }
  return {
    id: row.id,
    deviceLabel: row.device_label,
    platform: row.platform,
    targetPreview,
    regionBlock: row.region_block,
    minSeverity: row.min_severity,
    rainThresholdMmH: Number(row.rain_threshold_mm_h),
    active: Boolean(row.active),
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

/**
 * Returns the structured Node.js backend architecture blueprint covering:
 * 1) Balasore RSS news ingestion & caching
 * 2) OpenWeatherMap weather & severe alert evaluation
 * 3) Multi-channel Expo Push / FCM / Webhook fan-out
 */
function getBackendArchitectureBlueprint() {
  return {
    serviceName: 'Baleshwar 360 Real-Time RSS & Severe Weather Push Backend',
    runtime: 'Node.js (>=18) with native fetch & node:sqlite',
    region: {
      district: 'Balasore (Baleshwar), Odisha, India',
      coordinates: { lat: 21.4934, lon: 86.9135 },
      coveredBlocks: ALLOWED_REGION_BLOCKS,
    },
    layers: {
      rssIngestion: {
        schedule: 'Every 15 minutes (in-process scheduler) + on-demand TTL cache refresh',
        allowlistedHosts: ALLOWED_RSS_HOSTS,
        feeds: BALASORE_RSS_FEEDS.map((f) => ({
          id: f.id,
          name: f.name,
          reliabilityTier: f.reliabilityTier,
          alwaysDistrictRelevant: f.alwaysDistrictRelevant,
        })),
        pipelineSteps: [
          'Allowlist HTTPS host verification',
          'Parallel RSS 2.0 / Atom XML fetch with timeouts',
          'Entity decoding, HTML stripping & http(s) link sanitization',
          'Balasore block tagging & section classification',
          'Title normalization deduplication & SQLite upsert',
        ],
      },
      weatherMonitoring: {
        provider: 'OpenWeatherMap (Current 2.5 + 5-Day/3h Forecast + One Call 3.0 Alerts)',
        secretEnvVar: 'OPENWEATHERMAP_API_KEY',
        pollIntervalMs: 5 * 60 * 1000,
        severeThresholds: {
          cycloneOrSquallWindKmh: 60,
          windGustsKmh: 75,
          highCoastalWindKmh: 45,
          heavyRainfallMmH: 15,
          extremeRainfallMmH: 35,
          heatwaveTempC: 40,
          thunderstormOwmIds: '200-299, 781',
          officialImdAlerts: 'OpenWeatherMap One Call 3.0 alerts[]',
        },
      },
      pushNotificationFanOut: {
        deduplicationCooldownMs: 30 * 60 * 1000,
        channels: [
          {
            platform: 'EXPO',
            endpoint: EXPO_PUSH_ENDPOINT,
            secretEnvVar: 'EXPO_ACCESS_TOKEN (optional)',
            batchSize: 100,
            androidChannelId: 'balasore-severe-weather',
          },
          {
            platform: 'FCM',
            endpoint: FCM_LEGACY_ENDPOINT,
            secretEnvVar: 'FCM_SERVER_KEY',
            priority: 'high',
          },
          {
            platform: 'WEBHOOK',
            security: 'HTTPS-only with private/loopback/link-local SSRF blocklist',
          },
        ],
      },
    },
    apiEndpoints: [
      'GET /api/rss/balasore?category=&region=&q=&limit=&refresh=1',
      'GET /api/architecture/rss-weather-push',
      'POST /api/alerts/expo-push/register',
      'GET /api/alerts/expo-push/devices',
      'POST /api/alerts/weather/evaluate-push',
    ],
  };
}

/**
 * Unified Node.js RSS News Aggregator + OpenWeatherMap Severe Weather Push Service.
 */
function createRssWeatherPushService({
  dbPath = ':memory:',
  fetchImpl = fetch,
  rssFeeds = BALASORE_RSS_FEEDS,
  rssCacheTtlMs = 15 * 60 * 1000,
  alertCooldownMs = 30 * 60 * 1000,
  weatherFetcher = null,
  openWeatherApiKey = () => (process.env.OPENWEATHERMAP_API_KEY || '').trim(),
  fcmServerKey = () => (process.env.FCM_SERVER_KEY || '').trim(),
  expoAccessToken = () => (process.env.EXPO_ACCESS_TOKEN || '').trim(),
} = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  const schemaSql = fs.readFileSync(
    path.join(__dirname, 'schema', 'rss_weather_push.sql'),
    'utf8'
  );
  db.exec(schemaSql);

  const upsertArticleStmt = db.prepare(`
    INSERT INTO balasore_rss_articles (
      id, title, summary, source_name, source_id, url, image_url,
      category, region_block, is_breaking, curation_score, published_at, fetched_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(id) DO UPDATE SET
      summary = excluded.summary,
      image_url = COALESCE(excluded.image_url, balasore_rss_articles.image_url),
      category = excluded.category,
      region_block = excluded.region_block,
      is_breaking = excluded.is_breaking,
      curation_score = excluded.curation_score,
      fetched_at = excluded.fetched_at
  `);

  const listArticlesStmt = db.prepare(`
    SELECT * FROM balasore_rss_articles
    ORDER BY is_breaking DESC, published_at DESC, curation_score DESC
    LIMIT ?
  `);

  const upsertDeviceStmt = db.prepare(`
    INSERT INTO weather_push_devices (
      id, device_label, platform, push_token, webhook_url,
      region_block, min_severity, rain_threshold_mm_h, active, created_at, updated_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)
    ON CONFLICT(platform, push_token) WHERE push_token != '' DO UPDATE SET
      device_label = excluded.device_label,
      region_block = excluded.region_block,
      min_severity = excluded.min_severity,
      rain_threshold_mm_h = excluded.rain_threshold_mm_h,
      active = 1,
      updated_at = excluded.updated_at
  `);

  const listActiveDevicesStmt = db.prepare(`
    SELECT * FROM weather_push_devices WHERE active = 1 ORDER BY updated_at DESC
  `);

  const findDeviceByTokenStmt = db.prepare(`
    SELECT * FROM weather_push_devices WHERE platform = ? AND push_token = ? LIMIT 1
  `);

  const deleteDeviceStmt = db.prepare(`
    DELETE FROM weather_push_devices WHERE id = ?
  `);

  const recentDispatchStmt = db.prepare(`
    SELECT dispatched_at FROM weather_push_dispatch_log
    WHERE alert_fingerprint = ?
    ORDER BY dispatched_at DESC
    LIMIT 1
  `);

  const insertDispatchLogStmt = db.prepare(`
    INSERT INTO weather_push_dispatch_log (
      id, alert_fingerprint, severity, category, title, body, provider,
      temperature_c, wind_speed_kmh, rainfall_1h_mm,
      expo_sent, fcm_sent, webhooks_sent, failed_count, delivery_json, dispatched_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);

  const listDispatchLogStmt = db.prepare(`
    SELECT * FROM weather_push_dispatch_log ORDER BY dispatched_at DESC LIMIT ?
  `);

  let lastRssSyncMs = 0;
  let lastRssSyncIso = null;
  let lastRssFeedStats = [];
  let rssTimer = null;
  let weatherTimer = null;
  let lastWeatherEvaluation = null;

  function rowToArticle(row) {
    return {
      id: row.id,
      title: row.title,
      summary: row.summary,
      source: row.source_name,
      sourceId: row.source_id,
      url: row.url,
      imageUrl: row.image_url || null,
      category: row.category,
      region: row.region_block,
      isBreaking: Boolean(row.is_breaking),
      curationScore: Number(row.curation_score || 60),
      publishedAt: row.published_at,
      fetchedAt: row.fetched_at,
    };
  }

  /**
   * Fetches all allowlisted Balasore RSS feeds in parallel, deduplicates, classifies,
   * and upserts them into SQLite.
   */
  async function syncBalasoreRssFeeds({ maxArticles = 40 } = {}) {
    const collected = [];
    const feedStats = [];
    const nowIso = new Date().toISOString();

    await Promise.all(
      rssFeeds.map(async (feed) => {
        const check = validateAllowlistedRssFeedUrl(feed.url);
        if (!check.ok) {
          feedStats.push({ id: feed.id, name: feed.name, ok: false, count: 0, error: check.error });
          return;
        }
        try {
          const res = await fetchImpl(check.url, {
            headers: {
              'User-Agent': 'Baleshwar360-RssAggregator/2.0 (+Balasore District Service)',
              Accept: 'application/rss+xml, application/atom+xml, application/xml, text/xml',
            },
          });
          if (!res || !res.ok) {
            feedStats.push({
              id: feed.id,
              name: feed.name,
              ok: false,
              count: 0,
              status: res ? res.status : 0,
            });
            return;
          }
          const xmlText = await res.text();
          const parsed = parseRssFeedXml(xmlText, {
            sourceId: feed.id,
            defaultSourceName: feed.name,
            alwaysDistrictRelevant: Boolean(feed.alwaysDistrictRelevant),
            reliabilityTier: feed.reliabilityTier || 'AGGREGATOR_VERIFIED',
            limit: 15,
          });
          collected.push(...parsed);
          feedStats.push({ id: feed.id, name: feed.name, ok: true, count: parsed.length });
        } catch (err) {
          feedStats.push({
            id: feed.id,
            name: feed.name,
            ok: false,
            count: 0,
            error: err.message,
          });
        }
      })
    );

    const curated = curateRegionalBalasoreNews(collected, { maxArticles });
    for (const art of curated) {
      upsertArticleStmt.run(
        art.id,
        art.title,
        art.summary || art.title,
        art.source || 'Balasore RSS',
        art.sourceId || 'rss',
        art.url || '',
        art.imageUrl || null,
        art.category || 'Local News',
        art.region || 'BALASORE_DISTRICT',
        art.isBreaking ? 1 : 0,
        Number(art.curationScore || 60),
        art.publishedAt || nowIso,
        nowIso
      );
    }

    lastRssSyncMs = Date.now();
    lastRssSyncIso = nowIso;
    lastRssFeedStats = feedStats;

    return {
      syncedCount: curated.length,
      feedStats,
      syncedAt: nowIso,
      articles: curated,
    };
  }

  /**
   * Reads cached Balasore RSS articles from SQLite, refreshing from live feeds when cache expires.
   */
  async function getBalasoreRssNews({
    category = 'ALL',
    region = 'ALL',
    q = '',
    limit = 20,
    forceRefresh = false,
  } = {}) {
    const cappedLimit = Math.max(1, Math.min(60, Math.round(Number(limit) || 20)));
    const cacheExpired = Date.now() - lastRssSyncMs > rssCacheTtlMs;
    let cachedRows = listArticlesStmt.all(100);

    if (forceRefresh || cachedRows.length === 0 || cacheExpired) {
      try {
        await syncBalasoreRssFeeds({ maxArticles: 45 });
        cachedRows = listArticlesStmt.all(100);
      } catch (_) {
        // Keep serving last cached SQLite rows if upstream RSS is momentarily unreachable
      }
    }

    const allArticles = cachedRows.map(rowToArticle);
    let filtered = filterNewsBySection(allArticles, category, q);
    const normalizedRegion = String(region || 'ALL').trim().toUpperCase();
    if (normalizedRegion && normalizedRegion !== 'ALL') {
      filtered = filtered.filter((item) => item.region === normalizedRegion);
    }

    return {
      provider: 'Balasore RSS Aggregator (SQLite Cached)',
      totalCached: allArticles.length,
      count: Math.min(filtered.length, cappedLimit),
      sectionCounts: summarizeSectionCounts(allArticles),
      feedStats: lastRssFeedStats,
      lastSyncedAt: lastRssSyncIso,
      articles: filtered.slice(0, cappedLimit),
    };
  }

  /**
   * Registers or updates a mobile push device (Expo Push, FCM, or HTTPS Webhook).
   */
  function registerPushDevice(input) {
    const check = validatePushDeviceRegistration(input);
    if (!check.ok) {
      const err = new Error('Invalid push device registration');
      err.statusCode = 400;
      err.details = check.errors;
      throw err;
    }
    const d = check.data;
    const nowIso = new Date().toISOString();
    const id = `pdev_${crypto.randomBytes(6).toString('hex')}`;

    upsertDeviceStmt.run(
      id,
      d.deviceLabel,
      d.platform,
      d.pushToken,
      d.webhookUrl,
      d.regionBlock,
      d.minSeverity,
      d.rainThresholdMmH,
      nowIso,
      nowIso
    );

    if (d.pushToken) {
      const stored = findDeviceByTokenStmt.get(d.platform, d.pushToken);
      if (stored) return redactPushDevice(stored);
    }
    return redactPushDevice({
      id,
      device_label: d.deviceLabel,
      platform: d.platform,
      push_token: d.pushToken,
      webhook_url: d.webhookUrl,
      region_block: d.regionBlock,
      min_severity: d.minSeverity,
      rain_threshold_mm_h: d.rainThresholdMmH,
      active: 1,
      created_at: nowIso,
      updated_at: nowIso,
    });
  }

  function listPushDevices() {
    return listActiveDevicesStmt.all().map(redactPushDevice);
  }

  function removePushDevice(id) {
    const res = deleteDeviceStmt.run(String(id || ''));
    return Number(res.changes || 0) > 0;
  }

  function getDispatchLog(limit = 20) {
    const capped = Math.max(1, Math.min(100, Math.round(Number(limit) || 20)));
    return listDispatchLogStmt.all(capped).map((row) => {
      let delivery = {};
      try {
        delivery = JSON.parse(row.delivery_json || '{}');
      } catch (_) {}
      return {
        id: row.id,
        fingerprint: row.alert_fingerprint,
        severity: row.severity,
        category: row.category,
        title: row.title,
        body: row.body,
        provider: row.provider,
        temperatureC: row.temperature_c,
        windSpeedKmh: row.wind_speed_kmh,
        rainfall1hMm: row.rainfall_1h_mm,
        expoSent: row.expo_sent,
        fcmSent: row.fcm_sent,
        webhooksSent: row.webhooks_sent,
        failedCount: row.failed_count,
        delivery,
        dispatchedAt: row.dispatched_at,
      };
    });
  }

  async function dispatchSevereAlertNotifications(alertPayload, weather) {
    const devices = listActiveDevicesStmt.all();
    const alertRank = SEVERITY_RANK[alertPayload.severity] || 1;

    const eligible = devices.filter((dev) => {
      const minRank = SEVERITY_RANK[dev.min_severity] || 1;
      const rainOverride =
        alertPayload.category === 'HEAVY_RAINFALL' &&
        Number(weather.rainfall1hMm || 0) >= Number(dev.rain_threshold_mm_h || 15);
      return alertRank >= minRank || rainOverride;
    });

    const summary = {
      eligibleDevices: eligible.length,
      expoSent: 0,
      fcmSent: 0,
      fcmSkippedNoKey: 0,
      webhooksSent: 0,
      failed: 0,
    };

    // 1. Batch fan-out to Expo Push API (up to 100 messages per request)
    const expoDevices = eligible.filter((d) => d.platform === 'EXPO');
    const expoTokenHeader = typeof expoAccessToken === 'function' ? expoAccessToken() : String(expoAccessToken || '');
    for (let i = 0; i < expoDevices.length; i += 100) {
      const chunk = expoDevices.slice(i, i + 100);
      const messages = chunk.map((dev) => ({
        to: dev.push_token,
        sound: 'default',
        priority: 'high',
        channelId: 'balasore-severe-weather',
        title: `Balasore Weather Alert: ${alertPayload.title}`,
        body: alertPayload.body,
        data: {
          alertId: alertPayload.id,
          severity: alertPayload.severity,
          category: alertPayload.category,
          region: dev.region_block,
          channel: 'weather',
        },
      }));
      try {
        const headers = {
          'Content-Type': 'application/json',
          Accept: 'application/json',
        };
        if (expoTokenHeader) {
          headers.Authorization = `Bearer ${expoTokenHeader}`;
        }
        const res = await fetchImpl(EXPO_PUSH_ENDPOINT, {
          method: 'POST',
          headers,
          body: JSON.stringify(messages),
        });
        if (res && res.ok) {
          summary.expoSent += chunk.length;
        } else {
          summary.failed += chunk.length;
        }
      } catch (_) {
        summary.failed += chunk.length;
      }
    }

    // 2. Dispatch to FCM mobile tokens
    const fcmDevices = eligible.filter((d) => d.platform === 'FCM');
    const fcmKey = typeof fcmServerKey === 'function' ? fcmServerKey() : String(fcmServerKey || '');
    await Promise.all(
      fcmDevices.map(async (dev) => {
        if (!fcmKey) {
          summary.fcmSkippedNoKey += 1;
          return;
        }
        try {
          const res = await fetchImpl(FCM_LEGACY_ENDPOINT, {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              Authorization: `key=${fcmKey}`,
            },
            body: JSON.stringify({
              to: dev.push_token,
              priority: 'high',
              notification: {
                title: `Balasore Weather Alert: ${alertPayload.title}`,
                body: alertPayload.body,
                android_channel_id: 'balasore-severe-weather',
              },
              data: {
                alertId: alertPayload.id,
                severity: alertPayload.severity,
                category: alertPayload.category,
                region: dev.region_block,
              },
            }),
          });
          if (res && res.ok) summary.fcmSent += 1;
          else summary.failed += 1;
        } catch (_) {
          summary.failed += 1;
        }
      })
    );

    // 3. Dispatch to SSRF-validated HTTPS webhooks
    const webhookDevices = eligible.filter((d) => d.platform === 'WEBHOOK');
    await Promise.all(
      webhookDevices.map(async (dev) => {
        const safeCheck = validateSafeWebhookUrl(dev.webhook_url);
        if (!safeCheck.ok) {
          summary.failed += 1;
          return;
        }
        try {
          const res = await fetchImpl(safeCheck.url, {
            method: 'POST',
            redirect: 'manual',
            headers: {
              'Content-Type': 'application/json',
              'User-Agent': 'Baleshwar360-SevereWeatherPush/2.0',
            },
            body: JSON.stringify(alertPayload),
          });
          if (res && res.ok) summary.webhooksSent += 1;
          else summary.failed += 1;
        } catch (_) {
          summary.failed += 1;
        }
      })
    );

    return summary;
  }

  /**
   * Fetches OpenWeatherMap weather + official alerts for Balasore and triggers
   * deduplicated push notifications whenever severe weather is detected.
   */
  async function evaluateOpenWeatherAndNotify({
    weatherOverride = null,
    forceNotify = false,
  } = {}) {
    let weather = weatherOverride;
    if (!weather) {
      if (typeof weatherFetcher === 'function') {
        weather = await weatherFetcher();
      } else {
        const key = typeof openWeatherApiKey === 'function' ? openWeatherApiKey() : String(openWeatherApiKey || '');
        weather = await fetchOpenWeatherMapBalasore({ apiKey: key, fetchImpl });
      }
    }

    const evaluation =
      weather && weather.alert && weather.alert.category
        ? weather.alert
        : evaluateBalasoreWeatherWarnings({
            temperatureC: weather?.temperatureC,
            windSpeedKmh: weather?.windSpeedKmh,
            windGustsKmh: weather?.windGustsKmh,
            weatherCode: weather?.weatherCode,
            owmWeatherId: weather?.owmWeatherId,
            rainfall1hMm: weather?.rainfall1hMm,
            rainfall3hMm: weather?.rainfall3hMm,
            forecastNext6hRainMm: weather?.forecastNext6hRainMm,
          });

    const nowIso = new Date().toISOString();
    if (!evaluation.isSevere) {
      lastWeatherEvaluation = {
        dispatched: false,
        reason: 'NO_SEVERE_WEATHER',
        alert: evaluation,
        evaluatedAt: nowIso,
      };
      return lastWeatherEvaluation;
    }

    const fingerprint = evaluation.fingerprint || `${evaluation.category}:${evaluation.level}`;
    if (!forceNotify && alertCooldownMs > 0) {
      const prev = recentDispatchStmt.get(fingerprint);
      if (prev && prev.dispatched_at) {
        const elapsed = Date.now() - Date.parse(prev.dispatched_at);
        if (Number.isFinite(elapsed) && elapsed < alertCooldownMs) {
          lastWeatherEvaluation = {
            dispatched: false,
            deduplicated: true,
            reason: 'COOLDOWN_ACTIVE',
            alert: evaluation,
            evaluatedAt: nowIso,
          };
          return lastWeatherEvaluation;
        }
      }
    }

    const alertPayload = {
      id: `owmpush_${crypto.randomBytes(6).toString('hex')}`,
      location: weather.location || 'Balasore, Odisha',
      severity: evaluation.level,
      category: evaluation.category,
      title: evaluation.title,
      body: evaluation.advisory,
      provider: weather.provider || 'OpenWeatherMap Live API',
      temperatureC: weather.temperatureC ?? null,
      windSpeedKmh: weather.windSpeedKmh ?? null,
      rainfall1hMm: evaluation.rainfall1hMm ?? weather.rainfall1hMm ?? 0,
      officialAlerts: Array.isArray(evaluation.officialAlerts) ? evaluation.officialAlerts : [],
      dispatchedAt: nowIso,
    };

    const delivery = await dispatchSevereAlertNotifications(alertPayload, weather);

    insertDispatchLogStmt.run(
      alertPayload.id,
      fingerprint,
      alertPayload.severity,
      alertPayload.category,
      alertPayload.title,
      alertPayload.body,
      alertPayload.provider,
      alertPayload.temperatureC,
      alertPayload.windSpeedKmh,
      alertPayload.rainfall1hMm,
      delivery.expoSent,
      delivery.fcmSent,
      delivery.webhooksSent,
      delivery.failed,
      JSON.stringify(delivery),
      nowIso
    );

    lastWeatherEvaluation = {
      dispatched: true,
      alert: alertPayload,
      delivery,
      evaluatedAt: nowIso,
    };
    return lastWeatherEvaluation;
  }

  function startSchedulers({
    rssIntervalMs = 15 * 60 * 1000,
    weatherIntervalMs = 5 * 60 * 1000,
  } = {}) {
    stopSchedulers();
    const safeRssMs = Math.max(30_000, Math.min(6 * 60 * 60 * 1000, Number(rssIntervalMs) || 15 * 60 * 1000));
    const safeWeatherMs = Math.max(30_000, Math.min(60 * 60 * 1000, Number(weatherIntervalMs) || 5 * 60 * 1000));

    rssTimer = setInterval(() => {
      syncBalasoreRssFeeds().catch(() => {});
    }, safeRssMs);
    if (typeof rssTimer.unref === 'function') rssTimer.unref();

    weatherTimer = setInterval(() => {
      evaluateOpenWeatherAndNotify().catch(() => {});
    }, safeWeatherMs);
    if (typeof weatherTimer.unref === 'function') weatherTimer.unref();

    return true;
  }

  function stopSchedulers() {
    if (rssTimer) {
      clearInterval(rssTimer);
      rssTimer = null;
    }
    if (weatherTimer) {
      clearInterval(weatherTimer);
      weatherTimer = null;
    }
  }

  function getArchitectureStatus() {
    const key = typeof openWeatherApiKey === 'function' ? openWeatherApiKey() : String(openWeatherApiKey || '');
    const fcmKey = typeof fcmServerKey === 'function' ? fcmServerKey() : String(fcmServerKey || '');
    const devices = listPushDevices();
    return {
      blueprint: getBackendArchitectureBlueprint(),
      runtimeState: {
        schedulersRunning: Boolean(rssTimer || weatherTimer),
        openWeatherMapConfigured: Boolean(key && key !== 'YOUR_OPENWEATHERMAP_API_KEY'),
        fcmServerKeyConfigured: Boolean(fcmKey),
        lastRssSyncAt: lastRssSyncIso,
        rssFeedStats: lastRssFeedStats,
        registeredDevicesCount: devices.length,
        devicesByPlatform: {
          EXPO: devices.filter((d) => d.platform === 'EXPO').length,
          FCM: devices.filter((d) => d.platform === 'FCM').length,
          WEBHOOK: devices.filter((d) => d.platform === 'WEBHOOK').length,
        },
        lastWeatherEvaluation,
        recentDispatches: getDispatchLog(10),
      },
    };
  }

  function close() {
    stopSchedulers();
    db.close();
  }

  return {
    syncBalasoreRssFeeds,
    getBalasoreRssNews,
    registerPushDevice,
    listPushDevices,
    removePushDevice,
    getDispatchLog,
    evaluateOpenWeatherAndNotify,
    startSchedulers,
    stopSchedulers,
    getArchitectureStatus,
    close,
  };
}

module.exports = {
  ALLOWED_RSS_HOSTS,
  BALASORE_RSS_FEEDS,
  VALID_PUSH_PLATFORMS,
  ALLOWED_REGION_BLOCKS,
  EXPO_PUSH_ENDPOINT,
  FCM_LEGACY_ENDPOINT,
  validateAllowlistedRssFeedUrl,
  validatePushDeviceRegistration,
  getBackendArchitectureBlueprint,
  createRssWeatherPushService,
};
