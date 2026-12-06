'use strict';

/**
 * MongoDB & Mongoose Schema Definitions for Balasore 360 Backend
 * Collections:
 *  1. LocalNewsArticles  — Deduplicated regional Balasore news articles
 *  2. WeatherSnapshots   — Real-time OpenWeatherMap / Open-Meteo telemetry & alerts
 *  3. TourismHotspots    — GeoJSON 2dsphere-indexed tourist destinations in Balasore
 *                          (Chandipur Beach, Panchalingeswar, Remuna, etc.)
 */

const BALASORE_TOWN_COORDS = Object.freeze({
  latitude: 21.4942,
  longitude: 86.9336,
});

const TOURISM_CATEGORIES = Object.freeze([
  'BEACH',
  'TEMPLE',
  'NATURE',
  'HERITAGE',
  'ECO_TOURISM',
  'CULTURE',
]);

const NEWS_CATEGORIES = Object.freeze([
  'BREAKING',
  'CIVIC',
  'WEATHER',
  'TOURISM',
  'CULTURE',
  'EDUCATION',
  'SPORTS',
  'GENERAL',
]);

/**
 * 1. MongoDB JSON Schema & Indexes for `LocalNewsArticles`
 */
const LOCAL_NEWS_ARTICLES_SCHEMA = Object.freeze({
  collectionName: 'LocalNewsArticles',
  indexes: [
    { key: { urlHash: 1 }, unique: true, name: 'idx_news_url_hash_unique' },
    { key: { publishedAt: -1, relevanceScore: -1 }, name: 'idx_news_published_relevance' },
    { key: { dateKeyIst: -1, category: 1 }, name: 'idx_news_daily_category' },
    { key: { sourceId: 1, publishedAt: -1 }, name: 'idx_news_source_recent' },
    { key: { title: 'text', summary: 'text', tags: 'text' }, name: 'idx_news_fulltext' },
  ],
  mongooseSchemaDefinition: {
    urlHash: { type: String, required: true, unique: true, index: true },
    title: { type: String, required: true, trim: true },
    summary: { type: String, default: '' },
    articleUrl: { type: String, required: true },
    imageUrl: { type: String, default: null },
    sourceId: { type: String, required: true, index: true },
    sourceName: { type: String, required: true },
    language: { type: String, enum: ['en', 'or', 'hi'], default: 'en' },
    category: { type: String, enum: NEWS_CATEGORIES, default: 'GENERAL', index: true },
    districtLocations: [{ type: String }],
    tags: [{ type: String }],
    relevanceScore: { type: Number, min: 0, max: 100, default: 50 },
    dateKeyIst: { type: String, required: true, index: true }, // YYYY-MM-DD (Asia/Kolkata)
    publishedAt: { type: Date, required: true, index: true },
    fetchedAt: { type: Date, default: Date.now },
  },
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['urlHash', 'title', 'articleUrl', 'sourceId', 'sourceName', 'category', 'dateKeyIst', 'publishedAt'],
      properties: {
        urlHash: { bsonType: 'string' },
        title: { bsonType: 'string', minLength: 5 },
        summary: { bsonType: 'string' },
        articleUrl: { bsonType: 'string' },
        sourceId: { bsonType: 'string' },
        sourceName: { bsonType: 'string' },
        language: { enum: ['en', 'or', 'hi'] },
        category: { enum: NEWS_CATEGORIES },
        relevanceScore: { bsonType: ['int', 'double'], minimum: 0, maximum: 100 },
        dateKeyIst: { bsonType: 'string', pattern: '^\\d{4}-\\d{2}-\\d{2}$' },
      },
    },
  },
});

/**
 * 2. MongoDB JSON Schema & Indexes for `WeatherSnapshots`
 */
const WEATHER_SNAPSHOTS_SCHEMA = Object.freeze({
  collectionName: 'WeatherSnapshots',
  indexes: [
    { key: { recordedAt: -1 }, name: 'idx_weather_recorded_desc' },
    { key: { city: 1, recordedAt: -1 }, name: 'idx_weather_city_recent' },
    { key: { expiresAt: 1 }, expireAfterSeconds: 0, name: 'idx_weather_ttl' },
  ],
  mongooseSchemaDefinition: {
    city: { type: String, default: 'Balasore, Odisha', index: true },
    provider: { type: String, enum: ['openweathermap', 'open-meteo', 'hybrid'], default: 'openweathermap' },
    coordinates: {
      lat: { type: Number, default: BALASORE_TOWN_COORDS.latitude },
      lon: { type: Number, default: BALASORE_TOWN_COORDS.longitude },
    },
    current: {
      temperatureC: Number,
      feelsLikeC: Number,
      humidityPct: Number,
      windSpeedKmh: Number,
      pressureHpa: Number,
      condition: String,
      iconCode: String,
      rainMm1h: Number,
    },
    alerts: [
      {
        id: String,
        severity: { type: String, enum: ['INFO', 'ADVISORY', 'WARNING', 'SEVERE'] },
        headline: String,
        description: String,
        source: String,
      },
    ],
    recordedAt: { type: Date, default: Date.now, index: true },
    expiresAt: { type: Date },
  },
});

/**
 * 3. MongoDB JSON Schema & 2dsphere Geospatial Index for `TourismHotspots`
 * Supports `$geoNear` distance filtering + category filtering.
 */
const TOURISM_HOTSPOTS_SCHEMA = Object.freeze({
  collectionName: 'TourismHotspots',
  indexes: [
    { key: { location: '2dsphere' }, name: 'idx_tourism_location_2dsphere' },
    { key: { category: 1, rating: -1 }, name: 'idx_tourism_category_rating' },
    { key: { slug: 1 }, unique: true, name: 'idx_tourism_slug_unique' },
    { key: { name: 'text', summary: 'text', tags: 'text' }, name: 'idx_tourism_text_search' },
  ],
  mongooseSchemaDefinition: {
    slug: { type: String, required: true, unique: true },
    name: { type: String, required: true, trim: true },
    odiaName: { type: String, default: '' },
    hindiName: { type: String, default: '' },
    category: { type: String, enum: TOURISM_CATEGORIES, required: true, index: true },
    summary: { type: String, required: true },
    highlights: [{ type: String }],
    // GeoJSON Point strictly in [longitude, latitude] order for MongoDB 2dsphere index
    location: {
      type: {
        type: String,
        enum: ['Point'],
        required: true,
        default: 'Point',
      },
      coordinates: {
        type: [Number], // [longitude, latitude]
        required: true,
      },
    },
    address: { type: String, required: true },
    timings: { type: String, default: '06:00 AM – 07:00 PM' },
    entryFee: { type: String, default: 'Free' },
    bestSeason: { type: String, default: 'October – March' },
    rating: { type: Number, min: 1, max: 5, default: 4.5 },
    tags: [{ type: String }],
    updatedAt: { type: Date, default: Date.now },
  },
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['slug', 'name', 'category', 'summary', 'location', 'address'],
      properties: {
        slug: { bsonType: 'string' },
        name: { bsonType: 'string' },
        category: { enum: TOURISM_CATEGORIES },
        location: {
          bsonType: 'object',
          required: ['type', 'coordinates'],
          properties: {
            type: { enum: ['Point'] },
            coordinates: {
              bsonType: 'array',
              minItems: 2,
              maxItems: 2,
              items: { bsonType: 'double' },
            },
          },
        },
      },
    },
  },
});

/**
 * Curated Balasore Tourist Hotspots Seed Documents (GeoJSON [longitude, latitude])
 */
const BALASORE_TOURISM_SEED_DOCUMENTS = Object.freeze([
  {
    slug: 'chandipur-beach',
    name: 'Chandipur Beach',
    odiaName: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
    hindiName: 'चांदीपुर समुद्र तट',
    category: 'BEACH',
    summary: 'World-famous Vanishing Sea beach where the Bay of Bengal recedes up to 5 km during low tide, letting visitors walk on the seabed.',
    highlights: ['5 km receding tide phenomenon', 'Red crabs & horseshoe crab habitat', 'Sunrise sea walk'],
    location: { type: 'Point', coordinates: [87.0149, 21.4389] },
    address: 'Chandipur, Balasore District, Odisha 756025',
    timings: 'Open 24 Hours (Best during Low Tide)',
    entryFee: 'Free',
    bestSeason: 'October – March',
    rating: 4.8,
    tags: ['beach', 'vanishing-sea', 'tides', 'chandipur', 'coastal'],
  },
  {
    slug: 'panchalingeswar-temple',
    name: 'Panchalingeswar Temple',
    odiaName: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ମନ୍ଦିର',
    hindiName: 'पंचलिंगेश्वर मंदिर',
    category: 'TEMPLE',
    summary: 'Sacred hilltop Shiva shrine nestled in the Nilagiri hills where devotees feel five Shivalingas submerged under a perennial mountain spring.',
    highlights: ['5 submerged Shivalingas', 'Nilagiri hill forest trek', 'Perennial spring water'],
    location: { type: 'Point', coordinates: [86.7317, 21.4184] },
    address: 'Panchalingeswar, Nilagiri, Balasore, Odisha 756040',
    timings: '05:30 AM – 07:30 PM',
    entryFee: 'Free',
    bestSeason: 'October – February',
    rating: 4.8,
    tags: ['shiva', 'temple', 'hills', 'panchalingeswar', 'nilagiri', 'waterfall'],
  },
  {
    slug: 'remuna-khirachora-gopinath',
    name: 'Remuna (Khirachora Gopinath Temple)',
    odiaName: 'ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର',
    hindiName: 'रेमुणा क्षीरचोरा गोपीनाथ मंदिर',
    category: 'TEMPLE',
    summary: 'Revered 13th-century Vaishnava shrine in Remuna renowned across India for its divine Amrita Keli (condensed milk Khira) bhoga.',
    highlights: ['Famous Amrita Keli Khira Prasad', 'Sri Madhavendra Puri & Chaitanya heritage', 'Kalinga stone architecture'],
    location: { type: 'Point', coordinates: [86.8726, 21.5313] },
    address: 'Remuna, Balasore District, Odisha 756019',
    timings: '05:00 AM – 09:00 PM',
    entryFee: 'Free',
    bestSeason: 'Year-round',
    rating: 4.9,
    tags: ['temple', 'remuna', 'gopinath', 'khira', 'vaishnava', 'pilgrimage'],
  },
  {
    slug: 'emami-jagannath-temple',
    name: 'Emami Jagannath Temple',
    odiaName: 'ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର',
    hindiName: 'इमामी जगन्नाथ मंदिर',
    category: 'TEMPLE',
    summary: 'Architectural marvel at Balgopalpur built in authentic Kalinga sandstone craftsmanship resembling the Puri Srimandira.',
    highlights: ['Kalinga sandstone carvings', 'Evening Sandhya Alati', 'Peaceful landscaped courtyards'],
    location: { type: 'Point', coordinates: [86.8673, 21.5255] },
    address: 'Balgopalpur, Remuna Block, Balasore, Odisha 756020',
    timings: '06:00 AM – 08:30 PM',
    entryFee: 'Free',
    bestSeason: 'Year-round',
    rating: 4.8,
    tags: ['temple', 'jagannath', 'architecture', 'balgopalpur'],
  },
  {
    slug: 'kuldiha-wildlife-sanctuary',
    name: 'Kuldiha Wildlife Sanctuary',
    odiaName: 'କୁଳଡ଼ିହା ବନ୍ୟପ୍ରାଣୀ ଅଭୟାରଣ୍ୟ',
    hindiName: 'कुलडीहा वन्यजीव अभयारण्य',
    category: 'NATURE',
    summary: '272 sq km dense deciduous forest sanctuary connected to Similipal, home to Asian elephants, gaur, giant squirrels, and hill streams.',
    highlights: ['Elephant & Bison watchtowers', 'Gohirabhola & Rishia eco-camps', 'Forest safari trails'],
    location: { type: 'Point', coordinates: [86.6208, 21.4046] },
    address: 'Kuldiha, Nilagiri, Balasore, Odisha 756040',
    timings: '07:00 AM – 04:00 PM',
    entryFee: 'Forest Dept Permit',
    bestSeason: 'November – March',
    rating: 4.7,
    tags: ['wildlife', 'forest', 'nature', 'kuldiha', 'elephants', 'safari'],
  },
  {
    slug: 'talsari-beach',
    name: 'Talsari Beach',
    odiaName: 'ତାଳସାରୀ ବେଳାଭୂମି',
    hindiName: 'तालसारी समुद्र तट',
    category: 'BEACH',
    summary: 'Tranquil golden beach lined with palm groves, red sand dunes, and serene backwater boat crossings near the Subarnarekha estuary.',
    highlights: ['Backwater boat ride to sand island', 'Palm-fringed sunrise', 'Fresh coastal seafood'],
    location: { type: 'Point', coordinates: [87.4694, 21.6061] },
    address: 'Talsari, Bhograi, Balasore, Odisha 756085',
    timings: '05:30 AM – 06:30 PM',
    entryFee: 'Free',
    bestSeason: 'October – March',
    rating: 4.7,
    tags: ['beach', 'talsari', 'backwaters', 'sunset', 'boating'],
  },
  {
    slug: 'bichitrapur-mangrove-sanctuary',
    name: 'Bichitrapur Mangrove Eco-Park',
    odiaName: 'ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ',
    hindiName: 'बिचित्रपुर मैंग्रोव इको-पार्क',
    category: 'ECO_TOURISM',
    summary: 'Lush estuarine mangrove forest at the Subarnarekha river mouth offering guided eco-boating amid migratory birds and horseshoe crabs.',
    highlights: ['Mangrove creek boat safari', 'Migratory winter birds', 'Red crab sanctuary'],
    location: { type: 'Point', coordinates: [87.4258, 21.5778] },
    address: 'Bichitrapur, Bhograi, Balasore, Odisha 756085',
    timings: '07:00 AM – 05:00 PM',
    entryFee: 'Boat ticket at Eco-Tourism counter',
    bestSeason: 'November – February',
    rating: 4.6,
    tags: ['mangrove', 'eco-tourism', 'boating', 'birds', 'bichitrapur'],
  },
  {
    slug: 'raibania-fort',
    name: 'Raibania Medieval Fort',
    odiaName: 'ରାଇବଣିଆ ଦୁର୍ଗ',
    hindiName: 'रायबनिया किला',
    category: 'HERITAGE',
    summary: 'Eastern India’s largest medieval laterite stone fort complex built by the Ganga dynasty in Jaleswar.',
    highlights: ['Ancient laterite bastions', 'Jayachandi temple ruins', 'Historic Kalinga defence heritage'],
    location: { type: 'Point', coordinates: [87.1772, 21.9114] },
    address: 'Raibania, Jaleswar, Balasore, Odisha 756033',
    timings: '07:00 AM – 05:30 PM',
    entryFee: 'Free',
    bestSeason: 'October – February',
    rating: 4.5,
    tags: ['fort', 'heritage', 'history', 'jaleswar', 'raibania'],
  },
]);

/**
 * Haversine great-circle distance in kilometers.
 */
function haversineDistanceKm(lat1, lon1, lat2, lon2) {
  const toRad = (deg) => (deg * Math.PI) / 180;
  const R = 6371.0;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Number((R * c).toFixed(2));
}

/**
 * Builds an executable MongoDB Aggregation Pipeline using `$geoNear`
 * to filter Balasore `TourismHotspots` by distance (in km) and optional category/search query.
 */
function buildTourismGeoNearPipeline({
  lat = BALASORE_TOWN_COORDS.latitude,
  lon = BALASORE_TOWN_COORDS.longitude,
  maxDistanceKm = 100,
  category = null,
  queryText = null,
  limit = 25,
} = {}) {
  const geoNearStage = {
    $geoNear: {
      near: { type: 'Point', coordinates: [Number(lon), Number(lat)] },
      distanceField: 'distanceMeters',
      maxDistance: Math.max(1, Number(maxDistanceKm)) * 1000,
      spherical: true,
    },
  };

  const matchQuery = {};
  if (category && String(category).toUpperCase() !== 'ALL') {
    const normalized = String(category).trim().toUpperCase();
    if (TOURISM_CATEGORIES.includes(normalized)) {
      matchQuery.category = normalized;
    }
  }
  if (queryText && String(queryText).trim().length > 0) {
    const escaped = String(queryText).trim().replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    matchQuery.$or = [
      { name: { $regex: escaped, $options: 'i' } },
      { summary: { $regex: escaped, $options: 'i' } },
      { tags: { $regex: escaped, $options: 'i' } },
    ];
  }
  if (Object.keys(matchQuery).length > 0) {
    geoNearStage.$geoNear.query = matchQuery;
  }

  return [
    geoNearStage,
    {
      $addFields: {
        distanceKm: { $round: [{ $divide: ['$distanceMeters', 1000] }, 2] },
      },
    },
    { $sort: { distanceKm: 1, rating: -1 } },
    { $limit: Math.max(1, Math.min(100, Number(limit) || 25)) },
  ];
}

/**
 * In-memory equivalent of the MongoDB `$geoNear` + category + search query,
 * usable in tests, local fallback mode, or alongside live MongoDB.
 */
function filterTourismHotspots(
  documents = BALASORE_TOURISM_SEED_DOCUMENTS,
  {
    lat = BALASORE_TOWN_COORDS.latitude,
    lon = BALASORE_TOWN_COORDS.longitude,
    maxDistanceKm = null,
    category = null,
    queryText = null,
    limit = 25,
  } = {}
) {
  const originLat = Number(lat);
  const originLon = Number(lon);
  const normalizedCat =
    category && String(category).trim().toUpperCase() !== 'ALL'
      ? String(category).trim().toUpperCase()
      : null;
  const q = queryText ? String(queryText).trim().toLowerCase() : '';
  const maxKm = maxDistanceKm !== null && maxDistanceKm !== undefined && maxDistanceKm !== ''
    ? Number(maxDistanceKm)
    : null;

  return documents
    .map((doc) => {
      const [docLon, docLat] = doc.location.coordinates;
      const distanceKm = haversineDistanceKm(originLat, originLon, docLat, docLon);
      return {
        ...doc,
        latitude: docLat,
        longitude: docLon,
        distanceKm,
      };
    })
    .filter((doc) => {
      if (normalizedCat && doc.category !== normalizedCat) return false;
      if (maxKm !== null && !Number.isNaN(maxKm) && doc.distanceKm > maxKm) return false;
      if (q) {
        const haystack = `${doc.name} ${doc.odiaName || ''} ${doc.hindiName || ''} ${doc.summary} ${(doc.tags || []).join(' ')}`.toLowerCase();
        if (!haystack.includes(q)) return false;
      }
      return true;
    })
    .sort((a, b) => a.distanceKm - b.distanceKm || b.rating - a.rating)
    .slice(0, Math.max(1, Math.min(100, Number(limit) || 25)));
}

module.exports = {
  BALASORE_TOWN_COORDS,
  TOURISM_CATEGORIES,
  NEWS_CATEGORIES,
  LOCAL_NEWS_ARTICLES_SCHEMA,
  WEATHER_SNAPSHOTS_SCHEMA,
  TOURISM_HOTSPOTS_SCHEMA,
  BALASORE_TOURISM_SEED_DOCUMENTS,
  haversineDistanceKm,
  buildTourismGeoNearPipeline,
  filterTourismHotspots,
};
