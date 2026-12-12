import Constants from 'expo-constants';
import { Platform } from 'react-native';
import {
  BalasoreDashboardBundle,
  BalasoreWeatherSnapshot,
  CompactForecastDay,
  GpsCoordinate,
  NewsArticle,
  TouristHotspot,
  UpcomingTideEvent,
} from '../types/balasore';
import { computeHaversineDistanceKm } from './gpsLocationService';

function resolveApiBaseUrl(): string {
  const configured = Constants.expoConfig?.extra?.apiBaseUrl as string | undefined;
  if (configured && configured.startsWith('http')) {
    if (Platform.OS === 'android' && configured.includes('localhost')) {
      return configured.replace('localhost', '10.0.2.2');
    }
    return configured;
  }
  return Platform.OS === 'android' ? 'http://10.0.2.2:8080' : 'http://localhost:8080';
}

export const API_BASE_URL = resolveApiBaseUrl();

export const FALLBACK_NEWS: NewsArticle[] = [
  {
    id: 'bls-news-1',
    title: 'Chandipur Beach Coastal Promenade Upgrade Opens for Weekend Visitors',
    summary:
      'New solar lighting, low-tide safety signboards, and drinking water kiosks now line the 3 km Chandipur shoreline to guide seabed walkers safely.',
    source: 'Baleshwar District Desk',
    category: 'Tourism',
    publishedAt: '18 min ago',
    isBreaking: true,
  },
  {
    id: 'bls-news-2',
    title: 'IMD Issues Gusty Coastal Wind & Squall Advisory Along Baleshwar Coast',
    summary:
      'Bay of Bengal depression brings 45–55 km/h gusts and localized heavy showers across Chandipur, Talasari, and Balaramgadi harbors.',
    source: 'Odisha Coastal Weather Watch',
    category: 'Weather',
    publishedAt: '42 min ago',
    isBreaking: true,
  },
  {
    id: 'bls-news-3',
    title: 'Sahadevkhunta Bus Stand Adds Express Morning Shuttle to Panchalingeswar',
    summary:
      'Daily direct commuter and pilgrim buses now depart every 45 minutes between Baleshwar town, Remuna, and Nilagiri foothills.',
    source: 'Baleshwar Transit Bulletin',
    category: 'Local News',
    publishedAt: '2 hr ago',
  },
  {
    id: 'bls-news-4',
    title: 'Kuldiha Eco-Camp Opens Guided Dawn Birdwatching & Nature Trail',
    summary:
      'Forest department launches eco-certified morning trails highlighting Malabar giant squirrels, hornbills, and spring streams.',
    source: 'Baleshwar Community Updates',
    category: 'Community Updates',
    publishedAt: '4 hr ago',
  },
];

function computeHarmonicWaterLevelM(epochMs: number): number {
  const hours = epochMs / (1000 * 3600);
  const d2r = Math.PI / 180;
  const h =
    1.85 +
    1.42 * Math.cos((28.984104 * hours + 112.0) * d2r) +
    0.58 * Math.cos((30.0 * hours + 148.0) * d2r) +
    0.29 * Math.cos((28.43973 * hours + 94.0) * d2r) +
    0.18 * Math.cos((15.041069 * hours + 45.0) * d2r) +
    0.12 * Math.cos((13.943035 * hours + 31.0) * d2r);
  return Math.max(0.25, Math.min(3.95, h));
}

function formatClock12(epochMs: number): string {
  const d = new Date(epochMs);
  let hours = d.getHours();
  const minutes = String(d.getMinutes()).padStart(2, '0');
  const ampm = hours >= 12 ? 'PM' : 'AM';
  hours = hours % 12 || 12;
  return `${String(hours).padStart(2, '0')}:${minutes} ${ampm}`;
}

export function buildFallbackUpcomingTides(nowMs = Date.now(), maxEvents = 6): UpcomingTideEvent[] {
  const events: UpcomingTideEvent[] = [];
  const stepMs = 5 * 60 * 1000;
  const horizonMs = 48 * 3600 * 1000;
  const todayEnd = new Date(nowMs);
  todayEnd.setHours(23, 59, 59, 999);
  const tomorrowEndMs = todayEnd.getTime() + 24 * 3600 * 1000;

  let prevMs = nowMs;
  let currMs = nowMs + stepMs;
  let prevH = computeHarmonicWaterLevelM(prevMs);
  let currH = computeHarmonicWaterLevelM(currMs);

  for (let offset = stepMs * 2; offset <= horizonMs && events.length < maxEvents; offset += stepMs) {
    const nextMs = nowMs + offset;
    const nextH = computeHarmonicWaterLevelM(nextMs);
    const isMax = currH >= prevH && currH > nextH;
    const isMin = currH <= prevH && currH < nextH;
    if (isMax || isMin) {
      const lastPeak = events.length > 0 ? events[events.length - 1].timestampMs : 0;
      if (currMs > nowMs + 10 * 60 * 1000 && currMs - lastPeak >= 3 * 3600 * 1000) {
        const type = isMax ? 'HIGH' : 'LOW';
        const heightMeters = Math.round(currH * 100) / 100;
        const recessionKm = Math.round(Math.max(0.2, Math.min(4.2, ((3.8 - currH) / 3.4) * 4.2)) * 10) / 10;
        const dayLabel =
          currMs <= todayEnd.getTime()
            ? 'Today'
            : currMs <= tomorrowEndMs
              ? 'Tomorrow'
              : new Date(currMs).toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric' });
        const bucket = Math.floor(currMs / (15 * 60 * 1000));
        events.push({
          id: `chandipur_${type.toLowerCase()}_${bucket}`,
          type,
          label: type === 'HIGH' ? 'High Tide' : 'Low Tide',
          timestampMs: currMs,
          dayLabel,
          time12: formatClock12(currMs),
          heightMeters,
          recessionKm,
          safeWalkNote:
            type === 'LOW'
              ? `Prime seabed walk (~${recessionKm.toFixed(1)} km exposed)`
              : 'High water at promenade — return to shore before surge',
        });
      }
    }
    prevMs = currMs;
    prevH = currH;
    currMs = nextMs;
    currH = nextH;
  }
  return events;
}

export const FALLBACK_WEATHER: BalasoreWeatherSnapshot = {
  location: 'Baleshwar, Odisha (21.49°N, 86.91°E)',
  temperatureC: 29,
  feelsLikeC: 32,
  condition: 'Coastal Breeze & Scattered Clouds',
  humidityPercent: 78,
  windSpeedKmh: 24,
  windDirection: 'SE',
  rainfall1hMm: 2.4,
  nextHighTideTime: '04:15 PM IST',
  nextHighTideAlertTime: '03:45 PM IST',
  nextLowTideTime: '10:05 AM IST',
  nextLowTideAlertTime: '09:35 AM IST',
  upcomingTides: buildFallbackUpcomingTides(),
  dailyForecast: [
    { id: 'bls-f-0', dayName: 'Today', condition: 'Coastal Breeze', tempMaxC: 32, tempMinC: 25, precipProbabilityPercent: 30, windSpeedKmh: 24 },
    { id: 'bls-f-1', dayName: 'Tmrw', condition: 'Partly Cloudy', tempMaxC: 31, tempMinC: 25, precipProbabilityPercent: 40, windSpeedKmh: 20 },
    { id: 'bls-f-2', dayName: 'Day 3', condition: 'Passing Showers', tempMaxC: 30, tempMinC: 24, precipProbabilityPercent: 65, windSpeedKmh: 26 },
    { id: 'bls-f-3', dayName: 'Day 4', condition: 'Sunny & Humid', tempMaxC: 33, tempMinC: 25, precipProbabilityPercent: 15, windSpeedKmh: 16 },
    { id: 'bls-f-4', dayName: 'Day 5', condition: 'Sea Breeze', tempMaxC: 32, tempMinC: 24, precipProbabilityPercent: 20, windSpeedKmh: 18 },
  ],
  alerts: [
    {
      id: 'owm-bls-coastal-1',
      severity: 'WARNING',
      title: 'Coastal Gust & Heavy Shower Watch — Baleshwar',
      message:
        'OpenWeatherMap radar detects convective rain bands approaching Chandipur and Remuna with gusts up to 52 km/h over the next 3 hours.',
      category: 'COASTAL_SQUALL',
      issuedAt: 'Updated just now',
      recommendedAction:
        'Avoid walking beyond 1 km onto Chandipur seabed during incoming tide and secure loose outdoor items.',
    },
    {
      id: 'chandipur-tide-30m',
      severity: 'ADVISORY',
      title: 'Chandipur 30-Min High & Low Tide Reminder Active',
      message:
        'Automatic push alerts fire 30 minutes before Low Tide (safe walk window) and 30 minutes before High Tide (return to shore).',
      category: 'TIDE_WINDOW',
      issuedAt: 'Lunar Tide Engine',
      recommendedAction: 'Begin returning to the promenade as soon as the High Tide -30m alert sounds.',
    },
  ],
  updatedAt: new Date().toISOString(),
};

export const FALLBACK_HOTSPOTS: TouristHotspot[] = [
  // ======================== BEACHES (9) ========================
  {
    id: 'chandipur_beach',
    name: 'Chandipur Vanishing Beach',
    odiaName: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Unique shoreline where the Bay of Bengal recedes up to 5 km during low tide.',
    fullDescription:
      'Famous worldwide as the Vanishing Sea, Chandipur Beach lets visitors walk kilometers across the wet seabed during low tide before the ocean gracefully returns. Home to red ghost crabs, casuarina groves, and golden-hour tide pools.',
    distanceKm: 16,
    rating: 4.8,
    entryFee: 'Free',
    timings: 'Open 24 Hours (Best at Low Tide)',
    latitude: 21.4442,
    longitude: 87.0147,
    imageUrl: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=900&q=80',
    accentColor: '#006B8F',
  },
  {
    id: 'talasari_beach',
    name: 'Talasari Beach & Mangrove',
    odiaName: 'ତାଳସାରୀ ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Palm-fringed serene sands at the Subarnarekha estuary with calm backwater boat rides.',
    fullDescription:
      'Named after rows of swaying palm trees along golden dunes, Talasari is Baleshwar’s tranquil northern beach near Bichitrapur mangroves—ideal for sunrise photography, red crab sightings, and fresh coastal seafood.',
    distanceKm: 84,
    rating: 4.7,
    entryFee: 'Free (Boat ₹50–₹150)',
    timings: '6:00 AM – 6:30 PM',
    latitude: 21.6085,
    longitude: 87.4561,
    imageUrl: 'https://images.unsplash.com/photo-1506929562872-bb421503ef21?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0077A3',
  },
  {
    id: 'udaipur_beach',
    name: 'Udaipur Sea Beach',
    odiaName: 'ଉଦୟପୁର ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Virgin border beach between Odisha and West Bengal with unspoiled golden sands.',
    fullDescription:
      'Located just 3 km east of Talasari along the Odisha–West Bengal coastal border, Udaipur Beach offers peaceful casuarina-lined shores, morning fishing boats, and tranquil sunrise views without heavy tourist crowds.',
    distanceKm: 87,
    rating: 4.6,
    entryFee: 'Free',
    timings: '5:30 AM – 6:30 PM',
    latitude: 21.6131,
    longitude: 87.4872,
    imageUrl: 'https://images.unsplash.com/photo-1519046904884-53103b34b206?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0284C7',
  },
  {
    id: 'dagara_beach',
    name: 'Dagara Sea Beach',
    odiaName: 'ଡଗରା ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Secluded casuarina-bordered beach near Baliapal famous for calm waves and red crabs.',
    fullDescription:
      'Tucked away in Baliapal block about 64 km northeast of Baleshwar town, Dagara Beach is cherished for its quiet golden expanse, dense jhau (casuarina) forest trails, and dazzling carpets of tiny red crabs at low tide.',
    distanceKm: 64,
    rating: 4.7,
    entryFee: 'Free',
    timings: '6:00 AM – 6:00 PM',
    latitude: 21.5642,
    longitude: 87.3198,
    imageUrl: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0369A1',
  },
  {
    id: 'chaumukh_beach',
    name: 'Chaumukh Sea Beach',
    odiaName: 'ଚୌମୁଖ ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Scenic Subarnarekha river-mouth beach with rustic fishing boats and quiet dunes.',
    fullDescription:
      'Situated near the confluence of the Subarnarekha River and the Bay of Bengal in Baliapal, Chaumukh Beach features sweeping tidal flats, traditional catamarans, and unobstructed horizon sunsets.',
    distanceKm: 68,
    rating: 4.5,
    entryFee: 'Free',
    timings: '6:00 AM – 6:00 PM',
    latitude: 21.5568,
    longitude: 87.3455,
    imageUrl: 'https://images.unsplash.com/photo-1473116763249-2faaef81ccda?auto=format&fit=crop&w=900&q=80',
    accentColor: '#006B8F',
  },
  {
    id: 'bagda_dublagadi_beach',
    name: 'Bagda & Dublagadi Beach',
    odiaName: 'ବାଗଦା ଓ ଦୁବଲାଗଡ଼ି ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Eco-tourism nature camp beach with coastal pine trails and peaceful turquoise surf.',
    fullDescription:
      'Part of Odisha’s coastal eco-tourism circuit near Bahanaga and Remuna, Bagda–Dublagadi pairs untouched sandy flats with shaded casuarina cottages, starry night skies, and fresh catch from nearby villages.',
    distanceKm: 28,
    rating: 4.6,
    entryFee: 'Free (Eco-Camp stay extra)',
    timings: '6:00 AM – 7:00 PM',
    latitude: 21.3728,
    longitude: 86.9425,
    imageUrl: 'https://images.unsplash.com/photo-1506929562872-bb421503ef21?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0284C7',
  },
  {
    id: 'kasafal_beach',
    name: 'Kasafal Sea Beach',
    odiaName: 'କସାଫଳ ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Hidden tranquil shoreline near the Panchapada estuary loved for coastal photography.',
    fullDescription:
      'Located north of Chandipur past Balaramgadi, Kasafal Beach remains wonderfully uncrowded, offering shallow calm tides, rustic fisherfolk hamlets, and scenic casuarina avenues ideal for a quiet day trip.',
    distanceKm: 34,
    rating: 4.5,
    entryFee: 'Free',
    timings: '6:00 AM – 6:00 PM',
    latitude: 21.5226,
    longitude: 87.1292,
    imageUrl: 'https://images.unsplash.com/photo-1519046904884-53103b34b206?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0077A3',
  },
  {
    id: 'balaramgadi_beach',
    name: 'Balaramgadi Estuary Beach',
    odiaName: 'ବଳରାମଗଡ଼ି ମୁହାଣ ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Vibrant Budhabalanga river mouth harbor with trawlers, lighthouse views & fresh seafood.',
    fullDescription:
      'Just 2 km north of Chandipur promenade, Balaramgadi is where the Budhabalanga River meets the Bay of Bengal—famous for colorful wooden fishing trawlers, early-morning fish auctions, and breezy estuary panoramas.',
    distanceKm: 18,
    rating: 4.6,
    entryFee: 'Free',
    timings: '5:30 AM – 7:00 PM',
    latitude: 21.4718,
    longitude: 87.0532,
    imageUrl: 'https://images.unsplash.com/photo-1473116763249-2faaef81ccda?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0369A1',
  },
  {
    id: 'bichitrapur_mangrove_beach',
    name: 'Bichitrapur Mangrove Sanctuary & Beach',
    odiaName: 'ବିଚିତ୍ରପୁର ହେନ୍ତାଳବଣ ବେଳାଭୂମି',
    category: 'Beach',
    shortDescription: 'Lush mangrove island creek near Talasari with boat safaris, mudskippers & red crabs.',
    fullDescription:
      'At the northeastern tip of Baleshwar in Bhograi block, Bichitrapur combines a pristine mangrove sanctuary and untouched sandbar island reachable by eco-boat, rich with migratory birds, horseshoe crabs, and olive ridley nesting zones.',
    distanceKm: 88,
    rating: 4.8,
    entryFee: '₹30 entry / Boat ₹600–₹800',
    timings: '7:00 AM – 4:30 PM',
    latitude: 21.5912,
    longitude: 87.4198,
    imageUrl: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0F766E',
  },

  // ======================== TEMPLES (14) ========================
  {
    id: 'panchalingeswar',
    name: 'Panchalingeswar Shrine',
    odiaName: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପୀଠ',
    category: 'Temple',
    shortDescription: 'Five sacred Shiva Lingas nestled under a perennial crystal hill stream in Nilagiri.',
    fullDescription:
      'Set atop the emerald Nilagiri hillocks overlooking Baleshwar plains, pilgrims climb 263 stone steps to lie flat and worship five naturally formed Lingas perpetually bathed by a cool mountain spring.',
    distanceKm: 30,
    rating: 4.9,
    entryFee: 'Free',
    timings: '5:30 AM – 8:00 PM',
    latitude: 21.4258,
    longitude: 86.7367,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D95D39',
  },
  {
    id: 'khirachora_gopinath',
    name: 'Khirachora Gopinath Temple',
    odiaName: 'କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର',
    category: 'Temple',
    shortDescription: '13th-century Remuna shrine famous for its divine Amrutakeli condensed milk prasad.',
    fullDescription:
      'Built by King Langula Narasimha Deva I in Remuna and cherished in Gaudiya Vaishnava history for Sri Madhavendra Puri’s miracle, devotees gather daily for evening arati and earthen-pot Amrutakeli kheer prasad.',
    distanceKm: 9,
    rating: 4.9,
    entryFee: 'Free',
    timings: '5:00 AM – 9:30 PM',
    latitude: 21.5318,
    longitude: 86.8732,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#C77716',
  },
  {
    id: 'emami_jagannath',
    name: 'Emami Jagannath Temple',
    odiaName: 'ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର',
    category: 'Temple',
    shortDescription: 'Magnificent pink-sandstone Kalinga shrine in Balgopalpur inspired by Puri & Konark.',
    fullDescription:
      'Crafted from intricately sculpted pink sandstone over 14 acres in Balgopalpur, the Emami Jagannath Temple is an architectural marvel with landscaped gardens, evening light illumination, and peaceful darshan of Lord Jagannath, Balabhadra, and Subhadra.',
    distanceKm: 13,
    rating: 4.9,
    entryFee: 'Free',
    timings: '6:00 AM – 12:30 PM, 4:00 PM – 8:30 PM',
    latitude: 21.5229,
    longitude: 86.8358,
    imageUrl: 'https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D95D39',
  },
  {
    id: 'bhusandeshwar_temple',
    name: 'Baba Bhusandeshwar Shiva Temple',
    odiaName: 'ବାବା ଭୂଷଣ୍ଡେଶ୍ୱର ମନ୍ଦିର',
    category: 'Temple',
    shortDescription: 'Home to one of Asia’s largest monolithic black-granite Shiva Lingas near Subarnarekha.',
    fullDescription:
      'Located in Bhograi block near the Subarnarekha river delta, Baba Bhusandeshwar houses a colossal 12-foot black-granite Shiva Linga linked to Ravana legend, attracting lakhs of pilgrims during Maha Shivaratri.',
    distanceKm: 88,
    rating: 4.8,
    entryFee: 'Free',
    timings: '5:00 AM – 9:00 PM',
    latitude: 21.6531,
    longitude: 87.3914,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#B45309',
  },
  {
    id: 'chandaneswar_temple',
    name: 'Baba Chandaneswar Shiva Temple',
    odiaName: 'ବାବା ଚନ୍ଦନେଶ୍ୱର ମନ୍ଦିର',
    category: 'Temple',
    shortDescription: 'Famous northern Odisha Shaivite pilgrimage site renowned for Chadak Mela.',
    fullDescription:
      'Situated 4 km from Talasari near the Odisha–Bengal border, Chandaneswar Temple is revered across eastern India for its grand 13-day Chaitra Chadak Mela and Maha Vishuva Sankranti celebrations.',
    distanceKm: 82,
    rating: 4.8,
    entryFee: 'Free',
    timings: '5:00 AM – 9:00 PM',
    latitude: 21.6224,
    longitude: 87.4548,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D95D39',
  },
  {
    id: 'bhudhar_chandi_sajanagarh',
    name: 'Maa Bhudhar Chandi Temple, Sajanagarh',
    odiaName: 'ମାଆ ଭୂଧର ଚଣ୍ଡୀ ମନ୍ଦିର, ସଜନାଗଡ଼',
    category: 'Temple',
    shortDescription: 'Ancient Shakti Peetha perched against scenic Swarnachuda hills near Nilagiri.',
    fullDescription:
      'Located 25 km southwest of Baleshwar in Sajanagarh, this centuries-old shrine dedicated to Goddess Bhudhar Chandi is surrounded by green hills and comes alive during Durga Puja and Chandi Yatra.',
    distanceKm: 25,
    rating: 4.7,
    entryFee: 'Free',
    timings: '5:30 AM – 8:30 PM',
    latitude: 21.4562,
    longitude: 86.7278,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#C2410C',
  },
  {
    id: 'marichi_temple_ayodhya',
    name: 'Marichi Devi Temple, Ayodhya',
    odiaName: 'ମାରୀଚୀ ଦେବୀ ମନ୍ଦିର, ଅଯୋଧ୍ୟା',
    category: 'Temple',
    shortDescription: 'Rare 10th-century Vajrayana Buddhist–Shakti archaeological temple near Nilagiri.',
    fullDescription:
      'In the heritage village of Ayodhya near Nilagiri, the Marichi Temple preserves exquisite 10th-century stone sculptures of Goddess Marichi, Tara, and Avalokitesvara from Odisha’s golden Buddhist era.',
    distanceKm: 28,
    rating: 4.6,
    entryFee: 'Free',
    timings: '6:00 AM – 6:30 PM',
    latitude: 21.5015,
    longitude: 86.7592,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D97706',
  },
  {
    id: 'nilagiri_jagannath_temple',
    name: 'Nilagiri Sri Jagannath Temple',
    odiaName: 'ନୀଳଗିରି ଶ୍ରୀ ଜଗନ୍ନାଥ ମନ୍ଦିର',
    category: 'Temple',
    shortDescription: 'Historic 17th-century royal Jagannath shrine celebrated for grand Nilagiri Ratha Yatra.',
    fullDescription:
      'Standing beside the Nilagiri royal palace, this revered Jagannath temple follows traditional Puri rituals and hosts one of northern Odisha’s most vibrant Ratha Yatra chariot processions.',
    distanceKm: 20,
    rating: 4.8,
    entryFee: 'Free',
    timings: '5:30 AM – 9:00 PM',
    latitude: 21.4616,
    longitude: 86.7704,
    imageUrl: 'https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D95D39',
  },
  {
    id: 'langaleswar_temple',
    name: 'Baba Langaleswar Shiva Temple',
    odiaName: 'ବାବା ଲାଙ୍ଗଳେଶ୍ୱର ମନ୍ଦିର',
    category: 'Temple',
    shortDescription: 'Ancient coastal Shaivite shrine near Baliapal known for Jagar Mela & Makar fairs.',
    fullDescription:
      'Located 38 km northeast of Baleshwar along the Baliapal road, Baba Langaleswar is a cherished rural pilgrimage center surrounded by ponds and paddy fields, famed for all-night Shivaratri Mahadeepa vigils.',
    distanceKm: 38,
    rating: 4.6,
    entryFee: 'Free',
    timings: '5:30 AM – 8:30 PM',
    latitude: 21.6215,
    longitude: 87.2118,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#B45309',
  },
  {
    id: 'maninageswar_temple',
    name: 'Baba Maninageswar Temple, Bardhanpur',
    odiaName: 'ବାବା ମଣିନାଗେଶ୍ୱର ମନ୍ଦିର, ବର୍ଦ୍ଧନପୁର',
    category: 'Temple',
    shortDescription: '11th-century Kalinga-style Rekha Deula Shiva temple with intricately carved torana.',
    fullDescription:
      'Situated in Bardhanpur village about 16 km from Baleshwar town, Maninageswar showcases classic Somavamsi–Ganga era stonework, serene lotus tanks, and sacred Shravan Sombar rituals.',
    distanceKm: 16,
    rating: 4.7,
    entryFee: 'Free',
    timings: '5:30 AM – 8:00 PM',
    latitude: 21.4192,
    longitude: 86.8894,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D97706',
  },
  {
    id: 'gargeswar_temple',
    name: 'Baba Gargeswar Shiva Temple, Remuna',
    odiaName: 'ବାବା ଗର୍ଗେଶ୍ୱର ମନ୍ଦିର, ରେମୁଣା',
    category: 'Temple',
    shortDescription: 'Serene ancient Shiva shrine in Remuna revered by Sage Garga folklore.',
    fullDescription:
      'Just minutes from Khirachora Gopinath in Remuna, Baba Gargeswar Temple offers tranquil courtyard darshan, shaded banyan groves, and vibrant Kartika Purnima and Shivaratri celebrations.',
    distanceKm: 10,
    rating: 4.6,
    entryFee: 'Free',
    timings: '5:30 AM – 8:30 PM',
    latitude: 21.5398,
    longitude: 86.8685,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#C2410C',
  },
  {
    id: 'baneswar_temple',
    name: 'Baneswar Shiva Temple, Baleshwar Town',
    odiaName: 'ବାଣେଶ୍ୱର ଶିବ ମନ୍ଦିର, ବାଲେଶ୍ୱର',
    category: 'Temple',
    shortDescription: 'Historic town-center Shiva temple honoring King Banasura from which Baleshwar derives its name.',
    fullDescription:
      'Standing in the old quarter of Baleshwar town, Baneswar Temple is deeply woven into the city’s origin legend (Banasura → Baleshwar) and serves as a hub for daily Rudrabhishek and Shravan Kanwar devotees.',
    distanceKm: 2,
    rating: 4.7,
    entryFee: 'Free',
    timings: '5:00 AM – 9:30 PM',
    latitude: 21.4945,
    longitude: 86.9324,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#D95D39',
  },
  {
    id: 'jhadeswar_temple',
    name: 'Jhadeswar Shiva Temple, Baleshwar',
    odiaName: 'ଝାଡ଼େଶ୍ୱର ଶିବ ମନ୍ଦିର, ବାଲେଶ୍ୱର',
    category: 'Temple',
    shortDescription: 'Iconic landmark Shiva shrine at the heart of Baleshwar near Motiganj.',
    fullDescription:
      'One of Baleshwar’s most visited urban temples near Motiganj Bazaar, Baba Jhadeswar welcomes thousands of residents for morning darshan, Sankranti bhog, and grand Maha Shivaratri festivities.',
    distanceKm: 1,
    rating: 4.7,
    entryFee: 'Free',
    timings: '5:00 AM – 9:30 PM',
    latitude: 21.4912,
    longitude: 86.9278,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#B45309',
  },
  {
    id: 'brahmani_temple_soro',
    name: 'Maa Brahmani Devi Temple, Soro',
    odiaName: 'ମାଆ ବ୍ରାହ୍ମଣୀ ଦେବୀ ମନ୍ଦିର, ସୋରୋ',
    category: 'Temple',
    shortDescription: 'Revered Shakti shrine in Soro famous for Chaitra & Sharadiya Navaratri worship.',
    fullDescription:
      'Located in Soro town 34 km south of Baleshwar along NH-16, Maa Brahmani Temple is a vibrant devotional landmark visited by families and travelers across southern Baleshwar and Bhadrak.',
    distanceKm: 34,
    rating: 4.6,
    entryFee: 'Free',
    timings: '5:30 AM – 9:00 PM',
    latitude: 21.2882,
    longitude: 86.6884,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#C77716',
  },

  // ======================== PICNIC SPOTS (8) ========================
  {
    id: 'rishia_dam_picnic',
    name: 'Rishia Dam & Reservoir Picnic Spot',
    odiaName: 'ଋଷିଆ ଡ୍ୟାମ୍ ପିକନିକ୍ ସ୍ଥଳ',
    category: 'Picnic',
    shortDescription: 'Scenic hill-ringed reservoir bordering Kuldiha forest—Baleshwar’s #1 winter picnic valley.',
    fullDescription:
      'Framed by mist-draped Nilagiri hills and lush sal forests beside Kuldiha Sanctuary, Rishia Dam offers serene lakeside meadows, crisp mountain breezes, and spacious shaded clearings for family winter picnics.',
    distanceKm: 39,
    rating: 4.8,
    entryFee: 'Free (Parking ₹20)',
    timings: '6:30 AM – 5:30 PM',
    latitude: 21.4112,
    longitude: 86.6785,
    imageUrl: 'https://images.unsplash.com/photo-1501785888041-af3ef285b470?auto=format&fit=crop&w=900&q=80',
    accentColor: '#16A34A',
  },
  {
    id: 'panchalingeswar_picnic_valley',
    name: 'Panchalingeswar Foothill Picnic Valley',
    odiaName: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପାଦଦେଶ ପିକନିକ୍ ଉପତ୍ୟକା',
    category: 'Picnic',
    shortDescription: 'Stream-side shaded groves and grassy clearings at the base of Panchalingeswar hill.',
    fullDescription:
      'Just below the temple steps, the Panchalingeswar foothills welcome winter picnickers with bubbling hill streams, OTDC Panthanivas gardens, open cooking spots, and panoramic Devagiri ridge views.',
    distanceKm: 30,
    rating: 4.8,
    entryFee: 'Free (Picnic spot fee ₹50/group)',
    timings: '6:00 AM – 6:00 PM',
    latitude: 21.4235,
    longitude: 86.7392,
    imageUrl: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=900&q=80',
    accentColor: '#15803D',
  },
  {
    id: 'sindhua_dam_picnic',
    name: 'Sindhua Dam Picnic Valley, Nilagiri',
    odiaName: 'ସିନ୍ଧୁଆ ଡ୍ୟାମ୍ ପିକନିକ୍ ସ୍ଥଳ',
    category: 'Picnic',
    shortDescription: 'Quiet forest-fringed water reservoir near Kuldiha foothills ideal for nature outings.',
    fullDescription:
      'Tucked in the tranquil green belt near Nilagiri and Kuldiha, Sindhua Dam pairs calm turquoise reservoir waters with grassy embankments and birdwatching trails—perfect for peaceful weekend picnics.',
    distanceKm: 36,
    rating: 4.6,
    entryFee: 'Free',
    timings: '6:30 AM – 5:00 PM',
    latitude: 21.4342,
    longitude: 86.6954,
    imageUrl: 'https://images.unsplash.com/photo-1501785888041-af3ef285b470?auto=format&fit=crop&w=900&q=80',
    accentColor: '#16A34A',
  },
  {
    id: 'tinikosia_forest_picnic',
    name: 'Tinikosia Reserve Forest Picnic Spot',
    odiaName: 'ତିନିକୋଶିଆ ଜଙ୍ଗଲ ପିକନିକ୍ ସ୍ଥଳ',
    category: 'Picnic',
    shortDescription: 'Dense sal-tree canopy picnic haven along the Baleshwar–Nilagiri–Kuldiha corridor.',
    fullDescription:
      'Named for its three-kos verdant forest stretch near Nilagiri, Tinikosia Reserve Forest is a favorite winter feast destination with dappled forest shade, cool stream crossings, and tranquil woodland atmosphere.',
    distanceKm: 26,
    rating: 4.6,
    entryFee: 'Free',
    timings: '7:00 AM – 5:00 PM',
    latitude: 21.4488,
    longitude: 86.7155,
    imageUrl: 'https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=900&q=80',
    accentColor: '#15803D',
  },
  {
    id: 'sajanagarh_hill_picnic',
    name: 'Sajanagarh Hillock & Lake Picnic Ground',
    odiaName: 'ସଜନାଗଡ଼ ପାହାଡ଼ ପିକନିକ୍ ସ୍ଥଳ',
    category: 'Picnic',
    shortDescription: 'Lush green foothill meadows near Maa Bhudhar Chandi Shrine for family gatherings.',
    fullDescription:
      'Combining temple darshan with open-air winter feasts, Sajanagarh’s grassy clearings below the Swarnachuda hills offer fresh spring water access, scenic ridges, and ample space for group picnics.',
    distanceKm: 25,
    rating: 4.7,
    entryFee: 'Free',
    timings: '6:30 AM – 5:30 PM',
    latitude: 21.4548,
    longitude: 86.7295,
    imageUrl: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=900&q=80',
    accentColor: '#16A34A',
  },
  {
    id: 'swarnachuda_hills_picnic',
    name: 'Swarnachuda Hills & Nature Picnic Point',
    odiaName: 'ସ୍ୱର୍ଣ୍ଣଚୂଡ଼ା ପାହାଡ଼ ପିକନିକ୍ ସ୍ଥଳ',
    category: 'Picnic',
    shortDescription: 'Panoramic Eastern Ghats hill ridge near Nilagiri for trekking & winter picnics.',
    fullDescription:
      'Rising dramatically west of Nilagiri town, Swarnachuda Hills reward visitors with sweeping green valley panoramas, cool hillock breezes, rocky viewpoints, and serene forest picnic clearings.',
    distanceKm: 24,
    rating: 4.6,
    entryFee: 'Free',
    timings: '6:30 AM – 5:00 PM',
    latitude: 21.4712,
    longitude: 86.7445,
    imageUrl: 'https://images.unsplash.com/photo-1501785888041-af3ef285b470?auto=format&fit=crop&w=900&q=80',
    accentColor: '#15803D',
  },
  {
    id: 'emami_temple_gardens_picnic',
    name: 'Balgopalpur Temple Gardens & Park',
    odiaName: 'ବାଳଗୋପାଳପୁର ଉଦ୍ୟାନ ଓ ପାର୍କ',
    category: 'Picnic',
    shortDescription: 'Manicured lawns, musical fountains & family outing promenade near Emami Temple.',
    fullDescription:
      'Just 13 km from Baleshwar town, the verdant landscaped gardens surrounding the Emami Jagannath Temple complex are ideal for relaxed family outings, evening walks, and peaceful weekend gatherings.',
    distanceKm: 13,
    rating: 4.7,
    entryFee: 'Free',
    timings: '6:30 AM – 8:00 PM',
    latitude: 21.5236,
    longitude: 86.8371,
    imageUrl: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=900&q=80',
    accentColor: '#16A34A',
  },
  {
    id: 'budhabalanga_riverfront_park',
    name: 'Budhabalanga Riverfront & Gandhi Smruti Park',
    odiaName: 'ବୁଢ଼ାବଳଙ୍ଗ ନଦୀତଟ ପାର୍କ',
    category: 'Picnic',
    shortDescription: 'Breezy town-side riverfront park and shaded lawns along the Budhabalanga banks.',
    fullDescription:
      'A convenient in-town leisure and picnic spot along the winding Budhabalanga River, featuring sunset viewpoints, walking tracks, children’s play lawns, and cool river breezes.',
    distanceKm: 4,
    rating: 4.5,
    entryFee: '₹10 / person',
    timings: '6:00 AM – 7:30 PM',
    latitude: 21.5038,
    longitude: 86.9396,
    imageUrl: 'https://images.unsplash.com/photo-1501785888041-af3ef285b470?auto=format&fit=crop&w=900&q=80',
    accentColor: '#15803D',
  },

  // ======================== WILDLIFE & HERITAGE (4) ========================
  {
    id: 'kuldiha_sanctuary',
    name: 'Kuldiha Wildlife Sanctuary',
    odiaName: 'କୁଲଡ଼ିହା ଅଭୟାରଣ୍ୟ',
    category: 'Wildlife',
    shortDescription: '272 sq km dense sal forest sanctuary housing Asian elephants, gaur, and hornbills.',
    fullDescription:
      'Connected to Similipal via the Nato hill corridor, Kuldiha offers serene forest trails, watchtowers at Gahira and Jadachua, and cool waterfalls surrounded by Eastern Ghats biodiversity.',
    distanceKm: 40,
    rating: 4.7,
    entryFee: '₹50 / person',
    timings: '6:00 AM – 4:30 PM',
    latitude: 21.4048,
    longitude: 86.6524,
    imageUrl: 'https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=900&q=80',
    accentColor: '#0E8A6D',
  },
  {
    id: 'fakir_mohan_smruti',
    name: 'Fakir Mohan Senapati Smruti Bhawan',
    odiaName: 'ଫକୀର ମୋହନ ସ୍ମୃତି ଭବନ',
    category: 'Heritage',
    shortDescription: 'Historic residence & literary museum of Vyasa Kabi Fakir Mohan Senapati in Mallikashpur.',
    fullDescription:
      'Preserving manuscripts, personal artifacts, and literary heritage of the father of modern Odia literature, Shanti Kanan in Baleshwar is a must-visit cultural museum.',
    distanceKm: 3,
    rating: 4.7,
    entryFee: 'Free',
    timings: '9:00 AM – 6:00 PM',
    latitude: 21.4882,
    longitude: 86.9312,
    imageUrl: 'https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=900&q=80',
    accentColor: '#7C3AED',
  },
  {
    id: 'nilagiri_palace',
    name: 'Nilagiri Jagannath Palace',
    odiaName: 'ନୀଳଗିରି ରାଜବାଟୀ',
    category: 'Heritage',
    shortDescription: 'Royal architectural heritage palace and serene temple courtyard at Nilagiri.',
    fullDescription:
      'An iconic landmark of the historic Nilagiri princely state showcasing classical Odia-colonial arches, royal courtyards, and centuries-old Ratha Yatra traditions.',
    distanceKm: 20,
    rating: 4.6,
    entryFee: 'Free',
    timings: '7:00 AM – 6:00 PM',
    latitude: 21.4622,
    longitude: 86.7715,
    imageUrl: 'https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=900&q=80',
    accentColor: '#7C3AED',
  },
  {
    id: 'raibania_historic_fort',
    name: 'Raibania Medieval Fort Complex',
    odiaName: 'ରାଇବଣିଆ ଐତିହାସିକ ଦୁର୍ଗ',
    category: 'Heritage',
    shortDescription: 'Largest medieval laterite fort complex in eastern India near Jaleswar.',
    fullDescription:
      'Built during the Eastern Ganga dynasty in the 13th century to guard Odisha’s northern frontier, Raibania Fort spans four interconnected citadels surrounded by earthen ramparts, moats, and ancient stone shrines.',
    distanceKm: 65,
    rating: 4.6,
    entryFee: 'Free',
    timings: '7:00 AM – 5:30 PM',
    latitude: 21.9112,
    longitude: 87.1726,
    imageUrl: 'https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=900&q=80',
    accentColor: '#6D28D9',
  },

  // ======================== MAJOR BALASORE FESTIVALS (10) ========================
  {
    id: 'festival_chandaneswar_chadak',
    name: 'Chandaneswar Chadak Mela',
    odiaName: 'ଚନ୍ଦନେଶ୍ୱର ଚଡ଼କ ମେଳା',
    category: 'Festival',
    shortDescription: '13-day Chaitra Shaivite festival at Chandaneswar culminating on Pana Sankranti.',
    fullDescription:
      'One of eastern India’s largest spiritual fairs held every April at Baba Chandaneswar Temple near Talasari. Lakhs of bhaktas observe sacred penance, ritual walks, and grand Maha Vishuva Sankranti celebrations.',
    distanceKm: 82,
    rating: 4.9,
    entryFee: 'Free',
    timings: 'April (Chaitra • 13 Days)',
    latitude: 21.6224,
    longitude: 87.4548,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#DB2777',
  },
  {
    id: 'festival_bhusandeshwar_shivaratri',
    name: 'Bhusandeshwar & Panchalingeswar Maha Shivaratri',
    odiaName: 'ମହା ଶିବରାତ୍ରି ଓ ଜାଗର ମେଳା',
    category: 'Festival',
    shortDescription: 'Grand all-night Jagar vigil & Mahadeepa ceremony at Baleshwar’s premier Shiva shrines.',
    fullDescription:
      'Observed on Phalguna Krishna Chaturdashi across Baba Bhusandeshwar, Panchalingeswar, Langaleswar, and Jhadeswar temples with earthen lamp vigils, bhajans, and bustling rural handicrafts melas.',
    distanceKm: 30,
    rating: 4.9,
    entryFee: 'Free',
    timings: 'Feb–Mar (Phalguna Chaturdashi)',
    latitude: 21.4258,
    longitude: 86.7367,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#BE185D',
  },
  {
    id: 'festival_balasore_ratha_yatra',
    name: 'Nilagiri & Emami Jagannath Ratha Yatra',
    odiaName: 'ନୀଳଗିରି ଓ ବାଲେଶ୍ୱର ରଥଯାତ୍ରା',
    category: 'Festival',
    shortDescription: 'Grand wooden chariot processions of Lord Jagannath across Nilagiri, Remuna & Baleshwar.',
    fullDescription:
      'Celebrated on Ashadha Shukla Dwitiya with traditional Pahandi, Chhera Pahanra by Nilagiri royals, rhythmic cymbal kirtans, and thousands of devotees pulling towering decorated chariots.',
    distanceKm: 20,
    rating: 4.9,
    entryFee: 'Free',
    timings: 'June–July (Ashadha Dwitiya)',
    latitude: 21.4616,
    longitude: 86.7704,
    imageUrl: 'https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=900&q=80',
    accentColor: '#DB2777',
  },
  {
    id: 'festival_chandipur_bela_mahotsav',
    name: 'Chandipur Bela Mahotsav',
    odiaName: 'ଚାନ୍ଦିପୁର ବେଳା ମହୋତ୍ସବ',
    category: 'Festival',
    shortDescription: 'Annual winter coastal festival celebrating Odissi dance, folk music & coastal cuisine.',
    fullDescription:
      'Hosted on the breezy Chandipur beach promenade every winter, Bela Mahotsav brings together classical Odissi dancers, Baleshwar Chhau troupes, sand artists, handloom stalls, and coastal seafood delicacies.',
    distanceKm: 16,
    rating: 4.8,
    entryFee: 'Free',
    timings: 'December–January (Winter Beach Festival)',
    latitude: 21.4442,
    longitude: 87.0147,
    imageUrl: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=900&q=80',
    accentColor: '#E11D48',
  },
  {
    id: 'festival_remuna_dola_purnima',
    name: 'Remuna Khirachora Dola Purnima & Holi',
    odiaName: 'ରେମୁଣା ଦୋଳ ପୂର୍ଣ୍ଣିମା ମହୋତ୍ସବ',
    category: 'Festival',
    shortDescription: 'Sacred swing festival & floral abira rituals at Khirachora Gopinath Temple.',
    fullDescription:
      'Devotees from Odisha and Bengal flock to Remuna on Phalguna Purnima to witness Lord Gopinath’s ceremonial Dola Vimana procession, melodic Sankirtan, and special Amrutakeli kheer offerings.',
    distanceKm: 9,
    rating: 4.8,
    entryFee: 'Free',
    timings: 'March (Phalguna Purnima)',
    latitude: 21.5318,
    longitude: 86.8732,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#DB2777',
  },
  {
    id: 'festival_balasore_raja_parba',
    name: 'Baleshwar Raja Parba',
    odiaName: 'ବାଲେଶ୍ୱର ରଜ ପର୍ବ',
    category: 'Festival',
    shortDescription: 'Three-day joyous Odia festival celebrating womanhood, decorated swings & Poda Pitha.',
    fullDescription:
      'Across every village and town neighborhood in Baleshwar, mango groves ring with Raja folk songs, bamboo swings (Raja Doli), sweet paan, and freshly baked Poda Pitha welcoming the monsoon.',
    distanceKm: 2,
    rating: 4.8,
    entryFee: 'Free',
    timings: 'Mid-June (Mithuna Sankranti • 3 Days)',
    latitude: 21.4934,
    longitude: 86.9135,
    imageUrl: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=900&q=80',
    accentColor: '#BE185D',
  },
  {
    id: 'festival_balasore_durga_puja',
    name: 'Baleshwar Sharadiya Durga Puja',
    odiaName: 'ବାଲେଶ୍ୱର ଶାରଦୀୟ ଦୁର୍ଗା ପୂଜା',
    category: 'Festival',
    shortDescription: 'Illuminated pandals, dhak beats & heritage silver-filigree idols across Baleshwar town.',
    fullDescription:
      'Baleshwar’s biggest autumn celebration transforms Cinema Chhak, Motiganj, Sahadevkhunta, and Sajanagarh Maa Bhudhar Chandi Temple with grand artistic pandals, Pushpanjali rituals, and Bhasani processions.',
    distanceKm: 2,
    rating: 4.9,
    entryFee: 'Free',
    timings: 'September–October (Ashwina Shukla)',
    latitude: 21.4934,
    longitude: 86.9315,
    imageUrl: 'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=900&q=80',
    accentColor: '#E11D48',
  },
  {
    id: 'festival_balasore_kali_puja',
    name: 'Baleshwar Kali Puja & Deepavali',
    odiaName: 'ବାଲେଶ୍ୱର କାଳୀ ପୂଜା ଓ ଦୀପାବଳି',
    category: 'Festival',
    shortDescription: 'Famous midnight Shyama Kali worship & vibrant Bada Badua Daka lanterns.',
    fullDescription:
      'Baleshwar is renowned across Odisha for its magnificent Kali Puja pandals in Bhaskarganj, Station Chhak, and Motiganj alongside traditional Kaunria Kathi lighting on Kartika Amavasya.',
    distanceKm: 2,
    rating: 4.8,
    entryFee: 'Free',
    timings: 'October–November (Kartika Amavasya)',
    latitude: 21.4955,
    longitude: 86.9242,
    imageUrl: 'https://images.unsplash.com/photo-1590077428593-a55bb07c4665?auto=format&fit=crop&w=900&q=80',
    accentColor: '#DB2777',
  },
  {
    id: 'festival_boita_bandana',
    name: 'Budhabalanga Boita Bandana & Bali Yatra',
    odiaName: 'ବୁଢ଼ାବଳଙ୍ଗ ବୋଇତ ବନ୍ଦାଣ ଓ ବାଲିଯାତ୍ରା',
    category: 'Festival',
    shortDescription: 'Dawn floating of miniature lamps & banana-bark boats honoring ancient Kalinga mariners.',
    fullDescription:
      'On Kartika Purnima dawn, families gather along the Budhabalanga river ghats and Chandipur coast chanting “Aa Ka Ma Boi” as thousands of illuminated miniature boats drift seaward, followed by week-long riverfront fairs.',
    distanceKm: 4,
    rating: 4.9,
    entryFee: 'Free',
    timings: 'November (Kartika Purnima Dawn)',
    latitude: 21.5038,
    longitude: 86.9396,
    imageUrl: 'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=900&q=80',
    accentColor: '#BE185D',
  },
  {
    id: 'festival_makar_sankranti',
    name: 'Makar Sankranti & Makar Chaula Mela',
    odiaName: 'ମକର ସଂକ୍ରାନ୍ତି ଓ ମକର ମେଳା',
    category: 'Festival',
    shortDescription: 'Harvest sunrise festival featuring sweet Makar Chaula, kite skies & temple fairs.',
    fullDescription:
      'Celebrated with immense joy across Baleshwar, Nilagiri, and Baliapal with freshly harvested Makar Chaula offerings, colorful kites over Chandipur beach, and traditional rural Makar melas.',
    distanceKm: 16,
    rating: 4.7,
    entryFee: 'Free',
    timings: 'January 14 (Pausha Sankranti)',
    latitude: 21.4934,
    longitude: 86.9135,
    imageUrl: 'https://images.unsplash.com/photo-1501785888041-af3ef285b470?auto=format&fit=crop&w=900&q=80',
    accentColor: '#E11D48',
  },
];

async function fetchJsonWithTimeout<T>(url: string, timeoutMs = 4500): Promise<T | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, { signal: controller.signal });
    if (!res.ok) return null;
    return (await res.json()) as T;
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

export async function fetchBalasoreNews(section = 'ALL'): Promise<{ articles: NewsArticle[]; isLive: boolean }> {
  const sectionQuery = section && section !== 'ALL' ? `&section=${encodeURIComponent(section)}` : '';
  const aggregatedPayload = await fetchJsonWithTimeout<{ articles?: Array<Record<string, unknown>> }>(
    `${API_BASE_URL}/api/news/aggregated?limit=25${sectionQuery}`
  );
  const rssPayload = aggregatedPayload?.articles?.length
    ? aggregatedPayload
    : await fetchJsonWithTimeout<{ articles?: Array<Record<string, unknown>> }>(
        `${API_BASE_URL}/api/rss/balasore?limit=20`
      );
  const newsPayload =
    rssPayload?.articles?.length
      ? rssPayload
      : await fetchJsonWithTimeout<{ articles?: Array<Record<string, unknown>> }>(
          `${API_BASE_URL}/api/news/balasore?limit=20`
        );
  const payload =
    newsPayload?.articles?.length
      ? newsPayload
      : await fetchJsonWithTimeout<{ articles?: Array<Record<string, unknown>> }>(
          `${API_BASE_URL}/api/news/daily-feed?limit=25`
        );
  if (!payload?.articles?.length) {
    return { articles: FALLBACK_NEWS, isLive: false };
  }
  const normalized: NewsArticle[] = payload.articles.map((item, idx) => ({
    id: String(item.id || `live-news-${idx}`),
    title: String(item.title || 'Baleshwar 360 Update'),
    summary: String(item.summary || item.description || 'Latest verified district news from Baleshwar.'),
    source: String(item.source || 'Baleshwar 360 Desk'),
    category: (['Local News', 'Weather', 'Politics', 'Events', 'Sports', 'Tourism', 'Community Updates'].includes(
      String(item.category || '')
    )
      ? String(item.category)
      : 'Local News') as NewsArticle['category'],
    publishedAt: String(item.publishedAt || 'Today'),
    url: item.url ? String(item.url) : undefined,
    isBreaking: Boolean(item.isBreaking),
  }));
  return { articles: normalized, isLive: true };
}

export async function triggerDailySevereWeatherCheck(forceNotify = false): Promise<{
  checked: boolean;
  pushNotificationDispatched: boolean;
  summary: string;
}> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 5000);
  try {
    const res = await fetch(`${API_BASE_URL}/api/weather/daily-severe-check`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ forceNotify }),
      signal: controller.signal,
    });
    if (!res.ok) {
      return { checked: false, pushNotificationDispatched: false, summary: 'Weather alert worker unavailable' };
    }
    const json = (await res.json()) as Record<string, any>;
    return {
      checked: true,
      pushNotificationDispatched: Boolean(json.pushNotificationDispatched),
      summary: String(json.changeAnalysis?.summary || 'Daily severe weather check completed'),
    };
  } catch {
    return { checked: false, pushNotificationDispatched: false, summary: 'Offline — cached alerts active' };
  } finally {
    clearTimeout(timer);
  }
}

export async function fetchBalasoreWeatherSnapshot(): Promise<{
  weather: BalasoreWeatherSnapshot;
  isLive: boolean;
}> {
  const dash = await fetchJsonWithTimeout<Record<string, any>>(
    `${API_BASE_URL}/api/dashboard/balasore`
  );
  if (!dash?.weather) {
    return { weather: FALLBACK_WEATHER, isLive: false };
  }
  const w = dash.weather;
  const tides = dash.tides;
  const tideSchedule = dash.tideAlertStatus?.schedule;
  const alerts = [...FALLBACK_WEATHER.alerts];
  if (w.alert?.isSevere) {
    alerts.unshift({
      id: `live-alert-${Date.now()}`,
      severity: w.alert.level === 'CRITICAL' ? 'CRITICAL' : 'WARNING',
      title: String(w.alert.headline || 'Severe Weather Alert — Baleshwar'),
      message: String(w.alert.advisory || w.alert.message || 'Take coastal weather precautions.'),
      category: String(w.alert.category || 'SEVERE_WEATHER'),
      issuedAt: 'Live OpenWeatherMap',
      recommendedAction: 'Stay indoors away from coastal embankments and monitor district advisories.',
    });
  } else if (Array.isArray(dash.alertStatus?.recentAlerts) && dash.alertStatus.recentAlerts.length > 0) {
    const latest = dash.alertStatus.recentAlerts[0];
    alerts.unshift({
      id: String(latest.id || `live-alert-${Date.now()}`),
      severity:
        latest.severity === 'CRITICAL'
          ? 'CRITICAL'
          : latest.severity === 'WARNING'
            ? 'WARNING'
            : 'ADVISORY',
      title: String(latest.headline || latest.title || 'Severe Weather Alert — Baleshwar'),
      message: String(latest.summary || latest.message || 'Monitor Baleshwar coastal weather advisories.'),
      category: String(latest.category || 'SEVERE_WEATHER'),
      issuedAt: String(latest.triggeredAt || 'Live Monitor'),
      recommendedAction: String(
        latest.recommendedAction || 'Stay alert and follow Baleshwar district administration advisories.'
      ),
    });
  }

  const rawExtrema: Array<Record<string, any>> = Array.isArray(tides?.extrema) ? tides.extrema : [];
  const nowMs = Date.now();
  const parsedUpcoming: UpcomingTideEvent[] = rawExtrema
    .filter((item) => Number(item.timestampMs) > nowMs + 5 * 60 * 1000)
    .slice(0, 6)
    .map((item, idx) => {
      const type = String(item.type || '').toUpperCase() === 'LOW' ? 'LOW' : 'HIGH';
      return {
        id: String(item.id || `tide_${type.toLowerCase()}_${idx}`),
        type,
        label: String(item.label || (type === 'HIGH' ? 'High Tide' : 'Low Tide')),
        timestampMs: Number(item.timestampMs),
        dayLabel: String(item.dayLabel || 'Upcoming'),
        time12: String(item.time12 || formatClock12(Number(item.timestampMs))),
        heightMeters: Number(item.heightMeters ?? (type === 'HIGH' ? 3.5 : 0.8)),
        recessionKm: Number(item.recessionKm ?? (type === 'LOW' ? 3.8 : 0.6)),
        safeWalkNote: String(
          item.safeWalkNote ||
            (type === 'LOW'
              ? 'Prime seabed walk window at Chandipur'
              : 'High water at promenade — stay onshore')
        ),
      };
    });

  const rawDaily: Array<Record<string, any>> = Array.isArray(w.dailyForecast) ? w.dailyForecast : [];
  const parsedDailyForecast: CompactForecastDay[] = rawDaily.slice(0, 5).map((item, idx) => ({
    id: String(item.date || `daily-${idx}`),
    dayName: idx === 0 ? 'Today' : String(item.dayName || `D+${idx}`).slice(0, 5),
    condition: String(item.condition || 'Coastal Breeze'),
    tempMaxC: Math.round(Number(item.tempMaxC ?? item.tempMax ?? 32)),
    tempMinC: Math.round(Number(item.tempMinC ?? item.tempMin ?? 25)),
    precipProbabilityPercent: Math.round(Number(item.precipProbabilityPercent ?? item.popPercent ?? 20)),
    windSpeedKmh: Math.round(Number(item.windSpeedKmh ?? 18)),
  }));

  return {
    isLive: true,
    weather: {
      location: String(w.location || 'Baleshwar, Odisha'),
      temperatureC: Math.round(Number(w.temperatureC ?? 29)),
      feelsLikeC: Math.round(Number(w.feelsLikeC ?? w.temperatureC ?? 31)),
      condition: String(w.condition || 'Coastal Breeze'),
      humidityPercent: Math.round(Number(w.humidityPercent ?? 76)),
      windSpeedKmh: Math.round(Number(w.windSpeedKmh ?? 18)),
      windDirection: String(w.windDirectionCardinal || 'SE'),
      rainfall1hMm: Number(w.rainfall1hMm ?? 0),
      nextHighTideTime: String(
        tides?.nextHighTide?.time12 ||
          tideSchedule?.nextHighTideReminder?.eventTime12 ||
          FALLBACK_WEATHER.nextHighTideTime
      ),
      nextHighTideAlertTime: String(
        tideSchedule?.nextHighTideReminder?.triggerTime12 ||
          FALLBACK_WEATHER.nextHighTideAlertTime
      ),
      nextLowTideTime: String(
        tides?.nextLowTide?.time12 ||
          tideSchedule?.nextLowTideReminder?.eventTime12 ||
          FALLBACK_WEATHER.nextLowTideTime
      ),
      nextLowTideAlertTime: String(
        tideSchedule?.nextLowTideReminder?.triggerTime12 ||
          FALLBACK_WEATHER.nextLowTideAlertTime
      ),
      upcomingTides: parsedUpcoming.length > 0 ? parsedUpcoming : buildFallbackUpcomingTides(),
      dailyForecast: parsedDailyForecast.length > 0 ? parsedDailyForecast : FALLBACK_WEATHER.dailyForecast,
      alerts,
      updatedAt: new Date().toISOString(),
    },
  };
}

const HOTSPOT_HISTORY_BY_ID: Record<string, { eraOrFounded: string; historicalDescription: string }> = {
  chandipur_beach: {
    eraOrFounded: 'Ancient Kalinga Maritime Coast',
    historicalDescription:
      'Historically a coastal anchorage near the Budhabalanga river mouth documented by 17th-century Dutch, French, and British mariners navigating towards Pipli and Balasore port. Its shallow continental shelf exposes up to 5 km of seabed twice daily.',
  },
  talasari_beach: {
    eraOrFounded: 'Historic Subarnarekha Delta',
    historicalDescription:
      'Anchored near the Subarnarekha estuary, Talasari lies beside Bichitrapur’s ancient mangrove belt and trade routes linking northern Kalinga settlements to Bengal’s Tamralipti coast.',
  },
  khirachora_gopinath: {
    eraOrFounded: '13th Century (King Narasimha Deva I)',
    historicalDescription:
      'Constructed in the 13th century by Eastern Ganga King Langula Narasimha Deva I, the shrine gained timeless fame in 15th-century Gaudiya Vaishnava chronicles when Lord Gopinath famously hid a pot of khira (sweet condensed milk) for saint Madhavendra Puri.',
  },
  emami_jagannath: {
    eraOrFounded: '2015 Kalinga Revival Architecture',
    historicalDescription:
      'Built using carved pink sandstone by traditional Odia temple sculptors, the complex pays homage to the 12th-century Puri Jagannath Temple and 13th-century Konark Sun Chariot wheel stonework.',
  },
  panchalingeswar: {
    eraOrFounded: 'Ancient Shaivite Hill Peetha',
    historicalDescription:
      'Legend credits King Banasura and the Pandavas during their exile with worshipping five self-manifested (Swayambhu) Shiva Lingas beneath the perennial Devagiri mountain spring overlooking the Nilagiri valley.',
  },
  panchalingeswar_temple: {
    eraOrFounded: 'Ancient Shaivite Hill Peetha',
    historicalDescription:
      'Legend credits King Banasura and the Pandavas during their exile with worshipping five self-manifested (Swayambhu) Shiva Lingas beneath the perennial Devagiri mountain spring overlooking the Nilagiri valley.',
  },
  bhusandeshwar_temple: {
    eraOrFounded: 'Ancient Subarnarekha Megalithic Shrine',
    historicalDescription:
      'Revered in local folklore as established by Demon King Ravana while carrying a Shiva Linga from Kailash, Bhusandeshwar preserves a colossal 12-foot black-granite monolithic Linga near the Subarnarekha delta.',
  },
  bhusandeswar_temple: {
    eraOrFounded: 'Ancient Subarnarekha Megalithic Shrine',
    historicalDescription:
      'Revered in local folklore as established by Demon King Ravana while carrying a Shiva Linga from Kailash, Bhusandeshwar preserves a colossal 12-foot black-granite monolithic Linga near the Subarnarekha delta.',
  },
  raibania_historic_fort: {
    eraOrFounded: '13th Century Eastern Ganga Dynasty',
    historicalDescription:
      'Built by King Langula Narasimha Deva I as the largest medieval fort complex in eastern India, Raibania’s four interconnected laterite citadels (Jayachandi, Phulachandi, and Hathigada) defended Odisha’s northern frontier for centuries.',
  },
  fakir_mohan_smruti: {
    eraOrFounded: '1843–1918 • Odia Literary Renaissance',
    historicalDescription:
      'Shanti Kanan was the residence of Vyasa Kabi Fakir Mohan Senapati (1843–1918), father of modern Odia prose and author of "Chha Mana Atha Guntha", who championed the Odia language movement from Balasore.',
  },
  nilagiri_palace: {
    eraOrFounded: '16th–19th Century Princely Estate',
    historicalDescription:
      'Seat of the historic Nilagiri princely state (founded circa 1521), renowned for its Ratha Yatra patronage and one of India’s earliest princely mergers into the Republic of India in 1947–48.',
  },
  nilagiri_jagannath_palace: {
    eraOrFounded: '16th–19th Century Princely Estate',
    historicalDescription:
      'Seat of the historic Nilagiri princely state (founded circa 1521), renowned for its Ratha Yatra patronage and one of India’s earliest princely mergers into the Republic of India in 1947–48.',
  },
  kuldiha_sanctuary: {
    eraOrFounded: 'Est. 1984 (272.75 sq km Eastern Ghats)',
    historicalDescription:
      'Historically royal hunting and timber reserves of Nilagiri and Mayurbhanj kings, declared a protected wildlife sanctuary in 1984 to safeguard the elephant corridor linking Similipal Biosphere Reserve.',
  },
  kuldiha_wildlife_sanctuary: {
    eraOrFounded: 'Est. 1984 (272.75 sq km Eastern Ghats)',
    historicalDescription:
      'Historically royal hunting and timber reserves of Nilagiri and Mayurbhanj kings, declared a protected wildlife sanctuary in 1984 to safeguard the elephant corridor linking Similipal Biosphere Reserve.',
  },
  baneswar_temple: {
    eraOrFounded: 'Ancient Origin of Baleshwar',
    historicalDescription:
      'Linked directly to King Banasura of Purana legends; etymologists trace the modern city name "Baleshwar" (Banasura -> Baleswara) to this ancient town-center Shaivite shrine.',
  },
  marichi_temple_ayodhya: {
    eraOrFounded: '10th–11th Century Bhaumakara–Somavamsi Era',
    historicalDescription:
      'An archaeological jewel preserving 10th-century Vajrayana Buddhist and Shakti stone carvings of Goddess Marichi and Avalokitesvara from Ayodhya’s medieval monastic complex.',
  },
};

const CATEGORY_DEFAULT_TAGS: Record<TouristHotspot['category'], string[]> = {
  Beach: ['coastal', 'bay-of-bengal', 'sunrise'],
  Temple: ['shrine', 'kalinga-art', 'pilgrimage'],
  Picnic: ['family-spot', 'scenic', 'day-trip'],
  Festival: ['odia-culture', 'mela', 'heritage'],
  Wildlife: ['eco-tourism', 'forest', 'nature-trail'],
  Heritage: ['historic', 'architecture', 'odisha'],
};

export function enrichHotspotWithHistory(spot: TouristHotspot): TouristHotspot {
  const history = HOTSPOT_HISTORY_BY_ID[spot.id];
  const defaultTags = [
    spot.category.toLowerCase(),
    ...(CATEGORY_DEFAULT_TAGS[spot.category] || ['balasore']),
    spot.entryFee.toLowerCase().includes('free') ? 'free-entry' : 'ticketed',
  ];
  const tags =
    Array.isArray(spot.tags) && spot.tags.length > 0
      ? spot.tags.slice(0, 6)
      : defaultTags;
  return {
    ...spot,
    tags,
    reviewCount: typeof spot.reviewCount === 'number' ? spot.reviewCount : Math.round(spot.rating * 180),
    eraOrFounded: spot.eraOrFounded || history?.eraOrFounded || `Baleshwar ${spot.category} Heritage`,
    historicalDescription:
      spot.historicalDescription ||
      history?.historicalDescription ||
      spot.fullDescription,
  };
}

export async function fetchBalasoreHotspots(
  userCoord?: GpsCoordinate | null
): Promise<{
  hotspots: TouristHotspot[];
  isLive: boolean;
}> {
  const queryParams = userCoord
    ? `?lat=${encodeURIComponent(userCoord.latitude.toFixed(6))}&lon=${encodeURIComponent(userCoord.longitude.toFixed(6))}`
    : '';
  const payload = await fetchJsonWithTimeout<{ locations?: Array<Record<string, any>> }>(
    `${API_BASE_URL}/api/tourism/locations${queryParams}`
  );
  if (!payload?.locations?.length) {
    const fallbackList = FALLBACK_HOTSPOTS.map((spot) => {
      const enriched = enrichHotspotWithHistory(spot);
      if (!userCoord) return enriched;
      return {
        ...enriched,
        distanceKm: computeHaversineDistanceKm(
          userCoord.latitude,
          userCoord.longitude,
          enriched.latitude,
          enriched.longitude
        ),
      };
    });
    return {
      hotspots: userCoord ? [...fallbackList].sort((a, b) => a.distanceKm - b.distanceKm) : fallbackList,
      isLive: false,
    };
  }
  const categoryMap: Record<string, TouristHotspot['category']> = {
    BEACH: 'Beach',
    BEACHES: 'Beach',
    TEMPLE: 'Temple',
    TEMPLES: 'Temple',
    PICNIC: 'Picnic',
    'PICNIC SPOTS': 'Picnic',
    FESTIVAL: 'Festival',
    FESTIVALS: 'Festival',
    WILDLIFE: 'Wildlife',
    'ECO-TOURISM': 'Wildlife',
    HERITAGE: 'Heritage',
  };
  const accents: Record<TouristHotspot['category'], string> = {
    Beach: '#006B8F',
    Temple: '#D95D39',
    Picnic: '#16A34A',
    Festival: '#DB2777',
    Wildlife: '#0E8A6D',
    Heritage: '#7C3AED',
  };
  const mapped: TouristHotspot[] = payload.locations.map((loc, idx) => {
    const cat = categoryMap[String(loc.category || '').toUpperCase()] || 'Heritage';
    const fallbackImg = FALLBACK_HOTSPOTS[idx % FALLBACK_HOTSPOTS.length].imageUrl;
    const latitude = Number(loc.latitude ?? 21.4934);
    const longitude = Number(loc.longitude ?? 86.9135);
    const computedDistance = userCoord
      ? computeHaversineDistanceKm(userCoord.latitude, userCoord.longitude, latitude, longitude)
      : Number(loc.distanceKmFromBls ?? loc.distanceFromTownKm ?? 15);
    const parsedTags = Array.isArray(loc.tags)
      ? loc.tags.map((t: unknown) => String(t).trim()).filter(Boolean)
      : typeof loc.tags === 'string'
        ? loc.tags.split(',').map((t) => t.trim()).filter(Boolean)
        : undefined;
    return enrichHotspotWithHistory({
      id: String(loc.id || `spot-${idx}`),
      name: String(loc.name || 'Baleshwar Landmark'),
      odiaName: String(loc.odiaName || loc.name || ''),
      category: cat,
      shortDescription: String(loc.shortDescription || 'Scenic Baleshwar landmark.'),
      fullDescription: String(loc.fullDescription || loc.shortDescription || ''),
      historicalDescription: loc.historicalDescription ? String(loc.historicalDescription) : undefined,
      eraOrFounded: loc.eraOrFounded ? String(loc.eraOrFounded) : undefined,
      distanceKm: computedDistance,
      rating: Number(loc.rating ?? 4.7),
      reviewCount: typeof loc.reviewCount === 'number' ? loc.reviewCount : undefined,
      tags: parsedTags,
      entryFee: String(loc.entryFee || 'Free'),
      timings: String(loc.timings || '6:00 AM – 6:00 PM'),
      latitude,
      longitude,
      imageUrl:
        typeof loc.imageUrl === 'string' && loc.imageUrl.startsWith('http')
          ? loc.imageUrl
          : fallbackImg,
      accentColor: accents[cat],
    });
  });
  const seenIds = new Set(mapped.map((item) => item.id));
  const fallbackExtras = FALLBACK_HOTSPOTS.filter((item) => !seenIds.has(item.id)).map((spot) => {
    const enriched = enrichHotspotWithHistory(spot);
    if (!userCoord) return enriched;
    return {
      ...enriched,
      distanceKm: computeHaversineDistanceKm(
        userCoord.latitude,
        userCoord.longitude,
        enriched.latitude,
        enriched.longitude
      ),
    };
  });
  const merged = [...mapped, ...fallbackExtras];
  if (userCoord) {
    merged.sort((a, b) => a.distanceKm - b.distanceKm);
  }
  return { hotspots: merged, isLive: true };
}

export async function submitHotspotRating(params: {
  hotspotId: string;
  rating: number;
  currentRating: number;
  currentReviewCount: number;
}): Promise<{ rating: number; reviewCount: number; syncedToServer: boolean }> {
  const clamped = Math.max(1, Math.min(5, Math.round(params.rating)));
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 4500);
  try {
    const res = await fetch(
      `${API_BASE_URL}/api/tourism/hotspots/${encodeURIComponent(params.hotspotId)}/rate`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        signal: controller.signal,
        body: JSON.stringify({ rating: clamped }),
      }
    );
    if (res.ok) {
      const json = (await res.json()) as { hotspot?: { rating?: number; reviewCount?: number } };
      if (json?.hotspot && typeof json.hotspot.rating === 'number') {
        return {
          rating: json.hotspot.rating,
          reviewCount: Number(json.hotspot.reviewCount ?? params.currentReviewCount + 1),
          syncedToServer: true,
        };
      }
    }
  } catch {
    // Fall back to optimistic local calculation when backend is unreachable
  } finally {
    clearTimeout(timer);
  }
  const baseWeight = Math.max(1, params.currentReviewCount);
  const nextCount = params.currentReviewCount + 1;
  const nextRating = Number(
    ((params.currentRating * baseWeight + clamped) / (baseWeight + 1)).toFixed(1)
  );
  return {
    rating: Math.max(1, Math.min(5, nextRating)),
    reviewCount: nextCount,
    syncedToServer: false,
  };
}

export async function fetchBalasoreDashboardBundle(
  userCoord?: GpsCoordinate | null
): Promise<BalasoreDashboardBundle> {
  const [weatherRes, hotspotsRes, newsRes, fbStatus, dailyUpdate] = await Promise.all([
    fetchBalasoreWeatherSnapshot(),
    fetchBalasoreHotspots(userCoord),
    fetchBalasoreNews(),
    fetchJsonWithTimeout<Record<string, any>>(`${API_BASE_URL}/api/firebase/sync/status`),
    fetchJsonWithTimeout<Record<string, any>>(`${API_BASE_URL}/api/daily-updates`),
  ]);

  const topHotspots = [...hotspotsRes.hotspots]
    .sort((a, b) => (userCoord ? a.distanceKm - b.distanceKm : b.rating - a.rating))
    .slice(0, 8);

  return {
    weather: weatherRes.weather,
    topHotspots,
    headlines: newsRes.articles.slice(0, 4),
    isWeatherLive: weatherRes.isLive,
    isHotspotsLive: hotspotsRes.isLive,
    firebaseSyncActive: Boolean(fbStatus?.firebaseProjectId),
    dailySync: dailyUpdate?.dateKey
      ? {
          dateKey: String(dailyUpdate.dateKey),
          scheduleLabel: String(dailyUpdate.scheduler?.scheduleLabel || 'Daily 06:00 IST'),
          isSynced: true,
        }
      : {
          dateKey: new Date().toISOString().slice(0, 10),
          scheduleLabel: 'Daily 06:00 IST',
          isSynced: false,
        },
    lastSyncedAt: new Date().toISOString(),
  };
}

export async function registerPushSubscriptionOnBackend(params: {
  deviceToken: string;
  includeWeatherAlerts: boolean;
  includeTideAlerts: boolean;
}): Promise<boolean> {
  if (!params.includeWeatherAlerts && !params.includeTideAlerts) {
    return false;
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 4500);
  try {
    let syncedAny = false;
    if (params.includeWeatherAlerts) {
      const isExpoToken = /^(ExponentPushToken|ExpoPushToken)\[/.test(params.deviceToken);
      const endpoint = isExpoToken
        ? `${API_BASE_URL}/api/alerts/expo-push/register`
        : `${API_BASE_URL}/api/alerts/subscriptions`;
      const payload = isExpoToken
        ? {
            deviceLabel: `Baleshwar 360 (${Platform.OS})`,
            platform: 'EXPO',
            pushToken: params.deviceToken,
            regionBlock: 'BALASORE_DISTRICT',
            minSeverity: 'WARNING',
          }
        : {
            subscriberName: `Baleshwar 360 (${Platform.OS})`,
            channel: 'FCM',
            deviceToken: params.deviceToken,
            minSeverity: 'WARNING',
          };
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        signal: controller.signal,
        body: JSON.stringify(payload),
      });
      if (res.ok) syncedAny = true;
    }
    if (params.includeTideAlerts) {
      const res = await fetch(`${API_BASE_URL}/api/alerts/tides/subscriptions`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        signal: controller.signal,
        body: JSON.stringify({
          subscriberName: `Baleshwar 360 (${Platform.OS})`,
          channel: 'FCM',
          deviceToken: params.deviceToken,
          notifyHighTide: true,
          notifyLowTide: true,
          leadMinutes: 30,
        }),
      });
      if (res.ok) syncedAny = true;
    }
    return syncedAny;
  } catch {
    return false;
  } finally {
    clearTimeout(timer);
  }
}
