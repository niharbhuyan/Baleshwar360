'use strict';

const crypto = require('node:crypto');
const { URL } = require('node:url');
const {
  NEWS_SECTIONS,
  decodeEntitiesAndStripHtml,
  classifyBalasoreNewsSection,
  summarizeSectionCounts,
} = require('./news_scraper');
const {
  evaluateBalasoreWeatherWarnings,
  aggregateOwmForecastDays,
} = require('./weather_alerts');

const BALASORE_LAT = 21.4934;
const BALASORE_LON = 86.9135;
const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;
const MAX_XML_LENGTH = 1_500_000;

const COMPASS_16 = ['N', 'NNE', 'NE', 'ENE', 'E', 'ESE', 'SE', 'SSE', 'S', 'SSW', 'SW', 'WSW', 'W', 'WNW', 'NW', 'NNW'];

const BALASORE_DISTRICT_REGEX =
  /\b(balasore|baleshwar|baleswar|chandipur|remuna|nilagiri|nilgiri|soro|jaleswar|bhograi|talasari|kuldiha|panchalingeswar|basta|simulia|bahanaga|khaira|oupada|balaramgadi|fakir\s+mohan|sahadevkhunta)\b/i;

const URGENT_KEYWORDS_REGEX =
  /\b(breaking|red\s+alert|orange\s+alert|cyclone|evacuation|flash\s+flood|severe\s+storm|emergency|landfall|curfew|high\s+alert|heatwave\s+warning|heavy\s+rainfall\s+warning)\b/i;

const REGION_MATCHERS = Object.freeze([
  { code: 'CHANDIPUR', regex: /\b(chandipur|balaramgadi|itr\s+chandipur|vanishing\s+beach)\b/i },
  { code: 'REMUNA', regex: /\b(remuna|khirachora|balgopalpur|emami)\b/i },
  { code: 'NILAGIRI', regex: /\b(nilagiri|nilgiri|panchalingeswar|kuldiha)\b/i },
  { code: 'BHOGRAI', regex: /\b(bhograi|talasari|bhusandeswar|chandaneshwar|subarnarekha)\b/i },
  { code: 'JALESWAR', regex: /\b(jaleswar)\b/i },
  { code: 'SORO', regex: /\b(soro|simulia|khaira|bahanaga)\b/i },
  { code: 'BASTA', regex: /\b(basta|baliapal)\b/i },
  { code: 'BALASORE_SADAR', regex: /\b(balasore|baleshwar|baleswar|sahadevkhunta|fakir\s+mohan|f\.?m\.?\s+golei|station\s+square)\b/i },
]);

function degreesToCardinal(deg) {
  const num = Number(deg);
  if (!Number.isFinite(num)) return 'SE';
  const normalized = ((num % 360) + 360) % 360;
  return COMPASS_16[Math.round(normalized / 22.5) % 16];
}

function isPrivateOrUnsafeHost(hostname) {
  const host = String(hostname || '').trim().toLowerCase().replace(/^\[|\]$/g, '');
  if (!host) return true;
  if (
    host === 'localhost' ||
    host.endsWith('.localhost') ||
    host.endsWith('.local') ||
    host === '::1' ||
    host === '0.0.0.0'
  ) {
    return true;
  }
  if (!host.includes('.') && !host.includes(':')) return true;
  if (/^(0x[0-9a-f]+|\d+)$/i.test(host)) return true;

  const ipv4 = host.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (ipv4) {
    const [a, b] = [Number(ipv4[1]), Number(ipv4[2])];
    if (a === 10 || a === 127 || a === 0) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
  }
  if (/^(fc|fd|fe80|::ffff:127\.|::ffff:10\.|::ffff:192\.168\.|::ffff:169\.254\.)/i.test(host)) {
    return true;
  }
  return false;
}

/**
 * Validates that a URL uses http/https and points to a public non-loopback host.
 */
function sanitizePublicHttpUrl(rawUrl) {
  const trimmed = String(rawUrl || '').trim();
  if (!trimmed || trimmed.length > 1000) return '';
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') return '';
    if (parsed.username || parsed.password) return '';
    if (isPrivateOrUnsafeHost(parsed.hostname)) return '';
    return parsed.href;
  } catch (_) {
    return '';
  }
}

function detectBalasoreRegion(title, summary = '') {
  const combined = `${title || ''} ${summary || ''}`;
  for (const matcher of REGION_MATCHERS) {
    if (matcher.regex.test(combined)) {
      return matcher.code;
    }
  }
  return 'BALASORE_DISTRICT';
}

function computeNewsUrgency(title, summary = '', category = 'Local News') {
  const combined = `${title || ''} ${summary || ''}`;
  const isBreaking = URGENT_KEYWORDS_REGEX.test(combined);
  let priorityScore = 50;
  if (isBreaking) priorityScore += 35;
  if (category === 'Weather') priorityScore += 12;
  if (category === 'Community Updates') priorityScore += 6;
  if (BALASORE_DISTRICT_REGEX.test(combined)) priorityScore += 8;
  return {
    isBreaking,
    priorityScore: Math.min(100, priorityScore),
  };
}

function formatEpochToIstTime(epochSeconds) {
  const secs = Number(epochSeconds);
  if (!Number.isFinite(secs) || secs <= 0) return null;
  const ist = new Date(secs * 1000 + IST_OFFSET_MS);
  const hours24 = ist.getUTCHours();
  const minutes = String(ist.getUTCMinutes()).padStart(2, '0');
  const ampm = hours24 >= 12 ? 'PM' : 'AM';
  const hours12 = String(hours24 % 12 === 0 ? 12 : hours24 % 12).padStart(2, '0');
  return `${hours12}:${minutes} ${ampm} IST`;
}

function mapOwmConditionIdToWmo(owmId) {
  const id = Number(owmId);
  if (!Number.isFinite(id)) return 1;
  if (id >= 200 && id < 300) return 95;
  if (id >= 300 && id < 400) return 53;
  if (id === 502 || id === 503 || id === 504 || id === 522 || id === 531) return 82;
  if (id >= 500 && id < 600) return 61;
  if (id >= 700 && id < 780) return 45;
  if (id === 781) return 99;
  if (id === 800) return 0;
  return 2;
}

function mapWmoToIconKey(wmo) {
  const code = Number(wmo);
  if (code === 0) return 'clear';
  if (code <= 3) return 'partly_cloudy';
  if (code <= 48) return 'fog';
  if (code <= 67) return 'rain';
  if (code <= 82) return 'heavy_rain';
  if (code >= 95) return 'storm';
  return 'partly_cloudy';
}

function extractMediaImageUrl(block) {
  const mediaMatch =
    block.match(/<media:(?:content|thumbnail)\b[^>]*url=["']([^"']+)["'][^>]*\/?>/i) ||
    block.match(/<enclosure\b[^>]*type=["']image\/[^"']+["'][^>]*url=["']([^"']+)["'][^>]*\/?>/i) ||
    block.match(/<enclosure\b[^>]*url=["']([^"']+)["'][^>]*type=["']image\/[^"']+["'][^>]*\/?>/i);
  if (!mediaMatch) return '';
  return sanitizePublicHttpUrl(decodeEntitiesAndStripHtml(mediaMatch[1]));
}

function normalizeTitleFingerprint(title) {
  return String(title || '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ' ')
    .trim()
    .slice(0, 80);
}

/**
 * Security-hardened RSS 2.0 / Atom XML parser for the Balasore data parsing layer.
 * - Rejects XML containing <!DOCTYPE or <!ENTITY (XXE protection)
 * - Strips scripts/styles/HTML tags & decodes entities
 * - Enforces public http(s) URLs only (rejects javascript:, data:, private IPs)
 * - Classifies section, Balasore sub-region, and urgency
 */
function parseRssFeedXmlSafe(xmlText, {
  sourceId = 'balasore_rss',
  defaultSourceName = 'Balasore Local RSS',
  alwaysDistrictRelevant = true,
  limit = 20,
} = {}) {
  const raw = String(xmlText || '');
  if (!raw.trim()) return [];
  if (raw.length > MAX_XML_LENGTH) {
    throw new Error(`RSS XML payload exceeds ${MAX_XML_LENGTH} character safety limit`);
  }
  if (/<!\s*(DOCTYPE|ENTITY)\b/i.test(raw)) {
    throw new Error('Rejected unsafe XML containing DOCTYPE or ENTITY declarations');
  }

  const maxItems = Math.max(1, Math.min(100, Number(limit) || 20));
  const entryRegex = /<(item|entry)\b[^>]*>([\s\S]*?)<\/\1>/gi;
  const seenFingerprints = new Set();
  const parsedItems = [];
  let match;

  while ((match = entryRegex.exec(raw)) !== null && parsedItems.length < maxItems) {
    const block = match[2];
    const titleMatch = block.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
    const linkHrefMatch = block.match(/<link[^>]+href=["']([^"']+)["'][^>]*\/?>/i);
    const linkTagMatch = block.match(/<link[^>]*>([\s\S]*?)<\/link>/i);
    const pubDateMatch = block.match(/<(?:pubDate|published|updated)[^>]*>([\s\S]*?)<\/(?:pubDate|published|updated)>/i);
    const sourceMatch = block.match(/<source[^>]*>([\s\S]*?)<\/source>/i);
    const descMatch = block.match(/<(?:description|summary|content:encoded)[^>]*>([\s\S]*?)<\/(?:description|summary|content:encoded)>/i);

    const title = decodeEntitiesAndStripHtml(titleMatch ? titleMatch[1] : '');
    if (!title || title.length < 8) continue;

    const summaryRaw = decodeEntitiesAndStripHtml(descMatch ? descMatch[1] : title);
    const summary = (summaryRaw || title).slice(0, 260);

    if (!alwaysDistrictRelevant && !BALASORE_DISTRICT_REGEX.test(`${title} ${summary}`)) {
      continue;
    }

    const fingerprint = normalizeTitleFingerprint(title);
    if (!fingerprint || seenFingerprints.has(fingerprint)) continue;
    seenFingerprints.add(fingerprint);

    const rawLink = linkHrefMatch ? linkHrefMatch[1] : (linkTagMatch ? linkTagMatch[1] : '');
    const url = sanitizePublicHttpUrl(decodeEntitiesAndStripHtml(rawLink));
    const imageUrl = extractMediaImageUrl(block);
    const sourceName = decodeEntitiesAndStripHtml(sourceMatch ? sourceMatch[1] : defaultSourceName) || defaultSourceName;

    const publishedRaw = pubDateMatch ? decodeEntitiesAndStripHtml(pubDateMatch[1]) : '';
    const parsedTime = publishedRaw ? Date.parse(publishedRaw) : NaN;
    const publishedAt = Number.isFinite(parsedTime) ? new Date(parsedTime).toISOString() : new Date().toISOString();

    const category = classifyBalasoreNewsSection(title, summary);
    const region = detectBalasoreRegion(title, summary);
    const { isBreaking, priorityScore } = computeNewsUrgency(title, summary, category);
    const id = `rss_${crypto.createHash('sha1').update(`${sourceId}:${fingerprint}`).digest('hex').slice(0, 12)}`;

    parsedItems.push({
      id,
      title,
      summary,
      source: sourceName,
      sourceId,
      url,
      imageUrl: imageUrl || null,
      publishedAt,
      category,
      region,
      isBreaking,
      priorityScore,
      ingestionMethod: 'RSS',
    });
  }

  parsedItems.sort((a, b) => (Date.parse(b.publishedAt) || 0) - (Date.parse(a.publishedAt) || 0));
  return parsedItems;
}

/**
 * Normalizes raw OpenWeatherMap `/data/2.5/weather` + `/data/2.5/forecast` JSON
 * (or an already-normalized fallback weather payload such as Open-Meteo) into a
 * single frontend-ready Balasore daily weather digest.
 */
function parseOpenWeatherMapPayload(currentJson, forecastJson = null) {
  if (!currentJson || typeof currentJson !== 'object') {
    throw new Error('Weather payload must be a valid JSON object');
  }

  // If already normalized (e.g. from fetchLiveBalasoreWeather / Open-Meteo fallback),
  // standardize missing fields cleanly without re-interpreting units.
  if (typeof currentJson.temperatureC === 'number' && !currentJson.main) {
    const alert = currentJson.alert && currentJson.alert.category
      ? currentJson.alert
      : evaluateBalasoreWeatherWarnings({
          temperatureC: currentJson.temperatureC,
          windSpeedKmh: currentJson.windSpeedKmh,
          windGustsKmh: currentJson.windGustsKmh,
          weatherCode: currentJson.weatherCode,
          owmWeatherId: currentJson.owmWeatherId ?? null,
          rainfall1hMm: currentJson.rainfall1hMm,
          rainfall3hMm: currentJson.rainfall3hMm,
          forecastNext6hRainMm: currentJson.forecastNext6hRainMm,
        });

    const dailyForecast = Array.isArray(currentJson.dailyForecast) ? currentJson.dailyForecast : [];
    const todaySlot = dailyForecast[0] || null;

    return {
      location: currentJson.location || 'Balasore, Odisha',
      coordinates: currentJson.coordinates || { lat: BALASORE_LAT, lon: BALASORE_LON },
      provider: currentJson.provider || 'Open-Meteo Public API',
      temperatureC: Number(Number(currentJson.temperatureC).toFixed(1)),
      feelsLikeC: Number(Number(currentJson.feelsLikeC ?? currentJson.temperatureC).toFixed(1)),
      tempMaxC: Number(Number(todaySlot?.tempMaxC ?? currentJson.temperatureC + 2).toFixed(1)),
      tempMinC: Number(Number(todaySlot?.tempMinC ?? currentJson.temperatureC - 4).toFixed(1)),
      humidityPercent: Math.round(Number(currentJson.humidityPercent ?? 74)),
      windSpeedKmh: Number(Number(currentJson.windSpeedKmh ?? 12).toFixed(1)),
      windGustsKmh: Number(Number(currentJson.windGustsKmh ?? (currentJson.windSpeedKmh || 12) * 1.25).toFixed(1)),
      windDirectionDeg: Number(currentJson.windDirectionDeg ?? 135),
      windDirectionCardinal: currentJson.windDirectionCardinal || degreesToCardinal(currentJson.windDirectionDeg ?? 135),
      pressureHpa: Math.round(Number(currentJson.pressureHpa ?? 1012)),
      rainfall1hMm: Number(Number(currentJson.rainfall1hMm ?? 0).toFixed(1)),
      rainfall3hMm: Number(Number(currentJson.rainfall3hMm ?? 0).toFixed(1)),
      forecastNext6hRainMm: Number(Number(currentJson.forecastNext6hRainMm ?? 0).toFixed(1)),
      rainProbabilityPercent: Math.round(Number(todaySlot?.precipProbabilityPercent ?? 15)),
      condition: String(currentJson.condition || 'Coastal Breeze'),
      iconKey: String(currentJson.iconKey || mapWmoToIconKey(currentJson.weatherCode ?? 1)),
      weatherCode: Number(currentJson.weatherCode ?? 1),
      sunriseIst: currentJson.sunriseIst || null,
      sunsetIst: currentJson.sunsetIst || null,
      alert,
      hourlyPreview: Array.isArray(currentJson.hourlyPreview) ? currentJson.hourlyPreview : [],
      dailyForecast,
      fetchedAt: currentJson.fetchedAt || new Date().toISOString(),
    };
  }

  // Raw OpenWeatherMap 2.5/weather + 2.5/forecast parsing
  const tempC = Number(currentJson.main?.temp ?? 30);
  const feelsLikeC = Number(currentJson.main?.feels_like ?? tempC);
  const humidityPercent = Math.round(Number(currentJson.main?.humidity ?? 74));
  const windSpeedKmh = Number(((Number(currentJson.wind?.speed ?? 0)) * 3.6).toFixed(1));
  const windGustsKmh = currentJson.wind?.gust != null
    ? Number((Number(currentJson.wind.gust) * 3.6).toFixed(1))
    : Number((windSpeedKmh * 1.25).toFixed(1));
  const windDirRaw = Number(currentJson.wind?.deg ?? 135);
  const windDirectionDeg = Number.isFinite(windDirRaw) ? ((Math.round(windDirRaw) % 360) + 360) % 360 : 135;
  const owmId = Number(currentJson.weather?.[0]?.id ?? 800);
  const wmoCode = mapOwmConditionIdToWmo(owmId);
  const rainfall1hMm = Number(currentJson.rain?.['1h'] ?? 0);
  const rainfall3hMm = Number(currentJson.rain?.['3h'] ?? 0);
  const rawDesc = currentJson.weather?.[0]?.description || currentJson.weather?.[0]?.main || 'Coastal Breeze';
  const condition = String(rawDesc).replace(/\b\w/g, (c) => c.toUpperCase());

  const { days: dailyForecast, next6hRainMm } = aggregateOwmForecastDays(forecastJson, {
    temperatureC: tempC,
    humidityPercent,
    windDirectionDeg,
  });

  const todaySummary = dailyForecast[0] || null;
  const tempMaxC = Number(
    (todaySummary?.tempMaxC ?? currentJson.main?.temp_max ?? tempC + 2).toFixed(1)
  );
  const tempMinC = Number(
    (todaySummary?.tempMinC ?? currentJson.main?.temp_min ?? tempC - 4).toFixed(1)
  );

  const alert = evaluateBalasoreWeatherWarnings({
    temperatureC: tempC,
    windSpeedKmh,
    windGustsKmh,
    weatherCode: wmoCode,
    owmWeatherId: owmId,
    rainfall1hMm,
    rainfall3hMm,
    forecastNext6hRainMm: next6hRainMm,
  });

  const hourlyPreview = Array.isArray(forecastJson?.list)
    ? forecastJson.list.slice(0, 8).map((slot) => ({
        time: slot.dt_txt || new Date((Number(slot.dt) || 0) * 1000).toISOString(),
        temperatureC: Number((Number(slot.main?.temp ?? tempC)).toFixed(1)),
        windSpeedKmh: Number(((Number(slot.wind?.speed ?? 0)) * 3.6).toFixed(1)),
        rain3hMm: Number(slot.rain?.['3h'] ?? 0),
        popPercent: Math.round((Number(slot.pop) || 0) * 100),
      }))
    : [];

  return {
    location: currentJson.name ? `${currentJson.name}, Odisha` : 'Balasore, Odisha',
    coordinates: {
      lat: Number(currentJson.coord?.lat ?? BALASORE_LAT),
      lon: Number(currentJson.coord?.lon ?? BALASORE_LON),
    },
    provider: 'OpenWeatherMap Live API',
    temperatureC: Number(tempC.toFixed(1)),
    feelsLikeC: Number(feelsLikeC.toFixed(1)),
    tempMaxC,
    tempMinC,
    humidityPercent,
    windSpeedKmh,
    windGustsKmh,
    windDirectionDeg,
    windDirectionCardinal: degreesToCardinal(windDirectionDeg),
    pressureHpa: Math.round(Number(currentJson.main?.pressure ?? 1012)),
    rainfall1hMm: Number(rainfall1hMm.toFixed(1)),
    rainfall3hMm: Number(rainfall3hMm.toFixed(1)),
    forecastNext6hRainMm: next6hRainMm,
    rainProbabilityPercent: todaySummary?.precipProbabilityPercent ?? (hourlyPreview[0]?.popPercent || 0),
    condition,
    iconKey: mapWmoToIconKey(wmoCode),
    weatherCode: wmoCode,
    owmWeatherId: owmId,
    sunriseIst: formatEpochToIstTime(currentJson.sys?.sunrise),
    sunsetIst: formatEpochToIstTime(currentJson.sys?.sunset),
    alert,
    hourlyPreview,
    dailyForecast,
    fetchedAt: new Date().toISOString(),
  };
}

/**
 * Organizes parsed weather and local RSS news articles into a unified,
 * deduplicated, categorized daily brief ready for Android & Web frontends.
 */
function organizeDailyUpdatePayload({
  dateKey,
  weather,
  articles = [],
  sources = [],
  nextScheduledAt = null,
  trigger = 'SCHEDULED_DAILY',
  generatedAt = new Date().toISOString(),
} = {}) {
  const normalizedWeather = weather ? parseOpenWeatherMapPayload(weather) : null;

  const seenFingerprints = new Set();
  const cleanArticles = [];
  for (const item of Array.isArray(articles) ? articles : []) {
    if (!item || !item.title) continue;
    const title = decodeEntitiesAndStripHtml(item.title);
    if (!title) continue;
    const fp = normalizeTitleFingerprint(title);
    if (!fp || seenFingerprints.has(fp)) continue;
    seenFingerprints.add(fp);

    const summary = decodeEntitiesAndStripHtml(item.summary || title).slice(0, 260) || title;
    const category = NEWS_SECTIONS.includes(item.category)
      ? item.category
      : classifyBalasoreNewsSection(title, summary);
    const region = item.region || detectBalasoreRegion(title, summary);
    const urgency = computeNewsUrgency(title, summary, category);
    const url = sanitizePublicHttpUrl(item.url || '');
    const imageUrl = item.imageUrl ? sanitizePublicHttpUrl(item.imageUrl) || null : null;

    const priorityScore = Number.isFinite(Number(item.priorityScore)) ? Number(item.priorityScore) : urgency.priorityScore;
    const curationScore = Number.isFinite(Number(item.curationScore)) ? Number(item.curationScore) : Math.max(60, priorityScore);
    cleanArticles.push({
      id: item.id || `news_${crypto.createHash('sha1').update(fp).digest('hex').slice(0, 12)}`,
      title,
      summary,
      source: String(item.source || 'Balasore Local Feed').trim(),
      url,
      imageUrl,
      publishedAt: item.publishedAt || generatedAt,
      category,
      region,
      isBreaking: Boolean(item.isBreaking || urgency.isBreaking),
      priorityScore,
      curationScore,
      reliabilityTier: item.reliabilityTier || 'TIER_1_REGIONAL_DAILY',
      isCurated: item.isCurated !== false,
      ingestionMethod: item.ingestionMethod || 'RSS',
    });
  }

  cleanArticles.sort((a, b) => {
    if (a.isBreaking !== b.isBreaking) return a.isBreaking ? -1 : 1;
    const timeDiff = (Date.parse(b.publishedAt) || 0) - (Date.parse(a.publishedAt) || 0);
    if (timeDiff !== 0) return timeDiff;
    return b.priorityScore - a.priorityScore;
  });

  const groupedBySection = {};
  for (const section of NEWS_SECTIONS) {
    groupedBySection[section] = [];
  }
  const regionCounts = {};

  for (const article of cleanArticles) {
    const sec = Object.prototype.hasOwnProperty.call(groupedBySection, article.category)
      ? article.category
      : 'Local News';
    groupedBySection[sec].push(article);
    regionCounts[article.region] = (regionCounts[article.region] || 0) + 1;
  }

  const breakingNews = cleanArticles.filter((a) => a.isBreaking).slice(0, 5);
  const topHighlights = cleanArticles.slice(0, 5);
  const sectionCounts = summarizeSectionCounts(cleanArticles);

  const weatherSummaryLine = normalizedWeather
    ? `${normalizedWeather.temperatureC}°C • ${normalizedWeather.condition} • Wind ${normalizedWeather.windSpeedKmh} km/h ${normalizedWeather.windDirectionCardinal}`
    : 'Weather digest unavailable';

  return {
    dateKey: dateKey || new Date(Date.now() + IST_OFFSET_MS).toISOString().slice(0, 10),
    city: 'Balasore, Odisha',
    timezone: 'IST (UTC+05:30)',
    trigger,
    generatedAt,
    nextScheduledAt,
    digestHeadline: `${weatherSummaryLine} | ${cleanArticles.length} Balasore local news updates`,
    weather: normalizedWeather,
    news: {
      totalCount: cleanArticles.length,
      breakingCount: breakingNews.length,
      breakingNews,
      topHighlights,
      sectionCounts,
      regionCounts,
      groupedBySection,
      articles: cleanArticles,
    },
    sources: Array.isArray(sources) ? sources : [],
  };
}

module.exports = {
  BALASORE_LAT,
  BALASORE_LON,
  sanitizePublicHttpUrl,
  detectBalasoreRegion,
  computeNewsUrgency,
  parseRssFeedXmlSafe,
  parseOpenWeatherMapPayload,
  organizeDailyUpdatePayload,
};
