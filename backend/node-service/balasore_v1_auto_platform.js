'use strict';

const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const BALASORE_ANCHOR_ZONES = Object.freeze([
  { id: 'balasore_town', name: 'Balasore Town', lat: 21.4942, lon: 86.9336, blocks: ['Sadar', 'Remuna'] },
  { id: 'chandipur_coast', name: 'Chandipur & Balaramgadi Coast', lat: 21.4418, lon: 87.0185, blocks: ['Chandipur', 'Balaramgadi', 'Kasaphal'] },
  { id: 'rajghat_basin', name: 'Rajghat & Subarnarekha Basin', lat: 21.7681, lon: 87.1753, blocks: ['Jaleswar', 'Bhograi', 'Baliapal', 'Basta'] },
]);

const BALASORE_V1_RSS_SOURCES = Object.freeze([
  { name: 'Sambad English', url: 'https://sambadenglish.com/feed/' },
  { name: 'Odisha Bytes', url: 'https://odishabytes.com/feed/' },
  { name: 'Odisha TV', url: 'https://odishatv.in/feed' },
]);

const VALID_TOURISM_SPOT_CATEGORIES = Object.freeze([
  'BEACH', 'TEMPLE', 'WILDLIFE', 'HERITAGE', 'ESTUARY', 'HILL_SHRINE', 'WATERFALL',
]);

const VALID_TOURISM_SPOT_STATUSES = Object.freeze([
  'OPEN', 'SEASONALLY_CLOSED', 'RESTRICTED', 'WEATHER_ALERT',
]);

const BALASORE_GEO_KEYWORDS = [
  'balasore', 'baleshwar', 'baleswar', 'chandipur', 'remuna', 'nilagiri', 'soro',
  'jaleswar', 'bhograi', 'baliapal', 'basta', 'talasari', 'talsari', 'panchalingeswar',
  'kuldiha', 'fmmch', 'fakir mohan', 'drdo', 'itr chandipur', 'subarnarekha', 'budhabalanga',
  'ବାଲେଶ୍ୱର', 'ଚାନ୍ଦିପୁର', 'ରେମୁଣା', 'ନୀଳଗିରି', 'ସୋର', 'ଜଳେଶ୍ୱର',
];

const SEED_TOURISM_SPOTS = Object.freeze([
  {
    spotId: 'chandipur_beach',
    slug: 'chandipur-on-sea',
    category: 'BEACH',
    blockName: 'Balasore Sadar',
    nameEn: 'Chandipur-on-Sea (Vanishing Beach)',
    nameOr: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
    shortDescEn: 'Famous Bay of Bengal beach where seawater recedes up to 5 km twice daily.',
    shortDescOr: 'ଦିନକୁ ଦୁଇଥର ୫ କି.ମି. ପର୍ଯ୍ୟନ୍ତ ସମୁଦ୍ର ପଛକୁ ଘୁଞ୍ଚିଯାଉଥିବା ପ୍ରସିଦ୍ଧ ବେଳାଭୂମି ।',
    fullDescEn: 'Chandipur Beach offers a rare natural intertidal phenomenon allowing visitors to walk safely on the exposed seabed during low tide alongside red crabs and casuarina groves.',
    fullDescOr: 'ଭଟ୍ଟା ସମୟରେ ସମୁଦ୍ର ଶଯ୍ୟାରେ ଚାଲିବାର ବିରଳ ଅଭିଜ୍ଞତା ଓ ଲାଲ୍ କଙ୍କଡ଼ା ପାଇଁ ଚାନ୍ଦିପୁର ବିଶ୍ୱ ପ୍ରସିଦ୍ଧ ।',
    latitude: 21.4418,
    longitude: 87.0185,
    addressEn: 'Chandipur Sea Beach Road, Balasore, Odisha 756025',
    distanceFromBlsKm: 16.0,
    status: 'OPEN',
    statusNoteEn: 'Check 48-hour low-tide window before walking onto the seabed.',
    visitingHours: '05:30 AM – 07:30 PM',
    bestSeason: 'Oct – Mar',
    entryFeeInr: 0,
    safetyTips: ['Return to shore at least 30 mins before high tide inflow', 'Follow coastal guard flags'],
    amenities: ['OTDC Panthanivas', 'Parking', 'Seafood Stalls', 'Lifeguard Watch'],
    heroImageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/3/3e/Chandipur_Beach_Odisha.jpg/1280px-Chandipur_Beach_Odisha.jpg',
    galleryUrls: [],
    ratingAvg: 4.8,
    reviewCount: 1240,
    isFeatured: true,
    priorityRank: 1,
  },
  {
    spotId: 'panchalingeswar_shrine',
    slug: 'panchalingeswar-hill-shrine',
    category: 'HILL_SHRINE',
    blockName: 'Nilagiri',
    nameEn: 'Panchalingeswar Temple & Hill Stream',
    nameOr: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପୀଠ',
    shortDescEn: 'Five sacred Shiva lingas bathed continuously by a perennial Nilagiri hill stream.',
    shortDescOr: 'ନୀଳଗିରି ପାହାଡ଼ର ଝରଣା ଜଳରେ ନିରନ୍ତର ସ୍ନାନ କରୁଥିବା ପଞ୍ଚ ଶିବଲିଙ୍ଗ ।',
    fullDescEn: 'Perched on the scenic Nilagiri hillocks bordering Kuldiha Sanctuary, devotees climb 263 stone steps to touch the submerged lingas beneath a cool mountain spring.',
    fullDescOr: 'ନୀଳଗିରି ପାହାଡ଼ ଶିଖରରେ ୨୬୩ ପାହାଚ ଚଢ଼ି ପ୍ରାକୃତିକ ଝରଣା ତଳେ ଥିବା ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଦର୍ଶନ କରାଯାଏ ।',
    latitude: 21.4184,
    longitude: 86.7176,
    addressEn: 'Panchalingeswar, Nilagiri, Balasore, Odisha 756040',
    distanceFromBlsKm: 30.0,
    status: 'OPEN',
    statusNoteEn: 'Smooth stone steps can be slippery during monsoon showers.',
    visitingHours: '06:00 AM – 06:30 PM',
    bestSeason: 'Oct – Mar',
    entryFeeInr: 0,
    safetyTips: ['Wear grippy footwear on wet hill steps', 'Respect forest quiet zone'],
    amenities: ['OTDC Panthashala', 'Parking', 'Prasad Counters', 'Drinking Water'],
    heroImageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/8/85/Panchalingeswar_Temple.jpg/1280px-Panchalingeswar_Temple.jpg',
    galleryUrls: [],
    ratingAvg: 4.7,
    reviewCount: 980,
    isFeatured: true,
    priorityRank: 2,
  },
  {
    spotId: 'khiro_chora_gopinath',
    slug: 'khiro-chora-gopinath-remuna',
    category: 'TEMPLE',
    blockName: 'Remuna',
    nameEn: 'Khirachora Gopinath Temple, Remuna',
    nameOr: 'କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର, ରେମୁଣା',
    shortDescEn: 'Historic Vaishnava shrine famed for its divine Amruta Keli Khira prasad.',
    shortDescOr: 'ଅମୃତ କେଳି କ୍ଷୀର ପ୍ରସାଦ ପାଇଁ ପ୍ରସିଦ୍ଧ ଐତିହାସିକ ବୈଷ୍ଣବ ପୀଠ ।',
    fullDescEn: 'Built in the 13th century by King Langula Narasingha Deva, Remuna Gopinath is revered across India for its legend of Madhavendra Puri and evening sweet khira offering.',
    fullDescOr: '୧୩ଶ ଶତାବ୍ଦୀରେ ନିର୍ମିତ ଏହି ପୀଠର ଅମୃତ କେଳି କ୍ଷୀର ପ୍ରସାଦ ଦେଶ ବିଦେଶରେ ପ୍ରସିଦ୍ଧ ।',
    latitude: 21.5318,
    longitude: 86.8721,
    addressEn: 'Remuna Bazaar, Balasore, Odisha 756019',
    distanceFromBlsKm: 9.5,
    status: 'OPEN',
    statusNoteEn: 'Evening Khira Bhog distribution begins around 07:30 PM IST.',
    visitingHours: '05:00 AM – 01:00 PM, 04:00 PM – 09:30 PM',
    bestSeason: 'All Year',
    entryFeeInr: 0,
    safetyTips: ['Collect Khira coupon early during festival days'],
    amenities: ['Prasad Counter', 'Shoe Stand', 'Parking'],
    heroImageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/e/e1/Khirachora_Gopinath_Temple.jpg/1280px-Khirachora_Gopinath_Temple.jpg',
    galleryUrls: [],
    ratingAvg: 4.9,
    reviewCount: 1520,
    isFeatured: true,
    priorityRank: 3,
  },
  {
    spotId: 'kuldiha_wildlife_sanctuary',
    slug: 'kuldiha-wildlife-sanctuary',
    category: 'WILDLIFE',
    blockName: 'Nilagiri',
    nameEn: 'Kuldiha Wildlife Sanctuary',
    nameOr: 'କୁଳଡିହା ଅଭୟାରଣ୍ୟ',
    shortDescEn: '272 sq km dense forest reserve home to Asian elephants, Indian gaur, and hornbills.',
    shortDescOr: 'ହାତୀ, ଗୟଳ ଓ ବିରଳ ପକ୍ଷୀଙ୍କ ପାଇଁ ପ୍ରସିଦ୍ଧ ୨୭୨ ବର୍ଗ କି.ମି. ଅଭୟାରଣ୍ୟ ।',
    fullDescEn: 'Connected to Similipal via the Sukhupada hill corridor, Kuldiha offers forest watchtowers at Gahira and Rishia Dam plus eco-cottages managed by Odisha Forest Dept.',
    fullDescOr: 'ଶିମିଳିପାଳ ସହିତ ସଂଯୁକ୍ତ କୁଳଡିହା ଅଭୟାରଣ୍ୟରେ ରିଷିଆ ଡ୍ୟାମ୍ ଓ ଜଙ୍ଗଲ ସଫାରିର ମଜା ନିଅନ୍ତୁ ।',
    latitude: 21.4192,
    longitude: 86.6458,
    addressEn: 'Kuldiha Forest Entry Gate, Nilagiri, Balasore, Odisha',
    distanceFromBlsKm: 40.0,
    status: 'OPEN',
    statusNoteEn: 'Closed during peak monsoon (Jun 15 – Oct 15); advance entry permit at Gate.',
    visitingHours: '06:00 AM – 04:00 PM',
    bestSeason: 'Nov – Apr',
    entryFeeInr: 100,
    safetyTips: ['No plastic inside sanctuary', 'Stay inside vehicle near elephant corridors'],
    amenities: ['Forest Eco-Cottages', 'Watchtowers', 'Authorized Guides'],
    heroImageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/1/12/Kuldiha_Forest.jpg/1280px-Kuldiha_Forest.jpg',
    galleryUrls: [],
    ratingAvg: 4.6,
    reviewCount: 640,
    isFeatured: true,
    priorityRank: 4,
  },
  {
    spotId: 'talasari_bichitrapur',
    slug: 'talasari-bichitrapur-mangroves',
    category: 'ESTUARY',
    blockName: 'Bhograi',
    nameEn: 'Talasari Beach & Bichitrapur Mangroves',
    nameOr: 'ତାଳସାରୀ ଓ ବିଚିତ୍ରପୁର ହେନ୍ତାଳବଣ',
    shortDescEn: 'Pristine palm-lined estuary meeting the Subarnarekha River with mangrove boating.',
    shortDescOr: 'ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣରେ ଥିବା ତାଳସାରୀ ବେଳାଭୂମି ଓ ବିଚିତ୍ରପୁର ହେନ୍ତାଳବଣ ।',
    fullDescEn: 'Enjoy tranquil sunrise views, red-crab sandbars, and eco-boat rides through Odisha’s second-largest mangrove sanctuary at Bichitrapur.',
    fullDescOr: 'ବିଚିତ୍ରପୁର ହେନ୍ତାଳବଣରେ ଡଙ୍ଗା ଭ୍ରମଣ ଓ ତାଳସାରୀର ଶାନ୍ତ ବେଳାଭୂମି ଉପଭୋଗ କରନ୍ତୁ ।',
    latitude: 21.5982,
    longitude: 87.4564,
    addressEn: 'Talasari & Bichitrapur, Bhograi, Balasore, Odisha 756085',
    distanceFromBlsKm: 84.0,
    status: 'OPEN',
    statusNoteEn: 'Mangrove boat rides operate best during mid-to-high tide.',
    visitingHours: '06:00 AM – 05:30 PM',
    bestSeason: 'Oct – Mar',
    entryFeeInr: 50,
    safetyTips: ['Wear life jackets on estuary eco-boats'],
    amenities: ['OTDC Panthanivas', 'Eco-Boating Jetty', 'Parking'],
    heroImageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/a/a2/Talsari_Beach.jpg/1280px-Talsari_Beach.jpg',
    galleryUrls: [],
    ratingAvg: 4.7,
    reviewCount: 710,
    isFeatured: true,
    priorityRank: 5,
  },
  {
    spotId: 'emami_jagannath_temple',
    slug: 'emami-jagannath-temple-balgopalpur',
    category: 'TEMPLE',
    blockName: 'Remuna',
    nameEn: 'Emami Jagannath Temple, Balgopalpur',
    nameOr: 'ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର, ବାଳଗୋପାଳପୁର',
    shortDescEn: 'Architectural marvel modeled after Puri Srimandir with intricate Kalingan stone carvings.',
    shortDescOr: 'ପୁରୀ ଶ୍ରୀମନ୍ଦିର ଶୈଳୀରେ ନିର୍ମିତ ଭବ୍ୟ କଳିଙ୍ଗ ସ୍ଥାପତ୍ୟ ଜଗନ୍ନାଥ ମନ୍ଦିର ।',
    fullDescEn: 'Located near Remuna along the Balasore industrial corridor, this sandstone shrine features landscaped gardens, serene evening aarti, and detailed Konark-inspired sculpture.',
    fullDescOr: 'ସୁନ୍ଦର ବଗିଚା ଓ କଳିଙ୍ଗ କାରୁକାର୍ଯ୍ୟରେ ସଜ୍ଜିତ ବାଲେଶ୍ୱରର ପ୍ରମୁଖ ଦର୍ଶନୀୟ ସ୍ଥାନ ।',
    latitude: 21.5290,
    longitude: 86.8835,
    addressEn: 'Balgopalpur, Remuna, Balasore, Odisha 756020',
    distanceFromBlsKm: 11.0,
    status: 'OPEN',
    statusNoteEn: 'Evening illumination and Sandhya Aarti start at 06:30 PM.',
    visitingHours: '06:00 AM – 12:30 PM, 04:00 PM – 08:30 PM',
    bestSeason: 'All Year',
    entryFeeInr: 0,
    safetyTips: ['Photography restricted inside inner sanctum'],
    amenities: ['Free Parking', 'Gardens', 'Drinking Water'],
    heroImageUrl: 'https://upload.wikimedia.org/wikipedia/commons/thumb/2/2c/Emami_Jagannath_Temple_Balasore.jpg/1280px-Emami_Jagannath_Temple_Balasore.jpg',
    galleryUrls: [],
    ratingAvg: 4.8,
    reviewCount: 1120,
    isFeatured: true,
    priorityRank: 6,
  },
]);

function sha256Hex(value) {
  return crypto.createHash('sha256').update(String(value || '')).digest('hex');
}

function computeStrongEtag(payloadObj) {
  return `"${sha256Hex(JSON.stringify(payloadObj)).slice(0, 24)}"`;
}

function stripHtmlTags(raw) {
  return String(raw || '')
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/\s+/g, ' ')
    .trim();
}

function isBalasoreRelevantText(text) {
  const lower = String(text || '').toLowerCase();
  return BALASORE_GEO_KEYWORDS.some((kw) => lower.includes(kw));
}

function classifyBalasoreNewsCategory(text) {
  const lower = String(text || '').toLowerCase();
  if (/drdo|missile|itr|defence|defense|test range/.test(lower)) return 'Defense';
  if (/cyclone|rain|flood|subarnarekha|budhabalanga|imd|weather|heatwave|tide/.test(lower)) return 'Weather';
  if (/chandipur|panchalingeswar|talasari|kuldiha|tourism|beach|temple|festival/.test(lower)) return 'Tourism';
  if (/fmmch|hospital|college|university|school|exam|scholarship/.test(lower)) return 'Education';
  if (/paddy|mandi|paan|betel|farmer|krishi|fish|trawler/.test(lower)) return 'Agriculture';
  if (/train|railway|bus|nh-16|power|tpnodl|water|municipality|road/.test(lower)) return 'Civic';
  return 'Local';
}

function detectBalasoreBlockTag(text) {
  const lower = String(text || '').toLowerCase();
  const blocks = ['Chandipur', 'Remuna', 'Nilagiri', 'Soro', 'Jaleswar', 'Bhograi', 'Baliapal', 'Basta', 'Simulia', 'Khaira', 'Bahanaga', 'Oupada'];
  for (const b of blocks) {
    if (lower.includes(b.toLowerCase())) return b;
  }
  return 'Balasore Sadar';
}

function parseRssXmlItems(xml, sourceName) {
  const items = [];
  const itemRegex = /<item\b[^>]*>([\s\S]*?)<\/item>/gi;
  let match;
  while ((match = itemRegex.exec(String(xml || ''))) !== null) {
    const block = match[1];
    const readTag = (tag) => {
      const m = new RegExp(`<${tag}[^>]*>([\\s\\S]*?)<\\/${tag}>`, 'i').exec(block);
      return m ? stripHtmlTags(m[1]) : '';
    };
    const title = readTag('title');
    const link = readTag('link');
    const description = readTag('description');
    const pubDateRaw = readTag('pubDate');
    const enclosureMatch = /<enclosure[^>]+url=["']([^"']+)["']/i.exec(block)
      || /<media:content[^>]+url=["']([^"']+)["']/i.exec(block);
    const imageUrl = enclosureMatch ? enclosureMatch[1] : '';
    const publishedAtMs = Date.parse(pubDateRaw) || Date.now();
    if (title) {
      items.push({
        titleEn: title.slice(0, 220),
        titleOr: '',
        summaryEn: (description || title).slice(0, 340),
        summaryOr: '',
        bodyText: (description || title).slice(0, 2000),
        sourceName: sourceName || 'Odisha RSS',
        sourceUrl: /^https?:\/\//i.test(link) ? link : '',
        imageUrl: /^https?:\/\//i.test(imageUrl) ? imageUrl : '',
        publishedAtMs,
      });
    }
  }
  return items;
}

/**
 * Evaluates OpenWeatherMap One Call 3.0 payload (or Open-Meteo normalized payload)
 * against Balasore coastal wind, heavy rainfall, and heatwave thresholds.
 */
function detectOwmZoneAlerts(zone, owmPayload, nowMs = Date.now()) {
  const detected = [];
  const current = owmPayload && owmPayload.current ? owmPayload.current : {};
  const hourly = Array.isArray(owmPayload && owmPayload.hourly) ? owmPayload.hourly : [];
  const officialAlerts = Array.isArray(owmPayload && owmPayload.alerts) ? owmPayload.alerts : [];

  const tempC = Number(current.temp ?? 30);
  const feelsLikeC = Number(current.feels_like ?? tempC);
  const windMs = Number(current.wind_speed ?? 0);
  const gustMs = Number(current.wind_gust ?? windMs);
  const windKmh = Math.round(windMs * 3.6 * 10) / 10;
  const gustKmh = Math.round(gustMs * 3.6 * 10) / 10;

  let rain3hMm = Number((current.rain && current.rain['1h']) || 0);
  for (let i = 0; i < Math.min(3, hourly.length); i += 1) {
    const hRain = Number((hourly[i] && hourly[i].rain && hourly[i].rain['1h']) || 0);
    rain3hMm += hRain;
  }
  rain3hMm = Math.round(rain3hMm * 10) / 10;

  // 1. Official IMD / OWM Government Alerts
  for (const al of officialAlerts) {
    const event = String(al.event || 'Weather Advisory').slice(0, 100);
    const startsAtMs = al.start ? Number(al.start) * 1000 : nowMs;
    const expiresAtMs = al.end ? Number(al.end) * 1000 : nowMs + 6 * 3600 * 1000;
    const severity = /cyclone|red|extreme|severe|flood/i.test(event) ? 'EMERGENCY' : 'WARNING';
    detected.push({
      zoneId: zone.id,
      zoneName: zone.name,
      eventType: 'OFFICIAL_OWM_ALERT',
      severity,
      headline: `${event} — ${zone.name}`,
      description: String(al.description || event).slice(0, 1200),
      windKmh,
      rain3hMm,
      tempC,
      sourceProvider: String(al.sender_name || 'OpenWeatherMap Official'),
      startsAtMs,
      expiresAtMs,
    });
  }

  // 2. Deterministic Balasore Coastal Wind / Cyclone Threshold
  if (windKmh >= 45 || gustKmh >= 60) {
    const severity = windKmh >= 62 || gustKmh >= 80 ? 'EMERGENCY' : 'WARNING';
    detected.push({
      zoneId: zone.id,
      zoneName: zone.name,
      eventType: 'COASTAL_WIND_CYCLONE',
      severity,
      headline: `High Coastal Wind (${windKmh} km/h, gusts ${gustKmh} km/h) in ${zone.name}`,
      description: `Strong Bay of Bengal gusts detected across ${zone.blocks.join(', ')}. Avoid Chandipur/Balaramgadi shoreline and secure loose roofs.`,
      windKmh,
      rain3hMm,
      tempC,
      sourceProvider: 'OpenWeatherMap Threshold Engine',
      startsAtMs: nowMs,
      expiresAtMs: nowMs + 4 * 3600 * 1000,
    });
  }

  // 3. Heavy Rain / River Basin Flood Watch
  if (rain3hMm >= 35) {
    const severity = rain3hMm >= 65 ? 'EMERGENCY' : 'WARNING';
    detected.push({
      zoneId: zone.id,
      zoneName: zone.name,
      eventType: 'HEAVY_RAIN_FLOOD',
      severity,
      headline: `Heavy Rainfall Alert (${rain3hMm} mm / 3h) — ${zone.name}`,
      description: `Intense rainfall expected across ${zone.blocks.join(', ')}. Monitor Budhabalanga, Subarnarekha & Jalaka water levels.`,
      windKmh,
      rain3hMm,
      tempC,
      sourceProvider: 'OpenWeatherMap Threshold Engine',
      startsAtMs: nowMs,
      expiresAtMs: nowMs + 6 * 3600 * 1000,
    });
  }

  // 4. Heatwave Advisory
  if (tempC >= 40 || feelsLikeC >= 44) {
    detected.push({
      zoneId: zone.id,
      zoneName: zone.name,
      eventType: 'HEATWAVE',
      severity: 'ADVISORY',
      headline: `Heatwave Advisory (${tempC}°C, feels ${feelsLikeC}°C) — ${zone.name}`,
      description: `Peak afternoon heat stress in ${zone.blocks.join(', ')}. Avoid outdoor exposure between 11:00 AM and 03:30 PM IST.`,
      windKmh,
      rain3hMm,
      tempC,
      sourceProvider: 'OpenWeatherMap Threshold Engine',
      startsAtMs: nowMs,
      expiresAtMs: nowMs + 5 * 3600 * 1000,
    });
  }

  return detected;
}

function validateTourismSpotPayload(input, { isPartial = false } = {}) {
  const errors = [];
  if (!input || typeof input !== 'object') {
    return { valid: false, errors: ['JSON body object is required'] };
  }
  if (!isPartial) {
    if (!input.spotId || typeof input.spotId !== 'string' || !/^[a-z0-9_-]{3,64}$/i.test(input.spotId)) {
      errors.push('spotId must be 3-64 alphanumeric/underscore/hyphen characters');
    }
    if (!input.nameEn || typeof input.nameEn !== 'string' || input.nameEn.trim().length < 2) {
      errors.push('nameEn is required');
    }
    if (!input.category || !VALID_TOURISM_SPOT_CATEGORIES.includes(input.category)) {
      errors.push(`category must be one of: ${VALID_TOURISM_SPOT_CATEGORIES.join(', ')}`);
    }
    if (typeof input.latitude !== 'number' || input.latitude < -90 || input.latitude > 90) {
      errors.push('latitude must be a valid number between -90 and 90');
    }
    if (typeof input.longitude !== 'number' || input.longitude < -180 || input.longitude > 180) {
      errors.push('longitude must be a valid number between -180 and 180');
    }
  } else {
    if (input.category !== undefined && !VALID_TOURISM_SPOT_CATEGORIES.includes(input.category)) {
      errors.push(`category must be one of: ${VALID_TOURISM_SPOT_CATEGORIES.join(', ')}`);
    }
    if (input.latitude !== undefined && (typeof input.latitude !== 'number' || input.latitude < -90 || input.latitude > 90)) {
      errors.push('latitude must be between -90 and 90');
    }
    if (input.longitude !== undefined && (typeof input.longitude !== 'number' || input.longitude < -180 || input.longitude > 180)) {
      errors.push('longitude must be between -180 and 180');
    }
  }
  if (input.status !== undefined && !VALID_TOURISM_SPOT_STATUSES.includes(input.status)) {
    errors.push(`status must be one of: ${VALID_TOURISM_SPOT_STATUSES.join(', ')}`);
  }
  if (input.entryFeeInr !== undefined && (!Number.isInteger(input.entryFeeInr) || input.entryFeeInr < 0)) {
    errors.push('entryFeeInr must be a non-negative integer');
  }
  return { valid: errors.length === 0, errors };
}

function isAuthorizedAdminRequest(req, configuredKey) {
  if (!configuredKey || typeof configuredKey !== 'string' || configuredKey.length < 8) {
    return false;
  }
  const headerToken = req.headers['x-admin-token']
    || req.headers['x-admin-key']
    || (String(req.headers.authorization || '').startsWith('Bearer ')
      ? String(req.headers.authorization).slice(7).trim()
      : '');
  if (!headerToken) return false;
  const a = Buffer.from(headerToken);
  const b = Buffer.from(configuredKey);
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

function createBalasoreV1AutoPlatform({
  dbPath = ':memory:',
  fetchImpl = globalThis.fetch,
  rssSources = BALASORE_V1_RSS_SOURCES,
  owmApiKey = process.env.OPENWEATHERMAP_API_KEY || '',
  newsApiKey = process.env.NEWS_API_KEY || '',
  adminApiKey = process.env.BALASORE_ADMIN_API_KEY || '',
  fcmDispatcher = null,
  autoStartSchedulers = false,
  newsIntervalMs = 15 * 60 * 1000,
  weatherIntervalMs = 15 * 60 * 1000,
} = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE IF NOT EXISTS news_articles (
      id TEXT PRIMARY KEY,
      content_hash TEXT UNIQUE NOT NULL,
      title_en TEXT NOT NULL,
      title_or TEXT NOT NULL DEFAULT '',
      summary_en TEXT NOT NULL,
      summary_or TEXT NOT NULL DEFAULT '',
      body_text TEXT NOT NULL,
      category TEXT NOT NULL,
      block_tag TEXT NOT NULL,
      source_name TEXT NOT NULL,
      source_url TEXT NOT NULL,
      image_url TEXT NOT NULL DEFAULT '',
      is_breaking INTEGER NOT NULL DEFAULT 0,
      published_at_ms INTEGER NOT NULL,
      fetched_at_ms INTEGER NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_news_pub ON news_articles (published_at_ms DESC);

    CREATE TABLE IF NOT EXISTS weather_alerts_v1 (
      id TEXT PRIMARY KEY,
      alert_fingerprint TEXT UNIQUE NOT NULL,
      zone_id TEXT NOT NULL,
      zone_name TEXT NOT NULL,
      event_type TEXT NOT NULL,
      severity TEXT NOT NULL,
      headline TEXT NOT NULL,
      description TEXT NOT NULL,
      wind_kmh REAL NOT NULL DEFAULT 0,
      rain_3h_mm REAL NOT NULL DEFAULT 0,
      temp_c REAL NOT NULL DEFAULT 0,
      source_provider TEXT NOT NULL,
      fcm_dispatched INTEGER NOT NULL DEFAULT 0,
      starts_at_ms INTEGER NOT NULL,
      expires_at_ms INTEGER NOT NULL,
      created_at_ms INTEGER NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_alerts_exp ON weather_alerts_v1 (expires_at_ms DESC);

    CREATE TABLE IF NOT EXISTS tourism_spots_v1 (
      spot_id TEXT PRIMARY KEY,
      slug TEXT UNIQUE NOT NULL,
      category TEXT NOT NULL,
      block_name TEXT NOT NULL,
      name_en TEXT NOT NULL,
      name_or TEXT NOT NULL,
      short_desc_en TEXT NOT NULL,
      short_desc_or TEXT NOT NULL,
      full_desc_en TEXT NOT NULL,
      full_desc_or TEXT NOT NULL,
      latitude REAL NOT NULL,
      longitude REAL NOT NULL,
      address_en TEXT NOT NULL,
      distance_from_bls_km REAL NOT NULL DEFAULT 0,
      status TEXT NOT NULL DEFAULT 'OPEN',
      status_note_en TEXT NOT NULL DEFAULT '',
      visiting_hours TEXT NOT NULL DEFAULT '06:00 AM – 06:00 PM',
      best_season TEXT NOT NULL DEFAULT 'Oct – Mar',
      entry_fee_inr INTEGER NOT NULL DEFAULT 0,
      safety_tips_json TEXT NOT NULL DEFAULT '[]',
      amenities_json TEXT NOT NULL DEFAULT '[]',
      hero_image_url TEXT NOT NULL DEFAULT '',
      gallery_urls_json TEXT NOT NULL DEFAULT '[]',
      rating_avg REAL NOT NULL DEFAULT 4.5,
      review_count INTEGER NOT NULL DEFAULT 0,
      is_featured INTEGER NOT NULL DEFAULT 0,
      priority_rank INTEGER NOT NULL DEFAULT 100,
      schema_version INTEGER NOT NULL DEFAULT 1,
      is_active INTEGER NOT NULL DEFAULT 1,
      updated_at_ms INTEGER NOT NULL,
      created_at_ms INTEGER NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_tourism_updated ON tourism_spots_v1 (updated_at_ms DESC);
  `);

  const fcmDispatchedLog = [];
  const syncStats = {
    lastNewsSyncMs: 0,
    lastWeatherSyncMs: 0,
    newsSyncRuns: 0,
    weatherSyncRuns: 0,
    schedulersRunning: false,
  };

  function upsertTourismSpotInternal(spot, nowMs = Date.now()) {
    const stmt = db.prepare(`
      INSERT INTO tourism_spots_v1 (
        spot_id, slug, category, block_name, name_en, name_or, short_desc_en, short_desc_or,
        full_desc_en, full_desc_or, latitude, longitude, address_en, distance_from_bls_km,
        status, status_note_en, visiting_hours, best_season, entry_fee_inr,
        safety_tips_json, amenities_json, hero_image_url, gallery_urls_json,
        rating_avg, review_count, is_featured, priority_rank, schema_version,
        is_active, updated_at_ms, created_at_ms
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?)
      ON CONFLICT(spot_id) DO UPDATE SET
        category = excluded.category,
        block_name = excluded.block_name,
        name_en = excluded.name_en,
        name_or = excluded.name_or,
        short_desc_en = excluded.short_desc_en,
        short_desc_or = excluded.short_desc_or,
        full_desc_en = excluded.full_desc_en,
        full_desc_or = excluded.full_desc_or,
        latitude = excluded.latitude,
        longitude = excluded.longitude,
        address_en = excluded.address_en,
        distance_from_bls_km = excluded.distance_from_bls_km,
        status = excluded.status,
        status_note_en = excluded.status_note_en,
        visiting_hours = excluded.visiting_hours,
        best_season = excluded.best_season,
        entry_fee_inr = excluded.entry_fee_inr,
        safety_tips_json = excluded.safety_tips_json,
        amenities_json = excluded.amenities_json,
        hero_image_url = excluded.hero_image_url,
        gallery_urls_json = excluded.gallery_urls_json,
        rating_avg = excluded.rating_avg,
        review_count = excluded.review_count,
        is_featured = excluded.is_featured,
        priority_rank = excluded.priority_rank,
        is_active = excluded.is_active,
        updated_at_ms = excluded.updated_at_ms
    `);
    const slug = (spot.slug || spot.spotId).toLowerCase().replace(/[^a-z0-9-]+/g, '-');
    stmt.run(
      spot.spotId,
      slug,
      spot.category,
      spot.blockName || 'Balasore Sadar',
      spot.nameEn,
      spot.nameOr || spot.nameEn,
      spot.shortDescEn || '',
      spot.shortDescOr || spot.shortDescEn || '',
      spot.fullDescEn || spot.shortDescEn || '',
      spot.fullDescOr || spot.shortDescOr || '',
      spot.latitude,
      spot.longitude,
      spot.addressEn || 'Balasore, Odisha',
      Number(spot.distanceFromBlsKm || 0),
      spot.status || 'OPEN',
      spot.statusNoteEn || '',
      spot.visitingHours || '06:00 AM – 06:00 PM',
      spot.bestSeason || 'Oct – Mar',
      Number(spot.entryFeeInr || 0),
      JSON.stringify(Array.isArray(spot.safetyTips) ? spot.safetyTips : []),
      JSON.stringify(Array.isArray(spot.amenities) ? spot.amenities : []),
      spot.heroImageUrl || '',
      JSON.stringify(Array.isArray(spot.galleryUrls) ? spot.galleryUrls : []),
      Number(spot.ratingAvg || 4.5),
      Number(spot.reviewCount || 0),
      spot.isFeatured ? 1 : 0,
      Number(spot.priorityRank || 100),
      spot.isActive === false ? 0 : 1,
      nowMs,
      nowMs,
    );
  }

  // Seed default top Balasore tourist spots if table is empty
  const existingSpotCount = db.prepare('SELECT COUNT(*) AS cnt FROM tourism_spots_v1').get().cnt;
  if (existingSpotCount === 0) {
    const seedTs = Date.now();
    for (const s of SEED_TOURISM_SPOTS) {
      upsertTourismSpotInternal(s, seedTs);
    }
  }

  function rowToTourismSpot(r) {
    return {
      spotId: r.spot_id,
      slug: r.slug,
      category: r.category,
      blockName: r.block_name,
      nameEn: r.name_en,
      nameOr: r.name_or,
      shortDescEn: r.short_desc_en,
      shortDescOr: r.short_desc_or,
      fullDescEn: r.full_desc_en,
      fullDescOr: r.full_desc_or,
      latitude: r.latitude,
      longitude: r.longitude,
      addressEn: r.address_en,
      distanceFromBlsKm: r.distance_from_bls_km,
      status: r.status,
      statusNoteEn: r.status_note_en,
      visitingHours: r.visiting_hours,
      bestSeason: r.best_season,
      entryFeeInr: r.entry_fee_inr,
      safetyTips: JSON.parse(r.safety_tips_json || '[]'),
      amenities: JSON.parse(r.amenities_json || '[]'),
      heroImageUrl: r.hero_image_url,
      galleryUrls: JSON.parse(r.gallery_urls_json || '[]'),
      ratingAvg: r.rating_avg,
      reviewCount: r.review_count,
      isFeatured: r.is_featured === 1,
      priorityRank: r.priority_rank,
      schemaVersion: r.schema_version,
      isActive: r.is_active === 1,
      updatedAtMs: r.updated_at_ms,
      createdAtMs: r.created_at_ms,
    };
  }

  function upsertNewsArticles(rawArticles, nowMs = Date.now()) {
    const insertStmt = db.prepare(`
      INSERT INTO news_articles (
        id, content_hash, title_en, title_or, summary_en, summary_or, body_text,
        category, block_tag, source_name, source_url, image_url, is_breaking,
        published_at_ms, fetched_at_ms
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(content_hash) DO UPDATE SET
        summary_en = excluded.summary_en,
        image_url = CASE WHEN excluded.image_url != '' THEN excluded.image_url ELSE news_articles.image_url END,
        fetched_at_ms = excluded.fetched_at_ms
    `);
    let upserted = 0;
    for (const art of rawArticles) {
      const combined = `${art.titleEn || ''} ${art.summaryEn || ''} ${art.bodyText || ''}`;
      if (!isBalasoreRelevantText(combined) && !art.forceBalasore) continue;
      const dayBucket = new Date(art.publishedAtMs || nowMs).toISOString().slice(0, 10);
      const hashSource = art.sourceUrl || `${String(art.titleEn || '').toLowerCase().trim()}|${dayBucket}`;
      const contentHash = sha256Hex(hashSource);
      const id = `news_${contentHash.slice(0, 16)}`;
      const category = art.category || classifyBalasoreNewsCategory(combined);
      const blockTag = art.blockTag || detectBalasoreBlockTag(combined);
      const isBreaking = art.isBreaking || /cyclone|red alert|missile|emergency|flood warning/i.test(combined) ? 1 : 0;
      insertStmt.run(
        id,
        contentHash,
        String(art.titleEn || '').slice(0, 220),
        String(art.titleOr || '').slice(0, 220),
        String(art.summaryEn || art.titleEn || '').slice(0, 340),
        String(art.summaryOr || '').slice(0, 340),
        String(art.bodyText || art.summaryEn || '').slice(0, 2000),
        category,
        blockTag,
        String(art.sourceName || 'Balasore Feed').slice(0, 80),
        String(art.sourceUrl || '').slice(0, 500),
        String(art.imageUrl || '').slice(0, 500),
        isBreaking,
        Number(art.publishedAtMs || nowMs),
        nowMs,
      );
      upserted += 1;
    }
    // Prune articles older than 14 days
    const cutoff = nowMs - 14 * 24 * 3600 * 1000;
    db.prepare('DELETE FROM news_articles WHERE published_at_ms < ?').run(cutoff);
    return upserted;
  }

  async function runNewsAutoSync({ customRssSources = rssSources, nowMs = Date.now() } = {}) {
    const collected = [];
    const results = await Promise.allSettled(
      customRssSources.map(async (src) => {
        const res = await fetchImpl(src.url, { headers: { 'User-Agent': 'Baleshwar360-AutoSync/1.0' } });
        if (!res || !res.ok) return [];
        const xml = await res.text();
        return parseRssXmlItems(xml, src.name);
      }),
    );
    for (const r of results) {
      if (r.status === 'fulfilled' && Array.isArray(r.value)) {
        collected.push(...r.value);
      }
    }

    // Optional NewsAPI REST ingestion when NEWS_API_KEY is configured in environment
    if (newsApiKey) {
      try {
        const apiUrl = `https://newsapi.org/v2/everything?q=Balasore+OR+Baleshwar+OR+Chandipur&language=en&sortBy=publishedAt&pageSize=15&apiKey=${encodeURIComponent(newsApiKey)}`;
        const apiRes = await fetchImpl(apiUrl);
        if (apiRes && apiRes.ok) {
          const json = await apiRes.json();
          const articles = Array.isArray(json.articles) ? json.articles : [];
          for (const a of articles) {
            if (a && a.title) {
              collected.push({
                titleEn: a.title,
                summaryEn: a.description || a.title,
                bodyText: a.content || a.description || a.title,
                sourceName: (a.source && a.source.name) || 'NewsAPI',
                sourceUrl: a.url || '',
                imageUrl: a.urlToImage || '',
                publishedAtMs: Date.parse(a.publishedAt) || nowMs,
              });
            }
          }
        }
      } catch (_) {}
    }

    const upserted = upsertNewsArticles(collected, nowMs);
    syncStats.lastNewsSyncMs = nowMs;
    syncStats.newsSyncRuns += 1;
    return { fetchedRaw: collected.length, upserted, syncedAtMs: nowMs };
  }

  async function runOwmWeatherAlertsAutoSync({ nowMs = Date.now() } = {}) {
    const newlyCreatedAlerts = [];
    const insertAlert = db.prepare(`
      INSERT OR IGNORE INTO weather_alerts_v1 (
        id, alert_fingerprint, zone_id, zone_name, event_type, severity,
        headline, description, wind_kmh, rain_3h_mm, temp_c, source_provider,
        fcm_dispatched, starts_at_ms, expires_at_ms, created_at_ms
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);

    for (const zone of BALASORE_ANCHOR_ZONES) {
      let owmPayload = null;
      if (owmApiKey) {
        try {
          const url = `https://api.openweathermap.org/data/3.0/onecall?lat=${zone.lat}&lon=${zone.lon}&units=metric&exclude=minutely&appid=${encodeURIComponent(owmApiKey)}`;
          const resp = await fetchImpl(url);
          if (resp && resp.ok) {
            owmPayload = await resp.json();
          }
        } catch (_) {}
      }

      // Automatic keyless Open-Meteo fallback if OWM key is unset or rate-limited
      if (!owmPayload) {
        try {
          const omUrl = `https://api.open-meteo.com/v1/forecast?latitude=${zone.lat}&longitude=${zone.lon}&current=temperature_2m,apparent_temperature,wind_speed_10m,wind_gusts_10m,precipitation&hourly=precipitation&forecast_days=1&timezone=Asia%2FKolkata`;
          const omResp = await fetchImpl(omUrl);
          if (omResp && omResp.ok) {
            const om = await omResp.json();
            const cur = om.current || {};
            const hPrecip = (om.hourly && Array.isArray(om.hourly.precipitation)) ? om.hourly.precipitation : [];
            owmPayload = {
              current: {
                temp: cur.temperature_2m,
                feels_like: cur.apparent_temperature,
                wind_speed: Number(cur.wind_speed_10m || 0) / 3.6,
                wind_gust: Number(cur.wind_gusts_10m || 0) / 3.6,
                rain: { '1h': Number(cur.precipitation || 0) },
              },
              hourly: hPrecip.slice(0, 3).map((mm) => ({ rain: { '1h': Number(mm || 0) } })),
              alerts: [],
            };
          }
        } catch (_) {}
      }

      if (!owmPayload) continue;
      const alerts = detectOwmZoneAlerts(zone, owmPayload, nowMs);
      const twoHourBucket = Math.floor(nowMs / (2 * 3600 * 1000));

      for (const al of alerts) {
        const fingerprint = sha256Hex(`${al.zoneId}|${al.eventType}|${al.severity}|${twoHourBucket}`);
        const id = `al_${fingerprint.slice(0, 16)}`;
        const info = insertAlert.run(
          id,
          fingerprint,
          al.zoneId,
          al.zoneName,
          al.eventType,
          al.severity,
          al.headline,
          al.description,
          al.windKmh,
          al.rain3hMm,
          al.tempC,
          al.sourceProvider,
          0,
          al.startsAtMs,
          al.expiresAtMs,
          nowMs,
        );
        if (info.changes > 0) {
          const pushPayload = {
            topic: al.severity === 'EMERGENCY' ? 'balasore_cyclone_urgent' : 'balasore_alerts_all',
            notification: { title: al.headline, body: al.description.slice(0, 180) },
            data: {
              alertId: id,
              zoneId: al.zoneId,
              eventType: al.eventType,
              severity: al.severity,
              expiresAtMs: String(al.expiresAtMs),
            },
          };
          if (typeof fcmDispatcher === 'function') {
            await fcmDispatcher(pushPayload);
          }
          fcmDispatchedLog.push({ ...pushPayload, dispatchedAtMs: nowMs });
          db.prepare('UPDATE weather_alerts_v1 SET fcm_dispatched = 1 WHERE id = ?').run(id);
          newlyCreatedAlerts.push({ id, ...al, fcmDispatched: true });
        }
      }
    }

    syncStats.lastWeatherSyncMs = nowMs;
    syncStats.weatherSyncRuns += 1;
    return { newAlertsCount: newlyCreatedAlerts.length, newAlerts: newlyCreatedAlerts, syncedAtMs: nowMs };
  }

  function listNews({ category = 'All', block = '', query = '', limit = 20, cursorMs = null } = {}) {
    const safeLimit = Math.max(1, Math.min(Number(limit) || 20, 50));
    const where = [];
    const params = [];
    if (category && category.toLowerCase() !== 'all') {
      where.push('LOWER(category) = LOWER(?)');
      params.push(category);
    }
    if (block) {
      where.push('LOWER(block_tag) = LOWER(?)');
      params.push(block);
    }
    if (query) {
      where.push('(LOWER(title_en) LIKE ? OR LOWER(summary_en) LIKE ?)');
      const pat = `%${String(query).toLowerCase()}%`;
      params.push(pat, pat);
    }
    if (cursorMs) {
      where.push('published_at_ms < ?');
      params.push(Number(cursorMs));
    }
    const sql = `SELECT * FROM news_articles ${where.length ? `WHERE ${where.join(' AND ')}` : ''} ORDER BY published_at_ms DESC LIMIT ?`;
    params.push(safeLimit);
    const rows = db.prepare(sql).all(...params);
    const articles = rows.map((r) => ({
      id: r.id,
      titleEn: r.title_en,
      titleOr: r.title_or,
      summaryEn: r.summary_en,
      summaryOr: r.summary_or,
      category: r.category,
      blockTag: r.block_tag,
      sourceName: r.source_name,
      sourceUrl: r.source_url,
      imageUrl: r.image_url,
      isBreaking: r.is_breaking === 1,
      publishedAtMs: r.published_at_ms,
      fetchedAtMs: r.fetched_at_ms,
    }));
    const nextCursorMs = articles.length === safeLimit ? articles[articles.length - 1].publishedAtMs : null;
    return { count: articles.length, nextCursorMs, articles };
  }

  function listActiveWeatherAlerts(nowMs = Date.now()) {
    const rows = db.prepare('SELECT * FROM weather_alerts_v1 WHERE expires_at_ms >= ? ORDER BY created_at_ms DESC LIMIT 30').all(nowMs);
    return {
      count: rows.length,
      zonesMonitored: BALASORE_ANCHOR_ZONES.map((z) => z.name),
      alerts: rows.map((r) => ({
        id: r.id,
        zoneId: r.zone_id,
        zoneName: r.zone_name,
        eventType: r.event_type,
        severity: r.severity,
        headline: r.headline,
        description: r.description,
        windKmh: r.wind_kmh,
        rain3hMm: r.rain_3h_mm,
        tempC: r.temp_c,
        sourceProvider: r.source_provider,
        fcmDispatched: r.fcm_dispatched === 1,
        startsAtMs: r.starts_at_ms,
        expiresAtMs: r.expires_at_ms,
      })),
    };
  }

  function listTourismSpots({ updatedSinceMs = 0, category = 'All', includeInactive = false } = {}) {
    const where = [];
    const params = [];
    if (updatedSinceMs > 0) {
      where.push('updated_at_ms > ?');
      params.push(Number(updatedSinceMs));
    } else if (!includeInactive) {
      where.push('is_active = 1');
    }
    if (category && category.toLowerCase() !== 'all') {
      where.push('UPPER(category) = UPPER(?)');
      params.push(category);
    }
    const sql = `SELECT * FROM tourism_spots_v1 ${where.length ? `WHERE ${where.join(' AND ')}` : ''} ORDER BY priority_rank ASC, updated_at_ms DESC`;
    const rows = db.prepare(sql).all(...params);
    const maxUpdated = db.prepare('SELECT MAX(updated_at_ms) AS m FROM tourism_spots_v1').get().m || 0;
    return {
      catalogVersionMs: maxUpdated,
      deltaSync: updatedSinceMs > 0,
      count: rows.length,
      spots: rows.map(rowToTourismSpot),
    };
  }

  function createOrUpdateTourismSpot(payload, nowMs = Date.now()) {
    const check = validateTourismSpotPayload(payload, { isPartial: false });
    if (!check.valid) {
      const err = new Error(check.errors.join('; '));
      err.statusCode = 400;
      throw err;
    }
    upsertTourismSpotInternal(payload, nowMs);
    const row = db.prepare('SELECT * FROM tourism_spots_v1 WHERE spot_id = ?').get(payload.spotId);
    return rowToTourismSpot(row);
  }

  function patchTourismSpot(spotId, patch, nowMs = Date.now()) {
    const existing = db.prepare('SELECT * FROM tourism_spots_v1 WHERE spot_id = ?').get(spotId);
    if (!existing) {
      const err = new Error(`Tourism spot '${spotId}' not found`);
      err.statusCode = 404;
      throw err;
    }
    const check = validateTourismSpotPayload(patch, { isPartial: true });
    if (!check.valid) {
      const err = new Error(check.errors.join('; '));
      err.statusCode = 400;
      throw err;
    }
    const current = rowToTourismSpot(existing);
    const merged = { ...current, ...patch, spotId };
    upsertTourismSpotInternal(merged, nowMs);
    const updatedRow = db.prepare('SELECT * FROM tourism_spots_v1 WHERE spot_id = ?').get(spotId);
    return rowToTourismSpot(updatedRow);
  }

  function softDeleteTourismSpot(spotId, nowMs = Date.now()) {
    const existing = db.prepare('SELECT * FROM tourism_spots_v1 WHERE spot_id = ?').get(spotId);
    if (!existing) {
      const err = new Error(`Tourism spot '${spotId}' not found`);
      err.statusCode = 404;
      throw err;
    }
    db.prepare('UPDATE tourism_spots_v1 SET is_active = 0, updated_at_ms = ? WHERE spot_id = ?').run(nowMs, spotId);
    return { spotId, isActive: false, updatedAtMs: nowMs };
  }

  function getSyncManifest() {
    const latestNewsAtMs = db.prepare('SELECT MAX(published_at_ms) AS m FROM news_articles').get().m || 0;
    const latestAlertAtMs = db.prepare('SELECT MAX(created_at_ms) AS m FROM weather_alerts_v1').get().m || 0;
    const tourismCatalogVersionMs = db.prepare('SELECT MAX(updated_at_ms) AS m FROM tourism_spots_v1').get().m || 0;
    const activeSpotsCount = db.prepare('SELECT COUNT(*) AS c FROM tourism_spots_v1 WHERE is_active = 1').get().c || 0;
    return {
      district: 'Balasore (Baleshwar), Odisha',
      latestNewsAtMs,
      latestAlertAtMs,
      tourismCatalogVersionMs,
      activeSpotsCount,
      syncStats: { ...syncStats },
    };
  }

  let newsTimer = null;
  let weatherTimer = null;

  function startSchedulers() {
    if (syncStats.schedulersRunning) return;
    syncStats.schedulersRunning = true;
    newsTimer = setInterval(() => {
      runNewsAutoSync().catch(() => {});
    }, newsIntervalMs);
    newsTimer.unref();
    weatherTimer = setInterval(() => {
      runOwmWeatherAlertsAutoSync().catch(() => {});
    }, weatherIntervalMs);
    weatherTimer.unref();
  }

  function stopSchedulers() {
    syncStats.schedulersRunning = false;
    if (newsTimer) { clearInterval(newsTimer); newsTimer = null; }
    if (weatherTimer) { clearInterval(weatherTimer); weatherTimer = null; }
  }

  if (autoStartSchedulers) {
    startSchedulers();
  }

  async function handleV1Request(req, res, reqUrl, sendJson, readJsonBody) {
    const p = reqUrl.pathname;
    if (!p.startsWith('/v1/')) return false;

    const sendWithEtag = (payload) => {
      const etag = computeStrongEtag(payload);
      if (req.headers['if-none-match'] === etag) {
        res.writeHead(304, { ETag: etag, 'Cache-Control': 'public, max-age=300' });
        res.end();
        return true;
      }
      res.setHeader('ETag', etag);
      res.setHeader('Cache-Control', 'public, max-age=300');
      sendJson(res, 200, payload);
      return true;
    };

    if (req.method === 'GET' && p === '/v1/sync/manifest') {
      return sendWithEtag(getSyncManifest());
    }
    if (req.method === 'GET' && p === '/v1/news') {
      const payload = listNews({
        category: reqUrl.searchParams.get('category') || 'All',
        block: reqUrl.searchParams.get('block') || '',
        query: reqUrl.searchParams.get('q') || '',
        limit: Number(reqUrl.searchParams.get('limit') || 20),
        cursorMs: reqUrl.searchParams.get('cursor') ? Number(reqUrl.searchParams.get('cursor')) : null,
      });
      return sendWithEtag(payload);
    }
    if (req.method === 'GET' && p === '/v1/weather/alerts') {
      return sendWithEtag(listActiveWeatherAlerts());
    }
    if (req.method === 'GET' && p === '/v1/tourism/spots') {
      const updatedSinceMs = Number(reqUrl.searchParams.get('updatedSince') || 0);
      const category = reqUrl.searchParams.get('category') || 'All';
      const includeInactive = reqUrl.searchParams.get('includeInactive') === 'true';
      return sendWithEtag(listTourismSpots({ updatedSinceMs, category, includeInactive }));
    }

    // Admin CRUD routes (strictly gated by constant-time API key comparison)
    if (p === '/v1/admin/tourism' && req.method === 'POST') {
      if (!isAuthorizedAdminRequest(req, adminApiKey)) {
        sendJson(res, 401, { error: 'Unauthorized admin request' });
        return true;
      }
      const body = await readJsonBody(req);
      const created = createOrUpdateTourismSpot(body);
      sendJson(res, 201, { spot: created });
      return true;
    }

    const adminSpotMatch = /^\/v1\/admin\/tourism\/([a-z0-9_-]{3,64})$/i.exec(p);
    if (adminSpotMatch && (req.method === 'PATCH' || req.method === 'DELETE')) {
      if (!isAuthorizedAdminRequest(req, adminApiKey)) {
        sendJson(res, 401, { error: 'Unauthorized admin request' });
        return true;
      }
      const spotId = adminSpotMatch[1];
      if (req.method === 'PATCH') {
        const body = await readJsonBody(req);
        const updated = patchTourismSpot(spotId, body);
        sendJson(res, 200, { spot: updated });
        return true;
      }
      const deleted = softDeleteTourismSpot(spotId);
      sendJson(res, 200, deleted);
      return true;
    }

    return false;
  }

  return {
    upsertNewsArticles,
    runNewsAutoSync,
    runOwmWeatherAlertsAutoSync,
    listNews,
    listActiveWeatherAlerts,
    listTourismSpots,
    createOrUpdateTourismSpot,
    patchTourismSpot,
    softDeleteTourismSpot,
    getSyncManifest,
    getDispatchedFcmLog: () => [...fcmDispatchedLog],
    startSchedulers,
    stopSchedulers,
    handleV1Request,
    close: () => {
      stopSchedulers();
      db.close();
    },
  };
}

module.exports = {
  BALASORE_ANCHOR_ZONES,
  BALASORE_V1_RSS_SOURCES,
  VALID_TOURISM_SPOT_CATEGORIES,
  VALID_TOURISM_SPOT_STATUSES,
  SEED_TOURISM_SPOTS,
  sha256Hex,
  computeStrongEtag,
  stripHtmlTags,
  isBalasoreRelevantText,
  classifyBalasoreNewsCategory,
  detectBalasoreBlockTag,
  parseRssXmlItems,
  detectOwmZoneAlerts,
  validateTourismSpotPayload,
  createBalasoreV1AutoPlatform,
};
