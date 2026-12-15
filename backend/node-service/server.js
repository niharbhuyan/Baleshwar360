'use strict';

const http = require('node:http');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const { URL } = require('node:url');
const {
  VALID_TOURISM_CATEGORIES,
  validateLocationInput,
  haversineDistanceKm,
  createTourismStore,
} = require('./tourism_store');
const {
  VALID_CIVIC_CATEGORIES,
  VALID_CIVIC_STATUSES,
  validateCivicReportInput,
  createCivicStore,
} = require('./civic_store');
const {
  computeChandipurSolarWindows,
  buildSeabedWalkPlanner,
  buildSmartItinerary,
  BALASORE_TRANSIT_DATA,
  BALASORE_BUS_HUBS,
  POPULAR_BUS_CORRIDORS,
  searchBalasoreBusSchedules,
  BALASORE_EMERGENCY_DIRECTORY,
  listBalasoreEvents,
} = require('./district_features');
const {
  VALID_CHANNELS,
  VALID_SEVERITIES,
  validateSafeWebhookUrl,
  validateSubscriptionInput,
  evaluateBalasoreWeatherWarnings,
  normalizeOwmOfficialAlerts,
  fetchOpenWeatherMapOneCallAlerts,
  aggregateOwmForecastDays,
  fetchOpenWeatherMapBalasore,
  createWeatherAlertService,
} = require('./weather_alerts');
const {
  BALASORE_NEWS_SOURCES,
  NEWS_SECTIONS,
  detectBalasoreBlock,
  classifyBalasoreNewsSection,
  computeRegionalCurationMetadata,
  curateRegionalBalasoreNews,
  normalizeNewsSectionKey,
  filterNewsBySection,
  parseRssFeedXml,
  scrapeBalasoreHtmlHeadlines,
  summarizeSectionCounts,
  aggregateBalasoreRealTimeNews,
} = require('./news_scraper');
const {
  VALID_TIDE_TYPES,
  validateTideSubscriptionInput,
  evaluateChandipurTideReminders,
  createTideReminderService,
} = require('./tide_alerts');
const {
  parseRssFeedXmlSafe,
  parseOpenWeatherMapPayload,
  organizeDailyUpdatePayload,
} = require('./data_parser');
const {
  getIstDateKey,
  computeNextDailyRunIso,
  createDailyUpdateService,
} = require('./daily_scheduler');
const {
  DEFAULT_DAILY_CRON_EXPRESSION,
  DEFAULT_HOURLY_CRON_EXPRESSION,
  DEFAULT_HOURLY_INTERVAL_MS,
  TOURISM_CATEGORY_TAXONOMY,
  TOURISM_HOTSPOTS_MONGO_SCHEMA,
  DAILY_NEWS_WEATHER_MONGO_SCHEMA,
  NEWS_ARTICLES_MONGO_SCHEMA,
  WEATHER_ALERTS_MONGO_SCHEMA,
  HOURLY_PIPELINE_LOGS_MONGO_SCHEMA,
  parseCronScheduleExpression,
  formatAsTourismHotspotDocument,
  formatTourismHotspotsListResponse,
  registerMongooseModels,
  getMongoArchitectureSpec,
} = require('./mongodb_architecture');
const { createMongoDataStore } = require('./mongo_store');
const { createHourlyDataPipeline } = require('./hourly_pipeline');
const {
  getSubarnarekhaBudhabalangaEarlyWarningData,
  getBalasoreHaatCraftsCulinaryGuide,
  getCitizenWardScorecardAndResolutionWall,
  getHeritageAudioWalkingPassport,
  buildAiBalasoreConciergeResponse,
  getDecisionRubricTemplates,
  evaluateBalasoreDecisionRubric,
} = require('./nextgen_features');
const {
  BALASORE_DISTRICT_META,
  computeDailyTourismWeatherSuitability,
  normalizeMobileDailyWeather,
  normalizeMobileTourismHotspot,
  buildMobileWeatherAndTourismPayload,
} = require('./mobile_api_integration');
const {
  FOUR_HOURS_MS,
  FOUR_HOUR_CRON_EXPRESSION,
  createNewsAndWeatherDbStore,
  createFourHourTaskRunner,
} = require('./four_hour_task_runner');
const {
  SCRAPED_NEWS_SCHEMA,
  BALASORE_PORTAL_SOURCES,
  scrapePortalHtmlWithCheerio,
  normalizeToScrapedSchema,
  createCheerioBalasoreNewsService,
} = require('./cheerio_news_scraper');
const {
  ALLOWED_RSS_HOSTS,
  BALASORE_RSS_FEEDS,
  VALID_PUSH_PLATFORMS,
  ALLOWED_REGION_BLOCKS,
  validateAllowlistedRssFeedUrl,
  validatePushDeviceRegistration,
  getBackendArchitectureBlueprint,
  createRssWeatherPushService,
} = require('./rss_weather_push_architecture');
const {
  FIREBASE_PROJECT_ID,
  FIREBASE_DATABASE_ID,
  FCM_WEATHER_TOPIC,
  formatNewsForFirestore,
  formatWeatherSnapshotForFirestore,
  formatWeatherAlertsForFirestore,
  createFirebaseNewsWeatherSyncService,
} = require('./firebase_news_weather_sync');
const {
  BALASORE_ANCHOR_ZONES,
  BALASORE_V1_RSS_SOURCES,
  VALID_TOURISM_SPOT_CATEGORIES,
  VALID_TOURISM_SPOT_STATUSES,
  SEED_TOURISM_SPOTS,
  createBalasoreV1AutoPlatform,
} = require('./balasore_v1_auto_platform');

const BALASORE_LAT = 21.4934;
const BALASORE_LON = 86.9135;
const CHANDIPUR_LAT = 21.4442;
const CHANDIPUR_LON = 87.0147;
const CACHE_TTL_MS = 5 * 60 * 1000; // 5-minute TTL cache
const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;
const MAX_JSON_BODY_BYTES = 32 * 1024; // 32 KB default JSON cap
const MAX_CIVIC_BODY_BYTES = 960 * 1024; // 960 KB cap when attaching up to 4 compressed photos

const STATIC_PUBLIC_FILES = Object.freeze({
  '/i18n.js': { file: 'i18n.js', contentType: 'application/javascript; charset=utf-8' },
  '/features.js': { file: 'features.js', contentType: 'application/javascript; charset=utf-8' },
  '/features.css': { file: 'features.css', contentType: 'text/css; charset=utf-8' },
  '/privacy': { file: 'privacy.html', contentType: 'text/html; charset=utf-8' },
  '/privacy-policy': { file: 'privacy.html', contentType: 'text/html; charset=utf-8' },
  '/privacy.html': { file: 'privacy.html', contentType: 'text/html; charset=utf-8' },
  '/data-deletion': { file: 'data-deletion.html', contentType: 'text/html; charset=utf-8' },
  '/data-deletion.html': { file: 'data-deletion.html', contentType: 'text/html; charset=utf-8' },
  '/app-ads.txt': {
    file: 'app-ads.txt',
    contentType: 'text/plain; charset=utf-8',
    cacheControl: 'public, max-age=3600',
    allowOrigin: '*',
  },
});

const TOURISM_LOCATIONS = [
  {
    id: 'chandipur_beach',
    name: 'Chandipur-on-Sea (Vanishing Beach)',
    odiaName: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
    category: 'BEACH',
    subcategory: 'Beach & Coast',
    shortDescription: 'World-famous vanishing sea beach where the Bay of Bengal recedes up to 5 km twice daily.',
    latitude: 21.4442,
    longitude: 87.0147,
    distanceFromTownKm: 16.0,
    timings: '05:30 AM - 08:30 PM',
    rating: 4.9,
  },
  {
    id: 'talasari_beach',
    name: 'Talasari Beach & Subarnarekha Estuary',
    odiaName: 'ତାଳସାରୀ ବେଳାଭୂମି',
    category: 'BEACH',
    subcategory: 'Estuary Beach',
    shortDescription: 'Palm-fringed serene beach at the Subarnarekha river mouth with boat rides across calm tidal creeks.',
    latitude: 21.6085,
    longitude: 87.4659,
    distanceFromTownKm: 88.0,
    timings: '06:00 AM - 07:00 PM',
    rating: 4.8,
  },
  {
    id: 'khirachora_gopinath',
    name: 'Khirachora Gopinatha Temple, Remuna',
    odiaName: 'କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର, ରେମୁଣା',
    category: 'TEMPLE',
    subcategory: 'Heritage Temple',
    shortDescription: '13th-century Vaishnavite shrine renowned for sacred Amruta Keli condensed milk bhog.',
    latitude: 21.5292,
    longitude: 86.8711,
    distanceFromTownKm: 9.0,
    timings: '05:30 AM - 09:00 PM',
    rating: 4.9,
  },
  {
    id: 'emami_jagannath',
    name: 'Emami Jagannath Temple, Balgopalpur',
    odiaName: 'ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର',
    category: 'TEMPLE',
    subcategory: 'Architecture & Temple',
    shortDescription: 'Grand Konark Sun-Chariot style Jagannath temple featuring 16 carved stone wheels.',
    latitude: 21.4981,
    longitude: 86.8624,
    distanceFromTownKm: 11.0,
    timings: '06:00 AM - 08:30 PM',
    rating: 4.8,
  },
  {
    id: 'panchalingeswar_temple',
    name: 'Panchalingeswar Hill Shrine',
    odiaName: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଶୈବ ପୀଠ',
    category: 'TEMPLE',
    subcategory: 'Hill Shrine & Stream',
    shortDescription: 'Five natural Shiva Lingams bathed continuously by a cool mountain stream in the Nilagiri hills.',
    latitude: 21.4253,
    longitude: 86.7441,
    distanceFromTownKm: 30.0,
    timings: '06:00 AM - 06:30 PM',
    rating: 4.9,
  },
  {
    id: 'kuldiha_wildlife_sanctuary',
    name: 'Kuldiha Wildlife Sanctuary',
    odiaName: 'କୁଳଡ଼ିହା ଅଭୟାରଣ୍ୟ',
    category: 'NATURE',
    subcategory: 'Wildlife Sanctuary & Forest',
    shortDescription: '272 sq km dense Sal forest sanctuary home to Asian elephants, gaur, and hornbills.',
    latitude: 21.4196,
    longitude: 86.6203,
    distanceFromTownKm: 40.0,
    timings: '06:30 AM - 04:30 PM',
    rating: 4.8,
  },
  {
    id: 'nilagiri_jagannath_palace',
    name: 'Nilagiri Palace & Heritage Fort Precinct',
    odiaName: 'ନୀଳଗିରି ରାଜବାଟୀ ଓ ଐତିହ୍ୟ',
    category: 'HERITAGE',
    subcategory: 'Royal Heritage & Fort',
    shortDescription: 'Historic princely estate architecture and century-old Jagannath temple precinct at Nilagiri.',
    latitude: 21.4622,
    longitude: 86.7715,
    distanceFromTownKm: 22.0,
    timings: '07:00 AM - 06:30 PM',
    rating: 4.6,
  },
  {
    id: 'bhusandeswar_temple',
    name: 'Bhusandeswar Shiva Temple',
    odiaName: 'ଭୂଷଣ୍ଡେଶ୍ୱର ଶିବ ମନ୍ଦିର',
    category: 'HERITAGE',
    subcategory: 'Ancient Megalithic Shrine',
    shortDescription: 'Home to one of Asia\'s largest monolithic black-granite Shiva Lingams on the Subarnarekha coast.',
    latitude: 21.6625,
    longitude: 87.3812,
    distanceFromTownKm: 92.0,
    timings: '05:30 AM - 08:30 PM',
    rating: 4.7,
  },
];

const memoryCache = {
  weather: { data: null, expiresAt: 0 },
  news: { data: null, expiresAt: 0 },
};

function decodeXmlEntities(text) {
  return String(text || '')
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

function classifyNewsCategory(title, summary = '') {
  return classifyBalasoreNewsSection(title, summary);
}

function normalizeNewsCategoryKey(categoryParam) {
  return normalizeNewsSectionKey(categoryParam);
}

function filterNewsByCategory(articles, categoryParam, queryParam = '') {
  return filterNewsBySection(articles, categoryParam, queryParam);
}

function parseGoogleNewsRss(xmlText, limit = 12) {
  return parseRssFeedXml(xmlText, {
    sourceId: 'google_news_balasore',
    defaultSourceName: 'Google News Balasore',
    alwaysDistrictRelevant: true,
    limit,
  });
}

function evaluateSevereWeatherAlert(metrics) {
  return evaluateBalasoreWeatherWarnings(metrics);
}

function describeWmoCode(code) {
  if (code === 0) return 'Clear Sky';
  if (code <= 3) return 'Partly Cloudy';
  if (code <= 48) return 'Coastal Fog / Mist';
  if (code <= 67) return 'Rain Showers';
  if (code <= 82) return 'Heavy Coastal Rain';
  if (code >= 95) return 'Thunderstorm';
  return 'Coastal Breeze';
}

function describeWmoIconKey(code) {
  if (code === 0) return 'clear';
  if (code <= 3) return 'partly_cloudy';
  if (code <= 48) return 'fog';
  if (code <= 67) return 'rain';
  if (code <= 82) return 'heavy_rain';
  if (code >= 95) return 'storm';
  return 'partly_cloudy';
}

const COMPASS_16 = ['N', 'NNE', 'NE', 'ENE', 'E', 'ESE', 'SE', 'SSE', 'S', 'SSW', 'SW', 'WSW', 'W', 'WNW', 'NW', 'NNW'];

function degreesToCardinal(deg) {
  const num = Number(deg);
  if (!Number.isFinite(num)) return 'SE';
  const normalized = ((num % 360) + 360) % 360;
  return COMPASS_16[Math.round(normalized / 22.5) % 16];
}

function buildSevenDayForecastFromDaily(dailyJson, fallback = {}) {
  const times = Array.isArray(dailyJson?.time) ? dailyJson.time : [];
  if (!times.length) return [];
  const weekdays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const baseTemp = Number.isFinite(Number(fallback.temperatureC)) ? Number(fallback.temperatureC) : 30;
  const baseHumidity = Number.isFinite(Number(fallback.humidityPercent)) ? Number(fallback.humidityPercent) : 74;
  const baseWind = Number.isFinite(Number(fallback.windSpeedKmh)) ? Number(fallback.windSpeedKmh) : 14;
  const baseDir = Number.isFinite(Number(fallback.windDirectionDeg)) ? Number(fallback.windDirectionDeg) : 135;

  return times.slice(0, 7).map((isoDate, idx) => {
    const parsed = new Date(`${String(isoDate).slice(0, 10)}T00:00:00Z`);
    const validDate = !Number.isNaN(parsed.getTime());
    const dayName = idx === 0 ? 'Today' : (validDate ? weekdays[parsed.getUTCDay()] : `Day ${idx + 1}`);
    const shortDate = validDate ? `${months[parsed.getUTCMonth()]} ${parsed.getUTCDate()}` : String(isoDate);
    const wmo = Number(dailyJson.weather_code?.[idx] ?? 1);
    const maxC = Number(dailyJson.temperature_2m_max?.[idx] ?? (baseTemp + 2));
    const minC = Number(dailyJson.temperature_2m_min?.[idx] ?? (baseTemp - 5));
    const precipProb = Math.max(0, Math.min(100, Math.round(Number(dailyJson.precipitation_probability_max?.[idx] ?? 15))));
    const windMax = Number(dailyJson.wind_speed_10m_max?.[idx] ?? baseWind);
    const windDirRaw = Number(dailyJson.wind_direction_10m_dominant?.[idx] ?? baseDir);
    const windDirDeg = Number.isFinite(windDirRaw) ? ((Math.round(windDirRaw) % 360) + 360) % 360 : 135;
    const humMean = Math.max(10, Math.min(100, Math.round(Number(dailyJson.relative_humidity_2m_mean?.[idx] ?? baseHumidity))));
    const uvMax = Number(dailyJson.uv_index_max?.[idx] ?? 6.5);

    return {
      date: String(isoDate).slice(0, 10),
      dayName,
      shortDate,
      isToday: idx === 0,
      weatherCode: wmo,
      condition: describeWmoCode(wmo),
      iconKey: describeWmoIconKey(wmo),
      tempMaxC: Number(maxC.toFixed(1)),
      tempMinC: Number(minC.toFixed(1)),
      precipProbabilityPercent: precipProb,
      humidityPercent: humMean,
      windSpeedMaxKmh: Number(windMax.toFixed(1)),
      windDirectionDeg: windDirDeg,
      windDirectionCardinal: degreesToCardinal(windDirDeg),
      uvIndexMax: Number(uvMax.toFixed(1)),
    };
  });
}

function getIstComponents(date) {
  const ist = new Date(date.getTime() + IST_OFFSET_MS);
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const hours24 = ist.getUTCHours();
  const minutes = ist.getUTCMinutes();
  const ampm = hours24 >= 12 ? 'PM' : 'AM';
  const hours12 = hours24 % 12 === 0 ? 12 : hours24 % 12;
  const hh12 = String(hours12).padStart(2, '0');
  const hh24 = String(hours24).padStart(2, '0');
  const mm = String(minutes).padStart(2, '0');
  const day = ist.getUTCDate();
  const monthName = months[ist.getUTCMonth()];
  const dayKey = `${ist.getUTCFullYear()}-${ist.getUTCMonth() + 1}-${day}`;
  return {
    dayKey,
    dateShort: `${monthName} ${day}`,
    time12: `${hh12}:${mm} ${ampm}`,
    time24: `${hh24}:${mm}`,
  };
}

function evaluateChandipurHeightMeters(epochMs) {
  // Semi-diurnal Bay of Bengal (Chandipur) astronomical harmonic approximation:
  // M2 principal lunar (12.4206h), S2 principal solar (12.0000h), K1 diurnal (23.9345h)
  const refEpochMs = Date.UTC(2026, 0, 1, 0, 0, 0);
  const hoursSinceRef = (epochMs - refEpochMs) / 3600000;
  const twoPi = 2 * Math.PI;
  const m2 = 1.45 * Math.cos((twoPi * hoursSinceRef) / 12.4206 - 0.65);
  const s2 = 0.48 * Math.cos((twoPi * hoursSinceRef) / 12.0 + 0.35);
  const k1 = 0.24 * Math.cos((twoPi * hoursSinceRef) / 23.9345 - 1.1);
  const raw = 2.65 + m2 + s2 + k1;
  return Number(Math.max(0.35, Math.min(5.1, raw)).toFixed(2));
}

function heightToRecessionKm(heightMeters) {
  // Chandipur sea recedes up to ~4.8 km during peak low tide (~0.45m) and meets shore (~0.1 km) at high tide (~4.8m)
  const normalized = Math.max(0, Math.min(1, (4.85 - heightMeters) / 4.4));
  return Number((0.1 + normalized * 4.7).toFixed(2));
}

function computeChandipur48hTides(startDate = new Date(), hoursInput = 48) {
  const start = startDate instanceof Date && !Number.isNaN(startDate.getTime()) ? startDate : new Date();
  const horizonHours = Math.max(12, Math.min(72, Math.round(Number(hoursInput) || 48)));
  const startMs = start.getTime();
  const baseIst = getIstComponents(start);
  const tomorrowIst = getIstComponents(new Date(startMs + 24 * 3600000));

  const formatDayRelative = (ist) => {
    if (ist.dayKey === baseIst.dayKey) return 'Today';
    if (ist.dayKey === tomorrowIst.dayKey) return 'Tomorrow';
    return ist.dateShort;
  };

  // Sample at 15-minute intervals to pinpoint High & Low tide extrema accurately
  const stepMs = 15 * 60 * 1000;
  const totalSteps = horizonHours * 4;
  const dense = [];
  for (let i = 0; i <= totalSteps; i += 1) {
    const ms = startMs + i * stepMs;
    dense.push({
      ms,
      hourOffset: Number((i / 4).toFixed(2)),
      heightMeters: evaluateChandipurHeightMeters(ms),
    });
  }

  const extrema = [];
  for (let i = 1; i < dense.length - 1; i += 1) {
    const prev = dense[i - 1].heightMeters;
    const curr = dense[i].heightMeters;
    const next = dense[i + 1].heightMeters;
    const isHigh = curr >= prev && curr > next;
    const isLow = curr <= prev && curr < next;
    if (!isHigh && !isLow) continue;

    // Avoid duplicate extrema within 3 hours
    const last = extrema[extrema.length - 1];
    if (last && dense[i].ms - last.timestampMs < 3 * 3600000) continue;

    const dt = new Date(dense[i].ms);
    const ist = getIstComponents(dt);
    const relDay = formatDayRelative(ist);
    const type = isHigh ? 'HIGH' : 'LOW';
    const recessionKm = heightToRecessionKm(curr);

    extrema.push({
      id: `tide_${type.toLowerCase()}_${i}`,
      type,
      label: type === 'HIGH' ? 'High Tide' : 'Low Tide',
      timestampMs: dense[i].ms,
      timestampIso: dt.toISOString(),
      hourOffset: dense[i].hourOffset,
      dayBucket: dense[i].hourOffset <= 24 ? 'DAY_1' : 'DAY_2',
      dayLabel: relDay,
      dateShort: ist.dateShort,
      time12: ist.time12,
      time24: ist.time24,
      timeLabel: `${relDay === 'Today' ? 'Today' : ist.dateShort} ${ist.time24}`,
      timeDisplay: `${relDay}, ${ist.time12}`,
      heightMeters: curr,
      recessionKm,
      safeWalkNote:
        type === 'LOW'
          ? `Prime seabed walk (~${recessionKm.toFixed(1)} km exposed)`
          : 'High water at promenade — stay onshore',
    });
  }

  // Build graphical timeline (hourly samples merged with exact High/Low extrema points)
  const timelineMap = new Map();
  const buildPoint = (ms, hourOffset, extremaEvent = null) => {
    const dt = new Date(ms);
    const ist = getIstComponents(dt);
    const relDay = formatDayRelative(ist);
    const heightMeters = evaluateChandipurHeightMeters(ms);
    const nextHeight = evaluateChandipurHeightMeters(ms + 15 * 60 * 1000);
    const recessionKm = heightToRecessionKm(heightMeters);
    let phase = nextHeight >= heightMeters ? 'RISING' : 'RECEDING';
    if (extremaEvent) {
      phase = extremaEvent.type === 'HIGH' ? 'HIGH_TIDE' : 'LOW_TIDE';
    } else if (heightMeters >= 4.0) {
      phase = 'HIGH_TIDE';
    } else if (heightMeters <= 1.2) {
      phase = 'LOW_TIDE';
    }

    const isSafeWalk = heightMeters <= 2.35 && phase !== 'HIGH_TIDE';
    return {
      timestampMs: ms,
      timestampIso: dt.toISOString(),
      hourOffset: Number(hourOffset.toFixed(2)),
      dayBucket: hourOffset <= 24 ? 'DAY_1' : 'DAY_2',
      dayLabel: relDay,
      dateShort: ist.dateShort,
      time12: ist.time12,
      time24: ist.time24,
      axisLabel: hourOffset === 0 ? 'Now' : `${relDay === 'Today' ? 'Today' : ist.dateShort} ${ist.time24}`,
      shortLabel: hourOffset === 0 ? 'Now' : ist.time24,
      heightMeters,
      recessionKm,
      phase,
      isSafeWalk,
      safeWalkStatus: isSafeWalk
        ? 'Safe for Seabed Walk'
        : phase === 'HIGH_TIDE'
        ? 'Stay on Promenade'
        : 'Caution: Tide Returning',
      extremaType: extremaEvent ? extremaEvent.type : null,
      extremaLabel: extremaEvent ? `${extremaEvent.type === 'HIGH' ? 'High' : 'Low'} ${extremaEvent.time12}` : null,
    };
  };

  for (let h = 0; h <= horizonHours; h += 1) {
    const ms = startMs + h * 3600000;
    timelineMap.set(ms, buildPoint(ms, h, null));
  }
  extrema.forEach((ev) => {
    timelineMap.set(ev.timestampMs, buildPoint(ev.timestampMs, ev.hourOffset, ev));
  });

  const timeline = Array.from(timelineMap.values()).sort((a, b) => a.timestampMs - b.timestampMs);
  const currentPoint = timeline[0];
  const nextHighTide = extrema.find((ev) => ev.type === 'HIGH') || null;
  const nextLowTide = extrema.find((ev) => ev.type === 'LOW') || null;

  const baseTides = {
    location: 'Chandipur-on-Sea, Balasore',
    coordinates: { lat: CHANDIPUR_LAT, lon: CHANDIPUR_LON },
    model: 'Bay of Bengal Semi-Diurnal Harmonic (M2/S2/K1)',
    timezone: 'IST (UTC+05:30)',
    horizonHours,
    generatedAt: start.toISOString(),
    current: {
      heightMeters: currentPoint.heightMeters,
      recessionKm: currentPoint.recessionKm,
      phase: currentPoint.phase,
      isSafeWalk: currentPoint.isSafeWalk,
      safeWalkStatus: currentPoint.safeWalkStatus,
      time12: currentPoint.time12,
    },
    nextHighTide,
    nextLowTide,
    solarEvents: computeChandipurSolarWindows(start),
    extremaCount: extrema.length,
    extrema,
    timeline,
  };
  baseTides.walkPlanner = buildSeabedWalkPlanner(baseTides, start);
  return baseTides;
}

async function fetchLiveBalasoreWeather(fetchImpl = fetch, options = {}) {
  const now = Date.now();
  const bypassCache = Boolean(options && options.bypassCache);
  if (!bypassCache && memoryCache.weather.data && memoryCache.weather.expiresAt > now) {
    return { ...memoryCache.weather.data, cached: true };
  }

  const owmKey = (process.env.OPENWEATHERMAP_API_KEY || '').trim();
  const hasRealOwmKey = Boolean(owmKey && owmKey !== 'YOUR_OPENWEATHERMAP_API_KEY');
  const openMeteoDailyUrl =
    `https://api.open-meteo.com/v1/forecast?latitude=${BALASORE_LAT}&longitude=${BALASORE_LON}` +
    '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max,wind_direction_10m_dominant,relative_humidity_2m_mean,uv_index_max' +
    '&forecast_days=7&timezone=Asia%2FKolkata';
  let payload = null;
  let owmFallbackReason = null;

  if (hasRealOwmKey) {
    try {
      payload = await fetchOpenWeatherMapBalasore({
        apiKey: owmKey,
        fetchImpl,
        supplementalDailyBuilder: async (fallback) => {
          const dailyRes = await fetchImpl(openMeteoDailyUrl);
          if (!dailyRes || !dailyRes.ok) return [];
          const dailyJson = await dailyRes.json();
          return buildSevenDayForecastFromDaily(dailyJson?.daily, fallback);
        },
      });
    } catch (err) {
      owmFallbackReason = err && err.message ? err.message : 'OpenWeatherMap temporarily unavailable';
      payload = null;
    }
  }

  if (!payload) {
    const meteoUrl =
      `https://api.open-meteo.com/v1/forecast?latitude=${BALASORE_LAT}&longitude=${BALASORE_LON}` +
      '&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,rain,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,surface_pressure' +
      '&hourly=temperature_2m,wind_speed_10m,precipitation' +
      '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max,wind_direction_10m_dominant,relative_humidity_2m_mean,uv_index_max' +
      '&forecast_days=7&timezone=Asia%2FKolkata';
    const res = await fetchImpl(meteoUrl);
    if (!res.ok) throw new Error(`Open-Meteo HTTP ${res.status}`);
    const json = await res.json();
    const cur = json.current || {};
    const tempC = Number(cur.temperature_2m ?? 30);
    const humidityPercent = Number(cur.relative_humidity_2m ?? 74);
    const windKmh = Number(cur.wind_speed_10m ?? 12);
    const windGustsKmh = Number(cur.wind_gusts_10m ?? Number((windKmh * 1.25).toFixed(1)));
    const windDirRaw = Number(cur.wind_direction_10m ?? 135);
    const windDirectionDeg = Number.isFinite(windDirRaw) ? ((Math.round(windDirRaw) % 360) + 360) % 360 : 135;
    const rainfall1hMm = Number(cur.rain ?? cur.precipitation ?? 0);
    const next6hRainMm = (json.hourly?.precipitation || []).slice(0, 6).reduce((s, v) => s + (Number(v) || 0), 0);
    const wmo = Number(cur.weather_code ?? 1);
    const dailyForecast = buildSevenDayForecastFromDaily(json.daily, {
      temperatureC: tempC,
      humidityPercent,
      windSpeedKmh: windKmh,
      windDirectionDeg,
    });

    payload = {
      location: 'Balasore, Odisha',
      coordinates: { lat: BALASORE_LAT, lon: BALASORE_LON },
      provider: 'Open-Meteo Public API',
      temperatureC: tempC,
      feelsLikeC: Number(cur.apparent_temperature ?? tempC),
      humidityPercent,
      windSpeedKmh: Number(windKmh.toFixed(1)),
      windGustsKmh: Number(windGustsKmh.toFixed(1)),
      windDirectionDeg,
      windDirectionCardinal: degreesToCardinal(windDirectionDeg),
      pressureHpa: Number(Math.round(Number(cur.surface_pressure ?? 1012))),
      rainfall1hMm: Number(rainfall1hMm.toFixed(1)),
      rainfall3hMm: Number((rainfall1hMm * 2.5).toFixed(1)),
      forecastNext6hRainMm: Number(next6hRainMm.toFixed(1)),
      uvIndexMax: dailyForecast[0]?.uvIndexMax ?? 6.5,
      weatherCode: wmo,
      iconKey: describeWmoIconKey(wmo),
      condition: describeWmoCode(wmo),
      alert: evaluateBalasoreWeatherWarnings({
        temperatureC: tempC,
        windSpeedKmh: windKmh,
        windGustsKmh,
        weatherCode: wmo,
        rainfall1hMm,
        forecastNext6hRainMm: next6hRainMm,
      }),
      hourlyPreview: (json.hourly?.time || []).slice(0, 8).map((time, idx) => ({
        time,
        temperatureC: json.hourly?.temperature_2m?.[idx] ?? tempC,
        windSpeedKmh: json.hourly?.wind_speed_10m?.[idx] ?? windKmh,
      })),
      dailyForecast,
      ...(owmFallbackReason ? { fallbackFrom: 'OpenWeatherMap' } : {}),
      fetchedAt: new Date().toISOString(),
    };
  }

  memoryCache.weather = { data: payload, expiresAt: now + CACHE_TTL_MS };
  return { ...payload, cached: false };
}

async function fetchLiveBalasoreNews(fetchImpl = fetch, options = {}) {
  const now = Date.now();
  const bypassCache = Boolean(options && options.bypassCache);
  if (!bypassCache && memoryCache.news.data && memoryCache.news.expiresAt > now) {
    return { ...memoryCache.news.data, cached: true };
  }

  const payload = await aggregateBalasoreRealTimeNews({
    fetchImpl,
    newsApiKey: (process.env.NEWS_API_KEY || '').trim(),
  });

  memoryCache.news = { data: payload, expiresAt: now + CACHE_TTL_MS };
  return { ...payload, cached: false };
}

function filterTourismLocations(categoryParam, queryParam = '') {
  const normalized = String(categoryParam || 'ALL').trim().toUpperCase();
  const q = String(queryParam || '').trim().toLowerCase();
  return TOURISM_LOCATIONS.filter((spot) => {
    const catOk = !normalized || normalized === 'ALL' || spot.category === normalized;
    if (!catOk) return false;
    if (!q) return true;
    const haystack = `${spot.name} ${spot.odiaName || ''} ${spot.subcategory || ''} ${spot.shortDescription || ''}`.toLowerCase();
    return haystack.includes(q);
  });
}

function sendJson(res, statusCode, body, { allowWildcardCors = true } = {}) {
  const json = JSON.stringify(body);
  const headers = {
    'Content-Type': 'application/json; charset=utf-8',
    'X-Content-Type-Options': 'nosniff',
  };
  if (allowWildcardCors) {
    headers['Access-Control-Allow-Origin'] = '*';
    headers['Access-Control-Allow-Methods'] = 'GET, POST, PUT, PATCH, DELETE, OPTIONS';
    headers['Access-Control-Allow-Headers'] = 'Content-Type, Authorization';
  }
  res.writeHead(statusCode, headers);
  res.end(json);
}

function verifyCronAdminAuthorization(req) {
  const expectedToken = String(process.env.CRON_ADMIN_TOKEN || '').trim();
  if (!expectedToken || expectedToken.startsWith('YOUR_')) {
    return { authorized: true, authProtected: false };
  }
  const authHeader = String(req.headers?.authorization || '').trim();
  if (!authHeader.startsWith('Bearer ')) {
    return { authorized: false, authProtected: true };
  }
  const provided = authHeader.slice('Bearer '.length).trim();
  const expectedBuf = Buffer.from(expectedToken, 'utf8');
  const providedBuf = Buffer.from(provided, 'utf8');
  if (expectedBuf.length !== providedBuf.length) {
    return { authorized: false, authProtected: true };
  }
  return {
    authorized: crypto.timingSafeEqual(expectedBuf, providedBuf),
    authProtected: true,
  };
}

function readJsonBody(req, maxBytes = MAX_JSON_BODY_BYTES) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let totalBytes = 0;
    let settled = false;

    req.on('data', (chunk) => {
      if (settled) return;
      totalBytes += chunk.length;
      if (totalBytes > maxBytes) {
        settled = true;
        const err = new Error(`Request body exceeds ${maxBytes} bytes limit`);
        err.statusCode = 413;
        reject(err);
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });

    req.on('end', () => {
      if (settled) return;
      settled = true;
      const raw = Buffer.concat(chunks).toString('utf8').trim();
      if (!raw) {
        resolve({});
        return;
      }
      try {
        resolve(JSON.parse(raw));
      } catch (_) {
        const err = new Error('Request body must be valid JSON');
        err.statusCode = 400;
        reject(err);
      }
    });

    req.on('error', (err) => {
      if (settled) return;
      settled = true;
      reject(err);
    });
  });
}

function extractLocationIdFromPath(pathname) {
  const match = pathname.match(/^\/api\/tourism\/locations\/([^/]+)$/);
  if (!match) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch (_) {
    return null;
  }
}

function extractHotspotIdFromPath(pathname) {
  const match = pathname.match(/^\/api\/tourism\/hotspots\/([^/]+)$/);
  if (!match) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch (_) {
    return null;
  }
}

function normalizeIncomingHotspotPayload(payload) {
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) return payload;
  const clone = { ...payload };
  if (
    clone.latitude === undefined &&
    clone.lat === undefined &&
    clone.location &&
    Array.isArray(clone.location.coordinates) &&
    clone.location.coordinates.length >= 2
  ) {
    clone.longitude = Number(clone.location.coordinates[0]);
    clone.latitude = Number(clone.location.coordinates[1]);
  }
  if (!clone.imageUrl && Array.isArray(clone.images) && clone.images.length > 0) {
    const firstImg = clone.images[0];
    if (typeof firstImg === 'string') {
      clone.imageUrl = firstImg;
    } else if (firstImg && typeof firstImg.imageUrl === 'string') {
      clone.imageUrl = firstImg.imageUrl;
    }
  }
  return clone;
}

const HERITAGE_GEOFENCE_RADIUS_METERS = 500;

function haversineDistanceMeters(lat1, lon1, lat2, lon2) {
  const toRad = (deg) => (deg * Math.PI) / 180;
  const earthRadiusMeters = 6371000.0;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0, 1 - a)));
  return Math.round(earthRadiusMeters * c);
}

function isHeritageTourismLocation(loc) {
  const cat = String(loc && loc.category ? loc.category : '').trim().toUpperCase();
  return cat === 'HERITAGE' || cat.includes('HERITAGE');
}

function evaluateHeritageGeofences(locations, userLat, userLon, radiusMeters = HERITAGE_GEOFENCE_RADIUS_METERS) {
  const safeRadius = Number.isFinite(Number(radiusMeters))
    ? Math.max(50, Math.min(5000, Number(radiusMeters)))
    : HERITAGE_GEOFENCE_RADIUS_METERS;
  const heritageLocations = (Array.isArray(locations) ? locations : []).filter(isHeritageTourismLocation);

  const evaluated = heritageLocations
    .map((loc) => {
      const distMeters = haversineDistanceMeters(userLat, userLon, Number(loc.latitude), Number(loc.longitude));
      const entryFee = loc.entryFee || 'Free Entry';
      const timings = loc.timings || 'Open Daily';
      return {
        id: loc.id,
        name: loc.name,
        odiaName: loc.odiaName || '',
        category: loc.category,
        latitude: Number(loc.latitude),
        longitude: Number(loc.longitude),
        shortDescription: loc.shortDescription || '',
        entryFee,
        timings,
        distanceMeters: distMeters,
        insideGeofence: distMeters <= safeRadius,
        notificationTitle: `Approaching Heritage Site: ${loc.name}`,
        notificationBody: `${distMeters}m away • ${loc.shortDescription || 'Historic Balasore heritage site'} • Entry: ${entryFee} • Timings: ${timings}`,
      };
    })
    .sort((a, b) => a.distanceMeters - b.distanceMeters);

  const triggeredLocations = evaluated.filter((item) => item.insideGeofence);
  return {
    radiusMeters: safeRadius,
    userCoordinates: { lat: Number(userLat), lon: Number(userLon) },
    heritageLocationsCount: heritageLocations.length,
    triggeredCount: triggeredLocations.length,
    triggeredLocations,
    nearestHeritage: evaluated[0] || null,
  };
}

function resolveConfiguredMapsApiKey(explicitKey) {
  const candidate = String(
    explicitKey !== undefined && explicitKey !== null
      ? explicitKey
      : process.env.MAPS_API_KEY || process.env.GOOGLE_MAPS_API_KEY || ''
  ).trim();
  if (!candidate || candidate.length < 16) return null;
  const upper = candidate.toUpperCase();
  if (upper.startsWith('YOUR_') || upper.includes('PLACEHOLDER') || upper.includes('DEFAULT_VALUE')) {
    return null;
  }
  return candidate;
}

function createServer({
  weatherFetcher = fetchLiveBalasoreWeather,
  newsFetcher = fetchLiveBalasoreNews,
  tidesFetcher = async (hours = 48, startDate = new Date()) => computeChandipur48hTides(startDate, hours),
  tourismStore = null,
  civicStore = null,
  mongoStore = null,
  weatherAlertService = null,
  tideAlertService = null,
  dailyUpdateService = null,
  hourlyPipelineService = null,
  fourHourRunnerService = null,
  cheerioNewsService = null,
  rssWeatherPushService = null,
  firebaseSyncService = null,
  v1PlatformService = null,
  portalScraperFetcher = null,
  autoStartWeatherMonitor = false,
  autoStartTideMonitor = false,
  autoStartDailyScheduler = false,
  autoStartHourlyPipeline = false,
  autoStartFourHourRunner = false,
  autoStartRssWeatherPush = false,
  autoStartFirebaseSync = false,
  autoStartV1Platform = false,
  mapsApiKey = null,
} = {}) {
  const store = tourismStore || createTourismStore({ dbPath: ':memory:' });
  const civic = civicStore || createCivicStore({ dbPath: ':memory:' });
  const mongo = mongoStore || createMongoDataStore({ dbPath: ':memory:' });
  const alerts = weatherAlertService || createWeatherAlertService({
    dbPath: ':memory:',
    weatherFetcher,
  });
  const tideAlerts = tideAlertService || createTideReminderService({
    dbPath: ':memory:',
    tidesFetcher,
  });
  const dailyUpdates = dailyUpdateService || createDailyUpdateService({
    dbPath: ':memory:',
    weatherFetcher: (opts) => weatherFetcher(fetch, opts),
    newsFetcher: (opts) => newsFetcher(fetch, opts),
    mongoStore: mongo,
    weatherAlertService: alerts,
  });
  const hourlyPipeline = hourlyPipelineService || createHourlyDataPipeline({
    weatherFetcher: (opts) => weatherFetcher(fetch, opts),
    newsFetcher: (opts) => newsFetcher(fetch, opts),
    mongoStore: mongo,
    weatherAlertService: alerts,
    dailyUpdateService: dailyUpdates,
  });
  const fourHourRunner = fourHourRunnerService || createFourHourTaskRunner({
    weatherFetcher: (opts) => weatherFetcher(fetch, opts),
    newsFetcher: (opts) => newsFetcher(fetch, opts),
    mongoStore: mongo,
    weatherAlertService: alerts,
  });
  const cheerioScraper = cheerioNewsService || createCheerioBalasoreNewsService({
    fetchImpl: portalScraperFetcher || fetch,
  });
  const rssWeatherPush = rssWeatherPushService || createRssWeatherPushService({
    dbPath: ':memory:',
    weatherFetcher,
  });
  const firebaseSync = firebaseSyncService || createFirebaseNewsWeatherSyncService({
    dbPath: ':memory:',
    newsFetcher: (opts) => newsFetcher(fetch, opts),
    weatherFetcher: (opts) => weatherFetcher(fetch, opts),
    mongoStore: mongo,
  });
  const v1Platform = v1PlatformService || createBalasoreV1AutoPlatform({
    dbPath: ':memory:',
    autoStartSchedulers: autoStartV1Platform,
  });
  if (autoStartWeatherMonitor) {
    alerts.startMonitor(Number(process.env.WEATHER_ALERT_POLL_MS || 60 * 60 * 1000));
  }
  if (autoStartTideMonitor) {
    tideAlerts.startScheduler(Number(process.env.TIDE_ALERT_POLL_MS || 60 * 1000));
  }
  if (autoStartDailyScheduler) {
    dailyUpdates.startDailyScheduler({ runOnStartIfMissing: true });
  }
  if (autoStartHourlyPipeline) {
    hourlyPipeline.startHourlyPipeline({ runImmediately: true });
  }
  if (autoStartFourHourRunner) {
    fourHourRunner.start({ runImmediately: true });
  }
  if (autoStartRssWeatherPush) {
    rssWeatherPush.startSchedulers({
      rssIntervalMs: Number(process.env.RSS_POLL_MS || 15 * 60 * 1000),
      weatherIntervalMs: Number(process.env.WEATHER_PUSH_POLL_MS || 5 * 60 * 1000),
    });
  }
  if (autoStartFirebaseSync) {
    firebaseSync.startScheduler({ runImmediately: true });
  }
  if (autoStartV1Platform) {
    v1Platform.startSchedulers();
  }

  const server = http.createServer(async (req, res) => {
    if (req.method === 'OPTIONS') {
      res.writeHead(204, {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Methods': 'GET, POST, PUT, PATCH, DELETE, OPTIONS',
        'Access-Control-Allow-Headers': 'Content-Type, Authorization, X-Admin-Token, X-Admin-Key, If-None-Match',
      });
      res.end();
      return;
    }

    const reqUrl = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);

    try {
      if ((req.method === 'GET' || req.method === 'HEAD') && (reqUrl.pathname === '/' || reqUrl.pathname === '/index.html')) {
        const htmlPath = path.join(__dirname, 'public', 'index.html');
        const html = fs.readFileSync(htmlPath, 'utf8');
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        res.end(req.method === 'HEAD' ? undefined : html);
        return;
      }

      if ((req.method === 'GET' || req.method === 'HEAD') && Object.prototype.hasOwnProperty.call(STATIC_PUBLIC_FILES, reqUrl.pathname)) {
        const asset = STATIC_PUBLIC_FILES[reqUrl.pathname];
        const assetPath = path.join(__dirname, 'public', asset.file);
        const content = fs.readFileSync(assetPath, 'utf8');
        const headers = { 'Content-Type': asset.contentType };
        if (asset.cacheControl) headers['Cache-Control'] = asset.cacheControl;
        if (asset.allowOrigin) headers['Access-Control-Allow-Origin'] = asset.allowOrigin;
        res.writeHead(200, headers);
        res.end(req.method === 'HEAD' ? undefined : content);
        return;
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/health') {
        return sendJson(res, 200, {
          status: 'ok',
          service: 'balasore-realtime-dashboard-service',
          timestamp: new Date().toISOString(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/config/maps') {
        const resolvedKey = resolveConfiguredMapsApiKey(mapsApiKey);
        return sendJson(res, 200, {
          googleMapsEnabled: Boolean(resolvedKey),
          apiKey: resolvedKey,
          defaultCenter: { lat: BALASORE_LAT, lon: BALASORE_LON },
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/tourism/geofence/check') {
        const latRaw = reqUrl.searchParams.get('lat');
        const lonRaw = reqUrl.searchParams.get('lon');
        const radiusRaw = reqUrl.searchParams.get('radiusMeters');
        const lat = latRaw !== null ? Number(latRaw) : NaN;
        const lon = lonRaw !== null ? Number(lonRaw) : NaN;
        if (!Number.isFinite(lat) || !Number.isFinite(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
          return sendJson(res, 400, {
            error: 'Valid numeric lat (-90..90) and lon (-180..180) query parameters are required',
          });
        }
        const radiusMeters = radiusRaw !== null && radiusRaw !== '' ? Number(radiusRaw) : HERITAGE_GEOFENCE_RADIUS_METERS;
        const allLocations = store.listLocations({ category: 'ALL', limit: 200 }).locations;
        const result = evaluateHeritageGeofences(allLocations, lat, lon, radiusMeters);
        return sendJson(res, 200, result);
      }

      if (reqUrl.pathname === '/api/tourism/locations') {
        if (req.method === 'GET') {
          const category = reqUrl.searchParams.get('category') || 'ALL';
          const q = reqUrl.searchParams.get('q') ?? reqUrl.searchParams.get('search') ?? '';
          const bbox = reqUrl.searchParams.get('bbox');
          const lat = reqUrl.searchParams.get('lat');
          const lon = reqUrl.searchParams.get('lon');
          const radiusKm = reqUrl.searchParams.get('radiusKm');
          const maxDistanceKm = reqUrl.searchParams.get('maxDistanceKm');
          const limit = reqUrl.searchParams.get('limit');
          const result = store.listLocations({ category, q, bbox, lat, lon, radiusKm, maxDistanceKm, limit });
          return sendJson(res, 200, result);
        }

        if (req.method === 'POST') {
          const payload = await readJsonBody(req);
          const created = store.createLocation(payload);
          return sendJson(res, 201, { location: created });
        }
      }

      const locationId = extractLocationIdFromPath(reqUrl.pathname);
      if (locationId !== null) {
        if (req.method === 'GET') {
          const location = store.getLocationById(locationId);
          if (!location) {
            return sendJson(res, 404, { error: 'Tourist location not found', id: locationId });
          }
          return sendJson(res, 200, { location });
        }

        if (req.method === 'PUT' || req.method === 'PATCH') {
          const payload = await readJsonBody(req);
          const updated = store.updateLocation(locationId, payload);
          if (!updated) {
            return sendJson(res, 404, { error: 'Tourist location not found', id: locationId });
          }
          return sendJson(res, 200, { location: updated });
        }

        if (req.method === 'DELETE') {
          const deleted = store.deleteLocation(locationId);
          if (!deleted) {
            return sendJson(res, 404, { error: 'Tourist location not found', id: locationId });
          }
          return sendJson(res, 200, { deleted: true, id: locationId });
        }
      }

      const locationRateMatch = reqUrl.pathname.match(/^\/api\/tourism\/locations\/([^/]+)\/rate$/);
      if (locationRateMatch && req.method === 'POST') {
        let rateId = '';
        try {
          rateId = decodeURIComponent(locationRateMatch[1]);
        } catch (_) {
          return sendJson(res, 400, { error: 'Invalid location id' });
        }
        const body = await readJsonBody(req);
        const updated = store.rateLocation(rateId, body.rating);
        if (!updated) {
          return sendJson(res, 404, { error: 'Tourist location not found', id: rateId });
        }
        const hotspot = formatAsTourismHotspotDocument(updated);
        return sendJson(res, 200, {
          rated: true,
          submittedRating: Number(body.rating),
          location: updated,
          hotspot,
        });
      }

      // MongoDB Architecture, Hourly Data Pipeline & Cron Job Specification Endpoint
      if (req.method === 'GET' && reqUrl.pathname === '/api/architecture/mongodb') {
        return sendJson(res, 200, {
          ...getMongoArchitectureSpec(),
          storage: mongo.getEngineInfo(),
          hourlyPipelineStatus: hourlyPipeline.getPipelineStatus(),
          scheduler: dailyUpdates.getSchedulerStatus(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/pipeline/hourly') {
        return sendJson(res, 200, {
          ...hourlyPipeline.getPipelineStatus(),
          storage: mongo.getEngineInfo(),
        });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/pipeline/hourly/run') {
        const runSummary = await hourlyPipeline.runHourlyUpdate({
          trigger: 'MANUAL_API_TRIGGER',
          bypassCache: true,
        });
        return sendJson(res, 200, {
          executed: true,
          run: runSummary,
          pipeline: hourlyPipeline.getPipelineStatus(),
          storage: mongo.getEngineInfo(),
        });
      }

      // Automated 4-Hour Task Runner & Stored News/Weather SQL Endpoints
      if (req.method === 'GET' && reqUrl.pathname === '/api/pipeline/four-hour') {
        return sendJson(res, 200, fourHourRunner.getStatus());
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/pipeline/four-hour/run') {
        const runSummary = await fourHourRunner.runRefreshCycle({
          trigger: 'MANUAL_API_TRIGGER',
          bypassCache: true,
        });
        return sendJson(res, 200, {
          executed: true,
          run: runSummary,
          runner: fourHourRunner.getStatus(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/updates/stored') {
        const category = reqUrl.searchParams.get('category') || 'ALL';
        const newsLimit = Number(reqUrl.searchParams.get('newsLimit') || 25);
        const weatherLimit = Number(reqUrl.searchParams.get('weatherLimit') || 10);
        return sendJson(
          res,
          200,
          fourHourRunner.getLatestStoredUpdates({ category, newsLimit, weatherLimit })
        );
      }

      // Tourism Schema & Categorized Balasore Hotspots Endpoints
      if (req.method === 'GET' && reqUrl.pathname === '/api/tourism/schema') {
        return sendJson(res, 200, {
          collection: TOURISM_HOTSPOTS_MONGO_SCHEMA.collectionName,
          schema: TOURISM_HOTSPOTS_MONGO_SCHEMA,
          categories: TOURISM_CATEGORY_TAXONOMY,
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/tourism/categories') {
        const counts = store.getCategoryCounts();
        return sendJson(res, 200, {
          collection: 'TourismHotspots',
          totalHotspots: counts.ALL || 0,
          categories: TOURISM_CATEGORY_TAXONOMY.map((cat) => ({
            ...cat,
            count: counts[cat.id] || 0,
          })),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/tourism') {
        const category = reqUrl.searchParams.get('category') || 'ALL';
        const q = reqUrl.searchParams.get('q') ?? reqUrl.searchParams.get('search') ?? '';
        const bbox = reqUrl.searchParams.get('bbox');
        const lat = reqUrl.searchParams.get('lat');
        const lon = reqUrl.searchParams.get('lon') ?? reqUrl.searchParams.get('lng');
        const radiusKm = reqUrl.searchParams.get('radiusKm');
        const maxDistanceKm = reqUrl.searchParams.get('maxDistanceKm');
        const limit = reqUrl.searchParams.get('limit');
        const result = store.listLocations({ category, q, bbox, lat, lon, radiusKm, maxDistanceKm, limit });
        const formatted = formatTourismHotspotsListResponse(result);
        const groupedByCategory = {};
        for (const cat of TOURISM_CATEGORY_TAXONOMY) {
          groupedByCategory[cat.id] = [];
        }
        for (const spot of formatted.hotspots) {
          if (!groupedByCategory[spot.category]) groupedByCategory[spot.category] = [];
          groupedByCategory[spot.category].push(spot);
        }
        return sendJson(res, 200, {
          ...formatted,
          categoryTaxonomy: TOURISM_CATEGORY_TAXONOMY,
          groupedByCategory,
          schemaRef: '/api/tourism/schema',
        });
      }

      // MongoDB `TourismHotspots` Collection Endpoints (GeoJSON 2dsphere + Images + Categories)
      if (reqUrl.pathname === '/api/tourism/hotspots') {
        if (req.method === 'GET') {
          const category = reqUrl.searchParams.get('category') || 'ALL';
          const q = reqUrl.searchParams.get('q') ?? reqUrl.searchParams.get('search') ?? '';
          const bbox = reqUrl.searchParams.get('bbox');
          const lat = reqUrl.searchParams.get('lat');
          const lon = reqUrl.searchParams.get('lon') ?? reqUrl.searchParams.get('lng');
          const radiusKm = reqUrl.searchParams.get('radiusKm');
          const maxDistanceKm = reqUrl.searchParams.get('maxDistanceKm');
          const limit = reqUrl.searchParams.get('limit');
          const result = store.listLocations({ category, q, bbox, lat, lon, radiusKm, maxDistanceKm, limit });
          return sendJson(res, 200, formatTourismHotspotsListResponse(result));
        }

        if (req.method === 'POST') {
          const rawPayload = await readJsonBody(req);
          const payload = normalizeIncomingHotspotPayload(rawPayload);
          const created = store.createLocation(payload);
          const hotspot = formatAsTourismHotspotDocument(created);
          return sendJson(res, 201, { hotspot, location: hotspot });
        }
      }

      const hotspotId = extractHotspotIdFromPath(reqUrl.pathname);
      if (hotspotId !== null) {
        if (req.method === 'GET') {
          const location = store.getLocationById(hotspotId);
          if (!location) {
            return sendJson(res, 404, { error: 'Tourism hotspot not found', id: hotspotId });
          }
          const hotspot = formatAsTourismHotspotDocument(location);
          return sendJson(res, 200, { hotspot, location: hotspot });
        }

        if (req.method === 'PUT' || req.method === 'PATCH') {
          const rawPayload = await readJsonBody(req);
          const payload = normalizeIncomingHotspotPayload(rawPayload);
          const updated = store.updateLocation(hotspotId, payload);
          if (!updated) {
            return sendJson(res, 404, { error: 'Tourism hotspot not found', id: hotspotId });
          }
          const hotspot = formatAsTourismHotspotDocument(updated);
          return sendJson(res, 200, { hotspot, location: hotspot });
        }

        if (req.method === 'DELETE') {
          const deleted = store.deleteLocation(hotspotId);
          if (!deleted) {
            return sendJson(res, 404, { error: 'Tourism hotspot not found', id: hotspotId });
          }
          return sendJson(res, 200, { deleted: true, id: hotspotId, collection: 'TourismHotspots' });
        }
      }

      const hotspotRateMatch = reqUrl.pathname.match(/^\/api\/tourism\/hotspots\/([^/]+)\/rate$/);
      if (hotspotRateMatch && req.method === 'POST') {
        let rateId = '';
        try {
          rateId = decodeURIComponent(hotspotRateMatch[1]);
        } catch (_) {
          return sendJson(res, 400, { error: 'Invalid hotspot id' });
        }
        const body = await readJsonBody(req);
        const updated = store.rateLocation(rateId, body.rating);
        if (!updated) {
          return sendJson(res, 404, { error: 'Tourism hotspot not found', id: rateId });
        }
        const hotspot = formatAsTourismHotspotDocument(updated);
        return sendJson(res, 200, {
          rated: true,
          submittedRating: Number(body.rating),
          hotspot,
          location: updated,
        });
      }

      // Civic Eye Community Photo Reports & Resolution Tracker
      if (reqUrl.pathname === '/api/civic/reports') {
        if (req.method === 'GET') {
          const category = reqUrl.searchParams.get('category') || 'ALL';
          const status = reqUrl.searchParams.get('status') || 'ALL';
          const limit = reqUrl.searchParams.get('limit');
          return sendJson(res, 200, civic.listReports({ category, status, limit }));
        }
        if (req.method === 'POST') {
          const payload = await readJsonBody(req, MAX_CIVIC_BODY_BYTES);
          const created = civic.createReport(payload);
          return sendJson(res, 201, { report: created });
        }
      }

      const civicUpvoteMatch = reqUrl.pathname.match(/^\/api\/civic\/reports\/([^/]+)\/upvote$/);
      if (civicUpvoteMatch && req.method === 'POST') {
        const reportId = decodeURIComponent(civicUpvoteMatch[1]);
        const updated = civic.upvoteReport(reportId);
        if (!updated) {
          return sendJson(res, 404, { error: 'Civic report not found', id: reportId });
        }
        return sendJson(res, 200, { report: updated });
      }

      const civicStatusMatch = reqUrl.pathname.match(/^\/api\/civic\/reports\/([^/]+)\/status$/);
      if (civicStatusMatch && (req.method === 'PATCH' || req.method === 'PUT')) {
        const reportId = decodeURIComponent(civicStatusMatch[1]);
        const payload = await readJsonBody(req);
        const updated = civic.updateReportStatus(reportId, payload.status);
        if (!updated) {
          return sendJson(res, 404, { error: 'Civic report not found', id: reportId });
        }
        return sendJson(res, 200, { report: updated });
      }

      // Smart Tide-Synced Balasore Day-Trip Itinerary Builder
      if (req.method === 'GET' && reqUrl.pathname === '/api/itinerary/balasore') {
        const presetId = reqUrl.searchParams.get('preset') || 'coastal_heritage';
        const tides = await tidesFetcher(48);
        const itinerary = buildSmartItinerary({ presetId, tourismStore: store, tidesPayload: tides });
        return sendJson(res, 200, itinerary);
      }

      // Balasore Transit (BLS Station Trains + Local Buses + Hub Metadata)
      if (req.method === 'GET' && reqUrl.pathname === '/api/transit/balasore') {
        return sendJson(res, 200, {
          ...BALASORE_TRANSIT_DATA,
          hubs: BALASORE_BUS_HUBS,
          popularCorridors: POPULAR_BUS_CORRIDORS,
          generatedAt: new Date().toISOString(),
        });
      }

      // Searchable Balasore District Local Bus Schedules (Hub-to-Hub Departures & Arrivals)
      if (req.method === 'GET' && reqUrl.pathname === '/api/transit/buses/search') {
        const result = searchBalasoreBusSchedules({
          from: reqUrl.searchParams.get('from') || '',
          to: reqUrl.searchParams.get('to') || '',
          q: reqUrl.searchParams.get('q') || '',
          timeWindow: reqUrl.searchParams.get('timeWindow') || 'ALL',
          busType: reqUrl.searchParams.get('busType') || 'ALL',
          after: reqUrl.searchParams.get('after') || '',
          limit: reqUrl.searchParams.get('limit') || 60,
        });
        return sendJson(res, 200, {
          ...result,
          generatedAt: new Date().toISOString(),
        });
      }

      // Balasore Offline-Ready Emergency Directory & Cyclone Shelters
      if (req.method === 'GET' && reqUrl.pathname === '/api/emergency/balasore') {
        return sendJson(res, 200, {
          ...BALASORE_EMERGENCY_DIRECTORY,
          generatedAt: new Date().toISOString(),
        });
      }

      // Local Festivals & Weekly Haat Calendar
      if (req.method === 'GET' && reqUrl.pathname === '/api/events/balasore') {
        const typeParam = reqUrl.searchParams.get('type') || 'ALL';
        return sendJson(res, 200, listBalasoreEvents(typeParam));
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/weather/balasore') {
        const weather = await weatherFetcher();
        if (weather && weather.alert && weather.alert.isSevere) {
          await mongo.upsertWeatherAlert({
            ...weather.alert,
            location: weather.location || 'Balasore, Odisha',
            temperatureC: weather.temperatureC,
            windSpeedKmh: weather.windSpeedKmh,
            provider: weather.provider || 'OpenWeatherMap Live API',
            triggeredAt: weather.fetchedAt || new Date().toISOString(),
          }).catch(() => {});
        }
        return sendJson(res, 200, weather);
      }

      // OpenWeatherMap Live Weather Alerts Module Endpoint (Active + Stored MongoDB History)
      if (req.method === 'GET' && reqUrl.pathname === '/api/weather/alerts') {
        const weather = await weatherFetcher();
        const evaluation = weather?.alert || evaluateBalasoreWeatherWarnings(weather || {});
        if (evaluation && evaluation.isSevere) {
          await mongo.upsertWeatherAlert({
            ...evaluation,
            location: weather?.location || 'Balasore, Odisha',
            temperatureC: weather?.temperatureC,
            windSpeedKmh: weather?.windSpeedKmh,
            provider: weather?.provider || 'OpenWeatherMap Live API',
            triggeredAt: weather?.fetchedAt || new Date().toISOString(),
          }).catch(() => {});
        }
        if (Array.isArray(evaluation?.officialAlerts)) {
          await Promise.all(
            evaluation.officialAlerts.map((off) =>
              mongo.upsertWeatherAlert({
                ...off,
                location: weather?.location || 'Balasore, Odisha',
                provider: 'OpenWeatherMap One Call 3.0',
                triggeredAt: off.startsAt || weather?.fetchedAt || new Date().toISOString(),
              }).catch(() => null)
            )
          );
        }
        const severityParam = reqUrl.searchParams.get('severity') || 'ALL';
        const limitParam = Number(reqUrl.searchParams.get('limit') || 25);
        const stored = mongo.listStoredWeatherAlerts({ severity: severityParam, limit: limitParam });
        return sendJson(res, 200, {
          location: weather?.location || 'Balasore, Odisha',
          coordinates: weather?.coordinates || { lat: BALASORE_LAT, lon: BALASORE_LON },
          provider: weather?.provider || 'OpenWeatherMap Live API',
          openWeatherMapConfigured: Boolean(
            (process.env.OPENWEATHERMAP_API_KEY || '').trim() &&
            (process.env.OPENWEATHERMAP_API_KEY || '').trim() !== 'YOUR_OPENWEATHERMAP_API_KEY'
          ),
          currentWeather: {
            temperatureC: weather?.temperatureC ?? null,
            feelsLikeC: weather?.feelsLikeC ?? null,
            humidityPercent: weather?.humidityPercent ?? null,
            windSpeedKmh: weather?.windSpeedKmh ?? null,
            rainfall1hMm: weather?.rainfall1hMm ?? 0,
            condition: weather?.condition ?? null,
          },
          activeAlert: evaluation,
          officialAlerts: Array.isArray(evaluation?.officialAlerts) ? evaluation.officialAlerts : [],
          storedAlerts: stored.alerts,
          totalStoredAlerts: stored.totalStored,
          databaseEngine: mongo.getEngineInfo().databaseEngine,
          fetchedAt: weather?.fetchedAt || new Date().toISOString(),
        });
      }

      // Automated Severe Weather & Heavy Rainfall Push Alert System
      if (req.method === 'GET' && reqUrl.pathname === '/api/alerts/weather') {
        return sendJson(res, 200, alerts.getStatus());
      }

      if (
        req.method === 'POST' &&
        (reqUrl.pathname === '/api/alerts/weather/check' || reqUrl.pathname === '/api/weather/alerts/check')
      ) {
        const payload = await readJsonBody(req);
        const result = await alerts.evaluateAndDispatch({
          forceNotify: Boolean(payload && payload.forceNotify),
        });
        if (result && result.alert) {
          await mongo.upsertWeatherAlert(result.alert).catch(() => {});
        }
        return sendJson(res, 200, {
          ...result,
          collection: 'WeatherAlerts',
          databaseEngine: mongo.getEngineInfo().databaseEngine,
        });
      }

      // Automated Daily Severe Weather Change Worker Check + Push Notification Trigger
      if (
        req.method === 'POST' &&
        (reqUrl.pathname === '/api/weather/daily-severe-check' || reqUrl.pathname === '/api/alerts/weather/daily-check')
      ) {
        const payload = await readJsonBody(req);
        const result = await dailyUpdates.runDailySevereWeatherCheck({
          trigger: 'API_DAILY_SEVERE_WEATHER_CHECK',
          forceNotify: Boolean(payload && payload.forceNotify),
        });
        return sendJson(res, 200, {
          ...result,
          scheduler: dailyUpdates.getSchedulerStatus(),
        });
      }

      if (reqUrl.pathname === '/api/alerts/subscriptions') {
        if (req.method === 'GET') {
          const list = alerts.listSubscriptions();
          return sendJson(res, 200, { count: list.length, subscriptions: list });
        }
        if (req.method === 'POST') {
          const payload = await readJsonBody(req);
          const created = alerts.addSubscription(payload);
          return sendJson(res, 201, { subscription: created });
        }
      }

      const subDeleteMatch = reqUrl.pathname.match(/^\/api\/alerts\/subscriptions\/([^/]+)$/);
      if (subDeleteMatch && req.method === 'DELETE') {
        const subId = decodeURIComponent(subDeleteMatch[1]);
        const removed = alerts.removeSubscription(subId);
        if (!removed) {
          return sendJson(res, 404, { error: 'Subscription not found', id: subId });
        }
        return sendJson(res, 200, { deleted: true, id: subId });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/alerts/stream') {
        alerts.attachSseClient(res);
        return;
      }

      // Chandipur Beach 30-Minute High & Low Tide Push Notification Service
      if (req.method === 'GET' && reqUrl.pathname === '/api/alerts/tides') {
        const status = await tideAlerts.getStatus();
        return sendJson(res, 200, status);
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/alerts/tides/stream') {
        tideAlerts.attachSseClient(res);
        return;
      }

      if (reqUrl.pathname === '/api/alerts/tides/subscriptions') {
        if (req.method === 'GET') {
          const list = tideAlerts.listSubscriptions();
          return sendJson(res, 200, { count: list.length, subscriptions: list });
        }
        if (req.method === 'POST') {
          const payload = await readJsonBody(req);
          const created = tideAlerts.addSubscription(payload);
          return sendJson(res, 201, { subscription: created });
        }
      }

      const tideSubDeleteMatch = reqUrl.pathname.match(/^\/api\/alerts\/tides\/subscriptions\/([^/]+)$/);
      if (tideSubDeleteMatch && req.method === 'DELETE') {
        const subId = decodeURIComponent(tideSubDeleteMatch[1]);
        const removed = tideAlerts.removeSubscription(subId);
        if (!removed) {
          return sendJson(res, 404, { error: 'Tide reminder subscription not found', id: subId });
        }
        return sendJson(res, 200, { deleted: true, id: subId });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/alerts/tides/check') {
        const payload = await readJsonBody(req);
        const parsedNowMs = payload && payload.nowMs != null && Number.isFinite(Number(payload.nowMs))
          ? Number(payload.nowMs)
          : Date.now();
        const result = await tideAlerts.evaluateAndDispatch({
          nowMs: parsedNowMs,
          forceNotify: Boolean(payload && payload.forceNotify),
          tideType: payload && payload.tideType ? String(payload.tideType) : null,
        });
        return sendJson(res, 200, result);
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/tides/chandipur') {
        const hours = Number(reqUrl.searchParams.get('hours') || 48);
        const tides = await tidesFetcher(hours);
        return sendJson(res, 200, tides);
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/news/balasore/sections') {
        const news = await newsFetcher();
        const allArticles = Array.isArray(news.articles) ? news.articles : [];
        const grouped = {
          'Local News': [],
          Politics: [],
          Events: [],
          'Community Updates': [],
          Weather: [],
          Sports: [],
          Tourism: [],
        };
        for (const art of allArticles) {
          const sec = Object.prototype.hasOwnProperty.call(grouped, art.category) ? art.category : 'Local News';
          grouped[sec].push(art);
        }
        return sendJson(res, 200, {
          provider: news.provider || 'Balasore RSS & Web Scraper',
          totalCount: allArticles.length,
          sectionCounts: summarizeSectionCounts(allArticles),
          sections: grouped,
          fetchedAt: news.fetchedAt || new Date().toISOString(),
        });
      }

      // Database-Backed Automated Daily News Aggregation Service (Politics, Events, Community Updates, etc.)
      if (req.method === 'GET' && reqUrl.pathname === '/api/news/aggregated') {
        const sectionParam = reqUrl.searchParams.get('section') ?? reqUrl.searchParams.get('category') ?? 'ALL';
        const qParam = reqUrl.searchParams.get('q') ?? '';
        const rawLimit = reqUrl.searchParams.get('limit');
        const limit = rawLimit !== null ? Number(rawLimit) : 30;
        if (!Number.isFinite(limit) || limit < 1 || limit > 100) {
          return sendJson(res, 400, { error: 'limit must be a number between 1 and 100' });
        }
        const forceRefresh = reqUrl.searchParams.get('refresh') === 'true';
        let dbResult = dailyUpdates.queryAggregatedNews({ section: sectionParam, query: qParam, limit });
        if (forceRefresh || dbResult.totalStored === 0) {
          await dailyUpdates.runDailyCuratedNewsJob({
            trigger: forceRefresh ? 'MANUAL_AGGREGATED_REFRESH' : 'ON_DEMAND_AGGREGATED_INIT',
            bypassCache: forceRefresh,
          });
          dbResult = dailyUpdates.queryAggregatedNews({ section: sectionParam, query: qParam, limit });
        }
        return sendJson(res, 200, {
          region: 'Balasore, Odisha',
          sqliteTable: 'aggregated_news_articles',
          collection: 'NewsArticles',
          ...dbResult,
          scheduler: dailyUpdates.getSchedulerStatus(),
        });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/news/aggregated/sync') {
        const batch = await dailyUpdates.runDailyCuratedNewsJob({
          trigger: 'MANUAL_DAILY_NEWS_AGGREGATION',
          bypassCache: true,
        });
        const dbSummary = dailyUpdates.queryAggregatedNews({ section: 'ALL', limit: 30 });
        return sendJson(res, 200, {
          synced: true,
          region: 'Balasore, Odisha',
          sqliteTable: 'aggregated_news_articles',
          collection: 'NewsArticles',
          upsertedCount: batch.sqliteUpsertedCount,
          totalStored: dbSummary.totalStored,
          sectionCounts: dbSummary.sectionCounts,
          sections: NEWS_SECTIONS,
          articles: dbSummary.articles,
          scheduler: dailyUpdates.getSchedulerStatus(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/news/sources') {
        return sendJson(res, 200, {
          district: 'Balasore (Baleshwar), Odisha',
          totalRegionalSources: BALASORE_NEWS_SOURCES.length,
          sources: BALASORE_NEWS_SOURCES,
          sections: NEWS_SECTIONS,
          dailyScheduler: dailyUpdates.getSchedulerStatus(),
          storage: mongo.getEngineInfo(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/news/curated/daily') {
        let curatedBatch = dailyUpdates.getLatestCuratedNewsBatch();
        if (!curatedBatch) {
          curatedBatch = await dailyUpdates.runDailyCuratedNewsJob({
            trigger: 'ON_DEMAND_CURATION',
            bypassCache: false,
          });
        }
        return sendJson(res, 200, {
          ...curatedBatch,
          scheduler: dailyUpdates.getSchedulerStatus(),
          storage: mongo.getEngineInfo(),
        });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/news/curated/daily/run') {
        const curatedBatch = await dailyUpdates.runDailyCuratedNewsJob({
          trigger: 'MANUAL_DAILY_CURATION_TRIGGER',
          bypassCache: true,
        });
        return sendJson(res, 200, {
          executed: true,
          ...curatedBatch,
          scheduler: dailyUpdates.getSchedulerStatus(),
          storage: mongo.getEngineInfo(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/news/stored') {
        const category = reqUrl.searchParams.get('category') ?? reqUrl.searchParams.get('section') ?? 'ALL';
        const q = reqUrl.searchParams.get('q') ?? '';
        const source = reqUrl.searchParams.get('source') ?? '';
        const region = reqUrl.searchParams.get('region') ?? '';
        const limit = Number(reqUrl.searchParams.get('limit') || 40);
        return sendJson(res, 200, mongo.queryStoredNews({ category, q, source, region, limit }));
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/news/refresh') {
        const news = await newsFetcher(fetch, { bypassCache: true });
        const allArticles = Array.isArray(news.articles) ? news.articles : [];
        const storedResult = await mongo.upsertNewsArticles(allArticles, {
          fetchedAt: news.fetchedAt || new Date().toISOString(),
        });
        return sendJson(res, 200, {
          refreshed: true,
          ...news,
          collection: 'NewsArticles',
          upsertedCount: storedResult.upsertedCount,
          totalStored: storedResult.totalStored,
          databaseEngine: mongo.getEngineInfo().databaseEngine,
        });
      }

      if (req.method === 'GET' && (reqUrl.pathname === '/api/news/balasore' || reqUrl.pathname === '/api/news')) {
        const news = await newsFetcher();
        const allArticles = Array.isArray(news.articles) ? news.articles : [];
        const storedResult = await mongo.upsertNewsArticles(allArticles, {
          fetchedAt: news.fetchedAt || new Date().toISOString(),
        });
        const categoryParam = reqUrl.searchParams.get('category') ?? reqUrl.searchParams.get('section');
        const qParam = reqUrl.searchParams.get('q') ?? '';
        const limitParam = reqUrl.searchParams.get('limit');
        const maxItems = limitParam ? Math.max(1, Math.min(100, Number(limitParam) || 24)) : null;

        if ((categoryParam && categoryParam.trim() !== '') || qParam.trim() !== '' || maxItems) {
          const filteredAll = filterNewsByCategory(allArticles, categoryParam || 'ALL', qParam);
          const filteredArticles = maxItems ? filteredAll.slice(0, maxItems) : filteredAll;
          return sendJson(res, 200, {
            ...news,
            collection: 'NewsArticles',
            totalStored: storedResult.totalStored,
            databaseEngine: mongo.getEngineInfo().databaseEngine,
            category: normalizeNewsCategoryKey(categoryParam || 'ALL'),
            query: qParam.trim(),
            totalCount: allArticles.length,
            count: filteredArticles.length,
            sectionCounts: summarizeSectionCounts(allArticles),
            articles: filteredArticles,
          });
        }
        return sendJson(res, 200, {
          ...news,
          collection: 'NewsArticles',
          totalStored: storedResult.totalStored,
          databaseEngine: mongo.getEngineInfo().databaseEngine,
        });
      }

      // Unified Categorized Daily News Feed Endpoint (Regional Sources -> Categorized -> Stored in DB -> App Feed)
      if (req.method === 'GET' && reqUrl.pathname === '/api/news/daily-feed') {
        const categoryParam = reqUrl.searchParams.get('category') ?? reqUrl.searchParams.get('section') ?? 'ALL';
        const qParam = reqUrl.searchParams.get('q') ?? '';
        const rawLimit = reqUrl.searchParams.get('limit');
        const limit = rawLimit !== null ? Number(rawLimit) : 30;
        if (!Number.isFinite(limit) || limit < 1 || limit > 100) {
          return sendJson(res, 400, { error: 'limit must be a number between 1 and 100' });
        }
        const forceRefresh = reqUrl.searchParams.get('refresh') === 'true';
        const requestedDate = (reqUrl.searchParams.get('date') || '').trim();
        const existingCheck = mongo.queryStoredNews({ category: 'ALL', limit: 1 });
        let sourcesUsed = BALASORE_NEWS_SOURCES.map((s) => s.name);
        let fetchedAt = new Date().toISOString();

        if (forceRefresh || existingCheck.totalCount === 0) {
          const liveNews = await newsFetcher(fetch, { bypassCache: forceRefresh });
          const rawArticles = Array.isArray(liveNews?.articles) ? liveNews.articles : [];
          const categorized = rawArticles.map((art) => ({
            ...art,
            category: art.category && NEWS_SECTIONS.includes(art.category)
              ? art.category
              : classifyBalasoreNewsSection(art.title || '', art.summary || ''),
          }));
          await mongo.upsertNewsArticles(categorized, {
            fetchedAt: liveNews?.fetchedAt || fetchedAt,
          });
          if (Array.isArray(liveNews?.sourcesUsed) && liveNews.sourcesUsed.length > 0) {
            sourcesUsed = liveNews.sourcesUsed;
          }
          if (liveNews?.fetchedAt) {
            fetchedAt = liveNews.fetchedAt;
          }
        }

        const storedFiltered = mongo.queryStoredNews({ category: categoryParam, q: qParam, limit });
        const storedAll = mongo.queryStoredNews({ category: 'ALL', limit: 100 });
        const categorizedFeed = {};
        for (const section of NEWS_SECTIONS) {
          categorizedFeed[section] = [];
        }
        for (const art of storedFiltered.articles) {
          const sec = Object.prototype.hasOwnProperty.call(categorizedFeed, art.category)
            ? art.category
            : classifyBalasoreNewsSection(art.title || '', art.summary || '');
          categorizedFeed[sec].push(art);
        }

        return sendJson(res, 200, {
          schemaVersion: '1.0.0',
          dateKey: requestedDate || getIstDateKey(),
          region: 'Balasore, Odisha',
          collection: 'NewsArticles',
          databaseEngine: storedFiltered.databaseEngine,
          refreshed: forceRefresh || existingCheck.totalCount === 0,
          category: normalizeNewsSectionKey(categoryParam),
          query: qParam.trim(),
          categories: NEWS_SECTIONS,
          categoryCounts: storedAll.sectionCounts,
          categorizedFeed,
          totalCount: storedAll.totalCount,
          count: storedFiltered.count,
          articles: storedFiltered.articles,
          sourcesUsed,
          fetchedAt,
        });
      }

      // Cheerio HTML Portal Scraper Endpoints (title, summary, category, timestamp schema)
      if (req.method === 'GET' && reqUrl.pathname === '/api/news/scraped') {
        const category = reqUrl.searchParams.get('category') ?? reqUrl.searchParams.get('section') ?? 'ALL';
        const q = reqUrl.searchParams.get('q') ?? '';
        const rawLimit = reqUrl.searchParams.get('limit');
        const limit = rawLimit !== null ? Number(rawLimit) : 30;
        if (!Number.isFinite(limit) || limit < 1 || limit > 100) {
          return sendJson(res, 400, { error: 'limit must be a number between 1 and 100' });
        }
        const forceRefresh = reqUrl.searchParams.get('refresh') === 'true';
        const scraped = await cheerioScraper.fetchScrapedNews({
          category,
          q,
          limit,
          forceRefresh,
        });
        return sendJson(res, 200, scraped);
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/news/scraped/refresh') {
        const scraped = await cheerioScraper.fetchScrapedNews({
          forceRefresh: true,
        });
        return sendJson(res, 200, {
          refreshed: true,
          ...scraped,
        });
      }

      // Daily Automatic RSS News + Weather Digest (Parsed & Organized for Frontend)
      if (req.method === 'GET' && reqUrl.pathname === '/api/daily-updates') {
        const requestedDate = (reqUrl.searchParams.get('date') || '').trim();
        let brief = requestedDate
          ? dailyUpdates.getDailyUpdateByDate(requestedDate)
          : dailyUpdates.getLatestDailyUpdate();
        if (!brief && !requestedDate) {
          brief = await dailyUpdates.runDailySync({ trigger: 'ON_DEMAND_INITIAL', bypassCache: false });
        }
        if (!brief) {
          return sendJson(res, 404, { error: 'Daily update snapshot not found', date: requestedDate });
        }
        return sendJson(res, 200, {
          ...brief,
          scheduler: dailyUpdates.getSchedulerStatus(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/daily-updates/history') {
        const limit = Number(reqUrl.searchParams.get('limit') || 14);
        const history = dailyUpdates.getDailyHistory(limit);
        return sendJson(res, 200, {
          count: history.length,
          history,
          scheduler: dailyUpdates.getSchedulerStatus(),
        });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/daily-updates/refresh') {
        const auth = verifyCronAdminAuthorization(req);
        if (!auth.authorized) {
          return sendJson(
            res,
            401,
            { error: 'Unauthorized: valid CRON_ADMIN_TOKEN Bearer header required' },
            { allowWildcardCors: false }
          );
        }
        const brief = await dailyUpdates.runDailySync({ trigger: 'MANUAL_REFRESH', bypassCache: true });
        return sendJson(
          res,
          200,
          {
            refreshed: true,
            ...brief,
            scheduler: dailyUpdates.getSchedulerStatus(),
          },
          { allowWildcardCors: !auth.authProtected }
        );
      }

      // Dedicated Balasore Daily Cron Job Status & Authenticated Trigger API
      if (req.method === 'GET' && reqUrl.pathname === '/api/cron/daily/status') {
        const owmKey = (process.env.OPENWEATHERMAP_API_KEY || '').trim();
        const newsKey = (process.env.NEWS_API_KEY || '').trim();
        const cronToken = (process.env.CRON_ADMIN_TOKEN || '').trim();
        const limit = Number(reqUrl.searchParams.get('limit') || 10);
        return sendJson(res, 200, {
          district: 'Balasore, Odisha',
          coordinates: { lat: BALASORE_LAT, lon: BALASORE_LON },
          scheduler: dailyUpdates.getSchedulerStatus(),
          integrations: {
            weather: {
              primary: owmKey && !owmKey.startsWith('YOUR_') ? 'OpenWeatherMap API' : 'Open-Meteo Public API',
              fallback: 'Open-Meteo Public API',
              openWeatherMapConfigured: Boolean(owmKey && !owmKey.startsWith('YOUR_')),
            },
            news: {
              newsApiConfigured: Boolean(newsKey && !newsKey.startsWith('YOUR_')),
              regionalSources: BALASORE_NEWS_SOURCES.map((s) => ({
                id: s.id,
                name: s.name,
                type: s.type,
                regionCoverage: s.regionCoverage,
              })),
            },
            cronWebhookProtected: Boolean(cronToken && !cronToken.startsWith('YOUR_')),
          },
          recentRuns: typeof dailyUpdates.getCronRunHistory === 'function'
            ? dailyUpdates.getCronRunHistory(limit)
            : [],
        });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/cron/daily/run') {
        const auth = verifyCronAdminAuthorization(req);
        if (!auth.authorized) {
          return sendJson(
            res,
            401,
            { error: 'Unauthorized: valid CRON_ADMIN_TOKEN Bearer header required' },
            { allowWildcardCors: false }
          );
        }
        const brief = await dailyUpdates.runDailySync({ trigger: 'CRON_API_TRIGGER', bypassCache: true });
        return sendJson(
          res,
          200,
          {
            ok: true,
            triggered: true,
            dateKey: brief.dateKey,
            generatedAt: brief.generatedAt,
            weatherProvider: brief.weather?.provider || 'Unavailable',
            newsCount: brief.news?.totalCount ?? 0,
            sectionCounts: brief.news?.sectionCounts || {},
            severeWeatherWorker: brief.severeWeatherWorker || null,
            scheduler: dailyUpdates.getSchedulerStatus(),
            recentRuns: typeof dailyUpdates.getCronRunHistory === 'function'
              ? dailyUpdates.getCronRunHistory(5)
              : [],
          },
          { allowWildcardCors: !auth.authProtected }
        );
      }

      // Feature 1: AI Balasore Concierge & Odia Voice Assistant (with Search & Maps Grounding + Multi-Turn History)
      if ((reqUrl.pathname === '/api/concierge/ask' || reqUrl.pathname === '/api/concierge/chat') && (req.method === 'GET' || req.method === 'POST')) {
        const body = req.method === 'POST' ? await readJsonBody(req) : {};
        const query = String(body.query || body.message || body.q || reqUrl.searchParams.get('q') || '').trim();
        const language = String(body.language || body.lang || reqUrl.searchParams.get('lang') || 'AUTO').trim();
        const model = String(body.model || reqUrl.searchParams.get('model') || 'gemini-3.8-flash').trim();
        const history = Array.isArray(body.history) ? body.history : [];
        const enableSearchGrounding = body.enableSearchGrounding !== false;
        const enableMapsGrounding = body.enableMapsGrounding !== false;
        const [tides, weather, news] = await Promise.all([
          tidesFetcher(48).catch(() => null),
          weatherFetcher().catch(() => null),
          newsFetcher().catch(() => null),
        ]);
        const response = buildAiBalasoreConciergeResponse({
          query,
          language,
          model,
          history,
          enableSearchGrounding,
          enableMapsGrounding,
          tidesPayload: tides,
          weatherPayload: weather,
          newsPayload: news,
        });
        return sendJson(res, 200, response);
      }

      // Sort, Score & Decide (`gemini-decision-1` Calibrated Rubric Engine)
      if (req.method === 'GET' && reqUrl.pathname === '/api/ai/decisions/rubrics') {
        return sendJson(res, 200, getDecisionRubricTemplates());
      }

      if ((req.method === 'POST' || req.method === 'GET') && reqUrl.pathname === '/api/ai/decisions/evaluate') {
        const body = req.method === 'POST' ? await readJsonBody(req) : {};
        const scenario = String(body.scenario || body.input || reqUrl.searchParams.get('scenario') || '').trim();
        const language = String(body.language || reqUrl.searchParams.get('lang') || 'EN').trim();
        return sendJson(res, 200, evaluateBalasoreDecisionRubric({ scenario, language }));
      }

      // Feature 2: Subarnarekha & Budhabalanga Flood & Cyclone Early-Warning Tracker
      if (req.method === 'GET' && reqUrl.pathname === '/api/flood-cyclone/balasore') {
        const block = reqUrl.searchParams.get('block') || 'ALL';
        return sendJson(res, 200, getSubarnarekhaBudhabalangaEarlyWarningData(block));
      }

      // Feature 3: Balasore Local Haat, GI Crafts & Culinary Guide
      if (req.method === 'GET' && reqUrl.pathname === '/api/haat-crafts-culinary/balasore') {
        const category = reqUrl.searchParams.get('category') || 'ALL';
        return sendJson(res, 200, getBalasoreHaatCraftsCulinaryGuide(category));
      }

      // Feature 4: Citizen Ward Scorecard & Before/After Resolution Wall
      if (req.method === 'GET' && reqUrl.pathname === '/api/civic/ward-scorecard') {
        return sendJson(res, 200, getCitizenWardScorecardAndResolutionWall());
      }

      // Feature 5: Interactive Heritage Audio Walking Tours & Passport Stamps
      if (req.method === 'GET' && reqUrl.pathname === '/api/heritage/audio-passport') {
        return sendJson(res, 200, getHeritageAudioWalkingPassport());
      }

      // Full-Stack Unified API: Real-Time Weather Alerts + Daily Local News + Tourism Hotspots
      if (req.method === 'GET' && reqUrl.pathname === '/api/v1/balasore/live-hub') {
        const category = reqUrl.searchParams.get('category') || null;
        const searchQuery = reqUrl.searchParams.get('q') || null;
        const rawNewsLimit = reqUrl.searchParams.get('newsLimit');
        const rawHotspotLimit = reqUrl.searchParams.get('hotspotLimit');
        const rawLat = reqUrl.searchParams.get('lat');
        const rawLon = reqUrl.searchParams.get('lon');

        const newsLimit = rawNewsLimit !== null && rawNewsLimit !== '' ? Number(rawNewsLimit) : 15;
        if (!Number.isFinite(newsLimit) || newsLimit < 1 || newsLimit > 50) {
          return sendJson(res, 400, { error: 'newsLimit must be a number between 1 and 50' });
        }
        const hotspotLimit = rawHotspotLimit !== null && rawHotspotLimit !== '' ? Number(rawHotspotLimit) : 12;
        if (!Number.isFinite(hotspotLimit) || hotspotLimit < 1 || hotspotLimit > 50) {
          return sendJson(res, 400, { error: 'hotspotLimit must be a number between 1 and 50' });
        }
        const userLat = rawLat !== null && rawLat !== '' ? Number(rawLat) : null;
        const userLon = rawLon !== null && rawLon !== '' ? Number(rawLon) : null;
        if ((userLat !== null && !Number.isFinite(userLat)) || (userLon !== null && !Number.isFinite(userLon))) {
          return sendJson(res, 400, { error: 'lat and lon must be valid numeric coordinates' });
        }

        const [mobileBundle, rawNews, rawWeather] = await Promise.all([
          buildMobileWeatherAndTourismPayload({
            weatherFetcher,
            tourismStore: store,
            category,
            searchQuery,
            limit: hotspotLimit,
            userLat,
            userLon,
          }),
          newsFetcher(),
          weatherFetcher(),
        ]);

        const evaluatedWarnings = evaluateBalasoreWeatherWarnings(rawWeather);
        const rawArticles = Array.isArray(rawNews && rawNews.articles) ? rawNews.articles : [];
        const trimmedArticles = rawArticles.slice(0, newsLimit);

        return sendJson(res, 200, {
          schemaVersion: '1.0.0',
          district: BALASORE_DISTRICT_META,
          weather: mobileBundle.weather,
          weatherAlerts: {
            hasActiveSevereAlert: Boolean(
              (rawWeather && rawWeather.alert && rawWeather.alert.isSevere) ||
              (Array.isArray(evaluatedWarnings) && evaluatedWarnings.length > 0)
            ),
            activeWarnings: Array.isArray(evaluatedWarnings) ? evaluatedWarnings : [],
            primaryAlert: (rawWeather && rawWeather.alert) || { isSevere: false, level: 'NORMAL' },
            subscriptionStatus: alerts.getStatus(),
          },
          dailyNews: {
            provider: (rawNews && rawNews.provider) || 'Balasore News Aggregator',
            count: trimmedArticles.length,
            articles: trimmedArticles,
          },
          tourismHotspots: mobileBundle.tourismHotspots,
          syncMetadata: {
            generatedAt: new Date().toISOString(),
            cacheTtlSeconds: 180,
            endpoints: {
              weatherAlerts: '/api/weather/alerts',
              dailyNews: '/api/news/daily-feed',
              tourismHotspots: '/api/v1/mobile/balasore/tourism/hotspots',
              districtSuites: '/api/v1/balasore/district-suites',
            },
          },
        });
      }

      // Full-Stack Auto-Updated District Suites API (7 Balasore Smart Features)
      if (req.method === 'GET' && reqUrl.pathname === '/api/v1/balasore/district-suites') {
        const moduleFilter = (reqUrl.searchParams.get('module') || 'all').trim().toLowerCase();
        const validModules = new Set([
          'all', 'mandi', 'beach', 'outages', 'students', 'blood', 'temples', 'fares',
        ]);
        if (!validModules.has(moduleFilter)) {
          return sendJson(res, 400, {
            error: 'module must be one of: all, mandi, beach, outages, students, blood, temples, fares',
          });
        }
        const liveWeather = await weatherFetcher();
        const windKmh = Number(liveWeather && liveWeather.windSpeedKmh) || 14.5;
        const suites = {
          mandi: [
            { id: 'fish_hilsa', name: 'Balaramgadi Ilish (Hilsa)', marketHub: 'Balaramgadi Harbor', pricePerKgInr: 1205, dailyChangePercent: 2.4 },
            { id: 'fish_prawn', name: 'Coastal Tiger Prawn (Bagda)', marketHub: 'Balaramgadi Harbor', pricePerKgInr: 655, dailyChangePercent: -1.8 },
            { id: 'veg_potato', name: 'Desi Potato (Aloo)', marketHub: 'Motiganj Mandi', pricePerKgInr: 27, dailyChangePercent: -2.5 },
          ],
          beach: {
            location: 'Chandipur & Talasari Beach',
            windSpeedKmh: windKmh,
            ripCurrentRisk: windKmh >= 32 ? 'HIGH' : windKmh >= 20 ? 'MODERATE' : 'LOW',
            goldenHourMorning: '06:04 AM – 07:15 AM IST',
            goldenHourEvening: '04:20 PM – 05:18 PM IST',
          },
          outages: [
            { id: 'tpnodl_w14', utilityType: 'TPNODL Power', wardName: 'Ward 14 • OT Road', scheduleWindow: '09:30 AM – 11:30 AM', status: 'Planned Feeder Maintenance' },
            { id: 'bmc_water_w07', utilityType: 'BMC Water', wardName: 'Ward 7 & 8 • Motiganj', scheduleWindow: '06:00 AM – 08:30 AM', status: 'Normal Supply Active' },
          ],
          students: [
            { id: 'fmu_exam', title: 'FM University UG/PG Exam Form & Timetable', organization: 'Fakir Mohan University', daysRemaining: 6 },
            { id: 'bls_collectorate', title: 'Balasore Collectorate Recruitment Drive', organization: 'District Administration', daysRemaining: 11 },
          ],
          blood: [
            { bloodGroup: 'O+', unitsAvailable: 18, bankName: 'DHH Balasore Blood Bank' },
            { bloodGroup: 'O-', unitsAvailable: 3, bankName: 'DHH Balasore Blood Bank' },
          ],
          temples: [
            { id: 'tmp_remuna', name: 'Khirachora Gopinath, Remuna', bhogTimings: '12:00 PM & 08:30 PM', crowdLevel: 'Moderate (~15 min)' },
            { id: 'tmp_emami', name: 'Emami Jagannath Temple', bhogTimings: '07:00 PM Sandhya Alati', crowdLevel: 'Smooth (~5 min)' },
          ],
          fares: [
            { origin: 'Balasore Railway Station', destination: 'Chandipur Beach', distanceKm: 16.0, autoFareInr: '₹220 – ₹280', busFareInr: '₹25 – ₹30' },
            { origin: 'Balasore Railway Station', destination: 'Remuna', distanceKm: 9.5, autoFareInr: '₹120 – ₹160', busFareInr: '₹15 – ₹20' },
          ],
        };
        return sendJson(res, 200, {
          schemaVersion: '1.0.0',
          autoUpdateIntervalSeconds: 3600,
          module: moduleFilter,
          data: moduleFilter === 'all' ? suites : { [moduleFilter]: suites[moduleFilter] },
          generatedAt: new Date().toISOString(),
        });
      }

      // Auto-Updated Baleshwar 360 Pulse Pro Suite API (All 11 New Hyperlocal Features)
      if (req.method === 'GET' && reqUrl.pathname === '/api/v1/balasore/pulse-pro-suite') {
        const blockFilter = (reqUrl.searchParams.get('block') || 'sadar').trim().toLowerCase();
        const liveWeather = await weatherFetcher();
        const tempC = Number(liveWeather && liveWeather.temperatureC) || 30.0;
        const windKmh = Number(liveWeather && liveWeather.windSpeedKmh) || 13.5;

        const blocks = [
          { id: 'sadar', name: 'Balasore Sadar', gramPanchayats: 26, coastal: true },
          { id: 'remuna', name: 'Remuna', gramPanchayats: 27, coastal: false },
          { id: 'basta', name: 'Basta', gramPanchayats: 25, coastal: true },
          { id: 'bhograi', name: 'Bhograi', gramPanchayats: 50, coastal: true },
          { id: 'jaleswar', name: 'Jaleswar', gramPanchayats: 35, coastal: true },
          { id: 'soro', name: 'Soro', gramPanchayats: 24, coastal: false },
          { id: 'nilagiri', name: 'Nilagiri', gramPanchayats: 25, coastal: false },
          { id: 'bahanaga', name: 'Bahanaga', gramPanchayats: 21, coastal: true },
          { id: 'simulia', name: 'Simulia', gramPanchayats: 21, coastal: false },
          { id: 'khaira', name: 'Khaira', gramPanchayats: 37, coastal: false },
          { id: 'oupada', name: 'Oupada', gramPanchayats: 11, coastal: false },
          { id: 'baliapal', name: 'Baliapal', gramPanchayats: 28, coastal: true },
        ];
        const activeBlock = blocks.find((b) => b.id === blockFilter) || blocks[0];

        return sendJson(res, 200, {
          schemaVersion: '1.0.0',
          autoUpdateIntervalSeconds: 3600,
          activeBlock,
          modules: {
            morningBrief: {
              briefTimeIst: '06:30 AM',
              weatherSummary: `${Math.round(tempC)}°C • Wind ${Math.round(windKmh)} km/h`,
              safeWalkWindow: '07:15 AM – 10:45 AM & 04:10 PM – 05:50 PM',
              headlines: [
                'Chandipur receding-sea walk corridor active during morning and evening low tides.',
                `${activeBlock.name} Block civic & weather monitor running live.`,
                'Motiganj & Balaramgadi morning bazaar & fish arrivals steady.',
              ],
            },
            tpnodlFeeders: [
              { id: 'f_fmgolei', feeder: 'Fakir Mohan Golei 11kV', status: 'Scheduled', window: '09:00 AM – 11:00 AM' },
              { id: 'f_sahadev', feeder: 'Sahadevkhunta Town', status: 'Power Restored', window: 'Normal Supply' },
              { id: 'f_remuna', feeder: 'Remuna Golei', status: 'Scheduled', window: '10:30 AM – 12:00 PM' },
              { id: 'f_soro', feeder: 'Soro Urban', status: 'Power Restored', window: 'Restored 07:40 AM' },
              { id: 'f_jaleswar', feeder: 'Jaleswar Sub-Station', status: 'Scheduled', window: '02:00 PM – 03:30 PM' },
              { id: 'f_nilagiri', feeder: 'Nilagiri & Panchalingeswar', status: 'Power Restored', window: 'Normal Supply' },
            ],
            bazaarPrices: [
              { item: 'Chandipur Hilsa', market: 'Balaramgadi', priceInr: 1180, unit: '/kg' },
              { item: 'Tiger Prawn (Bagda)', market: 'Balaramgadi', priceInr: 640, unit: '/kg' },
              { item: 'Local Tomato', market: 'Motiganj', priceInr: 34, unit: '/kg' },
              { item: 'Pointed Gourd (Potala)', market: 'Nua Bazaar', priceInr: 58, unit: '/kg' },
              { item: 'Baleswari Swarna Rice', market: 'Station Square', priceInr: 44, unit: '/kg' },
            ],
            sunsetPhotoPlan: {
              goldenHourEvening: '04:28 PM – 05:28 PM',
              overlapScorePercent: 96,
              verdict: 'Prime Mirror-Seabed Reflection Window',
            },
            streetFoodTrail: [
              { name: 'Khirachora Remuna Khira', area: 'Remuna', priceRangeInr: '₹40 – ₹120', rating: 4.9 },
              { name: 'Station Square Chhena Gaja', area: 'Station Square', priceRangeInr: '₹20 – ₹180', rating: 4.8 },
              { name: 'Motiganj Dahi Bara Aloo Dum', area: 'Motiganj', priceRangeInr: '₹30 – ₹50', rating: 4.7 },
              { name: 'FM Golei Mudhi Mansa', area: 'Fakir Mohan Golei', priceRangeInr: '₹120 – ₹220', rating: 4.8 },
            ],
            localJobs: [
              { title: 'Production & QA Technician', zone: 'Somnathpur Industrial', type: 'Walk-In', daysLeft: 6 },
              { title: 'Staff Nurse Walk-In', zone: 'FM MCH', type: 'Walk-In', daysLeft: 8 },
              { title: 'OSSSC District Revenue Exam', zone: 'Odisha Govt', type: 'Govt Exam', daysLeft: 19 },
            ],
            communityBoard: [
              { category: 'Urgent Blood', title: 'O-Negative Blood Needed (2 Units)', location: 'FM MCH Blood Bank' },
              { category: 'Lost & Found', title: 'Found: Driving License near Station Square', location: 'Station Square' },
            ],
            blocks,
            heritagePassport: {
              totalStamps: 8,
              landmarks: [
                'Chandipur Beach', 'Panchalingeswar', 'Emami Jagannath', 'Khirochora Gopinath',
                'Kuldiha Sanctuary', 'Raibania Fort', 'Talasari Beach', 'Bhusandeswar Temple',
              ],
            },
            offlineEmergencyPack: {
              sheltersCount: 24,
              helplinesCount: 18,
              packSizeMb: 4.8,
              ready: true,
            },
          },
          generatedAt: new Date().toISOString(),
        });
      }

      // Mobile API Integration Module: Unified Daily Weather + Top Tourism Hotspots Bundle
      if (req.method === 'GET' && reqUrl.pathname === '/api/v1/mobile/balasore/bundle') {
        const category = reqUrl.searchParams.get('category') || null;
        const searchQuery = reqUrl.searchParams.get('q') || null;
        const rawLimit = reqUrl.searchParams.get('limit');
        const rawLat = reqUrl.searchParams.get('lat');
        const rawLon = reqUrl.searchParams.get('lon');
        const limit = rawLimit !== null ? Number(rawLimit) : 12;
        if (!Number.isFinite(limit) || limit < 1 || limit > 50) {
          return sendJson(res, 400, { error: 'limit must be a number between 1 and 50' });
        }
        const userLat = rawLat !== null && rawLat !== '' ? Number(rawLat) : null;
        const userLon = rawLon !== null && rawLon !== '' ? Number(rawLon) : null;
        if ((userLat !== null && !Number.isFinite(userLat)) || (userLon !== null && !Number.isFinite(userLon))) {
          return sendJson(res, 400, { error: 'lat and lon must be valid numeric coordinates' });
        }
        const payload = await buildMobileWeatherAndTourismPayload({
          weatherFetcher,
          tourismStore: store,
          category,
          searchQuery,
          limit,
          userLat,
          userLon,
        });
        return sendJson(res, 200, payload);
      }

      // Mobile API Integration Module: Normalized 7-Day Daily Weather Forecast for Balasore
      if (req.method === 'GET' && reqUrl.pathname === '/api/v1/mobile/balasore/weather/daily') {
        const rawWeather = await weatherFetcher();
        const normalizedWeather = normalizeMobileDailyWeather(rawWeather);
        return sendJson(res, 200, {
          schemaVersion: '1.0.0',
          targetConsumer: 'mobile-client-sdk',
          district: BALASORE_DISTRICT_META,
          weather: normalizedWeather,
          syncMetadata: {
            generatedAt: new Date().toISOString(),
            cacheTtlSeconds: 300,
          },
        });
      }

      // Mobile API Integration Module: Top Tourism Hotspots with Coordinates, GeoJSON & Details
      if (req.method === 'GET' && reqUrl.pathname === '/api/v1/mobile/balasore/tourism/hotspots') {
        const category = reqUrl.searchParams.get('category') || null;
        const searchQuery = reqUrl.searchParams.get('q') || null;
        const rawLimit = reqUrl.searchParams.get('limit');
        const rawLat = reqUrl.searchParams.get('lat');
        const rawLon = reqUrl.searchParams.get('lon');
        const limit = rawLimit !== null ? Number(rawLimit) : 12;
        if (!Number.isFinite(limit) || limit < 1 || limit > 50) {
          return sendJson(res, 400, { error: 'limit must be a number between 1 and 50' });
        }
        const userLat = rawLat !== null && rawLat !== '' ? Number(rawLat) : null;
        const userLon = rawLon !== null && rawLon !== '' ? Number(rawLon) : null;
        if ((userLat !== null && !Number.isFinite(userLat)) || (userLon !== null && !Number.isFinite(userLon))) {
          return sendJson(res, 400, { error: 'lat and lon must be valid numeric coordinates' });
        }
        const payload = await buildMobileWeatherAndTourismPayload({
          weatherFetcher,
          tourismStore: store,
          category,
          searchQuery,
          limit,
          userLat,
          userLon,
        });
        return sendJson(res, 200, {
          schemaVersion: payload.schemaVersion,
          targetConsumer: payload.targetConsumer,
          district: payload.district,
          tourismHotspots: payload.tourismHotspots,
          syncMetadata: payload.syncMetadata,
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/rss/balasore') {
        const category = reqUrl.searchParams.get('category') || 'ALL';
        const region = reqUrl.searchParams.get('region') || 'ALL';
        const q = reqUrl.searchParams.get('q') || '';
        const limit = reqUrl.searchParams.get('limit') || '20';
        const forceRefresh = reqUrl.searchParams.get('refresh') === '1';
        const rssPayload = await rssWeatherPush.getBalasoreRssNews({
          category,
          region,
          q,
          limit,
          forceRefresh,
        });
        return sendJson(res, 200, rssPayload);
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/architecture/rss-weather-push') {
        return sendJson(res, 200, rssWeatherPush.getArchitectureStatus());
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/alerts/expo-push/devices') {
        const devices = rssWeatherPush.listPushDevices();
        return sendJson(res, 200, { count: devices.length, devices });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/alerts/expo-push/register') {
        const body = await readJsonBody(req);
        const registered = rssWeatherPush.registerPushDevice(body);
        return sendJson(res, 201, {
          status: 'registered',
          device: registered,
        });
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/alerts/weather/evaluate-push') {
        const body = await readJsonBody(req);
        const result = await rssWeatherPush.evaluateOpenWeatherAndNotify({
          forceNotify: Boolean(body && body.forceNotify),
          weatherOverride: body && body.weatherOverride && typeof body.weatherOverride === 'object'
            ? body.weatherOverride
            : null,
        });
        return sendJson(res, 200, result);
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/firebase/sync/status') {
        return sendJson(res, 200, firebaseSync.getStatus());
      }

      if (req.method === 'POST' && reqUrl.pathname === '/api/firebase/sync/run') {
        const body = await readJsonBody(req);
        const runSummary = await firebaseSync.runSyncCycle({
          trigger: body && body.trigger ? String(body.trigger).slice(0, 60) : 'MANUAL_API_SYNC',
          bypassCache: body ? body.bypassCache !== false : true,
        });
        return sendJson(res, 200, {
          executed: true,
          run: runSummary,
          status: firebaseSync.getStatus(),
        });
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/firebase/synced-data') {
        const newsLimit = Number(reqUrl.searchParams.get('newsLimit') || 20);
        const alertLimit = Number(reqUrl.searchParams.get('alertLimit') || 10);
        return sendJson(res, 200, firebaseSync.getSyncedData({ newsLimit, alertLimit }));
      }

      if (req.method === 'GET' && reqUrl.pathname === '/api/dashboard/balasore') {
        const [weather, news, tides] = await Promise.all([
          weatherFetcher(),
          newsFetcher(),
          tidesFetcher(48),
        ]);
        const featured = store.listLocations({ limit: 4 }).locations;
        const tideAlertStatus = await tideAlerts.getStatus();
        return sendJson(res, 200, {
          city: 'Balasore, Odisha',
          weather,
          alertStatus: alerts.getStatus(),
          tideAlertStatus,
          tides,
          news,
          featuredLocations: featured,
          dailyScheduler: dailyUpdates.getSchedulerStatus(),
          firebaseSyncStatus: firebaseSync.getStatus(),
          generatedAt: new Date().toISOString(),
        });
      }

      if (await v1Platform.handleV1Request(req, res, reqUrl, sendJson, readJsonBody)) {
        return;
      }

      return sendJson(res, 404, { error: 'Not Found', path: reqUrl.pathname });
    } catch (error) {
      if (error && Number.isInteger(error.statusCode) && error.statusCode >= 400 && error.statusCode < 500) {
        const body = { error: error.message };
        if (Array.isArray(error.details) && error.details.length > 0) {
          body.details = error.details;
        }
        return sendJson(res, error.statusCode, body);
      }
      return sendJson(res, 502, {
        error: 'Upstream Balasore feed temporarily unavailable',
        detail: error.message,
      });
    }
  });

  server.on('close', () => {
    if (!tourismStore) {
      try {
        store.close();
      } catch (_) {}
    }
    if (!civicStore) {
      try {
        civic.close();
      } catch (_) {}
    }
    if (!mongoStore) {
      try {
        mongo.close();
      } catch (_) {}
    }
    if (!weatherAlertService) {
      try {
        alerts.close();
      } catch (_) {}
    }
    if (!tideAlertService) {
      try {
        tideAlerts.close();
      } catch (_) {}
    }
    if (!dailyUpdateService) {
      try {
        dailyUpdates.close();
      } catch (_) {}
    }
    try {
      hourlyPipeline.stopHourlyPipeline();
    } catch (_) {}
    if (!fourHourRunnerService) {
      try {
        fourHourRunner.close();
      } catch (_) {}
    } else {
      try {
        fourHourRunner.stop();
      } catch (_) {}
    }
    if (!rssWeatherPushService) {
      try {
        rssWeatherPush.close();
      } catch (_) {}
    } else {
      try {
        rssWeatherPush.stopSchedulers();
      } catch (_) {}
    }
    if (!firebaseSyncService) {
      try {
        firebaseSync.close();
      } catch (_) {}
    } else {
      try {
        firebaseSync.stopScheduler();
      } catch (_) {}
    }
    if (!v1PlatformService) {
      try {
        v1Platform.close();
      } catch (_) {}
    } else {
      try {
        v1Platform.stopSchedulers();
      } catch (_) {}
    }
  });

  return server;
}

if (require.main === module) {
  const port = Number(process.env.PORT || 3001);
  const dbPath = process.env.TOURISM_DB_PATH || path.join(__dirname, 'data', 'balasore_tourism.db');
  const civicDbPath = process.env.CIVIC_DB_PATH || path.join(__dirname, 'data', 'balasore_civic.db');
  const mongoDbPath = process.env.MONGO_CACHE_DB_PATH || path.join(__dirname, 'data', 'balasore_mongodb.db');
  const alertDbPath = process.env.ALERTS_DB_PATH || path.join(__dirname, 'data', 'balasore_alerts.db');
  const tideAlertDbPath = process.env.TIDE_ALERTS_DB_PATH || path.join(__dirname, 'data', 'balasore_tide_alerts.db');
  const dailyUpdateDbPath = process.env.DAILY_UPDATES_DB_PATH || path.join(__dirname, 'data', 'balasore_daily_updates.db');
  const updatesSqlDbPath = process.env.UPDATES_SQL_DB_PATH || path.join(__dirname, 'data', 'balasore_news_weather_updates.db');
  const rssPushDbPath = process.env.RSS_WEATHER_PUSH_DB_PATH || path.join(__dirname, 'data', 'balasore_rss_weather_push.db');
  const firebaseSyncDbPath = process.env.FIREBASE_SYNC_DB_PATH || path.join(__dirname, 'data', 'balasore_firebase_sync.db');
  const v1PlatformDbPath = process.env.V1_PLATFORM_DB_PATH || path.join(__dirname, 'data', 'balasore_v1_auto_platform.db');
  const persistentStore = createTourismStore({ dbPath });
  const persistentCivic = createCivicStore({ dbPath: civicDbPath });
  const persistentMongo = createMongoDataStore({ dbPath: mongoDbPath });
  const persistentAlerts = createWeatherAlertService({
    dbPath: alertDbPath,
    weatherFetcher: () => fetchLiveBalasoreWeather(fetch, { bypassCache: true }),
  });
  const persistentTideAlerts = createTideReminderService({
    dbPath: tideAlertDbPath,
    tidesFetcher: async (hours = 48, startDate = new Date()) => computeChandipur48hTides(startDate, hours),
  });
  const persistentDailyUpdates = createDailyUpdateService({
    dbPath: dailyUpdateDbPath,
    weatherFetcher: (opts) => fetchLiveBalasoreWeather(fetch, opts || { bypassCache: true }),
    newsFetcher: (opts) => fetchLiveBalasoreNews(fetch, opts || { bypassCache: true }),
    mongoStore: persistentMongo,
    weatherAlertService: persistentAlerts,
  });
  const persistentUpdatesDb = createNewsAndWeatherDbStore({ dbPath: updatesSqlDbPath });
  const persistentFourHourRunner = createFourHourTaskRunner({
    weatherFetcher: (opts) => fetchLiveBalasoreWeather(fetch, opts || { bypassCache: true }),
    newsFetcher: (opts) => fetchLiveBalasoreNews(fetch, opts || { bypassCache: true }),
    dbStore: persistentUpdatesDb,
    mongoStore: persistentMongo,
    weatherAlertService: persistentAlerts,
  });
  const persistentRssWeatherPush = createRssWeatherPushService({
    dbPath: rssPushDbPath,
    weatherFetcher: () => fetchLiveBalasoreWeather(fetch, { bypassCache: true }),
  });
  const persistentFirebaseSync = createFirebaseNewsWeatherSyncService({
    dbPath: firebaseSyncDbPath,
    newsFetcher: (opts) => fetchLiveBalasoreNews(fetch, opts || { bypassCache: true }),
    weatherFetcher: (opts) => fetchLiveBalasoreWeather(fetch, opts || { bypassCache: true }),
    mongoStore: persistentMongo,
  });
  const persistentV1Platform = createBalasoreV1AutoPlatform({
    dbPath: v1PlatformDbPath,
    autoStartSchedulers: false,
  });
  const server = createServer({
    tourismStore: persistentStore,
    civicStore: persistentCivic,
    mongoStore: persistentMongo,
    weatherAlertService: persistentAlerts,
    tideAlertService: persistentTideAlerts,
    dailyUpdateService: persistentDailyUpdates,
    fourHourRunnerService: persistentFourHourRunner,
    rssWeatherPushService: persistentRssWeatherPush,
    firebaseSyncService: persistentFirebaseSync,
    v1PlatformService: persistentV1Platform,
    autoStartWeatherMonitor: true,
    autoStartTideMonitor: true,
    autoStartDailyScheduler: true,
    autoStartHourlyPipeline: true,
    autoStartFourHourRunner: true,
    autoStartRssWeatherPush: true,
    autoStartFirebaseSync: true,
    autoStartV1Platform: true,
  });
  server.on('close', () => {
    persistentStore.close();
    persistentCivic.close();
    persistentMongo.close();
    persistentAlerts.close();
    persistentTideAlerts.close();
    persistentDailyUpdates.close();
    persistentFourHourRunner.stop();
    persistentUpdatesDb.close();
    persistentRssWeatherPush.close();
    persistentFirebaseSync.close();
    persistentV1Platform.close();
  });
  server.listen(port, () => {
    console.log(`Balasore Real-Time News & Weather Node.js service listening on port ${port} (DB: ${dbPath})`);
  });
}

module.exports = {
  BALASORE_LAT,
  BALASORE_LON,
  CHANDIPUR_LAT,
  CHANDIPUR_LON,
  TOURISM_LOCATIONS,
  VALID_TOURISM_CATEGORIES,
  TOURISM_CATEGORY_TAXONOMY,
  VALID_CIVIC_CATEGORIES,
  VALID_CIVIC_STATUSES,
  VALID_CHANNELS,
  VALID_SEVERITIES,
  VALID_TIDE_TYPES,
  BALASORE_NEWS_SOURCES,
  NEWS_SECTIONS,
  detectBalasoreBlock,
  classifyNewsCategory,
  classifyBalasoreNewsSection,
  computeRegionalCurationMetadata,
  curateRegionalBalasoreNews,
  normalizeNewsCategoryKey,
  filterNewsByCategory,
  parseGoogleNewsRss,
  parseRssFeedXml,
  scrapeBalasoreHtmlHeadlines,
  summarizeSectionCounts,
  aggregateBalasoreRealTimeNews,
  evaluateSevereWeatherAlert,
  evaluateBalasoreWeatherWarnings,
  normalizeOwmOfficialAlerts,
  fetchOpenWeatherMapOneCallAlerts,
  validateSafeWebhookUrl,
  validateSubscriptionInput,
  validateTideSubscriptionInput,
  evaluateChandipurTideReminders,
  createTideReminderService,
  aggregateOwmForecastDays,
  fetchOpenWeatherMapBalasore,
  createWeatherAlertService,
  degreesToCardinal,
  buildSevenDayForecastFromDaily,
  computeChandipur48hTides,
  computeChandipurSolarWindows,
  buildSeabedWalkPlanner,
  buildSmartItinerary,
  filterTourismLocations,
  validateLocationInput,
  validateCivicReportInput,
  haversineDistanceKm,
  haversineDistanceMeters,
  HERITAGE_GEOFENCE_RADIUS_METERS,
  evaluateHeritageGeofences,
  createTourismStore,
  createCivicStore,
  createMongoDataStore,
  createHourlyDataPipeline,
  BALASORE_BUS_HUBS,
  searchBalasoreBusSchedules,
  listBalasoreEvents,
  fetchLiveBalasoreWeather,
  fetchLiveBalasoreNews,
  parseRssFeedXmlSafe,
  parseOpenWeatherMapPayload,
  organizeDailyUpdatePayload,
  getIstDateKey,
  computeNextDailyRunIso,
  createDailyUpdateService,
  DEFAULT_DAILY_CRON_EXPRESSION,
  DEFAULT_HOURLY_CRON_EXPRESSION,
  DEFAULT_HOURLY_INTERVAL_MS,
  TOURISM_HOTSPOTS_MONGO_SCHEMA,
  DAILY_NEWS_WEATHER_MONGO_SCHEMA,
  NEWS_ARTICLES_MONGO_SCHEMA,
  WEATHER_ALERTS_MONGO_SCHEMA,
  HOURLY_PIPELINE_LOGS_MONGO_SCHEMA,
  parseCronScheduleExpression,
  formatAsTourismHotspotDocument,
  formatTourismHotspotsListResponse,
  registerMongooseModels,
  getMongoArchitectureSpec,
  BALASORE_DISTRICT_META,
  computeDailyTourismWeatherSuitability,
  normalizeMobileDailyWeather,
  normalizeMobileTourismHotspot,
  buildMobileWeatherAndTourismPayload,
  FOUR_HOURS_MS,
  FOUR_HOUR_CRON_EXPRESSION,
  createNewsAndWeatherDbStore,
  createFourHourTaskRunner,
  SCRAPED_NEWS_SCHEMA,
  BALASORE_PORTAL_SOURCES,
  scrapePortalHtmlWithCheerio,
  normalizeToScrapedSchema,
  createCheerioBalasoreNewsService,
  ALLOWED_RSS_HOSTS,
  BALASORE_RSS_FEEDS,
  VALID_PUSH_PLATFORMS,
  ALLOWED_REGION_BLOCKS,
  validateAllowlistedRssFeedUrl,
  validatePushDeviceRegistration,
  getBackendArchitectureBlueprint,
  createRssWeatherPushService,
  FIREBASE_PROJECT_ID,
  FIREBASE_DATABASE_ID,
  FCM_WEATHER_TOPIC,
  formatNewsForFirestore,
  formatWeatherSnapshotForFirestore,
  formatWeatherAlertsForFirestore,
  createFirebaseNewsWeatherSyncService,
  BALASORE_ANCHOR_ZONES,
  BALASORE_V1_RSS_SOURCES,
  VALID_TOURISM_SPOT_CATEGORIES,
  VALID_TOURISM_SPOT_STATUSES,
  SEED_TOURISM_SPOTS,
  createBalasoreV1AutoPlatform,
  createServer,
};
