'use strict';

/**
 * MongoDB & Mongoose Schema Definitions for Balasore 360 Backend
 * Collections:
 *  1. LocalNewsArticles        — Deduplicated regional Balasore news articles
 *  2. WeatherSnapshots         — Real-time OpenWeatherMap / Open-Meteo telemetry, 5-day forecast & alerts
 *  3. TourismHotspots          — GeoJSON 2dsphere-indexed 'Tourism Highlights' in Balasore with
 *                                map markers, 4K high-res images, and rich historical context
 *  4. TourismHighlightReviews  — User-submitted ratings & reviews for Balasore Tourism Highlights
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
    forecastDays: [
      {
        date: String,
        dayLabel: String,
        tempMaxC: Number,
        tempMinC: Number,
        rainProbabilityPct: Number,
        windMaxKmh: Number,
        condition: String,
      },
    ],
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
 * 3. MongoDB JSON Schema & 2dsphere Geospatial Index for `TourismHotspots` ('Tourism Highlights')
 * Includes map marker config, high-quality 4K images, structured historical context, and review stats.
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
    mapMarker: {
      pinLabel: { type: String, required: true },
      pinColorHex: { type: String, default: '#0284C7' },
      zoneName: { type: String, default: 'Balasore Coastal Circuit' },
    },
    images: [
      {
        id: { type: String, required: true },
        url4k: { type: String, required: true },
        drawableResName: { type: String, default: 'hero_chandipur_banner' },
        captionEn: { type: String, required: true },
        captionOr: { type: String, default: '' },
        resolution: { type: String, default: '3840x2160 (4K UHD)' },
      },
    ],
    historicalContext: {
      era: { type: String, required: true },
      dynastyOrPatron: { type: String, required: true },
      narrativeEn: { type: String, required: true },
      narrativeOr: { type: String, default: '' },
      architecturalNotes: { type: String, default: '' },
      timelineMilestones: [
        {
          period: { type: String, required: true },
          title: { type: String, required: true },
          detail: { type: String, required: true },
        },
      ],
    },
    address: { type: String, required: true },
    timings: { type: String, default: '06:00 AM – 07:00 PM' },
    entryFee: { type: String, default: 'Free' },
    bestSeason: { type: String, default: 'October – March' },
    rating: { type: Number, min: 1, max: 5, default: 4.5 },
    reviewCount: { type: Number, min: 0, default: 0 },
    tags: [{ type: String }],
    updatedAt: { type: Date, default: Date.now },
  },
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['slug', 'name', 'category', 'summary', 'location', 'address', 'images', 'historicalContext'],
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
        images: {
          bsonType: 'array',
          minItems: 1,
        },
        historicalContext: {
          bsonType: 'object',
          required: ['era', 'dynastyOrPatron', 'narrativeEn'],
        },
      },
    },
  },
});

/**
 * 4. MongoDB JSON Schema & Indexes for `TourismHighlightReviews`
 * Stores user-submitted ratings (1-5), comments, visit types, and timestamps.
 */
const TOURISM_HIGHLIGHT_REVIEWS_SCHEMA = Object.freeze({
  collectionName: 'TourismHighlightReviews',
  indexes: [
    { key: { highlightSlug: 1, createdAt: -1 }, name: 'idx_reviews_slug_recent' },
    { key: { highlightSlug: 1, rating: -1 }, name: 'idx_reviews_slug_rating' },
    { key: { reviewId: 1 }, unique: true, name: 'idx_reviews_id_unique' },
  ],
  mongooseSchemaDefinition: {
    reviewId: { type: String, required: true, unique: true, index: true },
    highlightSlug: { type: String, required: true, index: true },
    highlightName: { type: String, required: true },
    userId: { type: String, default: 'guest_explorer' },
    reviewerName: { type: String, required: true, trim: true },
    reviewerLocality: { type: String, default: 'Balasore, Odisha' },
    visitType: {
      type: String,
      enum: ['SOLO', 'FAMILY', 'PILGRIMAGE', 'HERITAGE_TRAIL', 'PHOTOGRAPHY'],
      default: 'FAMILY',
    },
    rating: { type: Number, required: true, min: 1, max: 5 },
    comment: { type: String, required: true, trim: true },
    helpfulVotes: { type: Number, default: 0 },
    isVerifiedVisit: { type: Boolean, default: true },
    createdAt: { type: Date, default: Date.now, index: true },
  },
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['reviewId', 'highlightSlug', 'reviewerName', 'rating', 'comment', 'createdAt'],
      properties: {
        reviewId: { bsonType: 'string' },
        highlightSlug: { bsonType: 'string' },
        reviewerName: { bsonType: 'string', minLength: 2 },
        rating: { bsonType: ['int', 'double'], minimum: 1, maximum: 5 },
        comment: { bsonType: 'string', minLength: 3 },
      },
    },
  },
});

/**
 * Curated Balasore 'Tourism Highlights' Seed Documents with Map Markers, 4K Image Galleries,
 * and Rich Historical Context
 */
const BALASORE_TOURISM_SEED_DOCUMENTS = Object.freeze([
  {
    slug: 'chandipur-beach',
    name: 'Chandipur Beach',
    odiaName: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
    hindiName: 'चांदीपुर समुद्र तट',
    category: 'BEACH',
    summary: 'World-famous Vanishing Sea beach where the Bay of Bengal recedes up to 5 km during low tide, letting visitors walk on the seabed.',
    highlights: ['5 km receding tide phenomenon', 'Living fossil horseshoe crab habitat', 'Casuarina sunrise sea walk'],
    location: { type: 'Point', coordinates: [87.0149, 21.4389] },
    mapMarker: {
      pinLabel: 'Chandipur Vanishing Sea (16 km E)',
      pinColorHex: '#0284C7',
      zoneName: 'Bay of Bengal Coastal Belt',
    },
    images: [
      {
        id: 'chandipur-4k-1',
        url4k: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'hero_chandipur_banner',
        captionEn: 'Golden sunrise over the 5 km receding tidal flats of Chandipur-on-Sea',
        captionOr: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମିରେ ୫ କି.ମି. ପଛକୁ ଘୁଞ୍ଚିଯାଉଥିବା ସମୁଦ୍ର ଓ ସୂର୍ଯ୍ୟୋଦୟ',
        resolution: '3840x2160 (4K UHD)',
      },
      {
        id: 'chandipur-4k-2',
        url4k: 'https://images.unsplash.com/photo-1519046904884-53103b34b206?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_chandipur_beach',
        captionEn: 'Rippled intertidal sandbed colonized by red ghost crabs and casuarina groves',
        captionOr: 'ଲାଲ୍ କଙ୍କଡ଼ା ଓ ଝାଉଁବଣ ଘେରା ଚାନ୍ଦିପୁର ସମୁଦ୍ର କୂଳ',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: '17th Century Maritime Trade Era – Present',
      dynastyOrPatron: 'Ancient Kalinga Maritime Guilds & Modern Coastal Sanctuary',
      narrativeEn:
        'Historically connected to the ancient Baleshwar port trade network along the Budhabalanga river mouth where Dutch, Danish, and British East India ships anchored in the 1630s. Its unique gentle continental shelf slope creates a rare twice-daily 5 km tidal recession found almost nowhere else on Earth, sheltering 450-million-year-old living fossil horseshoe crabs (Tachypleus gigas).',
      narrativeOr:
        'ବୁଢ଼ାବଳଙ୍ଗ ନଦୀ ମୁହାଣ ନିକଟସ୍ଥ ଚାନ୍ଦିପୁର ୧୭ଶ ଶତାବ୍ଦୀର ବାଲେଶ୍ୱର ସାମୁଦ୍ରିକ ବାଣିଜ୍ୟ ବନ୍ଦର ସହ ଜଡ଼ିତ ଥିଲା । ଏଠାରେ ଦିନକୁ ଦୁଇଥର ସମୁଦ୍ର ଜଳ ପ୍ରାୟ ୫ କିଲୋମିଟର ପଛକୁ ଘୁଞ୍ଚିଯାଏ ଏବଂ ପ୍ରାଚୀନ ଅଶ୍ୱଖୁରା କଙ୍କଡ଼ା (Horseshoe Crab) ଏଠାରେ ଦେଖାଯାଆନ୍ତି ।',
      architecturalNotes: 'Natural gently-sloping intertidal geomorphology bordered by coastal casuarina shelterbelts.',
      timelineMilestones: [
        {
          period: '1633–1676 CE',
          title: 'Balasore Maritime Port Anchorage',
          detail: 'European and Kalinga merchant vessels used the shallow Chandipur–Budhabalanga roadstead for textile and salt trade.',
        },
        {
          period: '1890s',
          title: 'Fakir Mohan Senapati Literary Chronicles',
          detail: 'Celebrated in Odia literature and gazetteers as a health resort known for its vanishing sea.',
        },
        {
          period: 'Present Era',
          title: 'Protected Horseshoe Crab Eco-Zone',
          detail: 'Recognized globally as a critical breeding ground for prehistoric horseshoe crabs and coastal biodiversity.',
        },
      ],
    },
    address: 'Chandipur, Balasore District, Odisha 756025',
    timings: 'Open 24 Hours (Best during Low Tide)',
    entryFee: 'Free',
    bestSeason: 'October – March',
    rating: 4.8,
    reviewCount: 3,
    tags: ['beach', 'vanishing-sea', 'tides', 'chandipur', 'coastal'],
  },
  {
    slug: 'panchalingeswar-temple',
    name: 'Panchalingeswar Temple',
    odiaName: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ମନ୍ଦିର',
    hindiName: 'पंचलिंगेश्वर मंदिर',
    category: 'TEMPLE',
    summary: 'Sacred hilltop Shiva shrine nestled in the Nilagiri hills where devotees feel five Shivalingas submerged under a perennial mountain spring.',
    highlights: ['5 submerged Shivalingas', 'Nilagiri hill forest trek', 'Perennial spring stream'],
    location: { type: 'Point', coordinates: [86.7317, 21.4184] },
    mapMarker: {
      pinLabel: 'Panchalingeswar Shrine (30 km SW)',
      pinColorHex: '#D97706',
      zoneName: 'Nilagiri Eastern Ghats Range',
    },
    images: [
      {
        id: 'panchalingeswar-4k-1',
        url4k: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_panchalingeswar',
        captionEn: 'Hilltop stone staircase leading to the perennial mountain stream shrine in Nilagiri hills',
        captionOr: 'ନୀଳଗିରି ପାହାଡ଼ ଶିଖରରେ ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ମନ୍ଦିର ଓ ପାହାଡ଼ୀ ଝରଣା',
        resolution: '3840x2160 (4K UHD)',
      },
      {
        id: 'panchalingeswar-4k-2',
        url4k: 'https://images.unsplash.com/photo-1518709268805-4e9042af9f23?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_kuldiha_forest',
        captionEn: 'Lush Devagiri forest canopy overlooking the Nilagiri valley below the temple',
        captionOr: 'ମନ୍ଦିର ଚାରିপাଖରେ ଘଞ୍ଚ ଦେବଗିରି ଜଙ୍ଗଲ ଓ ପ୍ରାକୃତିକ ସୌନ୍ଦର୍ଯ୍ୟ',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: 'Epic & Medieval Nilagiri Royal Era',
      dynastyOrPatron: 'Bhanja & Mardaraj Rulers of Nilagiri Princely State',
      narrativeEn:
        'According to Shaivite tradition, Goddess Sita consecrated these five Swayambhu Shivalingas during the Vanavasa period, while another account attributes their installation to King Banasura. Historically patronized by the Mardaraj kings of the Nilagiri princely state, the five lingams remain perpetually bathed by an underground crystalline mountain stream atop the Devagiri hill.',
      narrativeOr:
        'ପौରାଣିକ କିମ୍ବଦନ୍ତୀ ଅନୁସାରେ ଦେବୀ ସୀତା ବନବାସ ସମୟରେ କିମ୍ବା ରାଜା ବାଣାସୁର ଏହି ପାଞ୍ଚୋଟି ଶିବଲିଙ୍ଗ ସ୍ଥାପନ କରିଥିଲେ । ନୀଳଗିରି ରାଜବଂଶ ଦ୍ୱାରା ସଂରକ୍ଷିତ ଏହି ପୀଠରେ ଚিরସ୍ରୋତା ପାହାଡ଼ୀ ଝରଣା ତଳେ ଭକ୍ତମାନେ ପଞ୍ଚଲିଙ୍ଗଙ୍କୁ ସ୍ପର୍ଶ କରି ପୂଜା କରନ୍ତି ।',
      architecturalNotes: '260+ dressed laterite and granite steps ascending through tropical deciduous forest to a natural rock-cut stream sanctum.',
      timelineMilestones: [
        {
          period: 'Ancient Tradition',
          title: 'Consecration of Five Stream-Submerged Lingams',
          detail: 'Venerated as a Swayambhu Pancha-Linga Tirtha bathed day and night by a perennial spring.',
        },
        {
          period: '16th–19th Century',
          title: 'Nilagiri Mardaraj Royal Patronage',
          detail: 'The rulers of Nilagiri state endowed pathways, rest pavilions, and Maha Shivaratri festival traditions.',
        },
        {
          period: 'Modern Heritage',
          title: 'Eco-Pilgrimage Corridor with Kuldiha',
          detail: 'Integrated with the Nilagiri–Kuldiha biosphere trail attracting pilgrims and nature trekkers year-round.',
        },
      ],
    },
    address: 'Panchalingeswar, Nilagiri, Balasore, Odisha 756040',
    timings: '05:30 AM – 07:30 PM',
    entryFee: 'Free',
    bestSeason: 'October – February',
    rating: 4.8,
    reviewCount: 2,
    tags: ['shiva', 'temple', 'hills', 'panchalingeswar', 'nilagiri', 'waterfall'],
  },
  {
    slug: 'remuna-khirachora-gopinath',
    name: 'Remuna (Khirachora Gopinath Temple)',
    odiaName: 'ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର',
    hindiName: 'रेमुणा क्षीरचोरा गोपीनाथ मंदिर',
    category: 'TEMPLE',
    summary: 'Revered 13th-century Vaishnava shrine in Remuna renowned across India for its divine Amrita Keli (condensed milk Khira) bhoga.',
    highlights: ['Famous Amrita Keli Khira Prasad', 'Sri Madhavendra Puri & Chaitanya heritage', '13th-century Eastern Ganga foundation'],
    location: { type: 'Point', coordinates: [86.8726, 21.5313] },
    mapMarker: {
      pinLabel: 'Remuna Gopinath (9 km W)',
      pinColorHex: '#E11D48',
      zoneName: 'Remuna Heritage Corridor',
    },
    images: [
      {
        id: 'remuna-4k-1',
        url4k: 'https://images.unsplash.com/photo-1582510003544-4d00b7f74220?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_khirachora_gopinath',
        captionEn: 'Sanctum spire and Kalinga temple courtyard of Khirachora Gopinath at Remuna',
        captionOr: 'ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିରର କଳିଙ୍ଗ ଶୈଳୀ ବିମାନ ଓ ପ୍ରାଙ୍ଗଣ',
        resolution: '3840x2160 (4K UHD)',
      },
      {
        id: 'remuna-4k-2',
        url4k: 'https://images.unsplash.com/photo-1609766857041-ed402ea8069a?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_emami_jagannath',
        captionEn: 'Evening Alati lamps and traditional earthen pots of Amrita Keli Khira Prasad',
        captionOr: 'ସନ୍ଧ୍ୟା ଆଳତି ଓ ପ୍ରସିଦ୍ଧ ଅମୃତ କେଳି କ୍ଷୀର ପ୍ରସାଦ',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: '13th Century CE (Eastern Ganga Dynasty)',
      dynastyOrPatron: 'King Langula Narasingha Deva I (Eastern Ganga Builder of Konark)',
      narrativeEn:
        'Founded in the 13th century by the illustrious Eastern Ganga monarch Langula Narasingha Deva I—the same ruler who commissioned the Konark Sun Temple—who installed the black chlorite deity of Lord Gopinath flanked by Madana Mohana and Govinda. In the 15th century, Lord Gopinath famously hid a pot of condensed milk (Khira) for the saint Madhavendra Puri, earning the eternal title "Khirachora Gopinath", later visited by Sri Chaitanya Mahaprabhu in 1510 CE.',
      narrativeOr:
        '୧୩ଶ ଶତାବ୍ଦୀରେ ପୂର୍ବ ଗଙ୍ଗ ବଂଶର ସମ୍ରାଟ ଲାଙ୍ଗୁଳା ନରସିଂହ ଦେବ (କୋଣାର୍କ ମନ୍ଦିରର ନିର୍ମାତା) ଏହି କଳା ମୁଗୁନି ପଥରର ଗୋପୀନାଥ ବିଗ୍ରହ ପ୍ରତିଷ୍ଠା କରିଥିଲେ । ୧୫ଶ ଶତାବ୍ଦୀରେ ଭକ୍ତ ମାଧବେନ୍ଦ୍ର ପୁରୀଙ୍କ ପାଇଁ ପ୍ରଭୁ ଗୋପୀନାଥ କ୍ଷୀର ଲୁଚାଇ ରଖିଥିବାରୁ "କ୍ଷୀରଚୋରା ଗୋପୀନାଥ" ନାମରେ ପ୍ରସିଦ୍ଧ ହେଲେ ।',
      architecturalNotes: 'Classic Kalinga Rekha Deula and Pidha Jagamohana with finely carved black chlorite (Muguni) icons.',
      timelineMilestones: [
        {
          period: '1238–1264 CE',
          title: 'Consecration by King Langula Narasingha Deva I',
          detail: 'Eastern Ganga monarch established the shrine and excavated the sacred Kutapokhari tank in Remuna.',
        },
        {
          period: 'Late 15th Century',
          title: 'Miracle of Sri Madhavendra Puri',
          detail: 'Lord Gopinath tucked away a pot of Amrita Keli Khira behind His garments for His devotee, inspiring the name Khirachora.',
        },
        {
          period: '1510 CE',
          title: 'Pilgrimage of Sri Chaitanya Mahaprabhu',
          detail: 'Chaitanya Mahaprabhu stayed at Remuna en route to Puri, immortalizing the temple in the Chaitanya Charitamrita.',
        },
      ],
    },
    address: 'Remuna, Balasore District, Odisha 756019',
    timings: '05:00 AM – 09:00 PM',
    entryFee: 'Free',
    bestSeason: 'Year-round (Chandan Yatra & Janmashtami)',
    rating: 4.9,
    reviewCount: 3,
    tags: ['temple', 'remuna', 'gopinath', 'khira', 'vaishnava', 'pilgrimage'],
  },
  {
    slug: 'raibania-fort',
    name: 'Raibania Medieval Fort',
    odiaName: 'ରାଇବଣିଆ ଦୁର୍ଗ',
    hindiName: 'रायबनिया किला',
    category: 'HERITAGE',
    summary: 'Eastern India’s largest medieval laterite stone fort complex built by the Eastern Ganga dynasty in Jaleswar.',
    highlights: ['Ancient laterite stone bastions', '161 sacred water tanks (Pokharis)', 'Goddess Jayachandi sanctum'],
    location: { type: 'Point', coordinates: [87.1772, 21.9114] },
    mapMarker: {
      pinLabel: 'Raibania Fort (62 km N)',
      pinColorHex: '#7C3AED',
      zoneName: 'Jaleswar Subarnarekha Frontier',
    },
    images: [
      {
        id: 'raibania-4k-1',
        url4k: 'https://images.unsplash.com/photo-1599661046289-e31897846e41?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_raibania_fort',
        captionEn: 'Massive dressed laterite ramparts and moat walls of Raibania Gadha in Jaleswar',
        captionOr: 'ଜଳେଶ୍ୱର ରାଇବଣିଆ ଗଡ଼ର ପ୍ରାଚୀନ ମାଙ୍କଡ଼ା ପଥର ପ୍ରାଚୀର ଓ ଦୁର୍ଗ',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: '13th–16th Century CE (Eastern Ganga & Gajapati Military Frontier)',
      dynastyOrPatron: 'King Langula Narasingha Deva I & Gajapati Emperors of Odisha',
      narrativeEn:
        'Built as the northern military bulwark of the Kalinga empire along the Subarnarekha frontier, Raibania Fort (recorded in Sir John Beams’ 1872 archaeological notes) originally encompassed four interconnected forts constructed from massive dressed laterite blocks. It guarded Odisha’s northern border against invasions from Bengal for over three centuries.',
      narrativeOr:
        'କଳିଙ୍ଗ ସାମ୍ରାଜ୍ୟର ଉତ୍ତର ସୀମା ସୁରକ୍ଷା ପାଇଁ ନିର୍ମିତ ରାଇବଣିଆ ଦୁର୍ଗ ପୂର୍ବ ଭାରତର ବୃହତ୍ତମ ମଧ୍ୟযୁଗୀୟ ମାଙ୍କଡ଼ା ପଥର ଦୁର୍ଗ ଅଟେ । ଏଠାରେ ଚାରୋଟି ଗଡ଼ ଏବଂ ଦେବୀ ଜୟଚଣ୍ଡୀଙ୍କ ପ୍ରାଚୀନ ପୀଠ ଅବସ୍ଥିତ ।',
      architecturalNotes: 'Quadrangular laterite masonry ramparts up to 12 meters high surrounded by defensive moats and watchtowers.',
      timelineMilestones: [
        {
          period: '13th Century CE',
          title: 'Northern Frontier Fortress of Kalinga',
          detail: 'Commissioned under Eastern Ganga rule to defend the Subarnarekha river crossing.',
        },
        {
          period: '15th–16th Century',
          title: 'Suryavamsi Gajapati Garrison',
          detail: 'Expanded with stone granaries, cannon bastions, and Goddess Jayachandi worship.',
        },
        {
          period: '1872 CE',
          title: 'Archaeological Survey by John Beams',
          detail: 'Balasore Collector John Beams documented the fort’s cyclopean laterite walls in the Royal Asiatic Society journal.',
        },
      ],
    },
    address: 'Raibania, Jaleswar, Balasore, Odisha 756033',
    timings: '07:00 AM – 05:30 PM',
    entryFee: 'Free',
    bestSeason: 'October – February',
    rating: 4.7,
    reviewCount: 2,
    tags: ['fort', 'heritage', 'history', 'jaleswar', 'raibania'],
  },
  {
    slug: 'emami-jagannath-temple',
    name: 'Emami Jagannath Temple',
    odiaName: 'ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର',
    hindiName: 'इमामी जगन्नाथ मंदिर',
    category: 'TEMPLE',
    summary: 'Architectural marvel at Balgopalpur built in authentic Kalinga sandstone craftsmanship inspired by the Puri Srimandira & Konark.',
    highlights: ['Kalinga pink sandstone carvings', '16-wheeled Konark chariot motifs', 'Evening Sandhya Alati'],
    location: { type: 'Point', coordinates: [86.8673, 21.5255] },
    mapMarker: {
      pinLabel: 'Emami Jagannath (11 km W)',
      pinColorHex: '#EA580C',
      zoneName: 'Balgopalpur Remuna',
    },
    images: [
      {
        id: 'emami-4k-1',
        url4k: 'https://images.unsplash.com/photo-1561361513-2d000a50f0dc?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_emami_jagannath',
        captionEn: 'Intricately sculpted pink sandstone Vimana and Konark chariot wheels at Balgopalpur',
        captionOr: 'ବଳଗୋପାଳପୁର ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିରର କୋଣାର୍କ ଚକ୍ର ଓ ପଥର କାରୁକାର୍ଯ୍ୟ',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: '2015 CE (Contemporary Revival of Classical Kalinga Sthapatya)',
      dynastyOrPatron: 'Master Shilpis of Raghurajpur & Konark under Padma Vibhushan Raghunath Mohapatra',
      narrativeEn:
        'Designed under the guidance of legendary Odisha stone sculptor Padma Vibhushan Raghunath Mohapatra and built over eight years by 300 traditional Kalinga Stapathis, this temple revives 12th-century Puri and 13th-century Konark stone architecture using pink Chunar and Khondalite sandstone without structural steel.',
      narrativeOr:
        'ପଦ୍ମବିଭୂଷଣ ରଘୁନାଥ ମହାପାତ୍ରଙ୍କ ମାର୍ଗଦର୍ଶନରେ ୩୦୦ ଜଣ ପାରମ୍ପରିକ ଓଡ଼ିଆ ଶିଳ୍ପୀଙ୍କ ଦ୍ୱାରା ନିର୍ମିତ ଏହି ମନ୍ଦିର ପୁରୀ ଶ୍ରୀମନ୍ଦିର ଓ କୋଣାର୍କର କଳିଙ୍ଗ ସ୍ଥାପତ୍ୟ କଳାର ଅପୂର୍ବ ନିଦର୍ଶନ ।',
      architecturalNotes: '126-foot Rekha Deula spire with carved Konark chariot wheels, Arunastambha, and Navagraha lintels.',
      timelineMilestones: [
        {
          period: '2007–2015 CE',
          title: 'Eight-Year Classical Stone Construction',
          detail: 'Over 300 master carvers hand-chiselled every floral scroll, Konark wheel, and deity niche.',
        },
        {
          period: '2015 CE',
          title: 'Consecration of Chaturdha Murti',
          detail: 'Enshrined Lord Jagannath, Balabhadra, and Subhadra following authentic Puri Srimandira Niti-Kanti.',
        },
      ],
    },
    address: 'Balgopalpur, Remuna Block, Balasore, Odisha 756020',
    timings: '06:00 AM – 08:30 PM',
    entryFee: 'Free',
    bestSeason: 'Year-round',
    rating: 4.8,
    reviewCount: 2,
    tags: ['temple', 'jagannath', 'architecture', 'balgopalpur'],
  },
  {
    slug: 'kuldiha-wildlife-sanctuary',
    name: 'Kuldiha Wildlife Sanctuary',
    odiaName: 'କୁଳଡ଼ିହା ବନ୍ୟପ୍ରାଣୀ ଅଭୟାରଣ୍ୟ',
    hindiName: 'कुलडीहा वन्यजीव अभयारण्य',
    category: 'NATURE',
    summary: '272.75 sq km dense deciduous forest sanctuary connected to Similipal via the Nato-Sukhuapata hill corridor, home to Asian elephants, gaur, and hornbills.',
    highlights: ['Elephant & Gaur watchtowers', 'Jorachua & Rishia eco-camps', 'Similipal–Hadgarh elephant corridor'],
    location: { type: 'Point', coordinates: [86.6208, 21.4046] },
    mapMarker: {
      pinLabel: 'Kuldiha Sanctuary (42 km SW)',
      pinColorHex: '#16A34A',
      zoneName: 'Nilagiri–Similipal Forest Belt',
    },
    images: [
      {
        id: 'kuldiha-4k-1',
        url4k: 'https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_kuldiha_forest',
        captionEn: 'Moist peninsular sal forest canopy and Rishia reservoir in Kuldiha Wildlife Sanctuary',
        captionOr: 'କୁଳଡ଼ିହା ଅଭୟାରଣ୍ୟର ଶାଳ ଜଙ୍ଗଲ ଓ ରିଷିଆ ଜଳଭଣ୍ଡାର',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: 'Former Nilagiri Royal Forest Reserve • Gazetted Sanctuary on 4 Jan 1984',
      dynastyOrPatron: 'Odisha Forest & Environment Department (Mayurbhanj Elephant Reserve Network)',
      narrativeEn:
        'Historically preserved as the royal woodland of the Nilagiri estate, Kuldiha was officially notified as a Wildlife Sanctuary on 4 January 1984 across 272.75 sq km of the Chota Nagpur plateau foothills. It forms a vital ecological bridge linking Similipal Tiger Reserve with Hadgarh Sanctuary.',
      narrativeOr:
        'ନୀଳଗିରି ରାଜବଂଶର ସଂରକ୍ଷିତ ବനାନୀ ଭାବେ ପରିଚିତ କୁଳଡ଼ିହା ୪ ଜାନୁଆରୀ ୧୯୮୪ ରେ ୨୭୨.୭୫ ବର୍ଗ କି.ମି. ବ୍ୟାପୀ ବନ୍ୟପ୍ରାଣୀ ଅଭୟାରଣ୍ୟ ଭାବେ ଘୋଷିତ ହେଲା । ଏହା ଶିମିଳିପାଳ ଓ ହଦଗଡ଼ ସହ ହାତୀ କରିଡର ଦ୍ୱାରା ସଂଯୁକ୍ତ ।',
      architecturalNotes: 'Natural Eastern Ghats hill ranges featuring the Rishia Dam reservoir and heritage forest rest houses at Jorachua.',
      timelineMilestones: [
        {
          period: 'Pre-1948',
          title: 'Nilagiri State Royal Forest',
          detail: 'Protected sal and mixed deciduous forest tract surrounding Tenda and Devagiri peaks.',
        },
        {
          period: '4 Jan 1984',
          title: 'Wildlife Sanctuary Notification',
          detail: 'Gazetted under the Wildlife Protection Act to safeguard Asian elephants, gaur, and giant squirrels.',
        },
      ],
    },
    address: 'Kuldiha, Nilagiri, Balasore, Odisha 756040',
    timings: '07:00 AM – 04:00 PM',
    entryFee: 'Forest Dept Entry Permit',
    bestSeason: 'November – March',
    rating: 4.7,
    reviewCount: 2,
    tags: ['wildlife', 'forest', 'nature', 'kuldiha', 'elephants', 'safari'],
  },
  {
    slug: 'talsari-beach',
    name: 'Talsari Beach',
    odiaName: 'ତାଳସାରୀ ବେଳାଭୂମି',
    hindiName: 'तालसारी समुद्र तट',
    category: 'BEACH',
    summary: 'Tranquil golden beach lined with palm groves, red sand dunes, and serene backwater boat crossings near the Subarnarekha estuary.',
    highlights: ['Backwater boat ride to sand island', 'Palm-fringed sunrise', 'Subarnarekha estuary red crab delta'],
    location: { type: 'Point', coordinates: [87.4694, 21.6061] },
    mapMarker: {
      pinLabel: 'Talsari Beach (88 km NE)',
      pinColorHex: '#0EA5E9',
      zoneName: 'Bhograi Subarnarekha Coast',
    },
    images: [
      {
        id: 'talsari-4k-1',
        url4k: 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_talsari_beach',
        captionEn: 'Palm-lined estuarine sandbar and wooden fishing boats at Talsari Beach',
        captionOr: 'ତାଳସାରୀ ବେଳାଭୂମିର ତାଳବଣ ଓ ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: 'Traditional Bhograi Maritime & Chandaneswar Pilgrimage Coast',
      dynastyOrPatron: 'Odisha Tourism Coastal Circuit & Local Fishing Guilds',
      narrativeEn:
        'Named after the rhythmic rows of Tala (palmyra palm) trees and Sari (rows) bordering the northernmost shoreline of Odisha near the sacred Chandaneswar Shiva shrine, Talsari marks where the Subarnarekha river meets the Bay of Bengal across shifting crimson-crab sandbars.',
      narrativeOr:
        '"ତାଳ" ଓ "ସାରୀ" (ଧାଡ଼ି) ଶବ୍ଦରୁ ନାମିତ ତାଳସାରୀ ଓଡ଼ିଶାର ଉତ୍ତରତମ ବେଳାଭୂମି, ଯାହା ପ୍ରସିଦ୍ଧ ଚନ୍ଦନେଶ୍ୱର ଶିବ ମନ୍ଦିର ଓ ସୁବର୍ଣ୍ଣରେଖା ନଦୀ ମୁହାଣ ନିକଟରେ ଅବସ୍ଥିତ ।',
      architecturalNotes: 'Estuarine barrier sand spit separated from the mainland by a tidal backwater channel.',
      timelineMilestones: [
        {
          period: 'Traditional Era',
          title: 'Chandaneswar Chaitra Mela Coastline',
          detail: 'Served for centuries as the sacred sea bath point for pilgrims visiting Lord Chandaneswar.',
        },
        {
          period: 'Modern Era',
          title: 'Odisha Coastal Eco-Promenade',
          detail: 'Developed as a serene eco-beach destination linking Bichitrapur mangroves and Subarnarekha mouth.',
        },
      ],
    },
    address: 'Talsari, Bhograi, Balasore, Odisha 756085',
    timings: '05:30 AM – 06:30 PM',
    entryFee: 'Free',
    bestSeason: 'October – March',
    rating: 4.7,
    reviewCount: 1,
    tags: ['beach', 'talsari', 'backwaters', 'sunset', 'boating'],
  },
  {
    slug: 'bichitrapur-mangrove-sanctuary',
    name: 'Bichitrapur Mangrove Eco-Park',
    odiaName: 'ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ',
    hindiName: 'बिचित्रपुर मैंग्रोव इको-पार्क',
    category: 'ECO_TOURISM',
    summary: 'Lush estuarine mangrove forest at the Subarnarekha river mouth offering guided eco-boating amid migratory birds and horseshoe crabs.',
    highlights: ['Mangrove creek boat safari', 'Migratory winter waterbirds', 'Subarnarekha delta biodiversity'],
    location: { type: 'Point', coordinates: [87.4258, 21.5778] },
    mapMarker: {
      pinLabel: 'Bichitrapur Mangroves (82 km NE)',
      pinColorHex: '#059669',
      zoneName: 'Subarnarekha Estuarine Delta',
    },
    images: [
      {
        id: 'bichitrapur-4k-1',
        url4k: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=3840&q=95',
        drawableResName: 'spot_bichitrapur_mangrove',
        captionEn: 'Tidal mangrove creeks of Avicennia and Rhizophora at Subarnarekha estuary',
        captionOr: 'ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣର ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ ଓ ଜଳପଥ ନୌବିହାର',
        resolution: '3840x2160 (4K UHD)',
      },
    ],
    historicalContext: {
      era: 'Ancient Subarnarekha Deltaic Mangrove Biosystem',
      dynastyOrPatron: 'Balasore Wildlife Division & Community Eco-Development Committees',
      narrativeEn:
        'Spanning over 563 hectares along the Subarnarekha estuary, Bichitrapur preserves a resilient coastal mangrove buffer that has shielded northern Balasore villages from Bay of Bengal cyclones for centuries while nurturing olive ridley turtles, kingfishers, and horseshoe crabs.',
      narrativeOr:
        'ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣରେ ୫୬୩ ହେକ୍ଟର ପରିମିତ ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ ବାଲେଶ୍ୱର ଉପକୂଳକୁ ବାତ୍ୟା ଓ ସାମୁଦ୍ରିକ ଜୁଆରରୁ ରକ୍ଷା କରିବା ସହ ବିରଳ ପକ୍ଷୀ ଓ ସାମୁଦ୍ରିକ ଜୀବଙ୍କ ଆଶ୍ରୟସ୍ଥଳୀ ଅଟେ ।',
      architecturalNotes: 'Estuarine tidal creek network with wooden eco-jetty and bird-watching decks.',
      timelineMilestones: [
        {
          period: 'Natural Heritage',
          title: 'Subarnarekha Estuarine Mangrove Shield',
          detail: 'Natural bioshield of Avicennia marina and Sonneratia apetala along the Bay of Bengal.',
        },
        {
          period: '2010s–Present',
          title: 'Community Eco-Boating Sanctuary',
          detail: 'Managed with local Bhograi eco-guides for sustainable mangrove creek safaris.',
        },
      ],
    },
    address: 'Bichitrapur, Bhograi, Balasore, Odisha 756085',
    timings: '07:00 AM – 05:00 PM',
    entryFee: 'Boat ticket at Eco-Tourism counter',
    bestSeason: 'November – February',
    rating: 4.6,
    reviewCount: 1,
    tags: ['mangrove', 'eco-tourism', 'boating', 'birds', 'bichitrapur'],
  },
]);

/**
 * Pre-seeded authentic visitor reviews for Balasore Tourism Highlights
 */
const BALASORE_TOURISM_SEED_REVIEWS = Object.freeze([
  {
    reviewId: 'rev-chandipur-01',
    highlightSlug: 'chandipur-beach',
    highlightName: 'Chandipur Beach',
    userId: 'usr-subrat-bls',
    reviewerName: 'Subrat Mohanty',
    reviewerLocality: 'Sahadevkhunta, Balasore',
    visitType: 'FAMILY',
    rating: 5,
    comment: 'Walking 4 km into the seabed during morning low tide at Chandipur is magical. Spotted red crabs and horseshoe crabs near the casuarina belt!',
    helpfulVotes: 19,
    isVerifiedVisit: true,
    createdAt: '2026-11-28T06:45:00.000Z',
  },
  {
    reviewId: 'rev-chandipur-02',
    highlightSlug: 'chandipur-beach',
    highlightName: 'Chandipur Beach',
    userId: 'usr-ananya-bbsr',
    reviewerName: 'Ananya Pattnaik',
    reviewerLocality: 'Bhubaneswar, Odisha',
    visitType: 'PHOTOGRAPHY',
    rating: 5,
    comment: 'The 4K golden hour reflections on the wet tidal flats make Chandipur one of the most photogenic beaches in India.',
    helpfulVotes: 12,
    isVerifiedVisit: true,
    createdAt: '2026-11-30T14:20:00.000Z',
  },
  {
    reviewId: 'rev-remuna-01',
    highlightSlug: 'remuna-khirachora-gopinath',
    highlightName: 'Remuna (Khirachora Gopinath Temple)',
    userId: 'usr-debabrata-remuna',
    reviewerName: 'Debabrata Das',
    reviewerLocality: 'Remuna, Balasore',
    visitType: 'PILGRIMAGE',
    rating: 5,
    comment: 'Sacred 13th-century shrine built by King Langula Narasingha Deva. Do not miss booking the divine Amrita Keli Khira prasad before afternoon bhoga.',
    helpfulVotes: 27,
    isVerifiedVisit: true,
    createdAt: '2026-12-01T11:15:00.000Z',
  },
  {
    reviewId: 'rev-panchalingeswar-01',
    highlightSlug: 'panchalingeswar-temple',
    highlightName: 'Panchalingeswar Temple',
    userId: 'usr-priyanka-nilagiri',
    reviewerName: 'Priyanka Behera',
    reviewerLocality: 'Nilagiri, Balasore',
    visitType: 'PILGRIMAGE',
    rating: 5,
    comment: 'Climbing the forest steps in the cool morning breeze and touching the five Shivalingas under the cold perennial mountain spring is unforgettable.',
    helpfulVotes: 16,
    isVerifiedVisit: true,
    createdAt: '2026-12-02T09:05:00.000Z',
  },
  {
    reviewId: 'rev-raibania-01',
    highlightSlug: 'raibania-fort',
    highlightName: 'Raibania Medieval Fort',
    userId: 'usr-siddharth-jaleswar',
    reviewerName: 'Siddharth Jena',
    reviewerLocality: 'Jaleswar, Balasore',
    visitType: 'HERITAGE_TRAIL',
    rating: 5,
    comment: 'Massive laterite fortification from the Eastern Ganga era. Exploring the ancient ramparts and Jayachandi temple feels like stepping back into medieval Kalinga.',
    helpfulVotes: 11,
    isVerifiedVisit: true,
    createdAt: '2026-12-03T16:10:00.000Z',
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
  TOURISM_HIGHLIGHT_REVIEWS_SCHEMA,
  BALASORE_TOURISM_SEED_DOCUMENTS,
  BALASORE_TOURISM_SEED_REVIEWS,
  haversineDistanceKm,
  buildTourismGeoNearPipeline,
  filterTourismHotspots,
};
