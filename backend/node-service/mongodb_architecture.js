'use strict';

const { VALID_TOURISM_CATEGORIES } = require('./tourism_store');

const DEFAULT_DAILY_CRON_EXPRESSION = '0 6 * * *';
const DEFAULT_HOURLY_CRON_EXPRESSION = '0 * * * *';
const DEFAULT_HOURLY_INTERVAL_MS = 60 * 60 * 1000; // 1 hour (3,600,000 ms)

/**
 * MongoDB Collection Schema & Mongoose Definition for `TourismHotspots`
 * Stores Balasore tourist locations with GeoJSON Point coordinates (2dsphere index),
 * category classification, multilingual names, rich descriptions, and image galleries.
 */
const TOURISM_HOTSPOTS_MONGO_SCHEMA = Object.freeze({
  collectionName: 'TourismHotspots',
  indexes: [
    { key: { location: '2dsphere' }, name: 'idx_tourism_hotspots_location_2dsphere' },
    { key: { category: 1, rating: -1 }, name: 'idx_tourism_hotspots_category_rating' },
    { key: { id: 1 }, unique: true, name: 'idx_tourism_hotspots_id_unique' },
  ],
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['id', 'name', 'category', 'shortDescription', 'location', 'latitude', 'longitude'],
      properties: {
        id: {
          bsonType: 'string',
          description: 'Unique slug identifier for the Balasore tourism hotspot',
        },
        name: {
          bsonType: 'string',
          description: 'Display name of the hotspot in English',
        },
        odiaName: {
          bsonType: 'string',
          description: 'Display name of the hotspot in Odia script',
        },
        category: {
          enum: VALID_TOURISM_CATEGORIES,
          description: 'Primary hotspot category (BEACH, TEMPLE, NATURE, HERITAGE, CULTURE, ECO_TOURISM)',
        },
        subcategory: {
          bsonType: 'string',
          description: 'Descriptive subcategory label',
        },
        shortDescription: {
          bsonType: 'string',
          description: 'Concise summary for map markers and preview cards (8-500 chars)',
        },
        detailedDescription: {
          bsonType: 'string',
          description: 'Full narrative description and visitor guide (up to 2000 chars)',
        },
        historicalSignificance: {
          bsonType: 'string',
          description: 'Historical, architectural, or ecological significance',
        },
        location: {
          bsonType: 'object',
          required: ['type', 'coordinates'],
          description: 'GeoJSON Point [longitude, latitude] indexed with 2dsphere for proximity queries',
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
        latitude: {
          bsonType: 'double',
          minimum: -90,
          maximum: 90,
        },
        longitude: {
          bsonType: 'double',
          minimum: -180,
          maximum: 180,
        },
        images: {
          bsonType: 'array',
          description: 'Curated photo gallery for the hotspot',
          items: {
            bsonType: 'object',
            required: ['imageUrl'],
            properties: {
              id: { bsonType: ['int', 'string'] },
              imageUrl: { bsonType: 'string' },
              caption: { bsonType: 'string' },
              sortOrder: { bsonType: 'int' },
              isPrimary: { bsonType: 'bool' },
            },
          },
        },
        imageUrl: {
          bsonType: 'string',
          description: 'Primary hero image URL',
        },
        distanceFromTownKm: { bsonType: 'double' },
        address: { bsonType: 'string' },
        timings: { bsonType: 'string' },
        entryFee: { bsonType: 'string' },
        bestSeason: { bsonType: 'string' },
        nearestTransitStop: { bsonType: 'string' },
        tags: {
          bsonType: 'array',
          items: { bsonType: 'string' },
        },
        rating: { bsonType: 'double', minimum: 1.0, maximum: 5.0 },
        reviewCount: { bsonType: 'int', minimum: 0 },
      },
    },
  },
});

/**
 * MongoDB Collection Schema for `DailyNewsWeatherUpdates`
 * Stores daily and real-time synchronized Balasore weather telemetry and RSS/News API headlines.
 */
const DAILY_NEWS_WEATHER_MONGO_SCHEMA = Object.freeze({
  collectionName: 'DailyNewsWeatherUpdates',
  indexes: [
    { key: { dateKey: -1 }, unique: true, name: 'idx_daily_updates_date_key_unique' },
    { key: { generatedAt: -1 }, name: 'idx_daily_updates_generated_at_desc' },
  ],
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['dateKey', 'city', 'generatedAt', 'weather', 'news'],
      properties: {
        dateKey: {
          bsonType: 'string',
          description: 'IST calendar key (YYYY-MM-DD)',
        },
        city: {
          bsonType: 'string',
          description: 'Target district (Balasore, Odisha)',
        },
        generatedAt: {
          bsonType: 'string',
          description: 'ISO-8601 UTC generation timestamp',
        },
        trigger: {
          bsonType: 'string',
          description: 'Cron job or manual trigger identifier (e.g., CRON_DAILY_JOB, SCHEDULED_DAILY)',
        },
        digestHeadline: {
          bsonType: 'string',
        },
        weather: {
          bsonType: 'object',
          description: 'Normalized Balasore weather snapshot & 7-day forecast',
        },
        news: {
          bsonType: 'object',
          description: 'Deduplicated Balasore RSS & News API headlines organized by category',
        },
      },
    },
  },
});

/**
 * Parses a standard 5-field cron expression (`minute hour dayOfMonth month dayOfWeek`),
 * e.g. `0 6 * * *` (Daily at 06:00 IST), and returns the parsed hour and minute in IST.
 */
function parseCronScheduleExpression(cronExpression = DEFAULT_DAILY_CRON_EXPRESSION, fallbackHour = 6, fallbackMinute = 0) {
  const raw = String(cronExpression || DEFAULT_DAILY_CRON_EXPRESSION).trim();
  const parts = raw.split(/\s+/);
  if (parts.length !== 5) {
    return {
      cronExpression: `${fallbackMinute} ${fallbackHour} * * *`,
      minuteIst: fallbackMinute,
      hourIst: fallbackHour,
      isValid: false,
    };
  }
  const [minField, hourField] = parts;
  const parsedMin = /^\d+$/.test(minField) ? Number(minField) : fallbackMinute;
  const parsedHour = /^\d+$/.test(hourField) ? Number(hourField) : fallbackHour;
  const safeMinute = Math.max(0, Math.min(59, parsedMin));
  const safeHour = Math.max(0, Math.min(23, parsedHour));
  return {
    cronExpression: raw,
    minuteIst: safeMinute,
    hourIst: safeHour,
    timezone: 'Asia/Kolkata',
    isValid: true,
  };
}

/**
 * Formats a tourism store record into a canonical MongoDB `TourismHotspots` document
 * with GeoJSON `location: { type: 'Point', coordinates: [longitude, latitude] }`,
 * normalized `images` array, and ready-to-use Google Maps view & directions URLs.
 */
function formatAsTourismHotspotDocument(loc) {
  if (!loc || typeof loc !== 'object') return null;
  const latitude = Number(loc.latitude);
  const longitude = Number(loc.longitude);
  const gallery = Array.isArray(loc.images) && loc.images.length > 0
    ? loc.images.map((img, idx) => ({
        id: img.id ?? idx + 1,
        imageUrl: img.imageUrl || loc.imageUrl || '',
        caption: img.caption || loc.name || '',
        sortOrder: Number.isFinite(Number(img.sortOrder)) ? Number(img.sortOrder) : idx + 1,
        isPrimary: Boolean(img.isPrimary ?? idx === 0),
      }))
    : loc.imageUrl
    ? [
        {
          id: 1,
          imageUrl: loc.imageUrl,
          caption: loc.name || '',
          sortOrder: 1,
          isPrimary: true,
        },
      ]
    : [];

  const primaryImageUrl = loc.imageUrl || (gallery[0] ? gallery[0].imageUrl : '');
  const encodedQuery = encodeURIComponent(`${loc.name || 'Balasore'}, Odisha (${latitude},${longitude})`);
  const googleMapsViewUrl = `https://www.google.com/maps/search/?api=1&query=${latitude},${longitude}`;
  const googleMapsDirectionsUrl = `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}&travelmode=driving`;

  return {
    _id: loc.id,
    id: loc.id,
    collection: 'TourismHotspots',
    name: loc.name,
    odiaName: loc.odiaName || '',
    category: loc.category,
    subcategory: loc.subcategory || '',
    shortDescription: loc.shortDescription || '',
    detailedDescription: loc.detailedDescription || loc.shortDescription || '',
    historicalSignificance: loc.historicalSignificance || '',
    location: {
      type: 'Point',
      coordinates: [longitude, latitude],
    },
    coordinates: {
      lat: latitude,
      lon: longitude,
      lng: longitude,
    },
    latitude,
    longitude,
    distanceFromTownKm: Number(loc.distanceFromTownKm ?? 0),
    ...(loc.distanceFromCenterKm !== undefined ? { distanceFromCenterKm: Number(loc.distanceFromCenterKm) } : {}),
    ...(loc.distanceFromQueryKm !== undefined ? { distanceFromQueryKm: Number(loc.distanceFromQueryKm) } : {}),
    address: loc.address || 'Balasore, Odisha',
    timings: loc.timings || '06:00 AM - 08:00 PM',
    entryFee: loc.entryFee || 'Free',
    bestSeason: loc.bestSeason || 'October - March',
    nearestTransitStop: loc.nearestTransitStop || '',
    tags: Array.isArray(loc.tags) ? loc.tags : [],
    rating: Number(loc.rating ?? 4.5),
    reviewCount: Number(loc.reviewCount ?? 0),
    imageUrl: primaryImageUrl,
    images: gallery,
    googleMaps: {
      viewUrl: googleMapsViewUrl,
      directionsUrl: googleMapsDirectionsUrl,
      queryParam: encodedQuery,
      coordinates: { lat: latitude, lng: longitude },
    },
    createdAt: loc.createdAt || null,
    updatedAt: loc.updatedAt || null,
  };
}

function formatTourismHotspotsListResponse(listResult) {
  const hotspots = (Array.isArray(listResult?.locations) ? listResult.locations : []).map(
    formatAsTourismHotspotDocument
  );
  return {
    collection: 'TourismHotspots',
    schemaVersion: '1.0',
    geoIndex: '2dsphere',
    category: listResult?.category || 'ALL',
    query: listResult?.query || '',
    maxDistanceKm: listResult?.maxDistanceKm ?? null,
    centerCoordinates: listResult?.centerCoordinates || { lat: 21.4934, lon: 86.9135 },
    count: hotspots.length,
    totalCount: listResult?.totalCount ?? hotspots.length,
    categories: listResult?.categories || VALID_TOURISM_CATEGORIES,
    categoryCounts: listResult?.categoryCounts || {},
    bounds: listResult?.bounds || null,
    hotspots,
    locations: hotspots,
  };
}

const TOURISM_CATEGORY_TAXONOMY = Object.freeze([
  { id: 'BEACH', label: 'Beaches & Estuaries', description: 'Coastal beaches, intertidal shores, and river mouths along the Bay of Bengal.' },
  { id: 'TEMPLE', label: 'Temples & Shrines', description: 'Historic Kalinga temples, Vaishnavite shrines, and hilltop pilgrimage seats.' },
  { id: 'NATURE', label: 'Nature & Wildlife', description: 'Sal forests, wildlife sanctuaries, waterfalls, and biodiversity corridors.' },
  { id: 'HERITAGE', label: 'Heritage & Monuments', description: 'Princely palaces, archaeological precincts, and ancient monolithic monuments.' },
  { id: 'CULTURE', label: 'Literature & Culture', description: 'Memorials, district museums, artisan crafts, and cultural landmarks.' },
  { id: 'ECO_TOURISM', label: 'Eco-Tourism & Mangroves', description: 'Wetlands, mangrove trails, estuary habitats, and sustainable eco-parks.' },
]);

/**
 * MongoDB Collection Schema for `NewsArticles`
 * Stores deduplicated, categorized real-time Balasore news from RSS feeds and local news APIs.
 */
const NEWS_ARTICLES_MONGO_SCHEMA = Object.freeze({
  collectionName: 'NewsArticles',
  indexes: [
    { key: { id: 1 }, unique: true, name: 'idx_news_articles_id_unique' },
    { key: { category: 1, publishedAt: -1 }, name: 'idx_news_articles_category_published' },
    { key: { publishedAt: -1 }, name: 'idx_news_articles_published_desc' },
    { key: { isBreaking: 1, priorityScore: -1 }, name: 'idx_news_articles_breaking_priority' },
  ],
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['id', 'title', 'source', 'category', 'publishedAt', 'fetchedAt'],
      properties: {
        id: { bsonType: 'string', description: 'Deterministic SHA-1 article identifier' },
        title: { bsonType: 'string', description: 'Sanitized news headline' },
        summary: { bsonType: 'string', description: 'Clean plain-text summary (up to 300 chars)' },
        source: { bsonType: 'string', description: 'Publisher or RSS feed name' },
        sourceId: { bsonType: 'string', description: 'Internal feed identifier' },
        url: { bsonType: 'string', description: 'Validated public http/https article URL' },
        imageUrl: { bsonType: ['string', 'null'], description: 'Validated article thumbnail URL' },
        category: {
          enum: ['Local News', 'Politics', 'Community Updates', 'Weather', 'Sports', 'Tourism'],
          description: 'Balasore news section classification',
        },
        region: { bsonType: 'string', description: 'Balasore district block / sub-region code' },
        isBreaking: { bsonType: 'bool', description: 'Urgency flag for coastal/district breaking alerts' },
        priorityScore: { bsonType: 'int', minimum: 0, maximum: 100 },
        curationScore: { bsonType: 'int', minimum: 0, maximum: 100, description: 'Regional relevance & reliability curation score' },
        reliabilityTier: { bsonType: 'string', description: 'Regional source reliability tier (TIER_1_REGIONAL_DAILY, TIER_1_BROADCAST, AGGREGATOR_VERIFIED)' },
        isCurated: { bsonType: 'bool', description: 'Indicates article passed regional Balasore curation pipeline' },
        ingestionMethod: { enum: ['RSS', 'NEWS_API', 'WEB_SCRAPER'] },
        publishedAt: { bsonType: 'string', description: 'ISO-8601 publication timestamp' },
        fetchedAt: { bsonType: 'string', description: 'ISO-8601 ingestion timestamp' },
      },
    },
  },
});

/**
 * MongoDB Collection Schema for `WeatherAlerts`
 * Stores OpenWeatherMap live severe weather alerts & IMD/threshold advisories for Balasore.
 */
const WEATHER_ALERTS_MONGO_SCHEMA = Object.freeze({
  collectionName: 'WeatherAlerts',
  indexes: [
    { key: { id: 1 }, unique: true, name: 'idx_weather_alerts_id_unique' },
    { key: { triggeredAt: -1 }, name: 'idx_weather_alerts_triggered_desc' },
    { key: { severity: 1, active: 1 }, name: 'idx_weather_alerts_severity_active' },
    { key: { fingerprint: 1, triggeredAt: -1 }, name: 'idx_weather_alerts_fingerprint' },
  ],
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['id', 'location', 'severity', 'category', 'title', 'message', 'triggeredAt'],
      properties: {
        id: { bsonType: 'string' },
        fingerprint: { bsonType: 'string' },
        location: { bsonType: 'string' },
        severity: { enum: ['NORMAL', 'WARNING', 'URGENT', 'CRITICAL'] },
        category: { bsonType: 'string' },
        title: { bsonType: 'string' },
        message: { bsonType: 'string' },
        sourceType: { enum: ['THRESHOLD_ENGINE', 'OWM_OFFICIAL_ALERT'] },
        senderName: { bsonType: 'string' },
        temperatureC: { bsonType: ['double', 'null'] },
        rainfall1hMm: { bsonType: ['double', 'null'] },
        windSpeedKmh: { bsonType: ['double', 'null'] },
        provider: { bsonType: 'string' },
        active: { bsonType: 'bool' },
        triggeredAt: { bsonType: 'string' },
      },
    },
  },
});

/**
 * MongoDB Collection Schema for `HourlyPipelineLogs`
 * Tracks every hourly automated pipeline execution that fetches Balasore News API / RSS headlines
 * and OpenWeatherMap weather alerts and updates the MongoDB collections.
 */
const HOURLY_PIPELINE_LOGS_MONGO_SCHEMA = Object.freeze({
  collectionName: 'HourlyPipelineLogs',
  indexes: [
    { key: { runId: 1 }, unique: true, name: 'idx_hourly_pipeline_run_id_unique' },
    { key: { ranAt: -1 }, name: 'idx_hourly_pipeline_ran_at_desc' },
  ],
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['runId', 'ranAt', 'trigger', 'status', 'newsUpserted', 'alertsUpserted'],
      properties: {
        runId: { bsonType: 'string' },
        ranAt: { bsonType: 'string' },
        trigger: { bsonType: 'string' },
        status: { enum: ['SUCCESS', 'PARTIAL', 'FAILED'] },
        newsUpserted: { bsonType: 'int', minimum: 0 },
        alertsUpserted: { bsonType: 'int', minimum: 0 },
        weatherCondition: { bsonType: 'string' },
        temperatureC: { bsonType: ['double', 'null'] },
        alertLevel: { bsonType: 'string' },
        nextRunAt: { bsonType: 'string' },
      },
    },
  },
});

/**
 * Registers Mongoose models (`TourismHotspot`, `DailyNewsWeatherUpdate`, `NewsArticle`, `WeatherAlert`, `HourlyPipelineLog`)
 * if a Mongoose instance is supplied at runtime when `MONGODB_URI` is configured.
 */
function registerMongooseModels(mongooseInstance) {
  if (!mongooseInstance || !mongooseInstance.Schema) {
    return null;
  }
  const { Schema } = mongooseInstance;

  const HotspotImageSubSchema = new Schema(
    {
      imageUrl: { type: String, required: true },
      caption: { type: String, default: '' },
      sortOrder: { type: Number, default: 1 },
      isPrimary: { type: Boolean, default: false },
    },
    { _id: true }
  );

  const TourismHotspotMongooseSchema = new Schema(
    {
      id: { type: String, required: true, unique: true, index: true },
      name: { type: String, required: true, trim: true },
      odiaName: { type: String, default: '' },
      category: { type: String, required: true, enum: VALID_TOURISM_CATEGORIES, index: true },
      subcategory: { type: String, default: '' },
      shortDescription: { type: String, required: true },
      detailedDescription: { type: String, default: '' },
      historicalSignificance: { type: String, default: '' },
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
      latitude: { type: Number, required: true, min: -90, max: 90 },
      longitude: { type: Number, required: true, min: -180, max: 180 },
      distanceFromTownKm: { type: Number, default: 0 },
      address: { type: String, default: 'Balasore, Odisha' },
      timings: { type: String, default: '06:00 AM - 08:00 PM' },
      entryFee: { type: String, default: 'Free' },
      bestSeason: { type: String, default: 'October - March' },
      nearestTransitStop: { type: String, default: '' },
      tags: { type: [String], default: [] },
      rating: { type: Number, default: 4.5, min: 1.0, max: 5.0 },
      reviewCount: { type: Number, default: 0, min: 0 },
      imageUrl: { type: String, default: '' },
      images: { type: [HotspotImageSubSchema], default: [] },
    },
    {
      collection: 'TourismHotspots',
      timestamps: true,
    }
  );
  TourismHotspotMongooseSchema.index({ location: '2dsphere' });
  TourismHotspotMongooseSchema.index({ category: 1, rating: -1 });

  const DailyNewsWeatherMongooseSchema = new Schema(
    {
      dateKey: { type: String, required: true, unique: true, index: true },
      city: { type: String, default: 'Balasore, Odisha' },
      generatedAt: { type: String, required: true },
      trigger: { type: String, default: 'CRON_DAILY_JOB' },
      digestHeadline: { type: String, default: '' },
      weather: { type: Schema.Types.Mixed, required: true },
      news: { type: Schema.Types.Mixed, required: true },
      sources: { type: [Schema.Types.Mixed], default: [] },
    },
    {
      collection: 'DailyNewsWeatherUpdates',
      timestamps: true,
    }
  );

  const NewsArticleMongooseSchema = new Schema(
    {
      id: { type: String, required: true, unique: true, index: true },
      title: { type: String, required: true, trim: true },
      summary: { type: String, default: '' },
      source: { type: String, required: true },
      sourceId: { type: String, default: 'rss' },
      url: { type: String, default: '' },
      imageUrl: { type: String, default: null },
      category: {
        type: String,
        required: true,
        enum: ['Local News', 'Politics', 'Community Updates', 'Weather', 'Sports', 'Tourism'],
        index: true,
      },
      region: { type: String, default: 'BALASORE_DISTRICT' },
      isBreaking: { type: Boolean, default: false, index: true },
      priorityScore: { type: Number, default: 50, min: 0, max: 100 },
      curationScore: { type: Number, default: 60, min: 0, max: 100, index: true },
      reliabilityTier: { type: String, default: 'AGGREGATOR_VERIFIED' },
      isCurated: { type: Boolean, default: true },
      ingestionMethod: { type: String, enum: ['RSS', 'NEWS_API', 'WEB_SCRAPER'], default: 'RSS' },
      publishedAt: { type: String, required: true, index: true },
      fetchedAt: { type: String, required: true },
    },
    {
      collection: 'NewsArticles',
      timestamps: true,
    }
  );
  NewsArticleMongooseSchema.index({ category: 1, publishedAt: -1 });

  const WeatherAlertMongooseSchema = new Schema(
    {
      id: { type: String, required: true, unique: true, index: true },
      fingerprint: { type: String, required: true, index: true },
      location: { type: String, default: 'Balasore, Odisha' },
      severity: { type: String, required: true, enum: ['NORMAL', 'WARNING', 'URGENT', 'CRITICAL'], index: true },
      category: { type: String, required: true },
      title: { type: String, required: true },
      message: { type: String, required: true },
      sourceType: { type: String, enum: ['THRESHOLD_ENGINE', 'OWM_OFFICIAL_ALERT'], default: 'THRESHOLD_ENGINE' },
      senderName: { type: String, default: 'OpenWeatherMap' },
      temperatureC: { type: Number, default: null },
      rainfall1hMm: { type: Number, default: null },
      windSpeedKmh: { type: Number, default: null },
      provider: { type: String, default: 'OpenWeatherMap Live API' },
      active: { type: Boolean, default: true, index: true },
      triggeredAt: { type: String, required: true, index: true },
    },
    {
      collection: 'WeatherAlerts',
      timestamps: true,
    }
  );

  const HourlyPipelineLogMongooseSchema = new Schema(
    {
      runId: { type: String, required: true, unique: true, index: true },
      ranAt: { type: String, required: true, index: true },
      trigger: { type: String, default: 'HOURLY_SCHEDULER' },
      status: { type: String, enum: ['SUCCESS', 'PARTIAL', 'FAILED'], default: 'SUCCESS' },
      newsUpserted: { type: Number, default: 0 },
      alertsUpserted: { type: Number, default: 0 },
      weatherCondition: { type: String, default: '' },
      temperatureC: { type: Number, default: null },
      alertLevel: { type: String, default: 'NORMAL' },
      nextRunAt: { type: String, default: '' },
    },
    {
      collection: 'HourlyPipelineLogs',
      timestamps: true,
    }
  );

  return {
    TourismHotspot:
      mongooseInstance.models.TourismHotspot ||
      mongooseInstance.model('TourismHotspot', TourismHotspotMongooseSchema),
    DailyNewsWeatherUpdate:
      mongooseInstance.models.DailyNewsWeatherUpdate ||
      mongooseInstance.model('DailyNewsWeatherUpdate', DailyNewsWeatherMongooseSchema),
    NewsArticle:
      mongooseInstance.models.NewsArticle ||
      mongooseInstance.model('NewsArticle', NewsArticleMongooseSchema),
    WeatherAlert:
      mongooseInstance.models.WeatherAlert ||
      mongooseInstance.model('WeatherAlert', WeatherAlertMongooseSchema),
    HourlyPipelineLog:
      mongooseInstance.models.HourlyPipelineLog ||
      mongooseInstance.model('HourlyPipelineLog', HourlyPipelineLogMongooseSchema),
  };
}

function getMongoArchitectureSpec() {
  const mongoUriConfigured = Boolean((process.env.MONGODB_URI || '').trim());
  const cronSpec = parseCronScheduleExpression(
    process.env.DAILY_CRON_SCHEDULE || DEFAULT_DAILY_CRON_EXPRESSION
  );
  const hourlyIntervalMs = Math.max(
    60 * 1000,
    Number(process.env.HOURLY_PIPELINE_INTERVAL_MS || DEFAULT_HOURLY_INTERVAL_MS)
  );
  return {
    service: 'balasore-nodejs-mongodb-realtime-service',
    databaseEngine: mongoUriConfigured ? 'MongoDB (MONGODB_URI)' : 'MongoDB-Compatible Document Store (SQLite Backing)',
    mongoUriConfigured,
    hourlyPipeline: {
      cronExpression: process.env.HOURLY_CRON_SCHEDULE || DEFAULT_HOURLY_CRON_EXPRESSION,
      intervalMs: hourlyIntervalMs,
      intervalMinutes: Math.round(hourlyIntervalMs / 60000),
      timezone: 'Asia/Kolkata',
      scheduleDescription: 'Automated hourly data pipeline fetching Balasore News API / RSS headlines & OpenWeatherMap alerts into MongoDB every 60 minutes',
      sources: ['NewsAPI.org (NEWS_API_KEY)', 'Balasore Multi-Source RSS', 'OpenWeatherMap 2.5 + One Call 3.0 Alerts'],
      targetCollections: ['NewsArticles', 'WeatherAlerts', 'DailyNewsWeatherUpdates', 'HourlyPipelineLogs'],
    },
    cronJob: {
      cronExpression: cronSpec.cronExpression,
      timezone: cronSpec.timezone,
      scheduleDescription: `Automatic daily Balasore weather & RSS news sync at ${String(cronSpec.hourIst).padStart(2, '0')}:${String(cronSpec.minuteIst).padStart(2, '0')} IST`,
    },
    collections: {
      TourismHotspots: TOURISM_HOTSPOTS_MONGO_SCHEMA,
      DailyNewsWeatherUpdates: DAILY_NEWS_WEATHER_MONGO_SCHEMA,
      NewsArticles: NEWS_ARTICLES_MONGO_SCHEMA,
      WeatherAlerts: WEATHER_ALERTS_MONGO_SCHEMA,
      HourlyPipelineLogs: HOURLY_PIPELINE_LOGS_MONGO_SCHEMA,
    },
    tourismCategories: TOURISM_CATEGORY_TAXONOMY,
    endpoints: {
      tourismList: 'GET /api/tourism?category=ALL&q=&lat=&lon=&radiusKm=',
      tourismSchema: 'GET /api/tourism/schema',
      tourismCategories: 'GET /api/tourism/categories',
      tourismHotspotsList: 'GET /api/tourism/hotspots?category=ALL&q=&lat=&lon=&radiusKm=',
      tourismHotspotDetail: 'GET /api/tourism/hotspots/:id',
      tourismHotspotCreate: 'POST /api/tourism/hotspots',
      hourlyPipelineStatus: 'GET /api/pipeline/hourly',
      hourlyPipelineRun: 'POST /api/pipeline/hourly/run',
      dailyUpdatesLatest: 'GET /api/daily-updates',
      dailyUpdatesHistory: 'GET /api/daily-updates/history',
      dailyUpdatesTriggerRefresh: 'POST /api/daily-updates/refresh',
      liveWeather: 'GET /api/weather/balasore',
      liveWeatherAlerts: 'GET /api/weather/alerts',
      checkWeatherAlerts: 'POST /api/weather/alerts/check',
      liveNews: 'GET /api/news',
      liveNewsBalasore: 'GET /api/news/balasore',
      regionalNewsSources: 'GET /api/news/sources',
      dailyCuratedNews: 'GET /api/news/curated/daily',
      dailyCuratedNewsRun: 'POST /api/news/curated/daily/run',
      refreshNews: 'POST /api/news/refresh',
      storedNews: 'GET /api/news/stored',
      googleMapsConfig: 'GET /api/config/maps',
    },
  };
}

module.exports = {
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
};
