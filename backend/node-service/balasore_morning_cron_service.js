'use strict';

/**
 * Balasore 360 — Node.js 6:00 AM Daily Cron Service (RSS Local News + OpenWeatherMap + MongoDB Tourism)
 *
 * Architecture:
 *  1. Local News Aggregator (RSS): Polls regional Odisha & Balasore RSS feeds (Sambad English,
 *     OTV Odisha, Pragativadi, Dharitri, Google News Balasore), filters for Balasore district
 *     relevance, deduplicates by SHA-256 URL hash, and validates safe http/https links.
 *  2. Weather Telemetry (OpenWeatherMap API): Fetches live Balasore weather (`lat=21.4942, lon=86.9336`)
 *     from OpenWeatherMap using `process.env.OPENWEATHERMAP_API_KEY` (or `OPENWEATHER_API_KEY`),
 *     with automatic Open-Meteo fallback when no API key is configured.
 *  3. Scheduled 6:00 AM Daily Cron Job (`0 6 * * *` Asia/Kolkata): Uses `node-cron` when installed,
 *     and seamlessly falls back to a precision IST 6:00 AM scheduler so the morning database update
 *     works in every Node.js runtime.
 *  4. MongoDB 'Tourism' Collection API (`GET /api/tourism`): Serves validated Balasore tourist
 *     locations with { locationName, coordinates, description, imageUrls } ready for the React
 *     Google Maps component.
 */

const crypto = require('crypto');
const http = require('http');
const { URL } = require('url');
const {
  BALASORE_MAP_CENTER,
  ALLOWED_TOURISM_CATEGORIES,
  TOURISM_COLLECTION_SCHEMA,
  BALASORE_TOURISM_COLLECTION_SEED,
  isSafeHttpUrl,
  validateAndNormalizeTourismDocument,
  serializeTourismForGoogleMaps,
} = require('./schema/tourism_collection_schema');

const MORNING_CRON_EXPRESSION = '0 6 * * *';
const MORNING_CRON_TIMEZONE = 'Asia/Kolkata';
const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;

const BALASORE_RSS_FEEDS = Object.freeze([
  {
    id: 'google_news_balasore',
    name: 'Google News • Balasore Odisha',
    url: 'https://news.google.com/rss/search?q=Balasore+OR+Baleshwar+OR+Chandipur+Odisha&hl=en-IN&gl=IN&ceid=IN:en',
    language: 'en',
  },
  {
    id: 'sambad_english',
    name: 'Sambad English (Odisha)',
    url: 'https://sambadenglish.com/feed/',
    language: 'en',
  },
  {
    id: 'odisha_tv',
    name: 'OTV News Odisha',
    url: 'https://odishatv.in/feed',
    language: 'en',
  },
  {
    id: 'pragativadi',
    name: 'Pragativadi Odisha',
    url: 'https://pragativadi.com/feed/',
    language: 'en',
  },
  {
    id: 'dharitri_odia',
    name: 'Dharitri Odia',
    url: 'https://www.dharitri.com/feed/',
    language: 'or',
  },
]);

const BALASORE_DISTRICT_KEYWORDS = Object.freeze([
  'balasore', 'baleshwar', 'baleswar', 'chandipur', 'remuna', 'nilagiri',
  'soro', 'jaleswar', 'bhograi', 'basta', 'simulia', 'bahanaga', 'khaira',
  'panchalingeswar', 'talsari', 'bichitrapur', 'raibania', 'budhabalanga',
  'subarnarekha', 'fakir mohan', 'drdo chandipur',
  'ବାଲେଶ୍ୱର', 'ଚାନ୍ଦିପୁର', 'ରେମୁଣା', 'ନୀଳଗିରି', 'ସୋର', 'ଜଳେଶ୍ୱର',
]);

function getIstDateKey(date = new Date()) {
  const safe = date instanceof Date && !Number.isNaN(date.getTime()) ? date : new Date();
  return new Date(safe.getTime() + IST_OFFSET_MS).toISOString().slice(0, 10);
}

/**
 * Computes the next 6:00 AM IST execution timestamp and millisecond delay.
 */
function computeNextSixAmIst(nowDate = new Date()) {
  const now = nowDate instanceof Date && !Number.isNaN(nowDate.getTime()) ? nowDate : new Date();
  const istNow = new Date(now.getTime() + IST_OFFSET_MS);
  const sixAmIstUtcMs = Date.UTC(
    istNow.getUTCFullYear(),
    istNow.getUTCMonth(),
    istNow.getUTCDate(),
    6,
    0,
    0,
    0
  );
  let targetEpochMs = sixAmIstUtcMs - IST_OFFSET_MS;
  if (targetEpochMs <= now.getTime()) {
    targetEpochMs += DAY_MS;
  }
  return {
    cronExpression: MORNING_CRON_EXPRESSION,
    timezone: MORNING_CRON_TIMEZONE,
    nextRunIsoUtc: new Date(targetEpochMs).toISOString(),
    nextRunIstLabel: `${getIstDateKey(new Date(targetEpochMs))} 06:00:00 IST`,
    delayMs: Math.max(1000, targetEpochMs - now.getTime()),
  };
}

function decodeXmlText(raw) {
  return String(raw || '')
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/<[^>]+>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function hashArticleUrl(url) {
  return crypto.createHash('sha256').update(String(url).trim().toLowerCase()).digest('hex').slice(0, 24);
}

/**
 * Parses an RSS 2.0 XML payload into sanitized, Balasore-filtered news documents.
 */
function parseBalasoreRssFeed(xmlText, source) {
  const results = [];
  const itemRegex = /<item\b[\s\S]*?<\/item>/gi;
  let match;

  while ((match = itemRegex.exec(String(xmlText || ''))) !== null) {
    const block = match[0];
    const readTag = (tag) => {
      const m = new RegExp(`<${tag}[^>]*>([\\s\\S]*?)<\\/${tag}>`, 'i').exec(block);
      return m ? decodeXmlText(m[1]) : '';
    };

    const title = readTag('title');
    const link = readTag('link');
    const description = readTag('description') || readTag('content:encoded');
    const pubDateRaw = readTag('pubDate');

    if (!title || !isSafeHttpUrl(link)) continue;

    const combined = `${title} ${description}`.toLowerCase();
    const matchedKeywords = BALASORE_DISTRICT_KEYWORDS.filter((kw) => combined.includes(kw));
    if (matchedKeywords.length === 0) continue;

    const parsedDate = pubDateRaw ? new Date(pubDateRaw) : new Date();
    const safePubDate = Number.isNaN(parsedDate.getTime()) ? new Date() : parsedDate;

    results.push({
      urlHash: hashArticleUrl(link),
      title: title.slice(0, 240),
      summary: description.slice(0, 420),
      articleUrl: link,
      sourceId: source.id,
      sourceName: source.name,
      language: source.language || 'en',
      matchedLocations: matchedKeywords,
      dateKeyIst: getIstDateKey(safePubDate),
      publishedAt: safePubDate.toISOString(),
      fetchedAt: new Date().toISOString(),
    });
  }
  return results;
}

/**
 * Fetches all configured Balasore RSS feeds concurrently and deduplicates by URL hash.
 */
async function fetchBalasoreLocalNewsRss({ fetchImpl = global.fetch, feeds = BALASORE_RSS_FEEDS } = {}) {
  if (typeof fetchImpl !== 'function') return [];

  const batches = await Promise.all(
    feeds.map(async (feed) => {
      try {
        const res = await fetchImpl(feed.url, {
          headers: { 'User-Agent': 'Baleshwar360-MorningCron/1.0' },
        });
        if (!res || !res.ok) return [];
        const xml = await res.text();
        return parseBalasoreRssFeed(xml, feed);
      } catch (_) {
        return [];
      }
    })
  );

  const uniqueByHash = new Map();
  for (const batch of batches) {
    for (const article of batch) {
      if (!uniqueByHash.has(article.urlHash)) {
        uniqueByHash.set(article.urlHash, article);
      }
    }
  }

  return Array.from(uniqueByHash.values()).sort(
    (a, b) => new Date(b.publishedAt).getTime() - new Date(a.publishedAt).getTime()
  );
}

/**
 * Evaluates Balasore coastal weather advisories from normalized weather metrics.
 */
function buildBalasoreWeatherAlerts(current) {
  const alerts = [];
  if (!current) return alerts;

  if (current.windSpeedKmh >= 45) {
    alerts.push({
      severity: current.windSpeedKmh >= 65 ? 'SEVERE' : 'WARNING',
      headline: 'High Coastal Wind Advisory — Balasore & Chandipur',
      detail: `Sustained winds at ${current.windSpeedKmh} km/h along the Bay of Bengal shore.`,
    });
  }
  if (current.temperatureC >= 40) {
    alerts.push({
      severity: 'WARNING',
      headline: 'Heatwave Advisory — Balasore District',
      detail: `Peak temperature at ${current.temperatureC}°C. Avoid midday sun exposure.`,
    });
  }
  if ((current.rainMm1h || 0) >= 15) {
    alerts.push({
      severity: 'ADVISORY',
      headline: 'Heavy Rainfall Watch — Budhabalanga & Subarnarekha Basins',
      detail: `Rainfall rate ${current.rainMm1h} mm/hr recorded in Balasore.`,
    });
  }
  return alerts;
}

/**
 * Fetches live Balasore weather via the OpenWeatherMap API using `process.env.OPENWEATHERMAP_API_KEY`
 * (or `OPENWEATHER_API_KEY`), falling back cleanly to Open-Meteo if no key is configured.
 */
async function fetchBalasoreOpenWeatherMap({
  apiKey = process.env.OPENWEATHERMAP_API_KEY || process.env.OPENWEATHER_API_KEY || '',
  fetchImpl = global.fetch,
} = {}) {
  const { lat, lng } = BALASORE_MAP_CENTER;
  const trimmedKey = String(apiKey || '').trim();
  const hasRealKey = trimmedKey.length > 0 && !trimmedKey.startsWith('YOUR_');

  if (hasRealKey && typeof fetchImpl === 'function') {
    const owmEndpoint = `https://api.openweathermap.org/data/2.5/weather?lat=${lat}&lon=${lng}&units=metric&appid=${encodeURIComponent(trimmedKey)}`;
    const res = await fetchImpl(owmEndpoint);
    if (res && res.ok) {
      const payload = await res.json();
      const current = {
        temperatureC: Number((payload.main?.temp ?? 30).toFixed(1)),
        feelsLikeC: Number((payload.main?.feels_like ?? 32).toFixed(1)),
        humidityPct: Number(payload.main?.humidity ?? 70),
        pressureHpa: Number(payload.main?.pressure ?? 1008),
        windSpeedKmh: Number((((payload.wind?.speed ?? 3) * 3.6)).toFixed(1)),
        condition: payload.weather?.[0]?.description || 'Clear sky',
        iconCode: payload.weather?.[0]?.icon || '01d',
        rainMm1h: Number(payload.rain?.['1h'] ?? 0),
      };
      return {
        city: 'Balasore, Odisha',
        provider: 'openweathermap',
        coordinates: { lat, lng },
        current,
        alerts: buildBalasoreWeatherAlerts(current),
        dateKeyIst: getIstDateKey(),
        recordedAt: new Date().toISOString(),
      };
    }
  }

  // Automatic Open-Meteo fallback when OpenWeatherMap API key is not configured
  if (typeof fetchImpl === 'function') {
    const omEndpoint = `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lng}&current=temperature_2m,relative_humidity_2m,apparent_temperature,rain,surface_pressure,wind_speed_10m&timezone=Asia%2FKolkata`;
    const res = await fetchImpl(omEndpoint);
    if (res && res.ok) {
      const payload = await res.json();
      const cur = payload.current || {};
      const current = {
        temperatureC: Number((cur.temperature_2m ?? 29.5).toFixed(1)),
        feelsLikeC: Number((cur.apparent_temperature ?? 31.2).toFixed(1)),
        humidityPct: Number(cur.relative_humidity_2m ?? 72),
        pressureHpa: Number((cur.surface_pressure ?? 1009).toFixed(1)),
        windSpeedKmh: Number((cur.wind_speed_10m ?? 12.0).toFixed(1)),
        condition: (cur.rain ?? 0) > 0 ? 'Coastal Showers' : 'Partly Cloudy',
        iconCode: (cur.rain ?? 0) > 0 ? '10d' : '02d',
        rainMm1h: Number(cur.rain ?? 0),
      };
      return {
        city: 'Balasore, Odisha',
        provider: 'open-meteo-fallback',
        coordinates: { lat, lng },
        current,
        alerts: buildBalasoreWeatherAlerts(current),
        dateKeyIst: getIstDateKey(),
        recordedAt: new Date().toISOString(),
      };
    }
  }

  throw new Error('Unable to fetch Balasore weather from OpenWeatherMap or Open-Meteo');
}

/**
 * MongoDB-backed (with in-memory fallback) repository storing:
 *  - `LocalNewsArticles` (RSS morning sync)
 *  - `WeatherSnapshots` (OpenWeatherMap morning sync)
 *  - `Tourism` (Balasore tourist locations collection)
 */
class BalasoreMorningDatabase {
  constructor({ mongoDb = null } = {}) {
    this.mongoDb = mongoDb;
    this.newsByHash = new Map();
    this.weatherSnapshots = [];
    this.tourismLocations = BALASORE_TOURISM_COLLECTION_SEED.map((doc) => ({ ...doc }));
    this.lastMorningSync = null;
  }

  async ensureTourismSeeded() {
    if (!this.mongoDb) return this.tourismLocations.length;
    const col = this.mongoDb.collection(TOURISM_COLLECTION_SCHEMA.collectionName);
    await col.createIndex({ coordinates: '2dsphere' }, { name: 'idx_tourism_coordinates_2dsphere' });
    await col.createIndex({ locationName: 1 }, { unique: true, name: 'idx_tourism_location_name_unique' });

    for (const seed of BALASORE_TOURISM_COLLECTION_SEED) {
      await col.updateOne(
        { locationName: seed.locationName },
        { $setOnInsert: { ...seed, updatedAt: new Date() } },
        { upsert: true }
      );
    }
    return col.countDocuments();
  }

  async saveMorningNews(articles = []) {
    let inserted = 0;
    for (const art of articles) {
      if (!art || typeof art.urlHash !== 'string') continue;
      if (!this.newsByHash.has(art.urlHash)) inserted += 1;
      this.newsByHash.set(art.urlHash, art);
      if (this.mongoDb) {
        await this.mongoDb
          .collection('LocalNewsArticles')
          .updateOne({ urlHash: art.urlHash }, { $set: art }, { upsert: true });
      }
    }
    return { inserted, totalStored: this.newsByHash.size };
  }

  async saveMorningWeather(snapshot) {
    if (!snapshot) return null;
    this.weatherSnapshots.unshift(snapshot);
    if (this.weatherSnapshots.length > 30) this.weatherSnapshots.length = 30;
    if (this.mongoDb) {
      await this.mongoDb.collection('WeatherSnapshots').insertOne(snapshot);
    }
    return snapshot;
  }

  async listNews({ limit = 25, q = null } = {}) {
    const safeLimit = Math.max(1, Math.min(100, Number(limit) || 25));
    const search = typeof q === 'string' ? q.trim().toLowerCase() : '';
    let items = Array.from(this.newsByHash.values());
    if (search) {
      items = items.filter((a) => `${a.title} ${a.summary}`.toLowerCase().includes(search));
    }
    return items
      .sort((a, b) => new Date(b.publishedAt).getTime() - new Date(a.publishedAt).getTime())
      .slice(0, safeLimit);
  }

  async getLatestWeather() {
    return this.weatherSnapshots[0] || null;
  }

  async listTourismLocations({ category = null, q = null } = {}) {
    const safeCategory =
      typeof category === 'string' && category.trim().toUpperCase() !== 'ALL'
        ? category.trim().toUpperCase()
        : null;
    const validCategory = safeCategory && ALLOWED_TOURISM_CATEGORIES.includes(safeCategory) ? safeCategory : null;
    const search = typeof q === 'string' ? q.trim().toLowerCase() : '';

    let docs;
    if (this.mongoDb) {
      const mongoFilter = {};
      if (validCategory) mongoFilter.category = validCategory;
      docs = await this.mongoDb
        .collection(TOURISM_COLLECTION_SCHEMA.collectionName)
        .find(mongoFilter)
        .toArray();
    } else {
      docs = this.tourismLocations.filter((doc) => (!validCategory ? true : doc.category === validCategory));
    }

    if (search) {
      docs = docs.filter((doc) => `${doc.locationName} ${doc.description}`.toLowerCase().includes(search));
    }

    return docs.map(serializeTourismForGoogleMaps);
  }

  async upsertTourismLocation(payload) {
    const normalized = validateAndNormalizeTourismDocument(payload);
    const existingIdx = this.tourismLocations.findIndex(
      (d) => d.locationName.toLowerCase() === normalized.locationName.toLowerCase()
    );
    if (existingIdx >= 0) {
      this.tourismLocations[existingIdx] = normalized;
    } else {
      this.tourismLocations.push(normalized);
    }
    if (this.mongoDb) {
      await this.mongoDb
        .collection(TOURISM_COLLECTION_SCHEMA.collectionName)
        .updateOne({ locationName: normalized.locationName }, { $set: normalized }, { upsert: true });
    }
    return serializeTourismForGoogleMaps(normalized);
  }
}

/**
 * Creates the complete Node.js 6:00 AM Cron Backend Service + HTTP/Express Handler.
 */
function createBalasoreMorningCronService({
  db = new BalasoreMorningDatabase(),
  openWeatherApiKey = process.env.OPENWEATHERMAP_API_KEY || process.env.OPENWEATHER_API_KEY || '',
  cronAdminToken = process.env.CRON_ADMIN_TOKEN || '',
  fetchImpl = global.fetch,
} = {}) {
  let activeCronHandle = null;
  let schedulerEngine = 'idle';

  /**
   * Executes the morning 6:00 AM Balasore database refresh:
   *  1. Ensures MongoDB 'Tourism' collection is seeded & indexed.
   *  2. Fetches local Balasore RSS news feeds and upserts into `LocalNewsArticles`.
   *  3. Fetches OpenWeatherMap weather telemetry and stores snapshot in `WeatherSnapshots`.
   */
  async function runMorningDatabaseUpdate({ trigger = 'CRON_6AM_IST' } = {}) {
    await db.ensureTourismSeeded();

    const [newsSettled, weatherSettled] = await Promise.allSettled([
      fetchBalasoreLocalNewsRss({ fetchImpl }),
      fetchBalasoreOpenWeatherMap({ apiKey: openWeatherApiKey, fetchImpl }),
    ]);

    const newsStats =
      newsSettled.status === 'fulfilled'
        ? await db.saveMorningNews(newsSettled.value)
        : { inserted: 0, totalStored: db.newsByHash.size };

    const weatherSnapshot =
      weatherSettled.status === 'fulfilled'
        ? await db.saveMorningWeather(weatherSettled.value)
        : await db.getLatestWeather();

    const summary = {
      trigger,
      dateKeyIst: getIstDateKey(),
      executedAt: new Date().toISOString(),
      newsInserted: newsStats.inserted,
      totalNewsStored: newsStats.totalStored,
      weatherProvider: weatherSnapshot ? weatherSnapshot.provider : 'unavailable',
      temperatureC: weatherSnapshot?.current?.temperatureC ?? null,
      nextScheduledRun: computeNextSixAmIst(),
    };
    db.lastMorningSync = summary;
    return summary;
  }

  /**
   * Schedules the daily 6:00 AM IST (`0 6 * * *`, `Asia/Kolkata`) cron job.
   * Automatically prefers `node-cron` when installed; falls back to an exact IST 6 AM timer.
   */
  function startSixAmCronJob() {
    stopSixAmCronJob();
    try {
      // eslint-disable-next-line global-require
      const cron = require('node-cron');
      schedulerEngine = 'node-cron';
      activeCronHandle = cron.schedule(
        MORNING_CRON_EXPRESSION,
        () => {
          runMorningDatabaseUpdate({ trigger: 'NODE_CRON_6AM_IST' }).catch(() => {});
        },
        { timezone: MORNING_CRON_TIMEZONE }
      );
    } catch (_) {
      schedulerEngine = 'native-ist-6am-timer';
      const scheduleNext = () => {
        const { delayMs } = computeNextSixAmIst(new Date());
        const timer = setTimeout(() => {
          runMorningDatabaseUpdate({ trigger: 'NATIVE_CRON_6AM_IST' })
            .catch(() => {})
            .finally(() => {
              if (activeCronHandle) scheduleNext();
            });
        }, delayMs);
        if (typeof timer.unref === 'function') timer.unref();
        activeCronHandle = { stop: () => clearTimeout(timer) };
      };
      scheduleNext();
    }

    return {
      running: true,
      engine: schedulerEngine,
      schedule: computeNextSixAmIst(),
    };
  }

  function stopSixAmCronJob() {
    if (activeCronHandle && typeof activeCronHandle.stop === 'function') {
      activeCronHandle.stop();
    }
    activeCronHandle = null;
    schedulerEngine = 'idle';
  }

  async function handleRequest(method, rawUrl, headers = {}) {
    const parsed = new URL(rawUrl, 'http://localhost');
    const path = parsed.pathname.replace(/\/+$/, '') || '/';
    const qp = Object.fromEntries(parsed.searchParams.entries());

    if (method === 'GET' && path === '/api/health') {
      return {
        status: 200,
        body: {
          service: 'balasore-morning-cron-backend',
          status: 'ok',
          cron: {
            expression: MORNING_CRON_EXPRESSION,
            timezone: MORNING_CRON_TIMEZONE,
            engine: schedulerEngine,
            nextRun: computeNextSixAmIst(),
          },
          lastMorningSync: db.lastMorningSync,
          tourismCollection: TOURISM_COLLECTION_SCHEMA.collectionName,
        },
      };
    }

    if (method === 'GET' && path === '/api/news') {
      const articles = await db.listNews({ limit: qp.limit, q: qp.q });
      return {
        status: 200,
        body: {
          district: 'Balasore, Odisha',
          count: articles.length,
          lastMorningSync: db.lastMorningSync?.executedAt || null,
          articles,
        },
      };
    }

    if (method === 'GET' && path === '/api/weather') {
      const weather = await db.getLatestWeather();
      return {
        status: 200,
        body: {
          district: 'Balasore, Odisha',
          weather,
        },
      };
    }

    if (method === 'GET' && path === '/api/tourism') {
      const locations = await db.listTourismLocations({ category: qp.category, q: qp.q });
      return {
        status: 200,
        body: {
          collection: TOURISM_COLLECTION_SCHEMA.collectionName,
          mapCenter: BALASORE_MAP_CENTER,
          count: locations.length,
          locations,
        },
      };
    }

    if (method === 'POST' && path === '/api/cron/run-6am-sync') {
      if (cronAdminToken) {
        const authHeader = String(headers.authorization || headers.Authorization || '');
        if (authHeader !== `Bearer ${cronAdminToken}`) {
          return { status: 401, body: { error: 'Unauthorized: invalid cron admin bearer token' } };
        }
      }
      const summary = await runMorningDatabaseUpdate({ trigger: 'MANUAL_API_TRIGGER' });
      return { status: 200, body: summary };
    }

    return { status: 404, body: { error: 'Route not found', path } };
  }

  function createHttpServer() {
    return http.createServer(async (req, res) => {
      try {
        const result = await handleRequest(req.method || 'GET', req.url || '/', req.headers || {});
        const responseHeaders = { 'Content-Type': 'application/json; charset=utf-8' };
        // Allow public read-only GET requests for web frontend map/news widgets; restrict mutating routes
        if ((req.method || 'GET') === 'GET') {
          responseHeaders['Access-Control-Allow-Origin'] = process.env.ALLOWED_ORIGIN || '*';
        }
        res.writeHead(result.status, responseHeaders);
        res.end(JSON.stringify(result.body));
      } catch (err) {
        res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' });
        res.end(JSON.stringify({ error: 'Internal server error' }));
      }
    });
  }

  return {
    db,
    runMorningDatabaseUpdate,
    startSixAmCronJob,
    stopSixAmCronJob,
    handleRequest,
    createHttpServer,
  };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4060);
  const service = createBalasoreMorningCronService();
  service.runMorningDatabaseUpdate({ trigger: 'STARTUP_BOOTSTRAP' }).catch(() => {});
  const cronInfo = service.startSixAmCronJob();
  const server = service.createHttpServer();
  server.listen(port, () => {
    console.log(
      `[Balasore 6AM Cron Backend] listening on http://localhost:${port} | cron=${cronInfo.schedule.cronExpression} (${cronInfo.schedule.timezone})`
    );
  });
}

module.exports = {
  MORNING_CRON_EXPRESSION,
  MORNING_CRON_TIMEZONE,
  BALASORE_RSS_FEEDS,
  computeNextSixAmIst,
  parseBalasoreRssFeed,
  fetchBalasoreLocalNewsRss,
  buildBalasoreWeatherAlerts,
  fetchBalasoreOpenWeatherMap,
  BalasoreMorningDatabase,
  createBalasoreMorningCronService,
};
