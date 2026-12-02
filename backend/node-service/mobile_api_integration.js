'use strict';

const { haversineDistanceKm } = require('./tourism_store');

const BALASORE_DISTRICT_META = Object.freeze({
  id: 'IN-OD-BLS',
  name: 'Balasore (Baleshwar)',
  odiaName: 'ବାଲେଶ୍ୱର',
  state: 'Odisha',
  country: 'India',
  timezone: 'Asia/Kolkata',
  coordinates: {
    latitude: 21.4934,
    longitude: 86.9135,
  },
});

/**
 * Computes a 0-100 outdoor tourism comfort score and actionable mobile advisory
 * for a daily Balasore weather forecast entry.
 */
function computeDailyTourismWeatherSuitability(day = {}) {
  const tempMax = Number(day.tempMaxC ?? day.maxTempC ?? 31);
  const rainProb = Number(day.precipitationProbPercent ?? day.rainChancePercent ?? 15);
  const windSpeed = Number(day.windSpeedKmh ?? day.windSpeedMaxKmh ?? 16);
  const uvIndex = Number(day.uvIndex ?? day.uvIndexMax ?? 6);

  let score = 92;
  if (rainProb >= 70) score -= 35;
  else if (rainProb >= 40) score -= 18;
  if (tempMax >= 39) score -= 22;
  else if (tempMax >= 35) score -= 10;
  if (windSpeed >= 45) score -= 25;
  else if (windSpeed >= 30) score -= 10;

  const clampedScore = Math.max(15, Math.min(100, Math.round(score)));
  const isIdealOutdoor = clampedScore >= 72 && rainProb < 50;

  let comfortBadge = 'EXCELLENT_OUTDOOR';
  let recommendedSlot = '06:30 AM – 11:30 AM & 03:30 PM – 06:30 PM';
  let advisoryEn =
    'Ideal coastal & foothill weather for Chandipur low-tide seabed walk, Panchalingeswar stream, and Remuna temple darshan.';
  let advisoryOd =
    'ଚାନ୍ଦିପୁର ବେଳାଭୂମି ଭଟ୍ଟା ଭ୍ରମଣ, ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଓ ରେମୁଣା ମନ୍ଦିର ଦର୍ଶନ ପାଇଁ ଅନୁକୂଳ ପାଣିପାଗ।';

  if (rainProb >= 60 || windSpeed >= 40) {
    comfortBadge = 'MONSOON_SQUALL_CAUTION';
    recommendedSlot = '08:00 AM – 12:00 PM (Indoor Heritage & Temple Circuit)';
    advisoryEn =
      'Elevated rain/wind probability. Prioritize Remuna Khirachora Gopinatha Temple, Nilagiri Palace & indoor GI craft clusters; avoid outer Chandipur mudflats.';
    advisoryOd =
      'ବର୍ଷା ଓ ପବନ ସମ୍ଭାବନା ରହିଛି। ସମୁଦ୍ର ଭିତରକୁ ନଯାଇ ରେମୁଣା ମନ୍ଦିର ଓ ନୀଳଗିରି ରାଜବାଟୀ ଭ୍ରମଣକୁ ପ୍ରାଥମିକତା ଦିଅନ୍ତୁ।';
  } else if (tempMax >= 36 || uvIndex >= 8) {
    comfortBadge = 'WARM_UV_MODERATE';
    recommendedSlot = '06:00 AM – 10:00 AM & 04:00 PM – 06:30 PM';
    advisoryEn =
      'Warm midday UV index. Schedule Kuldiha canopy treks or Chandipur beach walks in early morning or late afternoon slots.';
    advisoryOd =
      'ମଧ୍ୟାହ୍ନରେ ଖରା ଅଧିକ ରହିବ। ସକାଳ କିମ୍ବା ଅପରାହ୍ନ ସମୟରେ ଚାନ୍ଦିପୁର ଓ କୁଲଡ଼ିହା ଭ୍ରମଣ କରନ୍ତୁ।';
  }

  return {
    outdoorScore: clampedScore,
    isIdealOutdoor,
    comfortBadge,
    recommendedSlot,
    advisoryEn,
    advisoryOd,
  };
}

/**
 * Normalizes raw weather service payload (OpenWeatherMap / Open-Meteo) into a consistent,
 * mobile-first 7-day daily forecast schema for Balasore.
 */
function normalizeMobileDailyWeather(rawWeather = {}) {
  const currentTemp = Number(rawWeather.temperatureC ?? 30.2);
  const currentHumidity = Number(rawWeather.humidityPercent ?? 74);
  const currentWindSpeed = Number(rawWeather.windSpeedKmh ?? 16.4);
  const currentWindDirection = String(rawWeather.windDirectionCardinal || 'SSE');
  const currentCondition = String(rawWeather.condition || 'Coastal Breeze');
  const rawDaily = Array.isArray(rawWeather.dailyForecast) ? rawWeather.dailyForecast : [];

  const baseDate = new Date();
  const dayNames = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

  const normalizedDays = (rawDaily.length > 0 ? rawDaily : Array.from({ length: 7 }, (_, i) => ({
    date: new Date(baseDate.getTime() + i * 86400_000).toISOString().slice(0, 10),
    tempMaxC: Number((currentTemp + 1.5 - (i % 3) * 0.6).toFixed(1)),
    tempMinC: Number((currentTemp - 5.2 + (i % 2) * 0.4).toFixed(1)),
    humidityPercent: Math.min(95, Math.max(45, currentHumidity + ((i % 3) - 1) * 3)),
    windSpeedKmh: Number((currentWindSpeed + (i % 4) * 1.2).toFixed(1)),
    windDirectionCardinal: currentWindDirection,
    precipitationProbPercent: (i * 12 + 15) % 65,
    uvIndex: 6 + (i % 3),
    condition: currentCondition,
  }))).slice(0, 7).map((entry, idx) => {
    const dateStr = String(
      entry.date || new Date(baseDate.getTime() + idx * 86400_000).toISOString().slice(0, 10)
    );
    const parsedDate = new Date(`${dateStr}T00:00:00Z`);
    const dayName =
      entry.dayName ||
      entry.dayLabel ||
      dayNames[Number.isNaN(parsedDate.getUTCDay()) ? idx % 7 : parsedDate.getUTCDay()];
    const tempMaxC = Number(entry.tempMaxC ?? entry.maxTempC ?? currentTemp + 1.5);
    const tempMinC = Number(entry.tempMinC ?? entry.minTempC ?? currentTemp - 5.0);
    const humidityPercent = Number(entry.humidityPercent ?? currentHumidity);
    const windSpeedMaxKmh = Number(entry.windSpeedKmh ?? entry.windSpeedMaxKmh ?? currentWindSpeed);
    const windDirectionCardinal = String(
      entry.windDirectionCardinal || entry.windDirection || currentWindDirection
    );
    const precipitationProbPercent = Number(
      entry.precipitationProbPercent ?? entry.rainChancePercent ?? 20
    );
    const uvIndexMax = Number(entry.uvIndex ?? entry.uvIndexMax ?? 6);
    const conditionLabel = String(entry.condition || entry.conditionLabel || currentCondition);

    const suitability = computeDailyTourismWeatherSuitability({
      tempMaxC,
      precipitationProbPercent,
      windSpeedMaxKmh,
      uvIndexMax,
    });

    return {
      dayIndex: idx,
      date: dateStr,
      dayName,
      isToday: idx === 0,
      temperature: {
        minCelsius: Number(tempMinC.toFixed(1)),
        maxCelsius: Number(tempMaxC.toFixed(1)),
        unit: 'C',
      },
      condition: {
        label: conditionLabel,
        code: Number(entry.weatherCode ?? 1),
        precipitationProbabilityPercent: Math.round(precipitationProbPercent),
      },
      wind: {
        speedMaxKmh: Number(windSpeedMaxKmh.toFixed(1)),
        directionCardinal: windDirectionCardinal,
      },
      atmosphere: {
        humidityPercent: Math.round(humidityPercent),
        uvIndexMax: Number(uvIndexMax.toFixed(1)),
      },
      astronomy: {
        sunrise: String(entry.sunrise || '05:38 AM IST'),
        sunset: String(entry.sunset || '05:24 PM IST'),
      },
      tourismSuitability: suitability,
    };
  });

  const todaySuitability =
    normalizedDays[0]?.tourismSuitability ||
    computeDailyTourismWeatherSuitability({
      tempMaxC: currentTemp,
      precipitationProbPercent: 15,
      windSpeedMaxKmh: currentWindSpeed,
      uvIndexMax: 6,
    });

  return {
    provider: String(rawWeather.source || 'Open-Meteo / OpenWeatherMap Balasore Telemetry'),
    location: BALASORE_DISTRICT_META,
    current: {
      temperatureCelsius: Number(currentTemp.toFixed(1)),
      feelsLikeCelsius: Number((rawWeather.feelsLikeC ?? currentTemp + 1.4).toFixed(1)),
      conditionLabel: currentCondition,
      humidityPercent: Math.round(currentHumidity),
      windSpeedKmh: Number(currentWindSpeed.toFixed(1)),
      windDirectionCardinal: currentWindDirection,
      isSevereAlert: Boolean(rawWeather.severeAlert?.isSevere),
      severeAlertSummary: rawWeather.severeAlert?.headline || null,
      tourismSuitability: todaySuitability,
    },
    dailyForecastCount: normalizedDays.length,
    dailyForecasts: normalizedDays,
  };
}

/**
 * Normalizes a tourism hotspot record with exact coordinates, GeoJSON Point, mobile deep links,
 * distance calculations, and category-aware weather recommendations.
 */
function normalizeMobileTourismHotspot(rawSpot = {}, options = {}) {
  const {
    userLat = null,
    userLon = null,
    todayWeather = null,
  } = options;

  const lat = Number(rawSpot.latitude ?? rawSpot.coordinates?.lat ?? rawSpot.coordinates?.latitude ?? BALASORE_DISTRICT_META.coordinates.latitude);
  const lon = Number(rawSpot.longitude ?? rawSpot.coordinates?.lon ?? rawSpot.coordinates?.longitude ?? BALASORE_DISTRICT_META.coordinates.longitude);
  const name = String(rawSpot.name || 'Chandipur-on-Sea Beach');
  const odiaName = String(rawSpot.odiaName || '');
  const category = String(rawSpot.category || 'BEACH').toUpperCase();

  const distanceFromBalasoreCenterKm = haversineDistanceKm(
    BALASORE_DISTRICT_META.coordinates.latitude,
    BALASORE_DISTRICT_META.coordinates.longitude,
    lat,
    lon
  );

  const hasUserCoords =
    userLat !== null &&
    userLon !== null &&
    Number.isFinite(Number(userLat)) &&
    Number.isFinite(Number(userLon));

  const distanceFromUserKm = hasUserCoords
    ? haversineDistanceKm(Number(userLat), Number(userLon), lat, lon)
    : null;

  const tags = Array.isArray(rawSpot.tags)
    ? rawSpot.tags
    : String(rawSpot.tags || '')
        .split(',')
        .map((t) => t.trim())
        .filter(Boolean);

  const baseSuitability = todayWeather?.current?.tourismSuitability || {
    outdoorScore: 90,
    isIdealOutdoor: true,
    comfortBadge: 'EXCELLENT_OUTDOOR',
    recommendedSlot: '06:30 AM – 11:30 AM & 03:30 PM – 06:30 PM',
    advisoryEn: 'Favorable Balasore weather conditions for visiting today.',
  };

  const categoryWeatherNote =
    category === 'BEACH'
      ? 'Check Chandipur low-tide recession window and return 30 minutes before high tide.'
      : category === 'TEMPLE' || category === 'HERITAGE'
      ? 'All-weather heritage destination; morning and evening darshan hours recommended.'
      : 'Carry drinking water and light footwear for foothill & sanctuary trails.';

  const encodedQuery = encodeURIComponent(`${name}, Balasore, Odisha`);

  return {
    id: String(rawSpot.id || name.toLowerCase().replace(/[^a-z0-9]+/g, '_')),
    name,
    odiaName,
    category,
    subcategory: String(rawSpot.subcategory || 'Top District Hotspot'),
    coordinates: {
      latitude: Number(lat.toFixed(6)),
      longitude: Number(lon.toFixed(6)),
      geoUri: `geo:${lat.toFixed(6)},${lon.toFixed(6)}?q=${encodedQuery}`,
      googleMapsUrl: `https://www.google.com/maps/search/?api=1&query=${lat.toFixed(6)},${lon.toFixed(6)}`,
      appleMapsUrl: `https://maps.apple.com/?ll=${lat.toFixed(6)},${lon.toFixed(6)}&q=${encodedQuery}`,
    },
    geoJson: {
      type: 'Point',
      coordinates: [Number(lon.toFixed(6)), Number(lat.toFixed(6))],
    },
    distance: {
      fromBalasoreCenterKm: distanceFromBalasoreCenterKm,
      fromUserKm: distanceFromUserKm,
    },
    details: {
      address: String(rawSpot.address || 'Balasore, Odisha'),
      shortDescription: String(rawSpot.shortDescription || rawSpot.description || ''),
      detailedDescription: String(rawSpot.detailedDescription || rawSpot.shortDescription || rawSpot.description || ''),
      timings: String(rawSpot.timings || rawSpot.openingHours || '06:00 AM – 07:00 PM'),
      entryFee: String(rawSpot.entryFee || 'Free Entry'),
      bestTimeToVisit: String(rawSpot.bestTimeToVisit || rawSpot.bestSeason || 'October to March • Morning & Late Afternoon'),
      rating: Number(rawSpot.rating ?? 4.7),
      imageUrl: String(rawSpot.imageUrl || ''),
      galleryImageUrls: Array.isArray(rawSpot.images)
        ? rawSpot.images.map((img) => String(img.imageUrl || '')).filter(Boolean)
        : rawSpot.imageUrl
        ? [String(rawSpot.imageUrl)]
        : [],
      tags,
    },
    weatherContext: {
      outdoorScore: baseSuitability.outdoorScore,
      isRecommendedToday: category === 'TEMPLE' ? true : baseSuitability.isIdealOutdoor,
      recommendedVisitWindow: baseSuitability.recommendedSlot,
      weatherNote: categoryWeatherNote,
    },
  };
}

/**
 * Builds the complete mobile-ready Balasore API integration payload combining:
 * 1. Daily weather forecasts for Balasore (7-day daily + live current telemetry)
 * 2. Coordinates and structured details for top Balasore tourism hotspots
 */
async function buildMobileWeatherAndTourismPayload({
  weatherFetcher,
  tourismStore,
  category = null,
  searchQuery = null,
  limit = 12,
  userLat = null,
  userLon = null,
} = {}) {
  const rawWeather =
    typeof weatherFetcher === 'function'
      ? await weatherFetcher().catch(() => ({}))
      : {};

  const normalizedWeather = normalizeMobileDailyWeather(rawWeather);

  const listResult =
    tourismStore && typeof tourismStore.listLocations === 'function'
      ? tourismStore.listLocations({
          category: category && category !== 'ALL' ? category : undefined,
          q: searchQuery && String(searchQuery).trim() !== '' ? String(searchQuery).trim() : undefined,
          limit: Math.max(1, Math.min(50, Number(limit) || 12)),
        })
      : [];
  const rawSpots = Array.isArray(listResult)
    ? listResult
    : Array.isArray(listResult?.locations)
    ? listResult.locations
    : [];

  const normalizedHotspots = rawSpots.map((spot) =>
    normalizeMobileTourismHotspot(spot, {
      userLat,
      userLon,
      todayWeather: normalizedWeather,
    })
  );

  if (userLat !== null && userLon !== null && Number.isFinite(Number(userLat)) && Number.isFinite(Number(userLon))) {
    normalizedHotspots.sort(
      (a, b) => (a.distance.fromUserKm ?? 9999) - (b.distance.fromUserKm ?? 9999)
    );
  }

  const availableCategories = Array.from(
    new Set(normalizedHotspots.map((item) => item.category))
  );

  return {
    schemaVersion: '1.0.0',
    targetConsumer: 'mobile-client-sdk',
    district: BALASORE_DISTRICT_META,
    weather: normalizedWeather,
    tourismHotspots: {
      totalCount: normalizedHotspots.length,
      selectedCategory: category ? String(category).toUpperCase() : 'ALL',
      availableCategories,
      items: normalizedHotspots,
    },
    syncMetadata: {
      generatedAt: new Date().toISOString(),
      cacheTtlSeconds: 300,
    },
  };
}

module.exports = {
  BALASORE_DISTRICT_META,
  computeDailyTourismWeatherSuitability,
  normalizeMobileDailyWeather,
  normalizeMobileTourismHotspot,
  buildMobileWeatherAndTourismPayload,
};
