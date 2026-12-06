'use strict';

/**
 * Balasore 360 — Node.js + Express Real-Time News, OpenWeatherMap & MongoDB Tourism Service
 *
 * Architecture:
 *  - Fetches & filters regional Balasore news from trusted Odisha sources (Sambad, Dharitri,
 *    Pragativadi, OTV, Kanak News RSS) + optional NewsAPI/GNews aggregator.
 *  - Pulls real-time Balasore weather & severe alerts from OpenWeatherMap API (with automatic
 *    Open-Meteo fallback when OPENWEATHER_API_KEY is unset).
 *  - Serves MongoDB-backed TourismHotspots (Chandipur Beach, Panchalingeswar, Remuna, etc.)
 *    with geospatial distance (`maxDistanceKm`, `lat`, `lon`) and `category` filtering.
 *  - Auto-updates on a configurable cron/interval schedule with zero manual intervention.
 *
 * Uses `express` directly when installed (`npm install express mongoose node-cron`), and
 * cleanly falls back to a native Express-compatible Node `http` router so tests & offline
 * deployments run cleanly without external binary blockers.
 */

const crypto = require('crypto');
const http = require('http');
const { URL } = require('url');
const {
  BALASORE_TOWN_COORDS,
  LOCAL_NEWS_ARTICLES_SCHEMA,
  WEATHER_SNAPSHOTS_SCHEMA,
  TOURISM_HOTSPOTS_SCHEMA,
  BALASORE_TOURISM_SEED_DOCUMENTS,
  buildTourismGeoNearPipeline,
  filterTourismHotspots,
} = require('./schema/mongodb_balasore_schemas');

const REGIONAL_BALASORE_NEWS_SOURCES = Object.freeze([
  {
    id: 'sambad_english',
    name: 'Sambad English (Odisha)',
    url: 'https://sambadenglish.com/feed/',
    language: 'en',
    trustWeight: 95,
  },
  {
    id: 'odisha_tv',
    name: 'OTV News Odisha',
    url: 'https://odishatv.in/feed',
    language: 'en',
    trustWeight: 94,
  },
  {
    id: 'pragativadi',
    name: 'Pragativadi Daily',
    url: 'https://pragativadi.com/feed/',
    language: 'en',
    trustWeight: 90,
  },
  {
    id: 'dharitri_odisha',
    name: 'Dharitri Odisha',
    url: 'https://www.dharitri.com/feed/',
    language: 'or',
    trustWeight: 92,
  },
  {
    id: 'google_news_balasore',
    name: 'Google News • Balasore Regional',
    url: 'https://news.google.com/rss/search?q=Balasore+OR+Baleshwar+OR+Chandipur+Odisha&hl=en-IN&gl=IN&ceid=IN:en',
    language: 'en',
    trustWeight: 88,
  },
]);

const BALASORE_LOCATION_KEYWORDS = Object.freeze([
  'balasore', 'baleshwar', 'baleswar', 'chandipur', 'remuna', 'nilagiri',
  'soro', 'jaleswar', 'bhograi', 'basta', 'simulia', 'bahanaga', 'khaira',
  'panchalingeswar', 'talsari', 'chandaneswar', 'budhabalanga', 'subarnarekha',
  'fakir mohan', 'fm university', 'itr chandipur', 'drdo chandipur',
  'ବାଲେଶ୍ୱର', 'ଚାନ୍ଦିପୁର', 'ରେମୁଣା', 'ନୀଳଗିରି', 'ସୋର', 'ଜଳେଶ୍ୱର',
]);

function getIstDateKey(date = new Date()) {
  const istMs = date.getTime() + 5.5 * 60 * 60 * 1000;
  return new Date(istMs).toISOString().slice(0, 10);
}

function hashUrl(url) {
  return crypto.createHash('sha256').update(String(url || '').trim().toLowerCase()).digest('hex').slice(0, 24);
}

function decodeXmlEntities(str) {
  return String(str || '')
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

/**
 * Lightweight RSS/Atom XML parser for regional Odisha feeds.
 */
function parseRegionalRssXml(xmlText, source) {
  const items = [];
  const itemRegex = /<item\b[\s\S]*?<\/item>/gi;
  let match;
  while ((match = itemRegex.exec(String(xmlText || ''))) !== null) {
    const block = match[0];
    const extract = (tag) => {
      const m = new RegExp(`<${tag}[^>]*>([\\s\\S]*?)<\\/${tag}>`, 'i').exec(block);
      return m ? decodeXmlEntities(m[1]) : '';
    };
    const title = extract('title');
    const link = extract('link');
    const summary = extract('description') || extract('content:encoded');
    const pubRaw = extract('pubDate');
    if (!title || !link) continue;
    const parsedDate = pubRaw ? new Date(pubRaw) : new Date();
    const publishedAt = Number.isNaN(parsedDate.getTime()) ? new Date() : parsedDate;
    items.push({
      title,
      summary: summary.slice(0, 420),
      articleUrl: link,
      sourceId: source.id,
      sourceName: source.name,
      language: source.language || 'en',
      publishedAt: publishedAt.toISOString(),
    });
  }
  return items;
}

/**
 * Scores & filters articles for genuine Balasore / Baleshwar district relevance
 * and assigns a structured mobile news category.
 */
function filterAndNormalizeBalasoreNews(rawArticles = [], { minRelevanceScore = 30 } = {}) {
  const seenHashes = new Set();
  const normalized = [];

  for (const raw of rawArticles) {
    if (!raw || !raw.title || !raw.articleUrl) continue;
    const urlHash = hashUrl(raw.articleUrl);
    if (seenHashes.has(urlHash)) continue;

    const text = `${raw.title} ${raw.summary || ''}`.toLowerCase();
    const matchedLocations = BALASORE_LOCATION_KEYWORDS.filter((kw) => text.includes(kw));
    const isOdishaWide = text.includes('odisha') || text.includes('imd') || text.includes('bay of bengal');

    let score = matchedLocations.length * 35;
    if (matchedLocations.some((k) => ['balasore', 'baleshwar', 'baleswar', 'chandipur', 'remuna'].includes(k))) {
      score += 35;
    } else if (isOdishaWide) {
      score += 20;
    }
    score = Math.min(100, score);

    if (score < minRelevanceScore) continue;
    seenHashes.add(urlHash);

    const category = classifyNewsCategory(text);
    const pubDate = raw.publishedAt ? new Date(raw.publishedAt) : new Date();
    const safePubDate = Number.isNaN(pubDate.getTime()) ? new Date() : pubDate;

    normalized.push({
      urlHash,
      title: String(raw.title).trim(),
      summary: String(raw.summary || '').trim(),
      articleUrl: String(raw.articleUrl).trim(),
      imageUrl: raw.imageUrl || null,
      sourceId: raw.sourceId || 'regional_feed',
      sourceName: raw.sourceName || 'Balasore Regional Desk',
      language: raw.language || 'en',
      category,
      districtLocations: matchedLocations,
      tags: Array.from(new Set(['balasore', category.toLowerCase(), ...matchedLocations])).slice(0, 8),
      relevanceScore: score,
      dateKeyIst: getIstDateKey(safePubDate),
      publishedAt: safePubDate.toISOString(),
      fetchedAt: new Date().toISOString(),
    });
  }

  return normalized.sort((a, b) => new Date(b.publishedAt) - new Date(a.publishedAt) || b.relevanceScore - a.relevanceScore);
}

function classifyNewsCategory(lowerText) {
  if (/cyclone|storm|imd|rain|flood|heatwave|tide|weather|thunderstorm/.test(lowerText)) return 'WEATHER';
  if (/beach|chandipur|panchalingeswar|remuna|talsari|temple|tourist|tourism|kuldiha/.test(lowerText)) return 'TOURISM';
  if (/festival|puja|rath yatra|odia|culture|panjika|mela/.test(lowerText)) return 'CULTURE';
  if (/university|college|school|exam|student|scholarship|fakir mohan/.test(lowerText)) return 'EDUCATION';
  if (/municipal|water|road|hospital|train|railway|police|collector|power|electricity/.test(lowerText)) return 'CIVIC';
  if (/cricket|football|sports|tournament|stadium/.test(lowerText)) return 'SPORTS';
  if (/breaking|alert|urgent|missile|drdo|itr/.test(lowerText)) return 'BREAKING';
  return 'GENERAL';
}

/**
 * Evaluates Balasore coastal/severe weather alerts from normalized weather metrics.
 */
function evaluateBalasoreWeatherAlerts(current) {
  const alerts = [];
  if (!current) return alerts;
  if (current.windSpeedKmh >= 45) {
    alerts.push({
      id: `wind-${getIstDateKey()}`,
      severity: current.windSpeedKmh >= 65 ? 'SEVERE' : 'WARNING',
      headline: 'High Coastal Wind Advisory — Balasore & Chandipur',
      description: `Sustained winds at ${current.windSpeedKmh} km/h along the Bay of Bengal coast. Avoid deep-sea fishing and low-tide beach walks.`,
      source: 'Balasore Weather Engine',
    });
  }
  if (current.temperatureC >= 40) {
    alerts.push({
      id: `heat-${getIstDateKey()}`,
      severity: 'WARNING',
      headline: 'Heatwave Alert — Balasore District',
      description: `Temperature reached ${current.temperatureC}°C. Stay hydrated and avoid outdoor activity between 11:00 AM and 3:30 PM.`,
      source: 'Balasore Weather Engine',
    });
  }
  if ((current.rainMm1h || 0) >= 15) {
    alerts.push({
      id: `rain-${getIstDateKey()}`,
      severity: 'ADVISORY',
      headline: 'Heavy Rainfall & Waterlogging Watch',
      description: `Rainfall rate ${current.rainMm1h} mm/hr detected across Balasore town and Budhabalanga basin.`,
      source: 'Balasore Weather Engine',
    });
  }
  return alerts;
}

/**
 * Fetches real-time Balasore weather from OpenWeatherMap API (when `OPENWEATHER_API_KEY` is provided),
 * seamlessly falling back to Open-Meteo API so the service never breaks without a key.
 */
async function fetchBalasoreRealtimeWeather({
  openWeatherApiKey = process.env.OPENWEATHER_API_KEY || '',
  fetchImpl = global.fetch,
} = {}) {
  const { latitude, longitude } = BALASORE_TOWN_COORDS;

  if (openWeatherApiKey && typeof fetchImpl === 'function') {
    const owmUrl = `https://api.openweathermap.org/data/2.5/weather?lat=${latitude}&lon=${longitude}&units=metric&appid=${encodeURIComponent(openWeatherApiKey)}`;
    const resp = await fetchImpl(owmUrl);
    if (resp.ok) {
      const data = await resp.json();
      const current = {
        temperatureC: Number((data.main?.temp ?? 30).toFixed(1)),
        feelsLikeC: Number((data.main?.feels_like ?? 32).toFixed(1)),
        humidityPct: Number(data.main?.humidity ?? 70),
        windSpeedKmh: Number((((data.wind?.speed ?? 3) * 3.6)).toFixed(1)),
        pressureHpa: Number(data.main?.pressure ?? 1008),
        condition: data.weather?.[0]?.description || 'Clear sky',
        iconCode: data.weather?.[0]?.icon || '01d',
        rainMm1h: Number(data.rain?.['1h'] ?? 0),
      };
      return {
        city: 'Balasore, Odisha',
        provider: 'openweathermap',
        coordinates: { lat: latitude, lon: longitude },
        current,
        alerts: evaluateBalasoreWeatherAlerts(current),
        recordedAt: new Date().toISOString(),
      };
    }
  }

  if (typeof fetchImpl === 'function') {
    const omUrl = `https://api.open-meteo.com/v1/forecast?latitude=${latitude}&longitude=${longitude}&current=temperature_2m,relative_humidity_2m,apparent_temperature,rain,surface_pressure,wind_speed_10m&timezone=Asia%2FKolkata`;
    const resp = await fetchImpl(omUrl);
    if (resp.ok) {
      const data = await resp.json();
      const cur = data.current || {};
      const current = {
        temperatureC: Number((cur.temperature_2m ?? 29.5).toFixed(1)),
        feelsLikeC: Number((cur.apparent_temperature ?? 31.0).toFixed(1)),
        humidityPct: Number(cur.relative_humidity_2m ?? 72),
        windSpeedKmh: Number((cur.wind_speed_10m ?? 12.0).toFixed(1)),
        pressureHpa: Number((cur.surface_pressure ?? 1009).toFixed(1)),
        condition: (cur.rain ?? 0) > 0 ? 'Coastal Showers' : 'Partly Cloudy',
        iconCode: (cur.rain ?? 0) > 0 ? '10d' : '02d',
        rainMm1h: Number(cur.rain ?? 0),
      };
      return {
        city: 'Balasore, Odisha',
        provider: 'open-meteo',
        coordinates: { lat: latitude, lon: longitude },
        current,
        alerts: evaluateBalasoreWeatherAlerts(current),
        recordedAt: new Date().toISOString(),
      };
    }
  }

  throw new Error('Unable to reach OpenWeatherMap or Open-Meteo API');
}

/**
 * Fetches regional Balasore news from RSS feeds and optional NewsAPI / GNews aggregator.
 */
async function fetchAndFilterRegionalBalasoreNews({
  newsApiKey = process.env.NEWS_API_KEY || '',
  fetchImpl = global.fetch,
} = {}) {
  const collected = [];

  if (typeof fetchImpl === 'function') {
    const tasks = REGIONAL_BALASORE_NEWS_SOURCES.map(async (src) => {
      try {
        const resp = await fetchImpl(src.url, { headers: { 'User-Agent': 'Baleshwar360-NewsBot/2.0' } });
        if (!resp.ok) return [];
        const xml = await resp.text();
        return parseRegionalRssXml(xml, src);
      } catch (_) {
        return [];
      }
    });

    if (newsApiKey) {
      tasks.push(
        (async () => {
          try {
            const url = `https://newsapi.org/v2/everything?q=${encodeURIComponent('Balasore OR Baleshwar OR Chandipur')}&language=en&sortBy=publishedAt&pageSize=20&apiKey=${encodeURIComponent(newsApiKey)}`;
            const resp = await fetchImpl(url);
            if (!resp.ok) return [];
            const payload = await resp.json();
            return (payload.articles || []).map((a) => ({
              title: a.title,
              summary: a.description || '',
              articleUrl: a.url,
              imageUrl: a.urlToImage || null,
              sourceId: 'newsapi_aggregator',
              sourceName: a.source?.name || 'NewsAPI Regional',
              language: 'en',
              publishedAt: a.publishedAt || new Date().toISOString(),
            }));
          } catch (_) {
            return [];
          }
        })()
      );
    }

    const batches = await Promise.all(tasks);
    for (const batch of batches) collected.push(...batch);
  }

  return filterAndNormalizeBalasoreNews(collected);
}

/**
 * In-memory / MongoDB-adapter repository for Balasore daily news, real-time weather & tourism hotspots.
 */
class BalasoreMongoServiceStore {
  constructor({ mongoDb = null } = {}) {
    this.mongoDb = mongoDb;
    this.articles = new Map(); // urlHash -> article
    this.latestWeather = null;
    this.tourismHotspots = [...BALASORE_TOURISM_SEED_DOCUMENTS];
    this.lastSyncedAt = null;
  }

  async upsertArticles(articles = []) {
    let inserted = 0;
    for (const doc of articles) {
      if (!doc || !doc.urlHash) continue;
      if (!this.articles.has(doc.urlHash)) inserted += 1;
      this.articles.set(doc.urlHash, doc);
      if (this.mongoDb) {
        await this.mongoDb
          .collection(LOCAL_NEWS_ARTICLES_SCHEMA.collectionName)
          .updateOne({ urlHash: doc.urlHash }, { $set: doc }, { upsert: true });
      }
    }
    this.lastSyncedAt = new Date().toISOString();
    return { inserted, totalStored: this.articles.size };
  }

  async queryDailyNews({ category = null, source = null, q = null, date = null, limit = 25 } = {}) {
    let list = Array.from(this.articles.values());
    if (date) list = list.filter((a) => a.dateKeyIst === date);
    if (category && category.toUpperCase() !== 'ALL') {
      const cat = category.toUpperCase();
      list = list.filter((a) => a.category === cat);
    }
    if (source) {
      const s = source.toLowerCase();
      list = list.filter((a) => a.sourceId.toLowerCase() === s || a.sourceName.toLowerCase().includes(s));
    }
    if (q) {
      const term = q.toLowerCase();
      list = list.filter((a) => `${a.title} ${a.summary} ${a.tags.join(' ')}`.toLowerCase().includes(term));
    }
    return list
      .sort((a, b) => new Date(b.publishedAt) - new Date(a.publishedAt) || b.relevanceScore - a.relevanceScore)
      .slice(0, Math.max(1, Math.min(100, Number(limit) || 25)));
  }

  async saveWeatherSnapshot(snapshot) {
    this.latestWeather = snapshot;
    this.lastSyncedAt = new Date().toISOString();
    if (this.mongoDb) {
      await this.mongoDb.collection(WEATHER_SNAPSHOTS_SCHEMA.collectionName).insertOne(snapshot);
    }
    return snapshot;
  }

  async queryTourismHotspots(filters = {}) {
    const pipeline = buildTourismGeoNearPipeline(filters);
    if (this.mongoDb) {
      const docs = await this.mongoDb
        .collection(TOURISM_HOTSPOTS_SCHEMA.collectionName)
        .aggregate(pipeline)
        .toArray();
      return { hotspots: docs, mongoPipeline: pipeline };
    }
    const hotspots = filterTourismHotspots(this.tourismHotspots, filters);
    return { hotspots, mongoPipeline: pipeline };
  }
}

/**
 * Builds an Express app (when `express` is installed) or a zero-dependency Express-compatible
 * Node HTTP request handler exposing all Balasore real-time API endpoints.
 */
function createBalasoreExpressService({
  store = new BalasoreMongoServiceStore(),
  openWeatherApiKey = process.env.OPENWEATHER_API_KEY || '',
  newsApiKey = process.env.NEWS_API_KEY || '',
  fetchImpl = global.fetch,
} = {}) {
  async function syncAllNow() {
    const [newsResult, weatherResult] = await Promise.allSettled([
      fetchAndFilterRegionalBalasoreNews({ newsApiKey, fetchImpl }),
      fetchBalasoreRealtimeWeather({ openWeatherApiKey, fetchImpl }),
    ]);

    let newsStats = { inserted: 0, totalStored: store.articles.size };
    if (newsResult.status === 'fulfilled' && newsResult.value.length > 0) {
      newsStats = await store.upsertArticles(newsResult.value);
    }
    if (weatherResult.status === 'fulfilled' && weatherResult.value) {
      await store.saveWeatherSnapshot(weatherResult.value);
    }
    return {
      syncedAt: new Date().toISOString(),
      news: newsStats,
      weatherProvider: store.latestWeather?.provider || 'pending',
    };
  }

  async function handleRequest(method, rawUrl) {
    const parsed = new URL(rawUrl, 'http://localhost');
    const path = parsed.pathname.replace(/\/+$/, '') || '/';
    const qp = Object.fromEntries(parsed.searchParams.entries());

    if (method === 'GET' && path === '/api/v1/health') {
      return {
        status: 200,
        body: {
          service: 'balasore-express-mongodb-backend',
          status: 'ok',
          lastSyncedAt: store.lastSyncedAt,
          articlesCached: store.articles.size,
          hotspotsCount: store.tourismHotspots.length,
          schemas: {
            news: LOCAL_NEWS_ARTICLES_SCHEMA.collectionName,
            weather: WEATHER_SNAPSHOTS_SCHEMA.collectionName,
            tourism: TOURISM_HOTSPOTS_SCHEMA.collectionName,
          },
        },
      };
    }

    if (method === 'GET' && path === '/api/v1/news/daily') {
      const articles = await store.queryDailyNews({
        category: qp.category || null,
        source: qp.source || null,
        q: qp.q || null,
        date: qp.date || null,
        limit: qp.limit ? Number(qp.limit) : 25,
      });
      return {
        status: 200,
        body: {
          district: 'Balasore, Odisha',
          dateKeyIst: qp.date || getIstDateKey(),
          count: articles.length,
          sourcesConfigured: REGIONAL_BALASORE_NEWS_SOURCES.map((s) => s.name),
          articles,
        },
      };
    }

    if (method === 'GET' && path === '/api/v1/weather/realtime') {
      if (!store.latestWeather) {
        try {
          const fresh = await fetchBalasoreRealtimeWeather({ openWeatherApiKey, fetchImpl });
          await store.saveWeatherSnapshot(fresh);
        } catch (_) {
          // Return structured empty state if offline without cached snapshot
        }
      }
      return {
        status: 200,
        body: {
          district: 'Balasore, Odisha',
          weather: store.latestWeather,
        },
      };
    }

    if (method === 'GET' && path === '/api/v1/tourism/hotspots') {
      const { hotspots, mongoPipeline } = await store.queryTourismHotspots({
        lat: qp.lat ? Number(qp.lat) : BALASORE_TOWN_COORDS.latitude,
        lon: qp.lon ? Number(qp.lon) : BALASORE_TOWN_COORDS.longitude,
        maxDistanceKm: qp.maxDistanceKm !== undefined ? Number(qp.maxDistanceKm) : null,
        category: qp.category || null,
        queryText: qp.q || null,
        limit: qp.limit ? Number(qp.limit) : 25,
      });
      return {
        status: 200,
        body: {
          district: 'Balasore, Odisha',
          origin: {
            lat: qp.lat ? Number(qp.lat) : BALASORE_TOWN_COORDS.latitude,
            lon: qp.lon ? Number(qp.lon) : BALASORE_TOWN_COORDS.longitude,
          },
          filtersApplied: {
            category: qp.category || 'ALL',
            maxDistanceKm: qp.maxDistanceKm !== undefined ? Number(qp.maxDistanceKm) : null,
            q: qp.q || null,
          },
          count: hotspots.length,
          hotspots,
          mongoGeoNearPipeline: mongoPipeline,
        },
      };
    }

    if (method === 'GET' && path === '/api/v1/dashboard/daily') {
      const [articles, tourism] = await Promise.all([
        store.queryDailyNews({ limit: 15 }),
        store.queryTourismHotspots({ limit: 10 }),
      ]);
      return {
        status: 200,
        body: {
          district: 'Balasore, Odisha',
          generatedAt: new Date().toISOString(),
          weather: store.latestWeather,
          dailyNewsCount: articles.length,
          dailyNews: articles,
          featuredHotspots: tourism.hotspots,
        },
      };
    }

    if (method === 'POST' && path === '/api/v1/sync/trigger') {
      const result = await syncAllNow();
      return { status: 200, body: { triggered: true, ...result } };
    }

    return {
      status: 404,
      body: { error: 'Route not found', path },
    };
  }

  // Prefer Express if available in node_modules; otherwise provide native Node http.Server
  let expressApp = null;
  try {
    // eslint-disable-next-line global-require
    const express = require('express');
    expressApp = express();
    expressApp.use(express.json());
    expressApp.use(async (req, res) => {
      try {
        const result = await handleRequest(req.method, req.originalUrl || req.url);
        res.status(result.status).json(result.body);
      } catch (err) {
        res.status(500).json({ error: err.message || 'Internal Server Error' });
      }
    });
  } catch (_) {
    expressApp = null;
  }

  function createHttpServer() {
    if (expressApp) return http.createServer(expressApp);
    return http.createServer(async (req, res) => {
      try {
        const result = await handleRequest(req.method || 'GET', req.url || '/');
        res.writeHead(result.status, {
          'Content-Type': 'application/json; charset=utf-8',
          'Access-Control-Allow-Origin': '*',
        });
        res.end(JSON.stringify(result.body));
      } catch (err) {
        res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' });
        res.end(JSON.stringify({ error: err.message || 'Internal Server Error' }));
      }
    });
  }

  function startAutoScheduler({ intervalMs = 30 * 60 * 1000 } = {}) {
    const timer = setInterval(() => {
      syncAllNow().catch(() => {});
    }, intervalMs);
    if (typeof timer.unref === 'function') timer.unref();
    return timer;
  }

  return {
    store,
    expressApp,
    handleRequest,
    syncAllNow,
    createHttpServer,
    startAutoScheduler,
  };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4000);
  const service = createBalasoreExpressService();
  service.syncAllNow().catch(() => {});
  service.startAutoScheduler();
  const server = service.createHttpServer();
  server.listen(port, () => {
    console.log(`[Balasore Express+MongoDB Service] listening on http://localhost:${port}`);
  });
}

module.exports = {
  REGIONAL_BALASORE_NEWS_SOURCES,
  BALASORE_LOCATION_KEYWORDS,
  parseRegionalRssXml,
  filterAndNormalizeBalasoreNews,
  evaluateBalasoreWeatherAlerts,
  fetchBalasoreRealtimeWeather,
  fetchAndFilterRegionalBalasoreNews,
  BalasoreMongoServiceStore,
  createBalasoreExpressService,
};
