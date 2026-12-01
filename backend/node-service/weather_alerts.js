'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { URL } = require('node:url');
const { DatabaseSync } = require('node:sqlite');

const BALASORE_LAT = 21.4934;
const BALASORE_LON = 86.9135;

const VALID_CHANNELS = Object.freeze(['SSE', 'FCM', 'WEBHOOK']);
const VALID_SEVERITIES = Object.freeze(['WARNING', 'URGENT', 'CRITICAL']);
const SEVERITY_RANK = Object.freeze({
  NORMAL: 0,
  WARNING: 1,
  URGENT: 2,
  CRITICAL: 3,
});

const COMPASS_16 = ['N', 'NNE', 'NE', 'ENE', 'E', 'ESE', 'SE', 'SSE', 'S', 'SSW', 'SW', 'WSW', 'W', 'WNW', 'NW', 'NNW'];

function degreesToCardinal(deg) {
  const num = Number(deg);
  if (!Number.isFinite(num)) return 'SE';
  const normalized = ((num % 360) + 360) % 360;
  return COMPASS_16[Math.round(normalized / 22.5) % 16];
}

function mapOwmIdToWmo(owmId) {
  const id = Number(owmId);
  if (!Number.isFinite(id)) return 1;
  if (id >= 200 && id < 300) return 95; // Thunderstorm
  if (id >= 300 && id < 400) return 53; // Drizzle
  if (id === 502 || id === 503 || id === 504 || id === 522 || id === 531) return 82; // Heavy rain
  if (id >= 500 && id < 600) return 61; // Rain showers
  if (id >= 700 && id < 780) return 45; // Mist / fog
  if (id === 781) return 99; // Tornado / extreme squall
  if (id === 800) return 0; // Clear
  return 2; // Partly cloudy / overcast
}

function owmIdToIconKey(owmId) {
  const wmo = mapOwmIdToWmo(owmId);
  if (wmo === 0) return 'clear';
  if (wmo <= 3) return 'partly_cloudy';
  if (wmo <= 48) return 'fog';
  if (wmo <= 67) return 'rain';
  if (wmo <= 82) return 'heavy_rain';
  if (wmo >= 95) return 'storm';
  return 'partly_cloudy';
}

function isPrivateOrLocalHostname(hostname) {
  const host = String(hostname || '').trim().toLowerCase().replace(/^\[|\]$/g, '');
  if (!host) return true;
  if (host === 'localhost' || host.endsWith('.localhost') || host.endsWith('.local') || host === '::1' || host === '0.0.0.0') {
    return true;
  }
  // Reject bare internal hostnames (no dot) and pure decimal/hex IP encodings
  if (!host.includes('.') && !host.includes(':')) {
    return true;
  }
  if (/^(0x[0-9a-f]+|\d+)$/i.test(host)) {
    return true;
  }
  // IPv4 literal private / loopback / link-local / CGNAT checks
  const ipv4Match = host.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (ipv4Match) {
    const [a, b] = [Number(ipv4Match[1]), Number(ipv4Match[2])];
    if (a === 10 || a === 127 || a === 0) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
  }
  // IPv6 unique local / link-local
  if (/^(fc|fd|fe80|::ffff:127\.|::ffff:10\.|::ffff:192\.168\.|::ffff:169\.254\.)/i.test(host)) {
    return true;
  }
  return false;
}

function validateSafeWebhookUrl(rawUrl) {
  const trimmed = String(rawUrl || '').trim();
  if (!trimmed || trimmed.length > 500) {
    return { ok: false, error: 'webhookUrl must be a valid HTTPS URL (max 500 chars)' };
  }
  let parsed;
  try {
    parsed = new URL(trimmed);
  } catch (_) {
    return { ok: false, error: 'webhookUrl is not a valid URL' };
  }
  if (parsed.protocol !== 'https:') {
    return { ok: false, error: 'webhookUrl must use https:// protocol' };
  }
  if (parsed.username || parsed.password) {
    return { ok: false, error: 'webhookUrl must not include embedded credentials' };
  }
  if (isPrivateOrLocalHostname(parsed.hostname)) {
    return { ok: false, error: 'webhookUrl cannot target private, loopback, or link-local hosts' };
  }
  return { ok: true, url: parsed.href };
}

function validateSubscriptionInput(input) {
  const errors = [];
  const raw = input && typeof input === 'object' ? input : {};
  const channel = String(raw.channel || 'SSE').trim().toUpperCase();
  if (!VALID_CHANNELS.includes(channel)) {
    errors.push(`channel must be one of: ${VALID_CHANNELS.join(', ')}`);
  }

  const subscriberName = String(raw.subscriberName || 'Balasore Resident').trim().slice(0, 80) || 'Balasore Resident';
  const minSeverity = String(raw.minSeverity || 'WARNING').trim().toUpperCase();
  if (!VALID_SEVERITIES.includes(minSeverity)) {
    errors.push(`minSeverity must be one of: ${VALID_SEVERITIES.join(', ')}`);
  }

  const rainThreshold = raw.rainThresholdMmH == null || raw.rainThresholdMmH === ''
    ? 15.0
    : Number(raw.rainThresholdMmH);
  if (!Number.isFinite(rainThreshold) || rainThreshold < 1 || rainThreshold > 250) {
    errors.push('rainThresholdMmH must be a number between 1 and 250');
  }

  let deviceToken = '';
  let webhookUrl = '';
  if (channel === 'FCM') {
    deviceToken = String(raw.deviceToken || '').trim();
    if (deviceToken.length < 16 || deviceToken.length > 512) {
      errors.push('deviceToken is required for FCM subscriptions (16-512 chars)');
    }
  } else if (channel === 'WEBHOOK') {
    const urlCheck = validateSafeWebhookUrl(raw.webhookUrl);
    if (!urlCheck.ok) {
      errors.push(urlCheck.error);
    } else {
      webhookUrl = urlCheck.url;
    }
  }

  if (errors.length > 0) {
    return { ok: false, errors };
  }

  return {
    ok: true,
    data: {
      subscriberName,
      channel,
      deviceToken,
      webhookUrl,
      minSeverity,
      rainThresholdMmH: Number(rainThreshold.toFixed(1)),
    },
  };
}

/**
 * Evaluates Balasore weather readings for severe weather and heavy rainfall warnings.
 * Combines OpenWeatherMap condition IDs, WMO codes, rainfall rates (mm/h & 3h),
 * upcoming forecast rain intensity, coastal wind speeds, and heatwave thresholds.
 */
function evaluateBalasoreWeatherWarnings({
  temperatureC = 30,
  windSpeedKmh = 12,
  windGustsKmh = 16,
  weatherCode = 1,
  owmWeatherId = null,
  rainfall1hMm = 0,
  rainfall3hMm = 0,
  forecastNext6hRainMm = 0,
  rainThresholdMmH = 15,
} = {}) {
  const temp = Number(temperatureC) || 0;
  const wind = Number(windSpeedKmh) || 0;
  const gusts = Number(windGustsKmh) || wind;
  const wmo = Number(weatherCode) || 0;
  const owmId = owmWeatherId != null ? Number(owmWeatherId) : null;
  const rain1h = Math.max(0, Number(rainfall1hMm) || 0);
  const rain3h = Math.max(0, Number(rainfall3hMm) || 0);
  const rain6h = Math.max(0, Number(forecastNext6hRainMm) || 0);
  const threshold = Math.max(1, Number(rainThresholdMmH) || 15);

  const triggers = [];

  // 1. Severe Thunderstorm / Cyclone Squall
  const isThunderstorm = wmo >= 95 || (owmId != null && ((owmId >= 200 && owmId < 300) || owmId === 781));
  if (isThunderstorm || wind >= 60 || gusts >= 75) {
    triggers.push({
      severity: 'CRITICAL',
      category: 'SEVERE_WEATHER',
      title: 'Severe Thunderstorm / Coastal Squall Warning',
      advisory: `Hazardous storm conditions over Balasore (${Math.round(wind)} km/h winds, gusts ${Math.round(gusts)} km/h). Avoid Chandipur coast and open areas.`,
    });
  }

  // 2. Heavy / Extreme Rainfall Warning
  const isExtremeRain = rain1h >= 35 || rain3h >= 75 || owmId === 503 || owmId === 504;
  const isHeavyRain =
    isExtremeRain ||
    rain1h >= threshold ||
    rain3h >= threshold * 2.2 ||
    rain6h >= threshold * 2.8 ||
    owmId === 502 ||
    owmId === 522 ||
    owmId === 531 ||
    wmo === 65 ||
    wmo === 81 ||
    wmo === 82;

  if (isHeavyRain) {
    const observedText = rain1h > 0
      ? `${rain1h.toFixed(1)} mm/h`
      : rain3h > 0
      ? `${rain3h.toFixed(1)} mm in 3h`
      : rain6h > 0
      ? `${rain6h.toFixed(1)} mm expected in next 6h`
      : 'intense coastal downpour';
    triggers.push({
      severity: isExtremeRain ? 'CRITICAL' : 'WARNING',
      category: 'HEAVY_RAINFALL',
      title: isExtremeRain ? 'Extreme Heavy Rainfall & Flash Flood Alert' : 'Heavy Rainfall Warning for Balasore',
      advisory: `Heavy rainfall detected over Balasore (${observedText}). Expect waterlogging in low-lying wards and watch Budhabalanga & Subarnarekha levels.`,
    });
  }

  // 3. High Coastal Wind Advisory
  if (wind >= 45 && wind < 60) {
    triggers.push({
      severity: 'WARNING',
      category: 'HIGH_WIND',
      title: 'High Coastal Wind Advisory',
      advisory: `Gusty coastal winds (${Math.round(wind)} km/h) along Chandipur & Balaramgadi. Small fishing boats advised to stay ashore.`,
    });
  }

  // 4. Balasore Heatwave Warning
  if (temp >= 40) {
    triggers.push({
      severity: 'URGENT',
      category: 'HEATWAVE',
      title: 'Balasore Heatwave Warning',
      advisory: `Extreme temperature (${temp.toFixed(1)}°C) recorded in Balasore. Avoid midday exposure and stay hydrated.`,
    });
  }

  if (triggers.length === 0) {
    return {
      isSevere: false,
      level: 'NORMAL',
      category: 'NORMAL',
      title: 'Normal Coastal Conditions',
      advisory: 'No severe weather or heavy rainfall warnings active for Balasore.',
      rainfall1hMm: Number(rain1h.toFixed(1)),
      rainfall3hMm: Number(rain3h.toFixed(1)),
      forecastNext6hRainMm: Number(rain6h.toFixed(1)),
      triggers: [],
      fingerprint: null,
    };
  }

  // Pick highest-severity trigger as primary headline while keeping all triggers
  triggers.sort((a, b) => SEVERITY_RANK[b.severity] - SEVERITY_RANK[a.severity]);
  const primary = triggers[0];
  const combinedAdvisory = triggers.length > 1
    ? `${primary.advisory} Also active: ${triggers.slice(1).map((t) => t.title).join(', ')}.`
    : primary.advisory;
  const fingerprint = `${primary.category}:${primary.severity}:${triggers.map((t) => t.category).sort().join('+')}`;

  return {
    isSevere: true,
    level: primary.severity,
    category: primary.category,
    title: primary.title,
    advisory: combinedAdvisory,
    rainfall1hMm: Number(rain1h.toFixed(1)),
    rainfall3hMm: Number(rain3h.toFixed(1)),
    forecastNext6hRainMm: Number(rain6h.toFixed(1)),
    triggers,
    fingerprint,
  };
}

/**
 * Aggregates OpenWeatherMap 5-day / 3-hour forecast slots into daily summaries
 * compatible with the Weather Details card and severe rainfall forecasting.
 */
function aggregateOwmForecastDays(forecastJson, fallback = {}) {
  const list = Array.isArray(forecastJson?.list) ? forecastJson.list : [];
  if (!list.length) return { days: [], next6hRainMm: 0 };

  const next6hRainMm = list.slice(0, 2).reduce((sum, slot) => sum + (Number(slot?.rain?.['3h']) || 0), 0);
  const byDate = new Map();

  for (const slot of list) {
    const dtMs = Number(slot.dt) ? Number(slot.dt) * 1000 : Date.parse(slot.dt_txt || '');
    if (!Number.isFinite(dtMs)) continue;
    // Shift to IST (UTC+05:30) for day grouping
    const ist = new Date(dtMs + 5.5 * 3600000);
    const isoDate = ist.toISOString().slice(0, 10);
    if (!byDate.has(isoDate)) byDate.set(isoDate, []);
    byDate.get(isoDate).push(slot);
  }

  const weekdays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const days = [];
  let idx = 0;

  for (const [isoDate, slots] of byDate.entries()) {
    if (days.length >= 7) break;
    const parsed = new Date(`${isoDate}T00:00:00Z`);
    const tempsMax = slots.map((s) => Number(s.main?.temp_max ?? s.main?.temp ?? fallback.temperatureC ?? 30));
    const tempsMin = slots.map((s) => Number(s.main?.temp_min ?? s.main?.temp ?? fallback.temperatureC ?? 24));
    const hums = slots.map((s) => Number(s.main?.humidity ?? fallback.humidityPercent ?? 74));
    const winds = slots.map((s) => Number(s.wind?.speed ?? 3) * 3.6);
    const pops = slots.map((s) => Math.round((Number(s.pop) || 0) * 100));
    const rainTotal = slots.reduce((sum, s) => sum + (Number(s.rain?.['3h']) || 0), 0);
    const midSlot = slots[Math.floor(slots.length / 2)] || slots[0];
    const condObj = midSlot?.weather?.[0] || {};
    const owmId = Number(condObj.id ?? 801);
    const windDeg = ((Math.round(Number(midSlot?.wind?.deg ?? fallback.windDirectionDeg ?? 135)) % 360) + 360) % 360;

    days.push({
      date: isoDate,
      dayName: idx === 0 ? 'Today' : weekdays[parsed.getUTCDay()],
      shortDate: `${months[parsed.getUTCMonth()]} ${parsed.getUTCDate()}`,
      isToday: idx === 0,
      weatherCode: mapOwmIdToWmo(owmId),
      owmWeatherId: owmId,
      condition: condObj.description
        ? condObj.description.replace(/\b\w/g, (c) => c.toUpperCase())
        : 'Partly Cloudy',
      iconKey: owmIdToIconKey(owmId),
      tempMaxC: Number(Math.max(...tempsMax).toFixed(1)),
      tempMinC: Number(Math.min(...tempsMin).toFixed(1)),
      precipProbabilityPercent: Math.max(0, Math.min(100, Math.max(...pops))),
      rainfallTotalMm: Number(rainTotal.toFixed(1)),
      humidityPercent: Math.round(hums.reduce((a, b) => a + b, 0) / hums.length),
      windSpeedMaxKmh: Number(Math.max(...winds).toFixed(1)),
      windDirectionDeg: windDeg,
      windDirectionCardinal: degreesToCardinal(windDeg),
      uvIndexMax: 6.5,
    });
    idx += 1;
  }

  return { days, next6hRainMm: Number(next6hRainMm.toFixed(1)) };
}

/**
 * Normalizes official OpenWeatherMap One Call `alerts[]` bulletins (IMD / NDMA advisories)
 * for the Balasore coastal region.
 */
function normalizeOwmOfficialAlerts(rawAlerts = []) {
  if (!Array.isArray(rawAlerts) || rawAlerts.length === 0) return [];
  return rawAlerts
    .filter((item) => item && (item.event || item.description))
    .map((item, idx) => {
      const eventName = String(item.event || 'Severe Weather Alert').trim();
      const description = String(item.description || eventName).trim();
      const lower = `${eventName} ${description}`.toLowerCase();
      let severity = 'WARNING';
      if (/\b(cyclone|red\s+alert|extremely\s+severe|emergency|tornado|evacuate)\b/i.test(lower)) {
        severity = 'CRITICAL';
      } else if (/\b(orange\s+alert|heatwave|thunderstorm|squall|flood|gale)\b/i.test(lower)) {
        severity = 'URGENT';
      }
      let category = 'ADVISORY';
      if (/\b(cyclone|storm|squall|thunderstorm|lightning)\b/i.test(lower)) category = 'SEVERE_WEATHER';
      else if (/\b(rain|flood|downpour)\b/i.test(lower)) category = 'HEAVY_RAINFALL';
      else if (/\b(wind|gale)\b/i.test(lower)) category = 'HIGH_WIND';
      else if (/\b(heat)\b/i.test(lower)) category = 'HEATWAVE';

      const startEpoch = Number(item.start);
      const endEpoch = Number(item.end);
      return {
        id: `owm_official_${idx}_${crypto.createHash('sha1').update(`${eventName}:${startEpoch || 0}`).digest('hex').slice(0, 8)}`,
        sourceType: 'OWM_OFFICIAL_ALERT',
        senderName: String(item.sender_name || 'India Meteorological Department (OWM)').trim(),
        event: eventName,
        severity,
        category,
        title: eventName,
        advisory: description.slice(0, 420),
        tags: Array.isArray(item.tags) ? item.tags : [],
        startsAt: Number.isFinite(startEpoch) && startEpoch > 0 ? new Date(startEpoch * 1000).toISOString() : null,
        endsAt: Number.isFinite(endEpoch) && endEpoch > 0 ? new Date(endEpoch * 1000).toISOString() : null,
      };
    });
}

async function fetchOpenWeatherMapOneCallAlerts({
  apiKey = (process.env.OPENWEATHERMAP_API_KEY || '').trim(),
  fetchImpl = fetch,
  lat = BALASORE_LAT,
  lon = BALASORE_LON,
} = {}) {
  if (!apiKey || apiKey === 'YOUR_OPENWEATHERMAP_API_KEY') {
    return [];
  }
  const oneCallUrl =
    `https://api.openweathermap.org/data/3.0/onecall?lat=${lat}&lon=${lon}` +
    `&exclude=minutely,hourly,daily&units=metric&appid=${encodeURIComponent(apiKey)}`;
  try {
    const res = await fetchImpl(oneCallUrl);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return normalizeOwmOfficialAlerts(json?.alerts);
  } catch (_) {
    return [];
  }
}

/**
 * Fetches live Balasore weather & 5-day/3-hour rainfall forecast from OpenWeatherMap API
 * using OPENWEATHERMAP_API_KEY from server-side environment, plus optional official One Call alerts.
 */
async function fetchOpenWeatherMapBalasore({
  apiKey = (process.env.OPENWEATHERMAP_API_KEY || '').trim(),
  fetchImpl = fetch,
  supplementalDailyBuilder = null,
  includeOneCallAlerts = true,
} = {}) {
  if (!apiKey || apiKey === 'YOUR_OPENWEATHERMAP_API_KEY') {
    throw new Error('OPENWEATHERMAP_API_KEY is not configured');
  }

  const currentUrl =
    `https://api.openweathermap.org/data/2.5/weather?lat=${BALASORE_LAT}&lon=${BALASORE_LON}` +
    `&units=metric&appid=${encodeURIComponent(apiKey)}`;
  const forecastUrl =
    `https://api.openweathermap.org/data/2.5/forecast?lat=${BALASORE_LAT}&lon=${BALASORE_LON}` +
    `&units=metric&appid=${encodeURIComponent(apiKey)}`;

  const [curRes, fcRes, officialAlerts] = await Promise.all([
    fetchImpl(currentUrl),
    fetchImpl(forecastUrl).catch(() => null),
    includeOneCallAlerts ? fetchOpenWeatherMapOneCallAlerts({ apiKey, fetchImpl }) : Promise.resolve([]),
  ]);

  if (!curRes.ok) {
    throw new Error(`OpenWeatherMap current API HTTP ${curRes.status}`);
  }
  const curJson = await curRes.json();
  const fcJson = fcRes && fcRes.ok ? await fcRes.json().catch(() => null) : null;

  const tempC = Number(curJson.main?.temp ?? 30);
  const feelsLikeC = Number(curJson.main?.feels_like ?? tempC);
  const humidityPercent = Number(curJson.main?.humidity ?? 74);
  const windSpeedKmh = Number(((Number(curJson.wind?.speed ?? 0)) * 3.6).toFixed(1));
  const windGustsKmh = curJson.wind?.gust != null
    ? Number((Number(curJson.wind.gust) * 3.6).toFixed(1))
    : Number((windSpeedKmh * 1.25).toFixed(1));
  const windDirRaw = Number(curJson.wind?.deg ?? 135);
  const windDirectionDeg = Number.isFinite(windDirRaw) ? ((Math.round(windDirRaw) % 360) + 360) % 360 : 135;
  const owmId = Number(curJson.weather?.[0]?.id ?? 800);
  const wmoCode = mapOwmIdToWmo(owmId);
  const rainfall1hMm = Number(curJson.rain?.['1h'] ?? 0);
  const rainfall3hMm = Number(curJson.rain?.['3h'] ?? 0);

  const { days: owmDays, next6hRainMm } = aggregateOwmForecastDays(fcJson, {
    temperatureC: tempC,
    humidityPercent,
    windDirectionDeg,
  });

  let dailyForecast = owmDays;
  if (dailyForecast.length < 7 && typeof supplementalDailyBuilder === 'function') {
    try {
      const extraDays = await supplementalDailyBuilder({
        temperatureC: tempC,
        humidityPercent,
        windSpeedKmh,
        windDirectionDeg,
      });
      if (Array.isArray(extraDays) && extraDays.length > dailyForecast.length) {
        // Merge OWM days first, extend to 7 days with Open-Meteo daily forecast
        const seenDates = new Set(dailyForecast.map((d) => d.date));
        for (const d of extraDays) {
          if (dailyForecast.length >= 7) break;
          if (!seenDates.has(d.date)) {
            dailyForecast.push(d);
            seenDates.add(d.date);
          }
        }
      }
    } catch (_) {}
  }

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

  if (Array.isArray(officialAlerts) && officialAlerts.length > 0) {
    alert.officialAlerts = officialAlerts;
    const highestOfficial = [...officialAlerts].sort(
      (a, b) => (SEVERITY_RANK[b.severity] || 1) - (SEVERITY_RANK[a.severity] || 1)
    )[0];
    if (!alert.isSevere || (SEVERITY_RANK[highestOfficial.severity] || 1) > (SEVERITY_RANK[alert.level] || 0)) {
      alert.isSevere = true;
      alert.level = highestOfficial.severity;
      alert.category = highestOfficial.category;
      alert.title = highestOfficial.title;
      alert.advisory = highestOfficial.advisory;
      alert.fingerprint = `OWM_OFFICIAL:${highestOfficial.category}:${highestOfficial.severity}`;
    }
  } else {
    alert.officialAlerts = [];
  }

  return {
    location: curJson.name ? `${curJson.name}, Odisha` : 'Balasore, Odisha',
    coordinates: { lat: BALASORE_LAT, lon: BALASORE_LON },
    provider: 'OpenWeatherMap Live API',
    temperatureC: Number(tempC.toFixed(1)),
    feelsLikeC: Number(feelsLikeC.toFixed(1)),
    humidityPercent,
    windSpeedKmh,
    windGustsKmh,
    windDirectionDeg,
    windDirectionCardinal: degreesToCardinal(windDirectionDeg),
    pressureHpa: Number(curJson.main?.pressure ?? 1012),
    visibilityMeters: Number(curJson.visibility ?? 10000),
    cloudsPercent: Number(curJson.clouds?.all ?? 20),
    rainfall1hMm: Number(rainfall1hMm.toFixed(1)),
    rainfall3hMm: Number(rainfall3hMm.toFixed(1)),
    forecastNext6hRainMm: next6hRainMm,
    uvIndexMax: dailyForecast[0]?.uvIndexMax ?? 6.5,
    weatherCode: wmoCode,
    owmWeatherId: owmId,
    iconKey: owmIdToIconKey(owmId),
    condition: curJson.weather?.[0]?.description
      ? String(curJson.weather[0].description).replace(/\b\w/g, (c) => c.toUpperCase())
      : 'Coastal Breeze',
    alert,
    hourlyPreview: (fcJson?.list || []).slice(0, 8).map((slot) => ({
      time: slot.dt_txt || new Date((slot.dt || 0) * 1000).toISOString(),
      temperatureC: Number((slot.main?.temp ?? tempC).toFixed(1)),
      windSpeedKmh: Number(((slot.wind?.speed ?? 0) * 3.6).toFixed(1)),
      rain3hMm: Number(slot.rain?.['3h'] ?? 0),
      popPercent: Math.round((Number(slot.pop) || 0) * 100),
    })),
    dailyForecast,
    fetchedAt: new Date().toISOString(),
  };
}

function redactSubscriptionRow(row) {
  return {
    id: row.id,
    subscriberName: row.subscriber_name,
    channel: row.channel,
    targetPreview:
      row.channel === 'FCM'
        ? `${row.device_token.slice(0, 6)}…${row.device_token.slice(-4)}`
        : row.channel === 'WEBHOOK'
        ? (() => {
            try {
              const u = new URL(row.webhook_url);
              return `${u.origin}${u.pathname.slice(0, 24)}`;
            } catch (_) {
              return 'https://***';
            }
          })()
        : 'Live Browser / SSE Stream',
    minSeverity: row.min_severity,
    rainThresholdMmH: Number(row.rain_threshold_mm_h),
    active: Boolean(row.active),
    createdAt: row.created_at,
  };
}

/**
 * Automated severe weather & heavy rainfall push notification engine.
 * Stores push subscriptions & dispatch audit log in SQLite, pushes via SSE,
 * FCM (when FCM_SERVER_KEY is configured), and HTTPS webhooks.
 */
function createWeatherAlertService({
  dbPath = ':memory:',
  weatherFetcher,
  fetchImpl = fetch,
  cooldownMs = 30 * 60 * 1000,
  fcmServerKey = () => (process.env.FCM_SERVER_KEY || '').trim(),
} = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  const schemaSql = fs.readFileSync(path.join(__dirname, 'schema', 'weather_alerts.sql'), 'utf8');
  db.exec(schemaSql);

  const sseClients = new Set();
  let monitorTimer = null;
  let lastCheckResult = null;
  let lastCheckedAt = null;
  let totalChecks = 0;

  const insertSubStmt = db.prepare(`
    INSERT INTO weather_alert_subscriptions (
      id, subscriber_name, channel, device_token, webhook_url, min_severity, rain_threshold_mm_h, active, created_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?)
  `);
  const listSubsStmt = db.prepare(`
    SELECT * FROM weather_alert_subscriptions WHERE active = 1 ORDER BY created_at DESC
  `);
  const deleteSubStmt = db.prepare(`
    DELETE FROM weather_alert_subscriptions WHERE id = ?
  `);
  const insertHistoryStmt = db.prepare(`
    INSERT INTO weather_alert_history (
      id, alert_fingerprint, severity, category, title, message,
      temperature_c, rainfall_mm_h, wind_speed_kmh, provider,
      recipients_notified, delivery_summary_json, triggered_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const recentFingerprintStmt = db.prepare(`
    SELECT triggered_at FROM weather_alert_history
    WHERE alert_fingerprint = ?
    ORDER BY triggered_at DESC
    LIMIT 1
  `);
  const listHistoryStmt = db.prepare(`
    SELECT * FROM weather_alert_history ORDER BY triggered_at DESC LIMIT ?
  `);

  function addSubscription(input) {
    const check = validateSubscriptionInput(input);
    if (!check.ok) {
      const err = new Error('Invalid weather alert subscription');
      err.statusCode = 400;
      err.details = check.errors;
      throw err;
    }
    const id = `sub_${crypto.randomBytes(6).toString('hex')}`;
    const createdAt = new Date().toISOString();
    const d = check.data;
    insertSubStmt.run(
      id,
      d.subscriberName,
      d.channel,
      d.deviceToken,
      d.webhookUrl,
      d.minSeverity,
      d.rainThresholdMmH,
      createdAt
    );
    return redactSubscriptionRow({
      id,
      subscriber_name: d.subscriberName,
      channel: d.channel,
      device_token: d.deviceToken,
      webhook_url: d.webhookUrl,
      min_severity: d.minSeverity,
      rain_threshold_mm_h: d.rainThresholdMmH,
      active: 1,
      created_at: createdAt,
    });
  }

  function listSubscriptions() {
    return listSubsStmt.all().map(redactSubscriptionRow);
  }

  function removeSubscription(id) {
    const res = deleteSubStmt.run(String(id || ''));
    return Number(res.changes || 0) > 0;
  }

  function getHistory(limit = 20) {
    const capped = Math.max(1, Math.min(100, Math.round(Number(limit) || 20)));
    return listHistoryStmt.all(capped).map((row) => {
      let deliverySummary = {};
      try {
        deliverySummary = JSON.parse(row.delivery_summary_json || '{}');
      } catch (_) {}
      return {
        id: row.id,
        fingerprint: row.alert_fingerprint,
        severity: row.severity,
        category: row.category,
        title: row.title,
        message: row.message,
        temperatureC: row.temperature_c,
        rainfallMmH: row.rainfall_mm_h,
        windSpeedKmh: row.wind_speed_kmh,
        provider: row.provider,
        recipientsNotified: row.recipients_notified,
        deliverySummary,
        triggeredAt: row.triggered_at,
      };
    });
  }

  function attachSseClient(res) {
    if (sseClients.size >= 200) {
      res.writeHead(503, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ error: 'Alert stream capacity reached' }));
      return;
    }
    res.writeHead(200, {
      'Content-Type': 'text/event-stream; charset=utf-8',
      'Cache-Control': 'no-cache, no-transform',
      Connection: 'keep-alive',
      'Access-Control-Allow-Origin': '*',
    });
    res.write(`event: connected\ndata: ${JSON.stringify({ status: 'listening', location: 'Balasore, Odisha', timestamp: new Date().toISOString() })}\n\n`);
    sseClients.add(res);
    res.on('close', () => {
      sseClients.delete(res);
    });
  }

  function broadcastSseEvent(eventName, payload) {
    const frame = `event: ${eventName}\ndata: ${JSON.stringify(payload)}\n\n`;
    let delivered = 0;
    for (const client of Array.from(sseClients)) {
      try {
        client.write(frame);
        delivered += 1;
      } catch (_) {
        sseClients.delete(client);
      }
    }
    return delivered;
  }

  async function dispatchPushToSubscribers(alertPayload, weather) {
    const subs = listSubsStmt.all();
    const delivery = { sseClients: 0, sseSubscribers: 0, fcmSent: 0, fcmSkippedNoKey: 0, webhooksSent: 0, failed: 0 };

    // Always broadcast to live SSE clients
    delivery.sseClients = broadcastSseEvent('weather-alert', alertPayload);

    const fcmKey = typeof fcmServerKey === 'function' ? fcmServerKey() : String(fcmServerKey || '');
    const alertRank = SEVERITY_RANK[alertPayload.severity] || 1;

    await Promise.all(
      subs.map(async (sub) => {
        const minRank = SEVERITY_RANK[sub.min_severity] || 1;
        const rainTriggerOverride =
          alertPayload.category === 'HEAVY_RAINFALL' &&
          Number(weather.rainfall1hMm || 0) >= Number(sub.rain_threshold_mm_h || 15);
        if (alertRank < minRank && !rainTriggerOverride) return;

        if (sub.channel === 'SSE') {
          delivery.sseSubscribers += 1;
          return;
        }

        if (sub.channel === 'FCM') {
          if (!fcmKey) {
            delivery.fcmSkippedNoKey += 1;
            return;
          }
          try {
            const res = await fetchImpl('https://fcm.googleapis.com/fcm/send', {
              method: 'POST',
              headers: {
                'Content-Type': 'application/json',
                Authorization: `key=${fcmKey}`,
              },
              body: JSON.stringify({
                to: sub.device_token,
                priority: 'high',
                notification: {
                  title: `Balasore Weather Alert: ${alertPayload.title}`,
                  body: alertPayload.message,
                },
                data: {
                  alertId: alertPayload.id,
                  severity: alertPayload.severity,
                  category: alertPayload.category,
                  location: 'Balasore, Odisha',
                },
              }),
            });
            if (res && res.ok) delivery.fcmSent += 1;
            else delivery.failed += 1;
          } catch (_) {
            delivery.failed += 1;
          }
          return;
        }

        if (sub.channel === 'WEBHOOK') {
          const recheck = validateSafeWebhookUrl(sub.webhook_url);
          if (!recheck.ok) {
            delivery.failed += 1;
            return;
          }
          try {
            const res = await fetchImpl(recheck.url, {
              method: 'POST',
              redirect: 'manual',
              headers: {
                'Content-Type': 'application/json',
                'User-Agent': 'Baleshwar360-WeatherAlertBot/1.0',
              },
              body: JSON.stringify(alertPayload),
            });
            if (res && res.ok) delivery.webhooksSent += 1;
            else delivery.failed += 1;
          } catch (_) {
            delivery.failed += 1;
          }
        }
      })
    );

    const recipientsNotified =
      delivery.sseClients + delivery.fcmSent + delivery.webhooksSent;
    return { recipientsNotified, delivery };
  }

  async function evaluateAndDispatch({ forceNotify = false, weatherOverride = null } = {}) {
    totalChecks += 1;
    const weather = weatherOverride || (typeof weatherFetcher === 'function' ? await weatherFetcher() : null);
    if (!weather) {
      throw new Error('Weather fetcher is not configured');
    }

    const evaluation = weather.alert && weather.alert.category
      ? weather.alert
      : evaluateBalasoreWeatherWarnings({
          temperatureC: weather.temperatureC,
          windSpeedKmh: weather.windSpeedKmh,
          windGustsKmh: weather.windGustsKmh,
          weatherCode: weather.weatherCode,
          owmWeatherId: weather.owmWeatherId,
          rainfall1hMm: weather.rainfall1hMm,
          rainfall3hMm: weather.rainfall3hMm,
          forecastNext6hRainMm: weather.forecastNext6hRainMm,
        });

    const nowIso = new Date().toISOString();
    lastCheckedAt = nowIso;

    if (!evaluation.isSevere) {
      lastCheckResult = {
        dispatched: false,
        reason: 'NO_SEVERE_WEATHER',
        alert: evaluation,
        checkedAt: nowIso,
      };
      return lastCheckResult;
    }

    const fingerprint = evaluation.fingerprint || `${evaluation.category}:${evaluation.level}`;
    if (!forceNotify && cooldownMs > 0) {
      const prev = recentFingerprintStmt.get(fingerprint);
      if (prev && prev.triggered_at) {
        const elapsed = Date.now() - Date.parse(prev.triggered_at);
        if (Number.isFinite(elapsed) && elapsed < cooldownMs) {
          lastCheckResult = {
            dispatched: false,
            deduplicated: true,
            reason: 'COOLDOWN_ACTIVE',
            alert: evaluation,
            checkedAt: nowIso,
          };
          return lastCheckResult;
        }
      }
    }

    const alertId = `walt_${crypto.randomBytes(6).toString('hex')}`;
    const alertPayload = {
      id: alertId,
      location: weather.location || 'Balasore, Odisha',
      severity: evaluation.level,
      category: evaluation.category,
      title: evaluation.title,
      message: evaluation.advisory,
      temperatureC: weather.temperatureC ?? null,
      rainfall1hMm: evaluation.rainfall1hMm ?? weather.rainfall1hMm ?? 0,
      windSpeedKmh: weather.windSpeedKmh ?? null,
      provider: weather.provider || 'OpenWeatherMap',
      triggeredAt: nowIso,
    };

    const { recipientsNotified, delivery } = await dispatchPushToSubscribers(alertPayload, weather);

    insertHistoryStmt.run(
      alertId,
      fingerprint,
      alertPayload.severity,
      alertPayload.category,
      alertPayload.title,
      alertPayload.message,
      alertPayload.temperatureC,
      alertPayload.rainfall1hMm,
      alertPayload.windSpeedKmh,
      alertPayload.provider,
      recipientsNotified,
      JSON.stringify(delivery),
      nowIso
    );

    lastCheckResult = {
      dispatched: true,
      alert: alertPayload,
      recipientsNotified,
      delivery,
      checkedAt: nowIso,
    };
    return lastCheckResult;
  }

  function startMonitor(intervalMs = 5 * 60 * 1000) {
    stopMonitor();
    const safeMs = Math.max(10_000, Math.min(60 * 60 * 1000, Number(intervalMs) || 5 * 60 * 1000));
    monitorTimer = setInterval(() => {
      evaluateAndDispatch().catch(() => {});
    }, safeMs);
    if (typeof monitorTimer.unref === 'function') {
      monitorTimer.unref();
    }
    return true;
  }

  function stopMonitor() {
    if (monitorTimer) {
      clearInterval(monitorTimer);
      monitorTimer = null;
    }
    for (const client of Array.from(sseClients)) {
      try {
        client.end();
      } catch (_) {}
      sseClients.delete(client);
    }
  }

  function getStatus() {
    const subs = listSubscriptions();
    return {
      monitorRunning: Boolean(monitorTimer),
      openWeatherMapConfigured: Boolean(
        (process.env.OPENWEATHERMAP_API_KEY || '').trim() &&
        (process.env.OPENWEATHERMAP_API_KEY || '').trim() !== 'YOUR_OPENWEATHERMAP_API_KEY'
      ),
      fcmConfigured: Boolean(typeof fcmServerKey === 'function' ? fcmServerKey() : fcmServerKey),
      activeSubscribers: subs.length,
      liveSseConnections: sseClients.size,
      totalChecks,
      lastCheckedAt,
      lastCheckResult,
      recentAlerts: getHistory(10),
    };
  }

  function close() {
    stopMonitor();
    db.close();
  }

  return {
    addSubscription,
    listSubscriptions,
    removeSubscription,
    getHistory,
    attachSseClient,
    broadcastSseEvent,
    evaluateAndDispatch,
    startMonitor,
    stopMonitor,
    getStatus,
    close,
  };
}

module.exports = {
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
};
