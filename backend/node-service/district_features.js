'use strict';

const { haversineDistanceKm, BALASORE_CENTER } = require('./tourism_store');

const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;

function formatIstClock(ms) {
  const ist = new Date(ms + IST_OFFSET_MS);
  const h24 = ist.getUTCHours();
  const min = ist.getUTCMinutes();
  const ampm = h24 >= 12 ? 'PM' : 'AM';
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return `${String(h12).padStart(2, '0')}:${String(min).padStart(2, '0')} ${ampm}`;
}

function computeChandipurSolarWindows(startDate = new Date()) {
  // Approximate sunrise/sunset for Chandipur (21.44°N, 87.01°E) in IST using seasonal day-of-year curve
  const start = startDate instanceof Date && !Number.isNaN(startDate.getTime()) ? startDate : new Date();
  const startMs = start.getTime();
  const istStart = new Date(startMs + IST_OFFSET_MS);
  const jan1Utc = Date.UTC(istStart.getUTCFullYear(), 0, 1);
  const dayOfYear = Math.floor((Date.UTC(istStart.getUTCFullYear(), istStart.getUTCMonth(), istStart.getUTCDate()) - jan1Utc) / 86400000) + 1;

  // Sunrise shifts roughly from 05:06 IST (June) to 06:18 IST (January); Sunset from 17:10 IST (Nov/Dec) to 18:28 IST (June)
  const seasonalCos = Math.cos(((dayOfYear - 172) * 2 * Math.PI) / 365);
  const sunriseHourIst = 5.7 - 0.58 * seasonalCos;
  const sunsetHourIst = 17.8 + 0.65 * seasonalCos;

  const events = [];
  for (let dayOffset = 0; dayOffset <= 2; dayOffset += 1) {
    const midnightIstUtcMs =
      Date.UTC(istStart.getUTCFullYear(), istStart.getUTCMonth(), istStart.getUTCDate() + dayOffset, 0, 0, 0) -
      IST_OFFSET_MS;

    const sunriseMs = midnightIstUtcMs + Math.round(sunriseHourIst * 3600000);
    const sunsetMs = midnightIstUtcMs + Math.round(sunsetHourIst * 3600000);

    [
      { type: 'SUNRISE', label: 'Sunrise', odiaLabel: 'ସୂର୍ଯ୍ୟୋଦୟ', ms: sunriseMs },
      { type: 'SUNSET', label: 'Sunset', odiaLabel: 'ସୂର୍ଯ୍ୟାସ୍ତ', ms: sunsetMs },
    ].forEach((ev) => {
      const hourOffset = Number(((ev.ms - startMs) / 3600000).toFixed(2));
      if (hourOffset >= 0 && hourOffset <= 48) {
        events.push({
          type: ev.type,
          label: ev.label,
          odiaLabel: ev.odiaLabel,
          timestampMs: ev.ms,
          timestampIso: new Date(ev.ms).toISOString(),
          hourOffset,
          time12: formatIstClock(ev.ms),
        });
      }
    });
  }

  return events.sort((a, b) => a.timestampMs - b.timestampMs);
}

function buildSeabedWalkPlanner(tidesPayload, startDate = new Date()) {
  const startMs = (startDate instanceof Date ? startDate : new Date()).getTime();
  const current = tidesPayload.current || {};
  const extrema = Array.isArray(tidesPayload.extrema) ? tidesPayload.extrema : [];
  const nextLow = extrema.find((e) => e.type === 'LOW') || null;
  const nextHigh = extrema.find((e) => e.type === 'HIGH') || null;

  // Prime seabed walk window spans ~2h before to ~1.5h after Low Tide peak
  let nextWalkStartMs = nextLow ? Math.max(startMs, nextLow.timestampMs - 2 * 3600000) : startMs;
  let nextWalkEndMs = nextLow ? nextLow.timestampMs + 1.5 * 3600000 : startMs + 2 * 3600000;
  const isWalkSafeNow = Boolean(current.isSafeWalk);

  if (isWalkSafeNow && nextHigh) {
    // If already safe right now, walk remains safe until ~2h before next high tide
    nextWalkStartMs = startMs;
    nextWalkEndMs = Math.max(startMs + 30 * 60000, nextHigh.timestampMs - 2 * 3600000);
  }

  const alertLeadMs = 30 * 60 * 1000;
  const alertTriggerMs = Math.max(startMs, nextWalkStartMs - alertLeadMs);
  const nextLowTideAlertMs = nextLow ? Math.max(startMs, nextLow.timestampMs - alertLeadMs) : null;
  const nextHighTideAlertMs = nextHigh ? Math.max(startMs, nextHigh.timestampMs - alertLeadMs) : null;
  const countdownTargetMs = isWalkSafeNow ? nextWalkEndMs : nextWalkStartMs;

  return {
    isWalkSafeNow,
    statusBadge: isWalkSafeNow ? 'SAFE TO WALK' : 'TIDE RETURNING / HIGH',
    statusBadgeOdia: isWalkSafeNow ? 'ସମୁଦ୍ର ଶଯ୍ୟା ଭ୍ରମଣ ପାଇଁ ସୁରକ୍ଷିତ' : 'ଜୁଆର ବଢୁଛି — ତଟରେ ରୁହନ୍ତୁ',
    advisory: isWalkSafeNow
      ? `Seabed is currently exposed (~${Number(current.recessionKm || 2.5).toFixed(1)} km). Plan to return to the promenade before ${formatIstClock(nextWalkEndMs)} IST.`
      : nextLow
      ? `Next prime Chandipur seabed walk opens around ${formatIstClock(nextWalkStartMs)} IST (peak low tide ${nextLow.time12}, ~${nextLow.recessionKm.toFixed(1)} km exposed).`
      : 'Check the 48-hour chart for the next low-tide window.',
    countdownMode: isWalkSafeNow ? 'EXIT_BEFORE_TIDE' : 'NEXT_SAFE_WALK',
    countdownTargetIso: new Date(countdownTargetMs).toISOString(),
    countdownTargetMs,
    alertLeadMinutes: 30,
    alertTriggerIso: new Date(alertTriggerMs).toISOString(),
    nextLowTideAlertIso: nextLowTideAlertMs ? new Date(nextLowTideAlertMs).toISOString() : null,
    nextLowTideAlertTime12: nextLowTideAlertMs ? formatIstClock(nextLowTideAlertMs) : null,
    nextHighTideAlertIso: nextHighTideAlertMs ? new Date(nextHighTideAlertMs).toISOString() : null,
    nextHighTideAlertTime12: nextHighTideAlertMs ? formatIstClock(nextHighTideAlertMs) : null,
    nextLowTide: nextLow
      ? {
          time12: nextLow.time12,
          dayLabel: nextLow.dayLabel,
          timestampIso: nextLow.timestampIso,
          recessionKm: nextLow.recessionKm,
          alertTriggerIso: new Date(nextLowTideAlertMs).toISOString(),
          alertTriggerTime12: formatIstClock(nextLowTideAlertMs),
        }
      : null,
    nextHighTide: nextHigh
      ? {
          time12: nextHigh.time12,
          dayLabel: nextHigh.dayLabel,
          timestampIso: nextHigh.timestampIso,
          heightMeters: nextHigh.heightMeters,
          alertTriggerIso: new Date(nextHighTideAlertMs).toISOString(),
          alertTriggerTime12: formatIstClock(nextHighTideAlertMs),
        }
      : null,
    nextSafeWalkWindow: nextLow
      ? {
          startIso: new Date(nextWalkStartMs).toISOString(),
          endIso: new Date(nextWalkEndMs).toISOString(),
          startTime12: formatIstClock(nextWalkStartMs),
          endTime12: formatIstClock(nextWalkEndMs),
          peakLowTime12: nextLow.time12,
          peakLowDayLabel: nextLow.dayLabel,
          maxRecessionKm: nextLow.recessionKm,
        }
      : null,
  };
}

const ITINERARY_PRESETS = Object.freeze({
  coastal_heritage: {
    id: 'coastal_heritage',
    title: 'Remuna Temples & Chandipur Low-Tide Trail',
    odiaTitle: 'ରେମୁଣା ମନ୍ଦିର ଓ ଚାନ୍ଦିପୁର ବେଳାଭୂମି ଯାତ୍ରା',
    durationLabel: 'Half-Day (5–6 hrs)',
    summary: 'Pairs 13th-century Remuna heritage shrines with Chandipur-on-Sea timed to the live receding tide.',
    stopIds: ['khirachora_gopinath', 'emami_jagannath', 'chandipur_beach'],
  },
  hills_wildlife: {
    id: 'hills_wildlife',
    title: 'Nilagiri Hills, Panchalingeswar & Kuldiha Safari',
    odiaTitle: 'ନୀଳଗିରି ରାଜବାଟୀ, ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଓ କୁଳଡ଼ିହା ସଫାରି',
    durationLabel: 'Full-Day (8–9 hrs)',
    summary: 'Royal Nilagiri heritage, mountain stream Shiva shrine, and Sal forest wildlife trails.',
    stopIds: ['nilagiri_jagannath_palace', 'panchalingeswar_temple', 'kuldiha_wildlife_sanctuary'],
  },
  northern_coast: {
    id: 'northern_coast',
    title: 'Subarnarekha Estuary & Bhograi Heritage Run',
    odiaTitle: 'ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ ଓ ଭୋଗରାଇ ଐତିହ୍ୟ ଭ୍ରମଣ',
    durationLabel: 'Full-Day (9 hrs)',
    summary: 'Northern coastal circuit featuring Bhusandeswar monolithic Shiva shrine and Talasari palm beach.',
    stopIds: ['bhusandeswar_temple', 'talasari_beach'],
  },
  full_day_balasore: {
    id: 'full_day_balasore',
    title: 'Signature Baleshwar 360 Full-Day Circuit',
    odiaTitle: 'ସମ୍ପୂର୍ଣ୍ଣ ବାଲେଶ୍ୱର ୩୬୦ ଦିନିକିଆ ଭ୍ରମଣ',
    durationLabel: 'Full-Day (10 hrs)',
    summary: 'Best of Balasore in one loop: Remuna Khira Prasad, Nilagiri hill shrine, and Chandipur Vanishing Sea.',
    stopIds: ['khirachora_gopinath', 'panchalingeswar_temple', 'emami_jagannath', 'chandipur_beach'],
  },
});

function buildSmartItinerary({ presetId = 'coastal_heritage', tourismStore, tidesPayload }) {
  const preset = ITINERARY_PRESETS[presetId] || ITINERARY_PRESETS.coastal_heritage;
  const walkWindow = tidesPayload?.walkPlanner?.nextSafeWalkWindow || null;
  const allLocations = tourismStore ? tourismStore.listLocations({ limit: 50 }).locations : [];
  const byId = new Map(allLocations.map((l) => [l.id, l]));

  const slotDefaults = ['07:30 AM', '10:00 AM', '01:00 PM', '03:45 PM'];
  let prevLat = BALASORE_CENTER.lat;
  let prevLon = BALASORE_CENTER.lon;
  let totalDistanceKm = 0;

  const stops = preset.stopIds
    .map((id, idx) => {
      const loc = byId.get(id);
      if (!loc) return null;
      const legDistanceKm = haversineDistanceKm(prevLat, prevLon, loc.latitude, loc.longitude);
      totalDistanceKm += legDistanceKm;
      prevLat = loc.latitude;
      prevLon = loc.longitude;
      const estDriveMin = Math.max(12, Math.round((legDistanceKm / 36) * 60));

      const isChandipur = loc.id === 'chandipur_beach';
      const scheduledTime =
        isChandipur && walkWindow
          ? `${walkWindow.startTime12} – ${walkWindow.endTime12} (Low Tide Sync)`
          : slotDefaults[idx] || '04:00 PM';

      const tip = isChandipur && walkWindow
        ? `Timed to Chandipur peak low tide (${walkWindow.peakLowTime12}, ~${walkWindow.maxRecessionKm.toFixed(1)} km exposed seabed).`
        : loc.id === 'khirachora_gopinath'
        ? 'Arrive early for fresh earthen-pot Amruta Keli Khira Prasad.'
        : loc.id === 'kuldiha_wildlife_sanctuary'
        ? 'Obtain Nilagiri forest range entry permit before 11:00 AM.'
        : `Recommended stay: 60–90 min (${loc.timings || 'Open daily'}).`;

      return {
        order: idx + 1,
        locationId: loc.id,
        name: loc.name,
        odiaName: loc.odiaName,
        category: loc.category,
        latitude: loc.latitude,
        longitude: loc.longitude,
        scheduledTime,
        tideSynced: Boolean(isChandipur && walkWindow),
        legDistanceKm,
        estDriveMinutes: estDriveMin,
        shortDescription: loc.shortDescription,
        tip,
      };
    })
    .filter(Boolean);

  return {
    presetId: preset.id,
    title: preset.title,
    odiaTitle: preset.odiaTitle,
    durationLabel: preset.durationLabel,
    summary: preset.summary,
    totalDistanceKm: Number(totalDistanceKm.toFixed(1)),
    estimatedDriveMinutes: stops.reduce((acc, s) => acc + s.estDriveMinutes, 0),
    tideSynced: stops.some((s) => s.tideSynced),
    chandipurWalkWindow: walkWindow,
    availablePresets: Object.values(ITINERARY_PRESETS).map((p) => ({
      id: p.id,
      title: p.title,
      odiaTitle: p.odiaTitle,
      durationLabel: p.durationLabel,
    })),
    stops,
  };
}

const BALASORE_TRANSIT_DATA = Object.freeze({
  station: {
    name: 'Balasore Railway Station',
    odiaName: 'ବାଲେଶ୍ୱର ରେଳ ଷ୍ଟେସନ',
    code: 'BLS',
    zone: 'South Eastern Railway (Kharagpur Division)',
    platforms: 4,
    enquiryHelpline: '139',
  },
  trains: [
    {
      number: '22895',
      name: 'Howrah – Puri Vande Bharat Express',
      direction: 'Southbound (Bhubaneswar / Puri)',
      arrivalIst: '08:52 AM',
      departureIst: '08:54 AM',
      platform: 'PF 1',
      frequency: 'Except Thu',
      status: 'Scheduled Daily Service',
    },
    {
      number: '12821',
      name: 'Dhauli Express',
      direction: 'Southbound (Cuttack / Puri)',
      arrivalIst: '12:25 PM',
      departureIst: '12:27 PM',
      platform: 'PF 2',
      frequency: 'Daily',
      status: 'Scheduled Daily Service',
    },
    {
      number: '12074',
      name: 'Bhubaneswar – Howrah Jan Shatabdi',
      direction: 'Northbound (Kharagpur / Howrah)',
      arrivalIst: '08:57 AM',
      departureIst: '08:59 AM',
      platform: 'PF 3',
      frequency: 'Except Sun',
      status: 'Scheduled Daily Service',
    },
    {
      number: '12841',
      name: 'Coromandel Express',
      direction: 'Southbound (Bhubaneswar / Chennai)',
      arrivalIst: '06:28 PM',
      departureIst: '06:30 PM',
      platform: 'PF 1',
      frequency: 'Daily',
      status: 'Scheduled Daily Service',
    },
    {
      number: '18410',
      name: 'Sri Jagannath Express',
      direction: 'Northbound (Kharagpur / Howrah)',
      arrivalIst: '03:20 AM',
      departureIst: '03:22 AM',
      platform: 'PF 3',
      frequency: 'Daily',
      status: 'Scheduled Daily Service',
    },
  ],
  localBuses: [
    {
      routeId: 'bus_chandipur',
      route: 'Balasore Town (Sahadevkhunta) ⇄ Chandipur Beach',
      odiaRoute: 'ବାଲେଶ୍ୱର ⇄ ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
      firstBus: '05:45 AM',
      lastBus: '07:45 PM',
      frequency: 'Every 20–30 min',
      approxFare: '₹25 – ₹35',
      durationMin: 35,
    },
    {
      routeId: 'bus_remuna',
      route: 'Balasore Town ⇄ Remuna (Khirachora Temple)',
      odiaRoute: 'ବାଲେଶ୍ୱର ⇄ ରେମୁଣା (କ୍ଷୀରଚୋରା)',
      firstBus: '05:30 AM',
      lastBus: '08:30 PM',
      frequency: 'Every 15 min',
      approxFare: '₹15 – ₹20',
      durationMin: 22,
    },
    {
      routeId: 'bus_nilagiri',
      route: 'Balasore Town ⇄ Nilagiri / Panchalingeswar',
      odiaRoute: 'ବାଲେଶ୍ୱର ⇄ ନୀଳଗିରି / ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର',
      firstBus: '06:00 AM',
      lastBus: '07:00 PM',
      frequency: 'Every 30 min',
      approxFare: '₹35 – ₹50',
      durationMin: 55,
    },
    {
      routeId: 'bus_bhograi',
      route: 'Balasore Town ⇄ Jaleswar / Chandaneshwar / Talasari',
      odiaRoute: 'ବାଲେଶ୍ୱର ⇄ ଜଳେଶ୍ୱର / ତାଳସାରୀ',
      firstBus: '05:30 AM',
      lastBus: '06:15 PM',
      frequency: 'Every 40 min',
      approxFare: '₹95 – ₹120',
      durationMin: 135,
    },
  ],
});

// =========================================================================
// Searchable Balasore District Local Bus Schedule Engine (12 Major Hubs)
// =========================================================================
const BALASORE_BUS_HUBS = Object.freeze([
  {
    id: 'sahadevkhunta',
    name: 'Sahadevkhunta Bus Stand',
    odiaName: 'ସହଦେବଖୁଣ୍ଟା ବସ୍ ଷ୍ଟାଣ୍ଡ',
    shortName: 'Sahadevkhunta',
    zone: 'Balasore Town HQ',
    aliases: ['balasore', 'baleshwar', 'central bus stand', 'town', 'sahadevkhunta'],
  },
  {
    id: 'bls_station',
    name: 'Balasore Railway Station',
    odiaName: 'ବାଲେଶ୍ୱର ରେଳ ଷ୍ଟେସନ',
    shortName: 'BLS Station',
    zone: 'Station Square',
    aliases: ['station', 'bls', 'railway', 'station chhak', 'ot road'],
  },
  {
    id: 'chandipur',
    name: 'Chandipur Sea Beach',
    odiaName: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି',
    shortName: 'Chandipur',
    zone: 'Coastal East',
    aliases: ['chandipur', 'otdc', 'panthanivas', 'drdo', 'beach'],
  },
  {
    id: 'remuna',
    name: 'Remuna Bazar (Khirachora)',
    odiaName: 'ରେମୁଣା ବଜାର',
    shortName: 'Remuna',
    zone: 'North-West',
    aliases: ['remuna', 'khirachora', 'gopinath', 'fm mch', 'medical'],
  },
  {
    id: 'nilagiri',
    name: 'Nilagiri Bus Stand',
    odiaName: 'ନୀଳଗିରି ବସ୍ ଷ୍ଟାଣ୍ଡ',
    shortName: 'Nilagiri',
    zone: 'West Foothills',
    aliases: ['nilagiri', 'nilgiri', 'panchalingeswar', 'palace', 'kuldiha'],
  },
  {
    id: 'fmu_nuapadhi',
    name: 'FM University (Nuapadhi)',
    odiaName: 'ଏଫ୍.ଏମ୍. ବିଶ୍ୱବିଦ୍ୟାଳୟ',
    shortName: 'FMU Nuapadhi',
    zone: 'University Bypass',
    aliases: ['fmu', 'university', 'nuapadhi', 'januganj', 'chhanpur'],
  },
  {
    id: 'bahanaga',
    name: 'Bahanaga Bazar',
    odiaName: 'ବାହାନଗା ବଜାର',
    shortName: 'Bahanaga',
    zone: 'NH-16 South',
    aliases: ['bahanaga', 'khantapara', 'gopalpur'],
  },
  {
    id: 'soro',
    name: 'Soro Bus Stand',
    odiaName: 'ସୋର ବସ୍ ଷ୍ଟାଣ୍ଡ',
    shortName: 'Soro',
    zone: 'South Sub-Division',
    aliases: ['soro', 'simulia', 'nh16'],
  },
  {
    id: 'basta',
    name: 'Basta Bus Stand',
    odiaName: 'ବସ୍ତା ବସ୍ ଷ୍ଟାଣ୍ଡ',
    shortName: 'Basta',
    zone: 'NH-60 North',
    aliases: ['basta', 'rupsa', 'amarda'],
  },
  {
    id: 'jaleswar',
    name: 'Jaleswar Bus Stand',
    odiaName: 'ଜଳେଶ୍ୱର ବସ୍ ଷ୍ଟାଣ୍ଡ',
    shortName: 'Jaleswar',
    zone: 'North Border Hub',
    aliases: ['jaleswar', 'laxmannath', 'subarnarekha'],
  },
  {
    id: 'baliapal',
    name: 'Baliapal Bus Stand',
    odiaName: 'ବାଲିଆପାଳ ବସ୍ ଷ୍ଟାଣ୍ଡ',
    shortName: 'Baliapal',
    zone: 'North-East Coastal',
    aliases: ['baliapal', 'chaumukh', 'dagara'],
  },
  {
    id: 'bhograi',
    name: 'Bhograi / Talasari',
    odiaName: 'ଭୋଗରାଇ / ତାଳସାରୀ',
    shortName: 'Bhograi',
    zone: 'Far North-East',
    aliases: ['bhograi', 'talasari', 'chandaneshwar', 'kamarda', 'bhusandeswar'],
  },
]);

const BALASORE_HUBS_BY_ID = new Map(BALASORE_BUS_HUBS.map((h) => [h.id, h]));

const POPULAR_BUS_CORRIDORS = Object.freeze([
  { id: 'pop_bls_chd', from: 'sahadevkhunta', to: 'chandipur', label: 'Balasore → Chandipur', odiaLabel: 'ବାଲେଶ୍ୱର → ଚାନ୍ଦିପୁର' },
  { id: 'pop_bls_nlg', from: 'sahadevkhunta', to: 'nilagiri', label: 'Balasore → Nilagiri', odiaLabel: 'ବାଲେଶ୍ୱର → ନୀଳଗିରି' },
  { id: 'pop_bls_soro', from: 'sahadevkhunta', to: 'soro', label: 'Balasore → Soro', odiaLabel: 'ବାଲେଶ୍ୱର → ସୋର' },
  { id: 'pop_bls_jls', from: 'sahadevkhunta', to: 'jaleswar', label: 'Balasore → Jaleswar', odiaLabel: 'ବାଲେଶ୍ୱର → ଜଳେଶ୍ୱର' },
  { id: 'pop_bls_bhg', from: 'sahadevkhunta', to: 'bhograi', label: 'Balasore → Bhograi', odiaLabel: 'ବାଲେଶ୍ୱର → ଭୋଗରାଇ' },
  { id: 'pop_rmn_bls', from: 'remuna', to: 'sahadevkhunta', label: 'Remuna → Balasore', odiaLabel: 'ରେମୁଣା → ବାଲେଶ୍ୱର' },
  { id: 'pop_bst_blp', from: 'basta', to: 'baliapal', label: 'Basta → Baliapal', odiaLabel: 'ବସ୍ତା → ବାଲିଆପାଳ' },
]);

const VALID_BUS_TIME_WINDOWS = Object.freeze({
  ALL: { startMin: 0, endMin: 1440 },
  MORNING: { startMin: 300, endMin: 719 },
  AFTERNOON: { startMin: 720, endMin: 1019 },
  EVENING: { startMin: 1020, endMin: 1439 },
});

const VALID_BUS_TYPES = Object.freeze(['ALL', 'MO_BUS', 'OSRTC', 'PRIVATE']);

const BALASORE_BUS_CORRIDORS = Object.freeze([
  {
    corridorId: 'route_71_chandipur',
    routeNumber: 'Mo Bus 71',
    serviceName: 'Coastal Sea Beach Express',
    odiaServiceName: 'ଚାନ୍ଦିପୁର ଉପକୂଳ ଏକ୍ସପ୍ରେସ୍',
    busType: 'MO_BUS',
    busTypeLabel: 'AC Electric',
    bayPlatform: 'Bay 3',
    frequency: 'Every 30–45 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'bls_station', offsetMin: 10, fareInr: 10 },
      { hubId: 'chandipur', offsetMin: 35, fareInr: 25 },
    ],
    forwardDepartures: [360, 410, 465, 525, 600, 690, 780, 870, 960, 1035, 1110, 1170],
    reverseDepartures: [405, 460, 515, 580, 655, 745, 835, 925, 1015, 1090, 1165, 1215],
  },
  {
    corridorId: 'route_72_remuna_nilagiri',
    routeNumber: 'Mo Bus 72',
    serviceName: 'Remuna – Nilagiri Heritage Link',
    odiaServiceName: 'ରେମୁଣା – ନୀଳଗିରି ଐତିହ୍ୟ ବସ୍',
    busType: 'MO_BUS',
    busTypeLabel: 'Clean CNG',
    bayPlatform: 'Bay 4',
    frequency: 'Every 35–50 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'bls_station', offsetMin: 8, fareInr: 10 },
      { hubId: 'remuna', offsetMin: 24, fareInr: 15 },
      { hubId: 'nilagiri', offsetMin: 58, fareInr: 35 },
    ],
    forwardDepartures: [345, 405, 465, 540, 630, 720, 810, 900, 990, 1065, 1140],
    reverseDepartures: [415, 475, 535, 610, 700, 790, 880, 970, 1055, 1135, 1195],
  },
  {
    corridorId: 'route_73_fmu_campus',
    routeNumber: 'Mo Bus 73',
    serviceName: 'FM University Academic Shuttle',
    odiaServiceName: 'ଏଫ୍.ଏମ୍. ବିଶ୍ୱବିଦ୍ୟାଳୟ ସଟଲ୍',
    busType: 'MO_BUS',
    busTypeLabel: 'AC Electric',
    bayPlatform: 'Bay 5',
    frequency: 'Every 40 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'bls_station', offsetMin: 10, fareInr: 10 },
      { hubId: 'fmu_nuapadhi', offsetMin: 32, fareInr: 20 },
      { hubId: 'remuna', offsetMin: 46, fareInr: 25 },
    ],
    forwardDepartures: [420, 460, 505, 555, 630, 720, 810, 900, 975, 1050, 1125],
    reverseDepartures: [475, 520, 565, 620, 695, 785, 875, 965, 1035, 1110, 1180],
  },
  {
    corridorId: 'route_74_soro_nh16',
    routeNumber: 'Mo Bus 74',
    serviceName: 'NH-16 Bahanaga – Soro Express',
    odiaServiceName: 'ବାହାନଗା – ସୋର ଏକ୍ସପ୍ରେସ୍',
    busType: 'MO_BUS',
    busTypeLabel: 'Regional AC',
    bayPlatform: 'Bay 1',
    frequency: 'Every 45 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'bls_station', offsetMin: 12, fareInr: 10 },
      { hubId: 'bahanaga', offsetMin: 42, fareInr: 30 },
      { hubId: 'soro', offsetMin: 68, fareInr: 45 },
    ],
    forwardDepartures: [360, 420, 480, 555, 630, 720, 810, 900, 990, 1080, 1155],
    reverseDepartures: [440, 500, 565, 640, 715, 805, 895, 985, 1075, 1150, 1210],
  },
  {
    corridorId: 'osrtc_104_jaleswar',
    routeNumber: 'OSRTC 104',
    serviceName: 'Subarnarekha North Express',
    odiaServiceName: 'ସୁବର୍ଣ୍ଣରେଖା ଉତ୍ତର ଏକ୍ସପ୍ରେସ୍',
    busType: 'OSRTC',
    busTypeLabel: 'OSRTC Deluxe',
    bayPlatform: 'Bay 2',
    frequency: 'Every 60 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'fmu_nuapadhi', offsetMin: 25, fareInr: 20 },
      { hubId: 'basta', offsetMin: 55, fareInr: 45 },
      { hubId: 'jaleswar', offsetMin: 92, fareInr: 75 },
    ],
    forwardDepartures: [330, 405, 495, 585, 675, 765, 855, 945, 1035, 1110],
    reverseDepartures: [435, 510, 600, 690, 780, 870, 960, 1050, 1135, 1190],
  },
  {
    corridorId: 'osrtc_108_bhograi',
    routeNumber: 'OSRTC 108',
    serviceName: 'Talasari – Chandaneshwar Coastal',
    odiaServiceName: 'ତାଳସାରୀ – ଚନ୍ଦନେଶ୍ୱର କୋଷ୍ଟାଲ୍',
    busType: 'OSRTC',
    busTypeLabel: 'OSRTC Express',
    bayPlatform: 'Bay 6',
    frequency: 'Every 75 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'basta', offsetMin: 52, fareInr: 45 },
      { hubId: 'jaleswar', offsetMin: 86, fareInr: 75 },
      { hubId: 'bhograi', offsetMin: 132, fareInr: 110 },
    ],
    forwardDepartures: [340, 435, 540, 660, 780, 900, 1005],
    reverseDepartures: [480, 585, 690, 810, 930, 1045, 1140],
  },
  {
    corridorId: 'bls_baliapal_coastal',
    routeNumber: 'BLS-BLP 22',
    serviceName: 'Basta – Baliapal – Bhograi Link',
    odiaServiceName: 'ବସ୍ତା – ବାଲିଆପାଳ – ଭୋଗରାଇ ବସ୍',
    busType: 'PRIVATE',
    busTypeLabel: 'Non-AC Express',
    bayPlatform: 'Bay 7',
    frequency: 'Every 60–75 min',
    stops: [
      { hubId: 'sahadevkhunta', offsetMin: 0, fareInr: 0 },
      { hubId: 'basta', offsetMin: 50, fareInr: 40 },
      { hubId: 'baliapal', offsetMin: 95, fareInr: 75 },
      { hubId: 'bhograi', offsetMin: 135, fareInr: 105 },
    ],
    forwardDepartures: [375, 465, 570, 690, 810, 930, 1020],
    reverseDepartures: [520, 615, 720, 840, 960, 1065, 1150],
  },
  {
    corridorId: 'bls_nilagiri_soro_direct',
    routeNumber: 'BLS-NLG 18',
    serviceName: 'Nilagiri – Bahanaga – Soro Link',
    odiaServiceName: 'ନୀଳଗିରି – ବାହାନଗା – ସୋର ବସ୍',
    busType: 'PRIVATE',
    busTypeLabel: 'District Shuttle',
    bayPlatform: 'Bay 8',
    frequency: 'Every 90 min',
    stops: [
      { hubId: 'nilagiri', offsetMin: 0, fareInr: 0 },
      { hubId: 'sahadevkhunta', offsetMin: 48, fareInr: 35 },
      { hubId: 'bahanaga', offsetMin: 82, fareInr: 55 },
      { hubId: 'soro', offsetMin: 108, fareInr: 70 },
    ],
    forwardDepartures: [390, 510, 645, 780, 915, 1035],
    reverseDepartures: [510, 630, 765, 900, 1020, 1125],
  },
]);

function formatMinutes12h(totalMinutes) {
  const wrapped = ((Math.round(totalMinutes) % 1440) + 1440) % 1440;
  const h24 = Math.floor(wrapped / 60);
  const mins = wrapped % 60;
  const amPm = h24 >= 12 ? 'PM' : 'AM';
  const h12 = h24 === 0 ? 12 : h24 > 12 ? h24 - 12 : h24;
  return `${String(h12).padStart(2, '0')}:${String(mins).padStart(2, '0')} ${amPm}`;
}

function formatDurationMinutes(durationMin) {
  const hrs = Math.floor(durationMin / 60);
  const mins = durationMin % 60;
  if (hrs > 0 && mins > 0) return `${hrs}h ${mins}m`;
  if (hrs > 0) return `${hrs}h`;
  return `${mins}m`;
}

function resolveBusHubId(raw) {
  const cleaned = String(raw || '').trim().toLowerCase();
  if (!cleaned || cleaned === 'all' || cleaned === 'any') return null;
  if (BALASORE_HUBS_BY_ID.has(cleaned)) return cleaned;
  for (const hub of BALASORE_BUS_HUBS) {
    if (
      hub.name.toLowerCase().includes(cleaned) ||
      hub.shortName.toLowerCase().includes(cleaned) ||
      hub.odiaName.includes(String(raw || '').trim()) ||
      hub.aliases.some((a) => a === cleaned || a.includes(cleaned))
    ) {
      return hub.id;
    }
  }
  return cleaned;
}

function parseAfterTimeMinutes(rawAfter) {
  if (rawAfter == null || String(rawAfter).trim() === '') return { ok: true, value: null };
  const match = String(rawAfter).trim().match(/^(\d{1,2}):(\d{2})$/);
  if (!match) return { ok: false, error: 'after must use HH:MM 24-hour format (e.g. 09:30)' };
  const hh = Number(match[1]);
  const mm = Number(match[2]);
  if (hh < 0 || hh > 23 || mm < 0 || mm > 59) {
    return { ok: false, error: 'after must be a valid time between 00:00 and 23:59' };
  }
  return { ok: true, value: hh * 60 + mm };
}

function searchBalasoreBusSchedules({
  from = '',
  to = '',
  q = '',
  timeWindow = 'ALL',
  busType = 'ALL',
  after = '',
  limit = 60,
} = {}) {
  const normalizedWindow = String(timeWindow || 'ALL').trim().toUpperCase();
  if (!VALID_BUS_TIME_WINDOWS[normalizedWindow]) {
    const err = new Error(`timeWindow must be one of: ${Object.keys(VALID_BUS_TIME_WINDOWS).join(', ')}`);
    err.statusCode = 400;
    throw err;
  }

  const normalizedType = String(busType || 'ALL').trim().toUpperCase();
  if (!VALID_BUS_TYPES.includes(normalizedType)) {
    const err = new Error(`busType must be one of: ${VALID_BUS_TYPES.join(', ')}`);
    err.statusCode = 400;
    throw err;
  }

  const afterCheck = parseAfterTimeMinutes(after);
  if (!afterCheck.ok) {
    const err = new Error(afterCheck.error);
    err.statusCode = 400;
    throw err;
  }

  const originHubId = resolveBusHubId(from);
  const destHubId = resolveBusHubId(to);
  const queryLower = String(q || '').trim().toLowerCase();
  const windowBounds = VALID_BUS_TIME_WINDOWS[normalizedWindow];
  const safeLimit = Math.max(1, Math.min(200, Math.round(Number(limit) || 60)));

  const matches = [];
  if (!(originHubId && destHubId && originHubId === destHubId)) {
    const evaluateDirection = (corridor, stops, departures, isReturn) => {
      const startIdx = originHubId ? stops.findIndex((s) => s.hubId === originHubId) : 0;
      const endIdx = destHubId ? stops.findIndex((s) => s.hubId === destHubId) : stops.length - 1;
      if (startIdx < 0 || endIdx < 0 || startIdx >= endIdx) return;

      const segment = stops.slice(startIdx, endIdx + 1);
      const originStop = segment[0];
      const destStop = segment[segment.length - 1];
      const originHub = BALASORE_HUBS_BY_ID.get(originStop.hubId);
      const destHub = BALASORE_HUBS_BY_ID.get(destStop.hubId);
      if (!originHub || !destHub) return;

      if (queryLower) {
        const haystack = [
          corridor.routeNumber,
          corridor.serviceName,
          corridor.odiaServiceName,
          corridor.busTypeLabel,
          corridor.busType,
          ...segment.flatMap((s) => {
            const h = BALASORE_HUBS_BY_ID.get(s.hubId);
            return h ? [h.name, h.shortName, h.odiaName, ...h.aliases] : [];
          }),
        ]
          .join(' ')
          .toLowerCase();
        if (!haystack.includes(queryLower)) return;
      }

      const durationMin = Math.max(10, destStop.offsetMin - originStop.offsetMin);
      const fareInr = Math.max(10, destStop.fareInr - originStop.fareInr);

      for (const baseDep of departures) {
        const depMin = baseDep + originStop.offsetMin;
        const arrMin = baseDep + destStop.offsetMin;
        if (depMin < windowBounds.startMin || depMin > windowBounds.endMin) continue;
        if (afterCheck.value != null && depMin < afterCheck.value) continue;

        const stopTimings = segment.map((s, idx) => {
          const hub = BALASORE_HUBS_BY_ID.get(s.hubId);
          const stopMin = baseDep + s.offsetMin;
          return {
            hubId: s.hubId,
            hubName: hub.name,
            odiaHubName: hub.odiaName,
            shortName: hub.shortName,
            timeMinutesOfDay: stopMin,
            timeFormatted: formatMinutes12h(stopMin),
            isOrigin: idx === 0,
            isDestination: idx === segment.length - 1,
          };
        });

        matches.push({
          tripId: `${corridor.corridorId}_${isReturn ? 'ret' : 'fwd'}_${depMin}_${originHub.id}_${destHub.id}`,
          corridorId: corridor.corridorId,
          routeNumber: corridor.routeNumber,
          serviceName: corridor.serviceName,
          odiaServiceName: corridor.odiaServiceName,
          busType: corridor.busType,
          busTypeLabel: corridor.busTypeLabel,
          bayPlatform: corridor.bayPlatform,
          frequency: corridor.frequency,
          originHubId: originHub.id,
          originHubName: originHub.name,
          originShortName: originHub.shortName,
          originOdiaName: originHub.odiaName,
          destinationHubId: destHub.id,
          destinationHubName: destHub.name,
          destinationShortName: destHub.shortName,
          destinationOdiaName: destHub.odiaName,
          departureMinutesOfDay: depMin,
          arrivalMinutesOfDay: arrMin,
          departureTime: formatMinutes12h(depMin),
          arrivalTime: formatMinutes12h(arrMin),
          durationMin,
          durationLabel: formatDurationMinutes(durationMin),
          fareInr,
          intermediateStopsCount: Math.max(0, segment.length - 2),
          stopTimings,
          isReturnTrip: isReturn,
        });
      }
    };

    for (const corridor of BALASORE_BUS_CORRIDORS) {
      if (normalizedType !== 'ALL' && corridor.busType !== normalizedType) continue;
      const forwardStops = corridor.stops;
      const totalMin = forwardStops[forwardStops.length - 1].offsetMin;
      const totalFare = forwardStops[forwardStops.length - 1].fareInr;
      const reverseStops = [...forwardStops].reverse().map((s) => ({
        hubId: s.hubId,
        offsetMin: totalMin - s.offsetMin,
        fareInr: totalFare - s.fareInr,
      }));
      evaluateDirection(corridor, forwardStops, corridor.forwardDepartures, false);
      evaluateDirection(corridor, reverseStops, corridor.reverseDepartures, true);
    }
  }

  matches.sort(
    (a, b) =>
      a.departureMinutesOfDay - b.departureMinutesOfDay ||
      a.durationMin - b.durationMin ||
      a.routeNumber.localeCompare(b.routeNumber)
  );

  return {
    query: {
      from: originHubId,
      to: destHubId,
      q: String(q || '').trim(),
      timeWindow: normalizedWindow,
      busType: normalizedType,
      after: after ? String(after).trim() : null,
    },
    totalMatched: matches.length,
    count: Math.min(matches.length, safeLimit),
    hubs: BALASORE_BUS_HUBS,
    popularCorridors: POPULAR_BUS_CORRIDORS,
    schedules: matches.slice(0, safeLimit),
  };
}

const BALASORE_EMERGENCY_DIRECTORY = Object.freeze({
  offlineReady: true,
  district: 'Balasore (Baleshwar), Odisha',
  helplines: [
    { id: 'em_112', label: 'National Emergency (Police / Fire / Rescue)', odiaLabel: 'ଜାତୀୟ ଜରୁରୀକାଳୀନ ସହାୟତା', phone: '112', category: 'EMERGENCY' },
    { id: 'em_1077', label: 'Balasore District Disaster / Cyclone Control Room', odiaLabel: 'ବାଲେଶ୍ୱର ବିପର୍ଯ୍ୟୟ ନିୟନ୍ତ୍ରଣ କକ୍ଷ', phone: '1077', category: 'DISASTER' },
    { id: 'em_108', label: 'Free Ambulance (108 Emergency Medical)', odiaLabel: '୧୦୮ ଜରୁରୀ ଆମ୍ବୁଲାନ୍ସ', phone: '108', category: 'MEDICAL' },
    { id: 'em_101', label: 'Balasore Fire Station', odiaLabel: 'ଅଗ୍ନିଶମ କେନ୍ଦ୍ର', phone: '101', category: 'FIRE' },
    { id: 'em_1093', label: 'Odisha Coastal / Marine Police Helpline', odiaLabel: 'ଉପକୂଳ ସାମୁଦ୍ରିକ ପୋଲିସ', phone: '1093', category: 'COASTAL' },
    { id: 'em_dhh', label: 'FM Medical College & District HQ Hospital, Balasore', odiaLabel: 'ଜିଲ୍ଲା ମୁଖ୍ୟ ଚିକିତ୍ସାଳୟ, ବାଲେଶ୍ୱର', phone: '06782-262011', category: 'MEDICAL' },
  ],
  cycloneShelters: [
    {
      id: 'shelter_chandipur',
      name: 'Chandipur Multi-Purpose Cyclone Shelter',
      odiaName: 'ଚାନ୍ଦିପୁର ବହୁମୁଖୀ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ',
      block: 'Sadar / Chandipur',
      capacity: 1200,
      latitude: 21.4495,
      longitude: 87.0112,
      elevationNote: 'Reinforced 2-storey coastal shelter near Panthanivas road',
    },
    {
      id: 'shelter_balaramgadi',
      name: 'Balaramgadi Coastal Cyclone Shelter',
      odiaName: 'ବଳରାମଗଡ଼ି ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ',
      block: 'Sadar / Balaramgadi',
      capacity: 950,
      latitude: 21.4718,
      longitude: 87.0494,
      elevationNote: 'Primary evacuation point for fishing harbour community',
    },
    {
      id: 'shelter_talasari',
      name: 'Talasari – Udaipur Cyclone Shelter',
      odiaName: 'ତାଳସାରୀ – ଉଦୟପୁର ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ',
      block: 'Bhograi',
      capacity: 1400,
      latitude: 21.6132,
      longitude: 87.4581,
      elevationNote: 'Elevated shelter serving Subarnarekha estuary villages',
    },
    {
      id: 'shelter_bahanaga',
      name: 'Bahanaga High School Cyclone Shelter',
      odiaName: 'ବାହାନଗା ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ',
      block: 'Bahanaga',
      capacity: 1000,
      latitude: 21.3375,
      longitude: 86.7598,
      elevationNote: 'Inland multi-purpose relief & medical staging center',
    },
  ],
});

const BALASORE_EVENTS_AND_HAATS = Object.freeze([
  {
    id: 'evt_chandipur_festival',
    title: 'Chandipur Beach Mahotsav & Sand Art Showcase',
    odiaTitle: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି ମହୋତ୍ସବ',
    type: 'FESTIVAL',
    scheduleLabel: 'December 18 – 22 (Annual)',
    isoStartDate: '2026-12-18',
    isoEndDate: '2026-12-22',
    venue: 'Chandipur-on-Sea Promenade',
    latitude: 21.4442,
    longitude: 87.0147,
    description: 'Coastal cultural festival featuring Odissi & Chhau performances, local handloom stalls, and vanishing-sea sand art.',
  },
  {
    id: 'evt_makar_mela_panchalingeswar',
    title: 'Makar Sankranti Mela at Panchalingeswar',
    odiaTitle: 'ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ମକର ମେଳା',
    type: 'FESTIVAL',
    scheduleLabel: 'January 14 – 16 (Annual)',
    isoStartDate: '2027-01-14',
    isoEndDate: '2027-01-16',
    venue: 'Panchalingeswar Foothills, Nilagiri',
    latitude: 21.4253,
    longitude: 86.7441,
    description: 'Traditional hilltop congregation with Makara Chaula offerings, folk theatre, and Nilagiri forest crafts.',
  },
  {
    id: 'evt_bhusandeswar_shivaratri',
    title: 'Maha Shivaratri Jagar Yatra at Bhusandeswar',
    odiaTitle: 'ଭୂଷଣ୍ଡେଶ୍ୱର ମହାଶିବରାତ୍ରି ଜାଗର ଯାତ୍ରା',
    type: 'FESTIVAL',
    scheduleLabel: 'March 6 (Annual)',
    isoStartDate: '2027-03-06',
    isoEndDate: '2027-03-06',
    venue: 'Bhusandeswar Temple, Bhograi',
    latitude: 21.6625,
    longitude: 87.3812,
    description: 'All-night lamp-lighting pilgrimage around the monumental monolithic black-granite Shiva Lingam.',
  },
  {
    id: 'evt_nilagiri_rathyatra',
    title: 'Nilagiri Heritage Rath Yatra',
    odiaTitle: 'ନୀଳଗିରି ଐତିହ୍ୟ ରଥଯାତ୍ରା',
    type: 'FESTIVAL',
    scheduleLabel: 'July (Ashadha Shukla Dwitiya)',
    isoStartDate: '2027-07-06',
    isoEndDate: '2027-07-14',
    venue: 'Nilagiri Jagannath Palace Precinct',
    latitude: 21.4622,
    longitude: 86.7715,
    description: 'Historic princely chariot festival pulling decorated wooden raths through Nilagiri heritage corridors.',
  },
  {
    id: 'haat_remuna_tuesday',
    title: 'Remuna Weekly Farmers & Craft Haat',
    odiaTitle: 'ରେମୁଣା ସାପ୍ତାହିକ ହାଟ',
    type: 'HAAT',
    scheduleLabel: 'Every Tuesday • 06:30 AM – 04:00 PM',
    isoStartDate: '2026-12-01',
    isoEndDate: '2026-12-01',
    venue: 'Remuna Bazar Square (near Khirachora)',
    latitude: 21.5292,
    longitude: 86.8711,
    description: 'Fresh seasonal produce, terracotta earthenware, local jaggery, and traditional Balasore brassware.',
  },
  {
    id: 'haat_nilagiri_sunday',
    title: 'Nilagiri Sunday Forest & Tribal Haat',
    odiaTitle: 'ନୀଳଗିରି ରବିବାର ହାଟ',
    type: 'HAAT',
    scheduleLabel: 'Every Sunday • 07:00 AM – 03:30 PM',
    isoStartDate: '2026-11-29',
    isoEndDate: '2026-11-29',
    venue: 'Nilagiri Main Market Ground',
    latitude: 21.4622,
    longitude: 86.7715,
    description: 'Vibrant Sunday market featuring Sal leaf plates, wild forest honey, stone carvings, and handloom textiles.',
  },
  {
    id: 'haat_motiganj_market',
    title: 'Motiganj Marine & Wholesale Morning Haat',
    odiaTitle: 'ମୋତିଗଞ୍ଜ ସକାଳ ହାଟ',
    type: 'HAAT',
    scheduleLabel: 'Daily Morning • 05:30 AM – 11:00 AM',
    isoStartDate: '2026-11-28',
    isoEndDate: '2026-11-28',
    venue: 'Motiganj Bazar, Balasore Town',
    latitude: 21.4911,
    longitude: 86.9334,
    description: 'Balasore town hub for fresh Balaramgadi coastal catch, green vegetables, spices, and festive flowers.',
  },
]);

function listBalasoreEvents(typeParam = 'ALL') {
  const normalized = String(typeParam || 'ALL').trim().toUpperCase();
  const events =
    !normalized || normalized === 'ALL'
      ? BALASORE_EVENTS_AND_HAATS
      : BALASORE_EVENTS_AND_HAATS.filter((e) => e.type === normalized);
  return {
    type: normalized || 'ALL',
    count: events.length,
    totalCount: BALASORE_EVENTS_AND_HAATS.length,
    events,
  };
}

module.exports = {
  computeChandipurSolarWindows,
  buildSeabedWalkPlanner,
  buildSmartItinerary,
  BALASORE_TRANSIT_DATA,
  BALASORE_BUS_HUBS,
  BALASORE_BUS_CORRIDORS,
  POPULAR_BUS_CORRIDORS,
  VALID_BUS_TIME_WINDOWS,
  VALID_BUS_TYPES,
  searchBalasoreBusSchedules,
  BALASORE_EMERGENCY_DIRECTORY,
  BALASORE_EVENTS_AND_HAATS,
  listBalasoreEvents,
};
