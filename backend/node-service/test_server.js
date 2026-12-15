'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  classifyNewsCategory,
  filterNewsByCategory,
  parseGoogleNewsRss,
  scrapeBalasoreHtmlHeadlines,
  aggregateBalasoreRealTimeNews,
  evaluateSevereWeatherAlert,
  evaluateBalasoreWeatherWarnings,
  fetchOpenWeatherMapBalasore,
  createWeatherAlertService,
  degreesToCardinal,
  buildSevenDayForecastFromDaily,
  fetchLiveBalasoreWeather,
  computeChandipur48hTides,
  filterTourismLocations,
  validateLocationInput,
  createTourismStore,
  evaluateChandipurTideReminders,
  createTideReminderService,
  FOUR_HOURS_MS,
  FOUR_HOUR_CRON_EXPRESSION,
  createNewsAndWeatherDbStore,
  createFourHourTaskRunner,
  SCRAPED_NEWS_SCHEMA,
  BALASORE_PORTAL_SOURCES,
  scrapePortalHtmlWithCheerio,
  createCheerioBalasoreNewsService,
  createServer,
} = require('./server');

test('parseGoogleNewsRss extracts structured Balasore articles', () => {
  const sampleXml = `
    <rss><channel>
      <item>
        <title>Chandipur Beach High Tide Advisory Issued for Weekend Visitors</title>
        <link>https://example.com/chandipur-tide</link>
        <pubDate>Thu, 26 Nov 2026 09:00:00 GMT</pubDate>
        <source>Odisha Samachar</source>
        <description><![CDATA[Coastal administration alerts visitors about spring tide window.]]></description>
      </item>
      <item>
        <title>Balasore Municipality Opens Smart Drainage Corridor</title>
        <link>https://example.com/balasore-drain</link>
        <pubDate>Thu, 26 Nov 2026 08:30:00 GMT</pubDate>
        <source>Baleshwar Wire</source>
      </item>
    </channel></rss>
  `;

  const articles = parseGoogleNewsRss(sampleXml, 10);
  assert.equal(articles.length, 2);
  assert.equal(articles[0].category, 'Weather');
  assert.equal(articles[0].source, 'Odisha Samachar');
  assert.equal(articles[1].category, 'Local News');
});

test('evaluateSevereWeatherAlert flags thunderstorm, gale winds, heatwave, and normal weather', () => {
  const storm = evaluateSevereWeatherAlert({ temperatureC: 29, windSpeedKmh: 65, weatherCode: 95 });
  assert.equal(storm.isSevere, true);
  assert.equal(storm.level, 'CRITICAL');

  const heat = evaluateSevereWeatherAlert({ temperatureC: 41.5, windSpeedKmh: 12, weatherCode: 0 });
  assert.equal(heat.isSevere, true);
  assert.equal(heat.level, 'URGENT');

  const calm = evaluateSevereWeatherAlert({ temperatureC: 30.2, windSpeedKmh: 14, weatherCode: 1 });
  assert.equal(calm.isSevere, false);
  assert.equal(calm.level, 'NORMAL');
});

test('filterTourismLocations filters accurately by attraction category', () => {
  const all = filterTourismLocations('ALL');
  const beaches = filterTourismLocations('BEACH');
  const temples = filterTourismLocations('TEMPLE');
  const nature = filterTourismLocations('NATURE');
  const heritage = filterTourismLocations('HERITAGE');

  assert.ok(all.length >= 8);
  assert.ok(beaches.length >= 2 && beaches.every((b) => b.category === 'BEACH'));
  assert.ok(temples.length >= 3 && temples.every((t) => t.category === 'TEMPLE'));
  assert.ok(nature.length >= 1 && nature.every((n) => n.category === 'NATURE'));
  assert.ok(heritage.length >= 2 && heritage.every((h) => h.category === 'HERITAGE'));
});

test('HTTP server serves /api/dashboard/balasore and /api/tourism/locations?category=BEACH', async () => {
  const server = createServer({
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      temperatureC: 31.2,
      windSpeedKmh: 18.4,
      condition: 'Partly Cloudy',
      alert: { isSevere: false, level: 'NORMAL' },
    }),
    newsFetcher: async () => ({
      provider: 'MockRSS',
      count: 1,
      articles: [{ id: 'a1', title: 'Chandipur Sea Festival', category: 'Tourism' }],
    }),
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const dashRes = await fetch(`http://127.0.0.1:${port}/api/dashboard/balasore`);
    assert.equal(dashRes.status, 200);
    const dashJson = await dashRes.json();
    assert.equal(dashJson.city, 'Balasore, Odisha');
    assert.equal(dashJson.weather.temperatureC, 31.2);
    assert.equal(dashJson.news.count, 1);

    const locRes = await fetch(`http://127.0.0.1:${port}/api/tourism/locations?category=BEACH`);
    assert.equal(locRes.status, 200);
    const locJson = await locRes.json();
    assert.equal(locJson.category, 'BEACH');
    assert.ok(locJson.locations.every((loc) => loc.category === 'BEACH'));

    const uiRes = await fetch(`http://127.0.0.1:${port}/`);
    assert.equal(uiRes.status, 200);
    const uiHtml = await uiRes.text();
    assert.ok(uiHtml.includes('Baleshwar 360'));
    assert.ok(uiHtml.includes('id="newsCategoryChips"'));
    assert.ok(uiHtml.includes('data-news-cat="LOCAL"'));
    assert.ok(uiHtml.includes('data-news-cat="WEATHER"'));
    assert.ok(uiHtml.includes('data-news-cat="POLITICS"'));
    assert.ok(uiHtml.includes('data-news-cat="SPORTS"'));
    assert.ok(uiHtml.includes('class="scroll-list news-grid"'));
    assert.ok(uiHtml.includes('.news-item.is-reordering'));
    assert.ok(uiHtml.includes('.news-item.is-entering'));
    assert.ok(uiHtml.includes('.news-item.is-exiting'));
    assert.ok(uiHtml.includes('prefers-reduced-motion: reduce'));
    assert.ok(uiHtml.includes('recharts@2.12.7/umd/Recharts.js'));
    assert.ok(uiHtml.includes('id="chandipurTidesSection"'));
    assert.ok(uiHtml.includes('id="chandipurTideChartMount"'));
    assert.ok(uiHtml.includes('id="tideExtremaGrid"'));
    assert.ok(uiHtml.includes('id="tourismExplorerSection"'));
    assert.ok(uiHtml.includes('id="tourismMap"'));
    assert.ok(uiHtml.includes('id="locationSearchInput"'));
    assert.ok(uiHtml.includes('id="locationDistanceFilter"'));
    assert.ok(uiHtml.includes('data-max-km="5"'));
    assert.ok(uiHtml.includes('data-max-km="10"'));
    assert.ok(uiHtml.includes('data-max-km="25"'));
    assert.ok(uiHtml.includes('id="addLocationForm"'));
    assert.ok(uiHtml.includes('leaflet@1.9.4/dist/leaflet.js'));
    assert.ok(uiHtml.includes('id="langToggleGroup"'));
    assert.ok(uiHtml.includes('id="headerThemeToggleBtn"'));
    assert.ok(uiHtml.includes('id="walkPlannerBanner"'));
    assert.ok(uiHtml.includes('id="nearbyRadarSection"'));
    assert.ok(uiHtml.includes('id="itineraryBuilderSection"'));
    assert.ok(uiHtml.includes('id="civicEyeSection"'));
    assert.ok(uiHtml.includes('id="transitEmergencySection"'));
    assert.ok(uiHtml.includes('id="weatherDetailsCard"'));
    assert.ok(uiHtml.includes('id="weatherHumidityPanel"'));
    assert.ok(uiHtml.includes('id="weatherWindCompass"'));
    assert.ok(uiHtml.includes('id="weatherSevenDayGrid"'));
    assert.ok(uiHtml.includes('id="weatherPushAlertBar"'));
    assert.ok(uiHtml.includes('data-news-cat="COMMUNITY"'));
    assert.ok(uiHtml.includes('id="eventsCalendarSection"'));

    const i18nRes = await fetch(`http://127.0.0.1:${port}/i18n.js`);
    assert.equal(i18nRes.status, 200);
    const i18nText = await i18nRes.text();
    assert.ok(i18nText.includes('BaleshwarI18n') && i18nText.includes('ବାଲେଶ୍ୱର ୩୬୦'));
    assert.ok(i18nText.includes('themeDarkBtn') && i18nText.includes('themeLightBtn'));

    const featuresJsRes = await fetch(`http://127.0.0.1:${port}/features.js`);
    assert.equal(featuresJsRes.status, 200);
    const featuresCssRes = await fetch(`http://127.0.0.1:${port}/features.css`);
    assert.equal(featuresCssRes.status, 200);
    const featuresCssText = await featuresCssRes.text();
    assert.ok(featuresCssText.includes('.theme-toggle-btn'));
    assert.ok(featuresCssText.includes('[data-theme="dark"]'));
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('computeChandipur48hTides generates 48-hour timeline with alternating High and Low tides', () => {
  const start = new Date('2026-11-27T06:00:00Z');
  const tides = computeChandipur48hTides(start, 48);

  assert.equal(tides.horizonHours, 48);
  assert.equal(tides.location, 'Chandipur-on-Sea, Balasore');
  assert.ok(tides.timeline.length >= 49);
  assert.ok(tides.extrema.length >= 6 && tides.extrema.length <= 10);

  const highs = tides.extrema.filter((e) => e.type === 'HIGH');
  const lows = tides.extrema.filter((e) => e.type === 'LOW');
  assert.ok(highs.length >= 3);
  assert.ok(lows.length >= 3);
  assert.ok(tides.nextHighTide && tides.nextHighTide.type === 'HIGH');
  assert.ok(tides.nextLowTide && tides.nextLowTide.type === 'LOW');

  // Verify chronological ordering and realistic height/recession ranges
  for (let i = 1; i < tides.timeline.length; i += 1) {
    assert.ok(tides.timeline[i].timestampMs > tides.timeline[i - 1].timestampMs);
  }
  highs.forEach((h) => assert.ok(h.heightMeters > 3.0));
  lows.forEach((l) => {
    assert.ok(l.heightMeters < 2.2);
    assert.ok(l.recessionKm > 2.5);
  });
});

test('HTTP server serves /api/tides/chandipur and includes 48h tides in /api/dashboard/balasore', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ location: 'Balasore, Odisha', temperatureC: 29.5 }),
    newsFetcher: async () => ({ provider: 'MockRSS', count: 0, articles: [] }),
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const tideRes = await fetch(`http://127.0.0.1:${port}/api/tides/chandipur?hours=48`);
    assert.equal(tideRes.status, 200);
    const tideJson = await tideRes.json();
    assert.equal(tideJson.horizonHours, 48);
    assert.ok(Array.isArray(tideJson.extrema) && tideJson.extrema.length >= 6);
    assert.ok(Array.isArray(tideJson.timeline) && tideJson.timeline.length >= 49);

    const dashRes = await fetch(`http://127.0.0.1:${port}/api/dashboard/balasore`);
    assert.equal(dashRes.status, 200);
    const dashJson = await dashRes.json();
    assert.ok(dashJson.tides && dashJson.tides.horizonHours === 48);
    assert.ok(dashJson.tides.nextHighTide && dashJson.tides.nextLowTide);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('classifyNewsCategory and filterNewsByCategory classify Local, Weather, Politics, Sports, and Tourism', () => {
  assert.equal(classifyNewsCategory('IMD issues cyclone warning for Balasore coast'), 'Weather');
  assert.equal(classifyNewsCategory('Balasore MLA addresses Assembly over highway funds'), 'Politics');
  assert.equal(classifyNewsCategory('District Football Tournament kicks off at Balasore Stadium'), 'Sports');
  assert.equal(classifyNewsCategory('Chandipur Beach eco-tourism boardwalk opens'), 'Tourism');
  assert.equal(classifyNewsCategory('Balasore Municipality Opens Smart Drainage Corridor'), 'Local News');

  const sampleArticles = [
    { id: '1', title: 'Smart Drainage', category: 'Local News' },
    { id: '2', title: 'IMD Rain Alert', category: 'Weather' },
    { id: '3', title: 'Assembly Election Prep', category: 'Politics' },
    { id: '4', title: 'District Cricket Match', category: 'Sports' },
    { id: '5', title: 'Kuldiha Sanctuary Trek', category: 'Tourism' },
  ];

  assert.equal(filterNewsByCategory(sampleArticles, 'ALL').length, 5);
  assert.equal(filterNewsByCategory(sampleArticles, 'LOCAL').length, 1);
  assert.equal(filterNewsByCategory(sampleArticles, 'WEATHER').length, 1);
  assert.equal(filterNewsByCategory(sampleArticles, 'POLITICS').length, 1);
  assert.equal(filterNewsByCategory(sampleArticles, 'SPORTS').length, 1);
  assert.equal(filterNewsByCategory(sampleArticles, 'TOURISM').length, 1);
});

test('HTTP server filters /api/news/balasore by ?category= query parameter', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ location: 'Balasore, Odisha' }),
    newsFetcher: async () => ({
      provider: 'MockRSS',
      count: 4,
      articles: [
        { id: '1', title: 'Balasore Road Upgrade', category: 'Local News' },
        { id: '2', title: 'Heavy Rain Alert', category: 'Weather' },
        { id: '3', title: 'Odisha Assembly Session', category: 'Politics' },
        { id: '4', title: 'Balasore Cricket Cup', category: 'Sports' },
      ],
    }),
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const sportsRes = await fetch(`http://127.0.0.1:${port}/api/news/balasore?category=SPORTS`);
    assert.equal(sportsRes.status, 200);
    const sportsJson = await sportsRes.json();
    assert.equal(sportsJson.category, 'SPORTS');
    assert.equal(sportsJson.count, 1);
    assert.equal(sportsJson.totalCount, 4);
    assert.equal(sportsJson.articles[0].id, '4');

    const localRes = await fetch(`http://127.0.0.1:${port}/api/news/balasore?category=LOCAL`);
    assert.equal(localRes.status, 200);
    const localJson = await localRes.json();
    assert.equal(localJson.category, 'LOCAL');
    assert.equal(localJson.count, 1);
    assert.equal(localJson.articles[0].id, '1');
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('createTourismStore seeds schema records and supports search, bbox, and proximity queries', () => {
  const store = createTourismStore({ dbPath: ':memory:' });
  try {
    const all = store.listLocations();
    assert.ok(all.count >= 10);
    assert.equal(all.totalCount, all.count);
    assert.ok(all.bounds && all.bounds.minLat < all.bounds.maxLat);
    assert.equal(all.categoryCounts.BEACH, 2);
    assert.equal(all.categoryCounts.TEMPLE, 3);

    // Distance filter from Balasore town center (5km, 10km, 25km)
    const within5 = store.listLocations({ maxDistanceKm: 5 });
    const within10 = store.listLocations({ maxDistanceKm: 10 });
    const within25 = store.listLocations({ maxDistanceKm: 25 });
    assert.ok(within5.count >= 2 && within5.locations.every((l) => l.distanceFromCenterKm <= 5));
    assert.ok(within10.count > within5.count && within10.locations.every((l) => l.distanceFromCenterKm <= 10));
    assert.ok(within25.count > within10.count && within25.locations.every((l) => l.distanceFromCenterKm <= 25));
    assert.ok(within25.locations.some((l) => l.id === 'chandipur_beach'));
    assert.ok(!within25.locations.some((l) => l.id === 'talasari_beach'));

    // Search by tag/description keyword
    const elephantSearch = store.listLocations({ q: 'elephants' });
    assert.equal(elephantSearch.count, 1);
    assert.equal(elephantSearch.locations[0].id, 'kuldiha_wildlife_sanctuary');

    // SQL-injection-like input safely returns 0 results without error
    const sqliSearch = store.listLocations({ q: "' OR 1=1 --" });
    assert.equal(sqliSearch.count, 0);

    // Bounding box around Remuna / Balasore town
    const bboxRes = store.listLocations({ bbox: '86.80,21.48,86.95,21.56' });
    assert.ok(bboxRes.count >= 2);
    assert.ok(bboxRes.locations.every((l) => l.latitude >= 21.48 && l.latitude <= 21.56));

    // Proximity search near Chandipur
    const nearChandipur = store.listLocations({ lat: 21.4442, lon: 87.0147, radiusKm: 20 });
    assert.ok(nearChandipur.count >= 1);
    assert.equal(nearChandipur.locations[0].id, 'chandipur_beach');
    assert.equal(nearChandipur.locations[0].distanceFromQueryKm, 0);
  } finally {
    store.close();
  }
});

test('validateLocationInput rejects invalid coordinates, categories, and unsafe image URLs', () => {
  const bad = validateLocationInput({
    name: 'A',
    category: 'INVALID_CAT',
    shortDescription: 'short',
    latitude: 145,
    longitude: -220,
    imageUrl: 'javascript:alert(1)',
  });
  assert.equal(bad.ok, false);
  assert.ok(bad.errors.length >= 5);

  const good = validateLocationInput({
    name: 'Balaramgadi Estuary Point',
    category: 'eco_tourism',
    shortDescription: 'Scenic confluence of Budhabalanga river and the Bay of Bengal near Chandipur.',
    latitude: 21.4721,
    longitude: 87.0528,
    tags: ['estuary', 'fishing', 'sunset'],
    imageUrl: 'https://example.com/balaramgadi.jpg',
  });
  assert.equal(good.ok, true);
  assert.equal(good.data.category, 'ECO_TOURISM');
  assert.equal(good.data.tags, 'estuary,fishing,sunset');
  assert.ok(good.data.distanceFromTownKm > 0);
});

test('HTTP server supports full CRUD, search, and validation for /api/tourism/locations', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ location: 'Balasore, Odisha' }),
    newsFetcher: async () => ({ provider: 'MockRSS', count: 0, articles: [] }),
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Validation error on bad POST
    const invalidRes = await fetch(`${baseUrl}/api/tourism/locations`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        name: 'Bad Coords Place',
        category: 'BEACH',
        shortDescription: 'Valid length description for invalid coordinates check.',
        latitude: 999,
        longitude: 87.0,
      }),
    });
    assert.equal(invalidRes.status, 400);
    const invalidJson = await invalidRes.json();
    assert.ok(Array.isArray(invalidJson.details) && invalidJson.details.length >= 1);

    // 2. Create new Balasore tourist location (POST -> 201)
    const createRes = await fetch(`${baseUrl}/api/tourism/locations`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        id: 'balaramgadi_estuary',
        name: 'Balaramgadi Fishing Harbour & Estuary',
        odiaName: 'ବଳରାମଗଡ଼ି',
        category: 'ECO_TOURISM',
        subcategory: 'Estuary & Harbour',
        shortDescription: 'Confluence of Budhabalanga river and the Bay of Bengal known for boats and sunrise views.',
        latitude: 21.4721,
        longitude: 87.0528,
        address: 'Balaramgadi, Balasore, Odisha 756025',
        timings: '05:30 AM - 07:00 PM',
        entryFee: 'Free',
        tags: 'budhabalanga,estuary,harbour,boats',
        rating: 4.7,
      }),
    });
    assert.equal(createRes.status, 201);
    const createdJson = await createRes.json();
    assert.equal(createdJson.location.id, 'balaramgadi_estuary');
    assert.equal(createdJson.location.category, 'ECO_TOURISM');
    assert.deepEqual(createdJson.location.coordinates, { lat: 21.4721, lon: 87.0528 });

    // 3. Duplicate explicit ID rejected (409)
    const dupRes = await fetch(`${baseUrl}/api/tourism/locations`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        id: 'balaramgadi_estuary',
        name: 'Duplicate Spot',
        category: 'BEACH',
        shortDescription: 'Duplicate ID should return HTTP 409 conflict.',
        latitude: 21.47,
        longitude: 87.05,
      }),
    });
    assert.equal(dupRes.status, 409);

    // 4. Retrieve by search query and by single ID
    const searchRes = await fetch(`${baseUrl}/api/tourism/locations?q=Budhabalanga&category=ECO_TOURISM`);
    assert.equal(searchRes.status, 200);
    const searchJson = await searchRes.json();
    assert.equal(searchJson.count, 1);
    assert.equal(searchJson.locations[0].id, 'balaramgadi_estuary');

    const getRes = await fetch(`${baseUrl}/api/tourism/locations/balaramgadi_estuary`);
    assert.equal(getRes.status, 200);
    const getJson = await getRes.json();
    assert.equal(getJson.location.name, 'Balaramgadi Fishing Harbour & Estuary');

    // 5. Update via PUT
    const putRes = await fetch(`${baseUrl}/api/tourism/locations/balaramgadi_estuary`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        rating: 4.9,
        shortDescription: 'Updated description for Budhabalanga river mouth and sunrise fishing harbour.',
      }),
    });
    assert.equal(putRes.status, 200);
    const putJson = await putRes.json();
    assert.equal(putJson.location.rating, 4.9);
    assert.ok(putJson.location.shortDescription.includes('Updated description'));

    // 6. Delete via DELETE and confirm 404 afterward
    const delRes = await fetch(`${baseUrl}/api/tourism/locations/balaramgadi_estuary`, {
      method: 'DELETE',
    });
    assert.equal(delRes.status, 200);
    const delJson = await delRes.json();
    assert.equal(delJson.deleted, true);

    const missingRes = await fetch(`${baseUrl}/api/tourism/locations/balaramgadi_estuary`);
    assert.equal(missingRes.status, 404);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('computeChandipur48hTides includes sunrise/sunset solarEvents and 30-min walkPlanner', () => {
  const start = new Date('2026-11-27T06:00:00Z');
  const tides = computeChandipur48hTides(start, 48);

  assert.ok(Array.isArray(tides.solarEvents) && tides.solarEvents.length >= 2);
  assert.ok(tides.solarEvents.some((e) => e.type === 'SUNRISE'));
  assert.ok(tides.solarEvents.some((e) => e.type === 'SUNSET'));
  assert.ok(tides.walkPlanner);
  assert.equal(tides.walkPlanner.alertLeadMinutes, 30);
  assert.ok(typeof tides.walkPlanner.countdownTargetIso === 'string');
  assert.ok(tides.walkPlanner.nextSafeWalkWindow && tides.walkPlanner.nextSafeWalkWindow.peakLowTime12);
});

test('HTTP server serves Civic Eye CRUD/upvotes/status, Smart Itinerary, Transit, Emergency & Events APIs', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ location: 'Balasore, Odisha' }),
    newsFetcher: async () => ({ provider: 'MockRSS', count: 0, articles: [] }),
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Smart Tide-Synced Itinerary Builder
    const itinRes = await fetch(`${baseUrl}/api/itinerary/balasore?preset=coastal_heritage`);
    assert.equal(itinRes.status, 200);
    const itinJson = await itinRes.json();
    assert.equal(itinJson.presetId, 'coastal_heritage');
    assert.equal(itinJson.tideSynced, true);
    assert.ok(Array.isArray(itinJson.stops) && itinJson.stops.length === 3);
    assert.ok(itinJson.stops.some((s) => s.locationId === 'chandipur_beach' && s.tideSynced));

    // 2. Civic Eye Reports — list, reject invalid photo, create with photo, upvote, status update
    const civicListRes = await fetch(`${baseUrl}/api/civic/reports`);
    assert.equal(civicListRes.status, 200);
    const civicListJson = await civicListRes.json();
    assert.ok(civicListJson.totalCount >= 5);

    const badCivicRes = await fetch(`${baseUrl}/api/civic/reports`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title: 'Bad Photo Test',
        category: 'POTHOLES',
        description: 'Testing rejection of javascript protocol photo URL.',
        photoUrl: 'javascript:alert(1)',
      }),
    });
    assert.equal(badCivicRes.status, 400);

    const tinyPngDataUrl = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';
    const postCivicRes = await fetch(`${baseUrl}/api/civic/reports`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title: 'Broken Streetlight at Remuna Golei',
        category: 'LIGHTING',
        ward: 'Ward 05 - Remuna Road',
        address: 'Remuna Golei Crossing, Balasore',
        description: 'Main crossing lamp has been off for three evenings creating safety hazards.',
        reporterName: 'B. Patra',
        photoUrl: tinyPngDataUrl,
      }),
    });
    assert.equal(postCivicRes.status, 201);
    const createdCivic = (await postCivicRes.json()).report;
    assert.equal(createdCivic.status, 'REPORTED');
    assert.equal(createdCivic.upvotes, 1);
    assert.equal(createdCivic.photoUrl, tinyPngDataUrl);

    const upvoteRes = await fetch(`${baseUrl}/api/civic/reports/${encodeURIComponent(createdCivic.id)}/upvote`, {
      method: 'POST',
    });
    assert.equal(upvoteRes.status, 200);
    assert.equal((await upvoteRes.json()).report.upvotes, 2);

    const statusRes = await fetch(`${baseUrl}/api/civic/reports/${encodeURIComponent(createdCivic.id)}/status`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status: 'RESOLVED' }),
    });
    assert.equal(statusRes.status, 200);
    assert.equal((await statusRes.json()).report.status, 'RESOLVED');

    // 3. Balasore Transit (BLS Trains & Local Buses)
    const transitRes = await fetch(`${baseUrl}/api/transit/balasore`);
    assert.equal(transitRes.status, 200);
    const transitJson = await transitRes.json();
    assert.equal(transitJson.station.code, 'BLS');
    assert.ok(transitJson.trains.length >= 4);
    assert.ok(transitJson.localBuses.length >= 4);

    // 4. Offline-Ready Emergency Directory
    const emRes = await fetch(`${baseUrl}/api/emergency/balasore`);
    assert.equal(emRes.status, 200);
    const emJson = await emRes.json();
    assert.equal(emJson.offlineReady, true);
    assert.ok(emJson.helplines.some((h) => h.phone === '112'));
    assert.ok(emJson.cycloneShelters.length >= 4);

    // 5. Local Events, Festivals & Weekly Haat Calendar
    const allEventsRes = await fetch(`${baseUrl}/api/events/balasore`);
    assert.equal(allEventsRes.status, 200);
    const allEventsJson = await allEventsRes.json();
    assert.ok(allEventsJson.count >= 6);

    const haatsRes = await fetch(`${baseUrl}/api/events/balasore?type=HAAT`);
    assert.equal(haatsRes.status, 200);
    const haatsJson = await haatsRes.json();
    assert.ok(haatsJson.count >= 3 && haatsJson.events.every((e) => e.type === 'HAAT'));

    // 6. Tourist location search bar distance filter (5km, 10km, 25km from Balasore town center)
    const d5Res = await fetch(`${baseUrl}/api/tourism/locations?maxDistanceKm=5`);
    assert.equal(d5Res.status, 200);
    const d5Json = await d5Res.json();
    assert.equal(d5Json.maxDistanceKm, 5);
    assert.ok(d5Json.count >= 2 && d5Json.locations.every((l) => l.distanceFromCenterKm <= 5));

    const d10Res = await fetch(`${baseUrl}/api/tourism/locations?maxDistanceKm=10&category=TEMPLE`);
    assert.equal(d10Res.status, 200);
    const d10Json = await d10Res.json();
    assert.ok(d10Json.count >= 2 && d10Json.locations.every((l) => l.category === 'TEMPLE' && l.distanceFromCenterKm <= 10));

    const d25Res = await fetch(`${baseUrl}/api/tourism/locations?maxDistanceKm=25`);
    assert.equal(d25Res.status, 200);
    const d25Json = await d25Res.json();
    assert.ok(d25Json.count > d10Json.count && d25Json.locations.every((l) => l.distanceFromCenterKm <= 25));

    const badDistRes = await fetch(`${baseUrl}/api/tourism/locations?maxDistanceKm=-5`);
    assert.equal(badDistRes.status, 400);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('degreesToCardinal and fetchLiveBalasoreWeather return humidity, wind direction, and 7-day dailyForecast', async () => {
  assert.equal(degreesToCardinal(0), 'N');
  assert.equal(degreesToCardinal(90), 'E');
  assert.equal(degreesToCardinal(135), 'SE');
  assert.equal(degreesToCardinal(225), 'SW');
  assert.equal(degreesToCardinal(359), 'N');

  const prevOwm = process.env.OPENWEATHERMAP_API_KEY;
  delete process.env.OPENWEATHERMAP_API_KEY;
  try {
    const mockOpenMeteo = {
      current: {
        temperature_2m: 30.4,
        relative_humidity_2m: 78,
        apparent_temperature: 33.1,
        weather_code: 2,
        wind_speed_10m: 16.5,
        wind_direction_10m: 142,
        wind_gusts_10m: 23.0,
        surface_pressure: 1011.2,
      },
      hourly: {
        time: ['2026-11-27T12:00', '2026-11-27T13:00'],
        temperature_2m: [30.4, 31.0],
        wind_speed_10m: [16.5, 17.2],
      },
      daily: {
        time: [
          '2026-11-27',
          '2026-11-28',
          '2026-11-29',
          '2026-11-30',
          '2026-12-01',
          '2026-12-02',
          '2026-12-03',
        ],
        weather_code: [2, 0, 1, 61, 3, 0, 2],
        temperature_2m_max: [31.5, 32.1, 30.8, 28.4, 29.7, 31.2, 31.8],
        temperature_2m_min: [22.4, 21.9, 22.1, 21.5, 20.8, 21.2, 22.0],
        precipitation_probability_max: [15, 5, 20, 75, 35, 10, 15],
        wind_speed_10m_max: [18.0, 14.5, 16.2, 26.4, 19.0, 13.8, 15.1],
        wind_direction_10m_dominant: [140, 125, 155, 185, 110, 95, 135],
        relative_humidity_2m_mean: [76, 70, 74, 86, 79, 68, 73],
        uv_index_max: [6.8, 7.2, 6.4, 4.9, 5.8, 7.0, 6.9],
      },
    };

    const weather = await fetchLiveBalasoreWeather(
      async () => ({ ok: true, json: async () => mockOpenMeteo }),
      { bypassCache: true }
    );

    assert.equal(weather.humidityPercent, 78);
    assert.equal(weather.windDirectionDeg, 142);
    assert.equal(weather.windDirectionCardinal, 'SE');
    assert.equal(weather.windGustsKmh, 23);
    assert.equal(weather.pressureHpa, 1011);
    assert.ok(Array.isArray(weather.dailyForecast) && weather.dailyForecast.length === 7);
    assert.equal(weather.dailyForecast[0].isToday, true);
    assert.equal(weather.dailyForecast[0].dayName, 'Today');
    assert.equal(weather.dailyForecast[3].condition, 'Rain Showers');
    assert.equal(weather.dailyForecast[3].precipProbabilityPercent, 75);
    assert.equal(weather.dailyForecast[3].windDirectionCardinal, 'S');
  } finally {
    if (prevOwm !== undefined) process.env.OPENWEATHERMAP_API_KEY = prevOwm;
  }
});

test('fetchOpenWeatherMapBalasore detects heavy rainfall and severe storms from OpenWeatherMap API', async () => {
  const mockCurrent = {
    name: 'Balasore',
    main: { temp: 27.4, feels_like: 30.2, humidity: 92, pressure: 1002 },
    wind: { speed: 14.5, deg: 145, gust: 20.0 },
    rain: { '1h': 26.8, '3h': 52.0 },
    clouds: { all: 95 },
    visibility: 3200,
    weather: [{ id: 502, main: 'Rain', description: 'heavy intensity rain' }],
  };
  const mockForecast = {
    list: [
      {
        dt: 1795780800,
        dt_txt: '2026-11-28 06:00:00',
        main: { temp: 27.0, temp_min: 25.4, temp_max: 28.2, humidity: 90 },
        wind: { speed: 12.0, deg: 140 },
        pop: 0.9,
        rain: { '3h': 24.5 },
        weather: [{ id: 502, description: 'heavy intensity rain' }],
      },
      {
        dt: 1795791600,
        dt_txt: '2026-11-28 09:00:00',
        main: { temp: 26.2, temp_min: 24.9, temp_max: 27.1, humidity: 93 },
        wind: { speed: 13.0, deg: 150 },
        pop: 0.95,
        rain: { '3h': 28.0 },
        weather: [{ id: 202, description: 'thunderstorm with heavy rain' }],
      },
    ],
  };

  const result = await fetchOpenWeatherMapBalasore({
    apiKey: 'test-owm-key-123',
    fetchImpl: async (url) => {
      if (url.includes('/data/2.5/weather')) {
        return { ok: true, json: async () => mockCurrent };
      }
      if (url.includes('/data/2.5/forecast')) {
        return { ok: true, json: async () => mockForecast };
      }
      return { ok: false, status: 404 };
    },
  });

  assert.equal(result.provider, 'OpenWeatherMap Live API');
  assert.equal(result.rainfall1hMm, 26.8);
  assert.equal(result.forecastNext6hRainMm, 52.5);
  assert.equal(result.windDirectionCardinal, 'SE');
  assert.equal(result.alert.isSevere, true);
  assert.equal(result.alert.category, 'HEAVY_RAINFALL');
  assert.ok(result.alert.triggers.some((t) => t.category === 'HEAVY_RAINFALL'));
  assert.ok(result.alert.triggers.some((t) => t.category === 'HIGH_WIND'));
});

test('Automated weather alert service validates subscriptions, blocks SSRF webhooks, dispatches push notifications, and deduplicates', async () => {
  const sentRequests = [];
  const severeWeather = {
    location: 'Balasore, Odisha',
    provider: 'OpenWeatherMap Live API',
    temperatureC: 27.2,
    windSpeedKmh: 64.0,
    windGustsKmh: 82.0,
    weatherCode: 95,
    owmWeatherId: 202,
    rainfall1hMm: 38.5,
  };

  const alertService = createWeatherAlertService({
    dbPath: ':memory:',
    weatherFetcher: async () => severeWeather,
    fcmServerKey: () => 'test-fcm-key',
    cooldownMs: 60_000,
    fetchImpl: async (url, opts) => {
      sentRequests.push({ url, body: JSON.parse(opts.body) });
      return { ok: true, status: 200 };
    },
  });

  try {
    // Reject private/localhost/http webhook URLs (SSRF guard)
    assert.throws(
      () => alertService.addSubscription({ channel: 'WEBHOOK', webhookUrl: 'http://127.0.0.1:8080/hook' }),
      /Invalid weather alert subscription/
    );
    assert.throws(
      () => alertService.addSubscription({ channel: 'WEBHOOK', webhookUrl: 'https://169.254.169.254/latest/meta-data/' }),
      /Invalid weather alert subscription/
    );

    // Register valid FCM and HTTPS webhook subscribers
    const fcmSub = alertService.addSubscription({
      subscriberName: 'Chandipur Resident',
      channel: 'FCM',
      deviceToken: 'fcm_token_balasore_device_1234567890',
      minSeverity: 'WARNING',
    });
    const hookSub = alertService.addSubscription({
      subscriberName: 'District Control Room',
      channel: 'WEBHOOK',
      webhookUrl: 'https://alerts.example.org/balasore-hook',
      minSeverity: 'WARNING',
    });
    assert.ok(fcmSub.id && hookSub.id);
    assert.equal(alertService.listSubscriptions().length, 2);

    // First automated evaluation dispatches push notifications to both FCM and webhook
    const first = await alertService.evaluateAndDispatch();
    assert.equal(first.dispatched, true);
    assert.equal(first.alert.severity, 'CRITICAL');
    assert.equal(first.delivery.fcmSent, 1);
    assert.equal(first.delivery.webhooksSent, 1);
    assert.equal(sentRequests.length, 2);
    assert.equal(alertService.getHistory().length, 1);

    // Second immediate check is deduplicated by cooldown window
    const second = await alertService.evaluateAndDispatch();
    assert.equal(second.dispatched, false);
    assert.equal(second.deduplicated, true);
    assert.equal(sentRequests.length, 2);
  } finally {
    alertService.close();
  }
});

test('Node.js Balasore news scraper parses RSS + HTML and categorizes Local News, Politics, and Community Updates', async () => {
  const sampleHtml = `
    <html><body>
      <article>
        <h2><a href="/news/balasore-blood-donation-camp">Balasore Youth NGO Organizes Mega Blood Donation &amp; Health Camp at FM College</a></h2>
        <p>Over 300 volunteers joined the community health camp and blood donation drive in Balasore town.</p>
        <time datetime="2026-11-27T10:00:00Z">Nov 27, 2026</time>
      </article>
      <article>
        <h3><a href="/news/balasore-mla-assembly-session">Balasore MLA Raises Coastal Highway Expansion in Odisha Assembly</a></h3>
        <p>Political leaders debated coastal infrastructure funding during the winter session.</p>
        <time datetime="2026-11-27T09:00:00Z">Nov 27, 2026</time>
      </article>
      <article>
        <h2><a href="/news/cuttack-only-story">Cuttack Silver Filigree Expo Opens</a></h2>
        <p>Unrelated district story should be skipped when strict filter applies.</p>
      </article>
    </body></html>
  `;

  const scraped = scrapeBalasoreHtmlHeadlines(sampleHtml, {
    sourceId: 'odishatv',
    sourceName: 'OdishaTV',
    baseOrigin: 'https://odishatv.in',
    alwaysDistrictRelevant: false,
  });
  assert.equal(scraped.length, 2);
  assert.equal(scraped[0].category, 'Community Updates');
  assert.equal(scraped[0].ingestionMethod, 'WEB_SCRAPER');
  assert.equal(scraped[0].url, 'https://odishatv.in/news/balasore-blood-donation-camp');
  assert.equal(scraped[1].category, 'Politics');

  const sampleRss = `
    <rss><channel>
      <item>
        <title>Balasore Municipality Launches Night Sweeping Along Station Square</title>
        <link>https://example.com/bls-road</link>
        <pubDate>Fri, 27 Nov 2026 11:00:00 GMT</pubDate>
        <source>Sambad</source>
        <description>Local municipal teams expand daily road upkeep in Balasore.</description>
      </item>
    </channel></rss>
  `;

  const aggregated = await aggregateBalasoreRealTimeNews({
    newsApiKey: '',
    sources: [
      { id: 'rss_mock', name: 'Sambad', type: 'RSS', url: 'https://sambadenglish.com/rss', alwaysDistrictRelevant: true },
      { id: 'html_mock', name: 'OdishaTV', type: 'HTML', url: 'https://odishatv.in/html', baseOrigin: 'https://odishatv.in', alwaysDistrictRelevant: false },
    ],
    fetchImpl: async (url) => ({
      ok: true,
      text: async () => (url.includes('/rss') ? sampleRss : sampleHtml),
    }),
  });

  assert.equal(aggregated.count, 3);
  assert.equal(aggregated.sectionCounts.LOCAL, 1);
  assert.equal(aggregated.sectionCounts.POLITICS, 1);
  assert.equal(aggregated.sectionCounts.COMMUNITY, 1);

  // Also test HTTP server endpoints for alerts + news sections
  const server = createServer({
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      provider: 'OpenWeatherMap Live API',
      temperatureC: 28.0,
      windSpeedKmh: 20.0,
      rainfall1hMm: 22.0,
      weatherCode: 82,
      owmWeatherId: 502,
      alert: evaluateBalasoreWeatherWarnings({ rainfall1hMm: 22.0, owmWeatherId: 502 }),
    }),
    newsFetcher: async () => aggregated,
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    const secRes = await fetch(`${baseUrl}/api/news/balasore/sections`);
    assert.equal(secRes.status, 200);
    const secJson = await secRes.json();
    assert.equal(secJson.sections['Local News'].length, 1);
    assert.equal(secJson.sections.Politics.length, 1);
    assert.equal(secJson.sections['Community Updates'].length, 1);

    const commRes = await fetch(`${baseUrl}/api/news/balasore?category=COMMUNITY`);
    assert.equal(commRes.status, 200);
    const commJson = await commRes.json();
    assert.equal(commJson.count, 1);
    assert.equal(commJson.articles[0].category, 'Community Updates');

    const subRes = await fetch(`${baseUrl}/api/alerts/subscriptions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ subscriberName: 'Test User', channel: 'SSE', minSeverity: 'WARNING' }),
    });
    assert.equal(subRes.status, 201);

    const checkRes = await fetch(`${baseUrl}/api/alerts/weather/check`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ forceNotify: true }),
    });
    assert.equal(checkRes.status, 200);
    const checkJson = await checkRes.json();
    assert.equal(checkJson.dispatched, true);
    assert.equal(checkJson.alert.category, 'HEAVY_RAINFALL');

    const statusRes = await fetch(`${baseUrl}/api/alerts/weather`);
    assert.equal(statusRes.status, 200);
    const statusJson = await statusRes.json();
    assert.equal(statusJson.activeSubscribers, 1);
    assert.equal(statusJson.recentAlerts.length, 1);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Tourism Map integrates Civic Eye pin layer with distinct status icons for Pending, In Progress, and Resolved', async () => {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    const htmlRes = await fetch(`${baseUrl}/`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.ok(html.includes('id="toggleCivicLayerBtn"'), 'Tourism Map should include Civic Eye layer toggle button');
    assert.ok(html.includes('id="civicMapStatusFilters"'), 'Tourism Map should include Civic Eye status filter controls');
    assert.ok(html.includes('data-civic-map-status="PENDING"'), 'Should include Pending status filter');
    assert.ok(html.includes('data-civic-map-status="IN_PROGRESS"'), 'Should include In Progress status filter');
    assert.ok(html.includes('data-civic-map-status="RESOLVED"'), 'Should include Resolved status filter');
    assert.ok(html.includes('buildCivicPinSvgHtml'), 'Should include distinct Civic Eye SVG pin builder');
    assert.ok(html.includes('leafletCivicLayer'), 'Should mount dedicated Leaflet Civic Eye pin layer');

    const civicRes = await fetch(`${baseUrl}/api/civic/reports?category=ALL&status=ALL`);
    assert.equal(civicRes.status, 200);
    const civicJson = await civicRes.json();
    assert.ok(Array.isArray(civicJson.reports) && civicJson.reports.length >= 3);
    const statuses = new Set(civicJson.reports.map((r) => r.status));
    assert.ok(statuses.has('REPORTED'), 'Seeded civic issues include pending/reported issues');
    assert.ok(statuses.has('IN_PROGRESS'), 'Seeded civic issues include in-progress issues');
    assert.ok(statuses.has('RESOLVED'), 'Seeded civic issues include resolved issues');
    for (const rep of civicJson.reports) {
      assert.ok(Number.isFinite(rep.latitude) && Number.isFinite(rep.longitude), 'Each civic issue has map coordinates');
    }
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Tourism Map integrates Google Maps SDK with interactive markers showing description, entry fee, and timings', async () => {
  // 1. Placeholder key must NOT enable Google Maps SDK
  const placeholderServer = createServer({ mapsApiKey: 'YOUR_MAPS_API_KEY' });
  await new Promise((resolve) => placeholderServer.listen(0, resolve));
  const placeholderPort = placeholderServer.address().port;
  try {
    const cfgRes = await fetch(`http://127.0.0.1:${placeholderPort}/api/config/maps`);
    assert.equal(cfgRes.status, 200);
    const cfgJson = await cfgRes.json();
    assert.equal(cfgJson.googleMapsEnabled, false);
    assert.equal(cfgJson.apiKey, null);
  } finally {
    await new Promise((resolve) => placeholderServer.close(resolve));
  }

  // 2. Valid key enables Google Maps SDK and exposes Balasore default center
  const configuredServer = createServer({ mapsApiKey: 'AIzaSyTestBalasoreMapsKey1234567890' });
  await new Promise((resolve) => configuredServer.listen(0, resolve));
  const { port } = configuredServer.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    const cfgRes = await fetch(`${baseUrl}/api/config/maps`);
    assert.equal(cfgRes.status, 200);
    const cfgJson = await cfgRes.json();
    assert.equal(cfgJson.googleMapsEnabled, true);
    assert.equal(cfgJson.apiKey, 'AIzaSyTestBalasoreMapsKey1234567890');
    assert.equal(cfgJson.defaultCenter.lat, 21.4934);
    assert.equal(cfgJson.defaultCenter.lon, 86.9135);

    const htmlRes = await fetch(`${baseUrl}/`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.ok(html.includes('maps.googleapis.com/maps/api/js'), 'Should dynamically load Google Maps JS SDK');
    assert.ok(html.includes('new window.google.maps.Map'), 'Should initialize google.maps.Map');
    assert.ok(html.includes('new window.google.maps.Marker'), 'Should render interactive google.maps.Marker pins');
    assert.ok(html.includes('new window.google.maps.InfoWindow'), 'Should open google.maps.InfoWindow on marker click');
    assert.ok(html.includes('Entry Fee') && html.includes('Timings'), 'InfoWindow should display Entry Fee and Timings');

    // Verify seeded Balasore locations include description, entryFee, and timings
    const locRes = await fetch(`${baseUrl}/api/tourism/locations`);
    assert.equal(locRes.status, 200);
    const locJson = await locRes.json();
    assert.ok(locJson.locations.length >= 8);
    for (const loc of locJson.locations) {
      assert.ok(typeof loc.shortDescription === 'string' && loc.shortDescription.length > 10);
      assert.ok(typeof loc.entryFee === 'string' && loc.entryFee.length > 0);
      assert.ok(typeof loc.timings === 'string' && loc.timings.length > 0);
    }
  } finally {
    await new Promise((resolve) => configuredServer.close(resolve));
  }
});

test('Tourism Map 500-meter Heritage geofence triggers push notification only for Heritage locations within 500m', async () => {
  const { evaluateHeritageGeofences } = require('./server');
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // 1. Direct unit check: inside 500m of Nilagiri Palace (HERITAGE: 21.4622, 86.7715)
    // ~150m north of Nilagiri Palace
    const nearHeritageRes = await fetch(`${baseUrl}/api/tourism/geofence/check?lat=21.4635&lon=86.7715&radiusMeters=500`);
    assert.equal(nearHeritageRes.status, 200);
    const nearJson = await nearHeritageRes.json();
    assert.equal(nearJson.radiusMeters, 500);
    assert.ok(nearJson.heritageLocationsCount >= 2, 'Should evaluate seeded Heritage locations');
    assert.equal(nearJson.triggeredCount, 1, 'Should trigger exactly 1 Heritage geofence within 500m');
    assert.equal(nearJson.triggeredLocations[0].id, 'nilagiri_jagannath_palace');
    assert.equal(nearJson.triggeredLocations[0].category, 'HERITAGE');
    assert.ok(nearJson.triggeredLocations[0].distanceMeters <= 500);
    assert.ok(nearJson.triggeredLocations[0].notificationTitle.includes('Approaching Heritage Site'));
    assert.ok(nearJson.triggeredLocations[0].notificationBody.includes('Entry:'));
    assert.ok(nearJson.triggeredLocations[0].notificationBody.includes('Timings:'));

    // 2. Just outside 500m (~750m north of Nilagiri Palace) should NOT trigger
    const outsideRes = await fetch(`${baseUrl}/api/tourism/geofence/check?lat=21.4690&lon=86.7715&radiusMeters=500`);
    assert.equal(outsideRes.status, 200);
    const outsideJson = await outsideRes.json();
    assert.equal(outsideJson.triggeredCount, 0, 'Heritage site beyond 500m must not trigger');
    assert.equal(outsideJson.nearestHeritage.id, 'nilagiri_jagannath_palace');
    assert.ok(outsideJson.nearestHeritage.distanceMeters > 500);

    // 3. Standing directly on a non-Heritage site (Chandipur Beach: 21.4442, 87.0147) must NOT trigger Heritage geofence
    const beachRes = await fetch(`${baseUrl}/api/tourism/geofence/check?lat=21.4442&lon=87.0147&radiusMeters=500`);
    assert.equal(beachRes.status, 200);
    const beachJson = await beachRes.json();
    assert.equal(beachJson.triggeredCount, 0, 'Non-Heritage location must not trigger Heritage geofence');

    // 4. Invalid coordinates return HTTP 400
    const badRes = await fetch(`${baseUrl}/api/tourism/geofence/check?lat=notanumber&lon=86.77`);
    assert.equal(badRes.status, 400);

    // 5. Pure evaluator test with custom Heritage spot at 480m vs 520m
    const customEval = evaluateHeritageGeofences(
      [
        { id: 'h_in', name: 'Old Balasore Heritage Gate', category: 'HERITAGE', latitude: 21.4940, longitude: 86.9135, entryFee: 'Free', timings: '6 AM - 6 PM' },
        { id: 'b_in', name: 'Nearby Beach', category: 'BEACH', latitude: 21.4934, longitude: 86.9135, entryFee: 'Free', timings: '24h' },
      ],
      21.4934,
      86.9135,
      500
    );
    assert.equal(customEval.heritageLocationsCount, 1);
    assert.equal(customEval.triggeredCount, 1);
    assert.equal(customEval.triggeredLocations[0].id, 'h_in');

    // 6. Verify web Tourism Map HTML wires 500m Heritage geofence UI, watchPosition, Notification API, and circles
    const htmlRes = await fetch(`${baseUrl}/`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.ok(html.includes('id="toggleHeritageGeofenceBtn"'), 'Should include Heritage 500m Alert toggle button');
    assert.ok(html.includes('HERITAGE_GEOFENCE_RADIUS_METERS = 500'), 'Should configure 500m geofence radius');
    assert.ok(html.includes('navigator.geolocation.watchPosition'), 'Should watch live user GPS location');
    assert.ok(html.includes('new window.Notification'), 'Should trigger browser push notification');
    assert.ok(html.includes('/api/tourism/geofence/check'), 'Should query Heritage geofence check endpoint');
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Civic Eye report cards support multiple attached photos with swipeable image gallery and validation', async () => {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // 1. Seeded reports expose multi-photo photoUrls arrays
    const listRes = await fetch(`${baseUrl}/api/civic/reports?category=ALL&status=ALL`);
    assert.equal(listRes.status, 200);
    const listJson = await listRes.json();
    const pothole = listJson.reports.find((r) => r.id === 'civic_station_sq_pothole');
    assert.ok(pothole, 'Seeded Station Square pothole report should exist');
    assert.ok(Array.isArray(pothole.photoUrls) && pothole.photoUrls.length === 3, 'Seeded pothole report should have 3 gallery photos');
    assert.equal(pothole.photoUrl, pothole.photoUrls[0], 'photoUrl should mirror first photo in photoUrls');

    // 2. Submitting a report with multiple photos persists all photos and preserves photoUrl
    const png1 = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';
    const png2 = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';
    const png3 = 'https://example.org/balasore-civic-photo-3.jpg';
    const createRes = await fetch(`${baseUrl}/api/civic/reports`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title: 'Multi-angle Waterlogging Near FM Golai',
        category: 'DRAINAGE',
        ward: 'Ward 14 - FM College Road',
        address: 'FM Golai Crossing, Balasore',
        description: 'Multiple angles showing culvert blockage and street runoff after heavy showers.',
        reporterName: 'R. Nayak',
        photoUrls: [png1, png2, png3],
      }),
    });
    assert.equal(createRes.status, 201);
    const created = (await createRes.json()).report;
    assert.deepEqual(created.photoUrls, [png1, png2, png3]);
    assert.equal(created.photoUrl, png1);

    // 3. Rejects > 4 photos
    const tooManyRes = await fetch(`${baseUrl}/api/civic/reports`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title: 'Too Many Photos Test',
        category: 'POTHOLES',
        description: 'Attempting to attach five photos should be rejected.',
        photoUrls: [
          'https://example.org/1.jpg',
          'https://example.org/2.jpg',
          'https://example.org/3.jpg',
          'https://example.org/4.jpg',
          'https://example.org/5.jpg',
        ],
      }),
    });
    assert.equal(tooManyRes.status, 400);

    // 4. Rejects unsafe protocol inside photoUrls
    const badProtoRes = await fetch(`${baseUrl}/api/civic/reports`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title: 'Unsafe Photo Protocol Test',
        category: 'SANITATION',
        description: 'Unsafe javascript URI inside photoUrls array must be rejected.',
        photoUrls: [png1, 'javascript:alert(1)'],
      }),
    });
    assert.equal(badProtoRes.status, 400);

    // 5. Backward-compatible single photoUrl still populates photoUrls[0]
    const singleRes = await fetch(`${baseUrl}/api/civic/reports`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        title: 'Single Photo Legacy Payload',
        category: 'LIGHTING',
        description: 'Verifying single photoUrl payload still returns a 1-element photoUrls array.',
        photoUrl: png1,
      }),
    });
    assert.equal(singleRes.status, 201);
    const singleCreated = (await singleRes.json()).report;
    assert.deepEqual(singleCreated.photoUrls, [png1]);
    assert.equal(singleCreated.photoUrl, png1);

    // 6. Web assets include swipeable gallery carousel, scroll-snap CSS, dot indicators, lightbox, and CSS entry/exit animations
    const jsRes = await fetch(`${baseUrl}/features.js`);
    assert.equal(jsRes.status, 200);
    const jsText = await jsRes.text();
    assert.ok(jsText.includes('civic-gallery-track'), 'features.js should render swipeable gallery track');
    assert.ok(jsText.includes('civic-gallery-dots'), 'features.js should render gallery dot indicators');
    assert.ok(jsText.includes('openCivicLightbox'), 'features.js should include photo lightbox viewer');
    assert.ok(jsText.includes('is-entering') && jsText.includes('is-exiting'), 'features.js should apply entry and exit animation classes');
    assert.ok(jsText.includes('is-filtering-out') && jsText.includes('is-status-updated'), 'features.js should animate filtering and status updates');

    const cssRes = await fetch(`${baseUrl}/features.css`);
    assert.equal(cssRes.status, 200);
    const cssText = await cssRes.text();
    assert.ok(cssText.includes('scroll-snap-type: x mandatory'), 'features.css should configure horizontal scroll-snap swipe gallery');
    assert.ok(cssText.includes('@keyframes civicCardEnter'), 'features.css should define civicCardEnter animation');
    assert.ok(cssText.includes('@keyframes civicCardExit'), 'features.css should define civicCardExit animation');
    assert.ok(cssText.includes('@keyframes civicStatusPulse'), 'features.css should define civicStatusPulse animation');
    assert.ok(cssText.includes('.civic-card.is-entering') && cssText.includes('.civic-card.is-exiting'), 'features.css should style entering and exiting Civic Eye cards');
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Searchable Balasore local bus schedule system queries departure/arrival times across major district transit hubs', async () => {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // 1. Forward query: Sahadevkhunta -> Chandipur
    const chdRes = await fetch(`${baseUrl}/api/transit/buses/search?from=sahadevkhunta&to=chandipur`);
    assert.equal(chdRes.status, 200);
    const chdJson = await chdRes.json();
    assert.ok(Array.isArray(chdJson.hubs) && chdJson.hubs.length >= 12, 'Should expose 12 major Balasore district transit hubs');
    assert.ok(chdJson.totalMatched >= 8, 'Should return multiple scheduled buses from Sahadevkhunta to Chandipur');
    for (let i = 0; i < chdJson.schedules.length; i += 1) {
      const trip = chdJson.schedules[i];
      assert.equal(trip.originHubId, 'sahadevkhunta');
      assert.equal(trip.destinationHubId, 'chandipur');
      assert.ok(trip.arrivalMinutesOfDay > trip.departureMinutesOfDay, 'Arrival time must be after departure time');
      assert.equal(trip.durationMin, 35);
      assert.ok(trip.departureTime.endsWith('AM') || trip.departureTime.endsWith('PM'));
      assert.ok(trip.arrivalTime.endsWith('AM') || trip.arrivalTime.endsWith('PM'));
      assert.ok(Array.isArray(trip.stopTimings) && trip.stopTimings.length === 3);
      if (i > 0) {
        assert.ok(trip.departureMinutesOfDay >= chdJson.schedules[i - 1].departureMinutesOfDay, 'Schedules must be sorted chronologically');
      }
    }

    // 2. Reverse direction query: Nilagiri -> Sahadevkhunta
    const revRes = await fetch(`${baseUrl}/api/transit/buses/search?from=nilagiri&to=sahadevkhunta`);
    assert.equal(revRes.status, 200);
    const revJson = await revRes.json();
    assert.ok(revJson.totalMatched >= 10, 'Should match return trips from Nilagiri to Sahadevkhunta');
    assert.ok(revJson.schedules.every((s) => s.originHubId === 'nilagiri' && s.destinationHubId === 'sahadevkhunta'));

    // 3. Intermediate hub-to-hub query: Basta -> Bhograi (served by both OSRTC 108 and BLS-BLP 22)
    const midRes = await fetch(`${baseUrl}/api/transit/buses/search?from=basta&to=bhograi`);
    assert.equal(midRes.status, 200);
    const midJson = await midRes.json();
    assert.ok(midJson.totalMatched >= 10, 'Should compute intermediate hub-to-hub departure and arrival times');
    const types = new Set(midJson.schedules.map((s) => s.busType));
    assert.ok(types.has('OSRTC') && types.has('PRIVATE'), 'Should match both OSRTC and District Express corridors');

    // 4. Time window, busType, after (HH:MM), and free-text query filters
    const filterRes = await fetch(`${baseUrl}/api/transit/buses/search?from=sahadevkhunta&to=soro&timeWindow=AFTERNOON&busType=MO_BUS&after=13:00&q=Bahanaga`);
    assert.equal(filterRes.status, 200);
    const filterJson = await filterRes.json();
    assert.ok(filterJson.totalMatched >= 2);
    assert.ok(filterJson.schedules.every((s) => s.busType === 'MO_BUS' && s.departureMinutesOfDay >= 13 * 60 && s.departureMinutesOfDay <= 1019));

    // 5. Alias resolution: querying by text name "Khirachora" -> "Nilagiri"
    const aliasRes = await fetch(`${baseUrl}/api/transit/buses/search?from=Khirachora&to=Nilagiri`);
    assert.equal(aliasRes.status, 200);
    const aliasJson = await aliasRes.json();
    assert.equal(aliasJson.query.from, 'remuna');
    assert.equal(aliasJson.query.to, 'nilagiri');
    assert.ok(aliasJson.totalMatched >= 5);

    // 6. Validation errors return HTTP 400
    const badWindowRes = await fetch(`${baseUrl}/api/transit/buses/search?timeWindow=MIDNIGHT`);
    assert.equal(badWindowRes.status, 400);
    const badAfterRes = await fetch(`${baseUrl}/api/transit/buses/search?after=25:99`);
    assert.equal(badAfterRes.status, 400);

    // 7. Web dashboard includes searchable hub-to-hub bus schedule UI elements
    const htmlRes = await fetch(`${baseUrl}/`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.ok(html.includes('id="busOriginSelect"'), 'Dashboard should include origin hub dropdown');
    assert.ok(html.includes('id="busDestSelect"'), 'Dashboard should include destination hub dropdown');
    assert.ok(html.includes('id="busSwapHubsBtn"'), 'Dashboard should include hub swap button');
    assert.ok(html.includes('id="busScheduleSearchInput"'), 'Dashboard should include bus schedule search input');
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Chandipur Beach 30-minute High & Low Tide push notification service routes reminders, deduplicates, blocks SSRF, and exposes HTTP endpoints', async () => {
  const baseNowMs = Date.UTC(2026, 10, 28, 6, 0, 0); // 11:30 AM IST
  const highIn25mMs = baseNowMs + 25 * 60 * 1000;
  const lowIn20mMs = baseNowMs + 20 * 60 * 1000;
  const highIn55mMs = baseNowMs + 55 * 60 * 1000;
  const lowIn6hMs = baseNowMs + 6 * 60 * 60 * 1000;

  const buildMockTides = (highMs, lowMs) => ({
    extrema: [
      {
        type: 'HIGH',
        timestampMs: highMs,
        timestampIso: new Date(highMs).toISOString(),
        time12: '11:55 AM',
        dayLabel: 'Today',
        heightMeters: 4.5,
        recessionKm: 0.2,
      },
      {
        type: 'LOW',
        timestampMs: lowMs,
        timestampIso: new Date(lowMs).toISOString(),
        time12: '05:30 PM',
        dayLabel: 'Today',
        heightMeters: 0.7,
        recessionKm: 4.3,
      },
    ].sort((a, b) => a.timestampMs - b.timestampMs),
  });

  // 1. Pure schedule evaluator inside vs outside 30-min lead window
  const dueEval = evaluateChandipurTideReminders(buildMockTides(highIn25mMs, lowIn6hMs), {
    nowMs: baseNowMs,
    defaultLeadMinutes: 30,
  });
  assert.equal(dueEval.dueReminders.length, 1);
  assert.equal(dueEval.dueReminders[0].tideType, 'HIGH_TIDE');
  assert.equal(dueEval.dueReminders[0].minutesRemaining, 25);

  const farEval = evaluateChandipurTideReminders(buildMockTides(highIn55mMs, lowIn6hMs), {
    nowMs: baseNowMs,
    defaultLeadMinutes: 30,
  });
  assert.equal(farEval.dueReminders.length, 0, '55 min away should not be due in 30-min window');

  // 2. SQLite-backed Tide Reminder Service: routing, dedup, SSRF guard
  const sentCalls = [];
  const tideService = createTideReminderService({
    dbPath: ':memory:',
    tidesFetcher: async () => buildMockTides(highIn25mMs, lowIn6hMs),
    fcmServerKey: () => 'test-chandipur-fcm-key',
    fetchImpl: async (url, opts) => {
      sentCalls.push({ url, body: JSON.parse(opts.body) });
      return { ok: true, status: 200 };
    },
  });

  try {
    // Reject SSRF webhook URLs
    assert.throws(
      () => tideService.addSubscription({ channel: 'WEBHOOK', webhookUrl: 'http://localhost:9000/tide' }),
      /Invalid tide reminder subscription/
    );
    assert.throws(
      () => tideService.addSubscription({ channel: 'WEBHOOK', webhookUrl: 'https://127.0.0.1/tide-hook' }),
      /Invalid tide reminder subscription/
    );

    // Add 3 subscribers: Both (FCM), High-only (Webhook), Low-only (FCM)
    tideService.addSubscription({
      subscriberName: 'Both Tides Walker',
      channel: 'FCM',
      deviceToken: 'fcm_chandipur_both_token_1234567890',
      notifyHighTide: true,
      notifyLowTide: true,
      leadMinutes: 30,
    });
    tideService.addSubscription({
      subscriberName: 'High Tide Lifeguard',
      channel: 'WEBHOOK',
      webhookUrl: 'https://coastal.example.org/chandipur-high-hook',
      notifyHighTide: true,
      notifyLowTide: false,
      leadMinutes: 30,
    });
    tideService.addSubscription({
      subscriberName: 'Low Tide Photographer',
      channel: 'FCM',
      deviceToken: 'fcm_chandipur_lowonly_token_12345678',
      notifyHighTide: false,
      notifyLowTide: true,
      leadMinutes: 30,
    });

    // High Tide in 25m -> reaches Both (FCM) + High-only (Webhook); skips Low-only
    const highRes = await tideService.evaluateAndDispatch({ nowMs: baseNowMs });
    assert.equal(highRes.dispatched, true);
    assert.equal(highRes.dispatchedCount, 1);
    assert.equal(highRes.reminders[0].tideType, 'HIGH_TIDE');
    assert.equal(highRes.reminders[0].delivery.fcmSent, 1);
    assert.equal(highRes.reminders[0].delivery.webhooksSent, 1);
    assert.equal(sentCalls.length, 2);

    // Repeat evaluation for same High Tide eventKey must deduplicate
    const dupRes = await tideService.evaluateAndDispatch({ nowMs: baseNowMs + 60_000 });
    assert.equal(dupRes.dispatched, false);
    assert.equal(dupRes.deduplicated.length, 1);
    assert.equal(sentCalls.length, 2);

    // Low Tide in 20m -> reaches Both (FCM) + Low-only (FCM); skips High-only (Webhook)
    const lowRes = await tideService.evaluateAndDispatch({
      nowMs: baseNowMs,
      tidesOverride: buildMockTides(highIn55mMs, lowIn20mMs),
    });
    assert.equal(lowRes.dispatched, true);
    assert.equal(lowRes.dispatchedCount, 1);
    assert.equal(lowRes.reminders[0].tideType, 'LOW_TIDE');
    assert.equal(lowRes.reminders[0].delivery.fcmSent, 2);
    assert.equal(lowRes.reminders[0].delivery.webhooksSent, 0);
    assert.equal(sentCalls.length, 4);

    // Outside 30-min window (55m away) -> does not dispatch
    const quietRes = await tideService.evaluateAndDispatch({
      nowMs: baseNowMs,
      tidesOverride: buildMockTides(highIn55mMs, lowIn6hMs),
    });
    assert.equal(quietRes.dispatched, false);
    assert.equal(quietRes.dispatchedCount, 0);
  } finally {
    tideService.close();
  }

  // 3. HTTP endpoints on createServer()
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    // /api/tides/chandipur exposes both Low & High 30-min alert timestamps
    const tideRes = await fetch(`${baseUrl}/api/tides/chandipur`);
    assert.equal(tideRes.status, 200);
    const tideJson = await tideRes.json();
    assert.ok(tideJson.walkPlanner.nextLowTideAlertIso, 'walkPlanner should expose nextLowTideAlertIso');
    assert.ok(tideJson.walkPlanner.nextHighTideAlertIso, 'walkPlanner should expose nextHighTideAlertIso');
    assert.ok(tideJson.walkPlanner.nextLowTideAlertTime12, 'walkPlanner should expose nextLowTideAlertTime12');
    assert.ok(tideJson.walkPlanner.nextHighTideAlertTime12, 'walkPlanner should expose nextHighTideAlertTime12');

    // SSRF webhook rejected with HTTP 400
    const badHookRes = await fetch(`${baseUrl}/api/alerts/tides/subscriptions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ channel: 'WEBHOOK', webhookUrl: 'http://localhost:8080/ssrf' }),
    });
    assert.equal(badHookRes.status, 400);

    // Subscribe via SSE
    const subRes = await fetch(`${baseUrl}/api/alerts/tides/subscriptions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        subscriberName: 'Chandipur Beach Visitor',
        channel: 'SSE',
        notifyHighTide: true,
        notifyLowTide: true,
        leadMinutes: 30,
      }),
    });
    assert.equal(subRes.status, 201);
    const subJson = await subRes.json();
    assert.ok(subJson.subscription.id);

    // List subscriptions
    const listSubsRes = await fetch(`${baseUrl}/api/alerts/tides/subscriptions`);
    assert.equal(listSubsRes.status, 200);
    const listSubsJson = await listSubsRes.json();
    assert.equal(listSubsJson.count, 1);

    // Force-test HIGH_TIDE and LOW_TIDE reminders
    const testHighRes = await fetch(`${baseUrl}/api/alerts/tides/check`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ forceNotify: true, tideType: 'HIGH_TIDE' }),
    });
    assert.equal(testHighRes.status, 200);
    const testHighJson = await testHighRes.json();
    assert.equal(testHighJson.dispatched, true);
    assert.equal(testHighJson.reminders[0].tideType, 'HIGH_TIDE');

    const testLowRes = await fetch(`${baseUrl}/api/alerts/tides/check`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ forceNotify: true, tideType: 'LOW_TIDE' }),
    });
    assert.equal(testLowRes.status, 200);
    const testLowJson = await testLowRes.json();
    assert.equal(testLowJson.dispatched, true);
    assert.equal(testLowJson.reminders[0].tideType, 'LOW_TIDE');

    // Status endpoint reflects subscribers & history
    const statusRes = await fetch(`${baseUrl}/api/alerts/tides`);
    assert.equal(statusRes.status, 200);
    const statusJson = await statusRes.json();
    assert.equal(statusJson.activeSubscribers, 1);
    assert.equal(statusJson.recentReminders.length, 2);

    // Delete subscription
    const delRes = await fetch(`${baseUrl}/api/alerts/tides/subscriptions/${subJson.subscription.id}`, {
      method: 'DELETE',
    });
    assert.equal(delRes.status, 200);
    const delJson = await delRes.json();
    assert.equal(delJson.deleted, true);

    // Multi-turn Gemini Concierge Chat with Google Search & Maps Grounding
    const chatRes = await fetch(`${baseUrl}/api/concierge/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        query: 'Plan a 1-day trip to Chandipur low tide and Remuna Khira Gaja',
        model: 'gemini-3.8-flash',
        history: [{ sender: 'USER', text: 'Namaskar' }],
        enableSearchGrounding: true,
        enableMapsGrounding: true,
      }),
    });
    assert.equal(chatRes.status, 200);
    const chatJson = await chatRes.json();
    assert.equal(chatJson.modelUsed, 'gemini-3.8-flash');
    assert.equal(chatJson.conversationTurns, 2);
    assert.ok(Array.isArray(chatJson.searchQueries) && chatJson.searchQueries.length >= 1);
    assert.ok(Array.isArray(chatJson.webCitations) && chatJson.webCitations.length >= 1);
    assert.ok(Array.isArray(chatJson.mapPlaces) && chatJson.mapPlaces.length >= 1);

    // Sort, Score & Decide (`gemini-decision-1` Calibrated Rubric Engine)
    const rubricsRes = await fetch(`${baseUrl}/api/ai/decisions/rubrics`);
    assert.equal(rubricsRes.status, 200);
    const rubricsJson = await rubricsRes.json();
    assert.equal(rubricsJson.modelProfile, 'gemini-decision-1');
    assert.ok(Array.isArray(rubricsJson.templates) && rubricsJson.templates.length >= 3);

    const evalRes = await fetch(`${baseUrl}/api/ai/decisions/evaluate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        scenario: 'Ward 12 broken storm drain RCC slab & waterlogging near Balasore Railway Station entry gate',
      }),
    });
    assert.equal(evalRes.status, 200);
    const evalJson = await evalRes.json();
    assert.equal(evalJson.modelProfile, 'gemini-decision-1');
    assert.equal(evalJson.verdictYesNo, 'YES');
    assert.equal(evalJson.categoryCode, 'CIVIC_PRIORITY_P1_DISPATCH');
    assert.ok(evalJson.totalRubricScore >= 85 && evalJson.totalRubricScore <= 100);
    assert.equal(evalJson.criteria.length, 4);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Mobile API integration endpoints return structured daily Balasore forecasts and top tourism hotspots with coordinates', async () => {
  const server = createServer({
    weatherFetcher: async () => ({
      source: 'Open-Meteo Balasore Telemetry',
      temperatureC: 30.6,
      feelsLikeC: 32.8,
      humidityPercent: 74,
      windSpeedKmh: 15.2,
      windDirectionCardinal: 'SSE',
      condition: 'Partly Cloudy',
      dailyForecast: [
        { date: '2026-12-02', tempMaxC: 31.4, tempMinC: 22.1, precipitationProbPercent: 15, windSpeedKmh: 16.0, uvIndex: 6.5, condition: 'Partly Cloudy' },
        { date: '2026-12-03', tempMaxC: 32.0, tempMinC: 22.4, precipitationProbPercent: 10, windSpeedKmh: 14.5, uvIndex: 7.0, condition: 'Sunny' },
        { date: '2026-12-04', tempMaxC: 29.8, tempMinC: 21.6, precipitationProbPercent: 70, windSpeedKmh: 34.0, uvIndex: 5.0, condition: 'Rain Showers' },
        { date: '2026-12-05', tempMaxC: 30.5, tempMinC: 21.2, precipitationProbPercent: 25, windSpeedKmh: 18.0, uvIndex: 6.4, condition: 'Breezy' },
        { date: '2026-12-06', tempMaxC: 31.1, tempMinC: 21.8, precipitationProbPercent: 10, windSpeedKmh: 13.5, uvIndex: 6.8, condition: 'Clear Sky' },
        { date: '2026-12-07', tempMaxC: 31.6, tempMinC: 22.0, precipitationProbPercent: 20, windSpeedKmh: 15.0, uvIndex: 6.9, condition: 'Partly Cloudy' },
        { date: '2026-12-08', tempMaxC: 30.9, tempMinC: 21.5, precipitationProbPercent: 15, windSpeedKmh: 14.2, uvIndex: 6.3, condition: 'Mainly Clear' },
      ],
    }),
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Unified Mobile Bundle Endpoint
    const bundleRes = await fetch(
      `${baseUrl}/api/v1/mobile/balasore/bundle?limit=8&lat=21.4934&lon=86.9135`
    );
    assert.equal(bundleRes.status, 200);
    const bundle = await bundleRes.json();
    assert.equal(bundle.schemaVersion, '1.0.0');
    assert.equal(bundle.targetConsumer, 'mobile-client-sdk');
    assert.equal(bundle.district.id, 'IN-OD-BLS');
    assert.equal(bundle.weather.dailyForecastCount, 7);
    assert.equal(bundle.weather.dailyForecasts.length, 7);
    assert.equal(bundle.weather.dailyForecasts[0].isToday, true);
    assert.ok(bundle.weather.dailyForecasts[0].tourismSuitability.outdoorScore >= 70);
    assert.equal(bundle.weather.dailyForecasts[2].tourismSuitability.comfortBadge, 'MONSOON_SQUALL_CAUTION');
    assert.ok(bundle.tourismHotspots.totalCount >= 4 && bundle.tourismHotspots.totalCount <= 8);

    const firstSpot = bundle.tourismHotspots.items[0];
    assert.equal(typeof firstSpot.coordinates.latitude, 'number');
    assert.equal(typeof firstSpot.coordinates.longitude, 'number');
    assert.ok(firstSpot.coordinates.googleMapsUrl.startsWith('https://www.google.com/maps/'));
    assert.ok(firstSpot.coordinates.geoUri.startsWith('geo:'));
    assert.equal(firstSpot.geoJson.type, 'Point');
    assert.equal(firstSpot.geoJson.coordinates.length, 2);
    assert.equal(typeof firstSpot.distance.fromUserKm, 'number');
    assert.equal(typeof firstSpot.weatherContext.outdoorScore, 'number');

    // Verify sorting by distance from user when lat/lon provided
    for (let i = 1; i < bundle.tourismHotspots.items.length; i += 1) {
      assert.ok(
        bundle.tourismHotspots.items[i].distance.fromUserKm >=
          bundle.tourismHotspots.items[i - 1].distance.fromUserKm
      );
    }

    // 2. Daily Weather Only Endpoint
    const weatherRes = await fetch(`${baseUrl}/api/v1/mobile/balasore/weather/daily`);
    assert.equal(weatherRes.status, 200);
    const weatherJson = await weatherRes.json();
    assert.equal(weatherJson.weather.dailyForecasts.length, 7);
    assert.equal(weatherJson.weather.current.temperatureCelsius, 30.6);

    // 3. Tourism Hotspots Filtered Endpoint (category + keyword search + imageUrl)
    const beachRes = await fetch(
      `${baseUrl}/api/v1/mobile/balasore/tourism/hotspots?category=BEACH&lat=21.4934&lon=86.9135`
    );
    assert.equal(beachRes.status, 200);
    const beachJson = await beachRes.json();
    assert.equal(beachJson.tourismHotspots.selectedCategory, 'BEACH');
    assert.ok(beachJson.tourismHotspots.totalCount >= 1);
    assert.ok(beachJson.tourismHotspots.items.every((item) => item.category === 'BEACH'));
    assert.ok(beachJson.tourismHotspots.items[0].details.imageUrl.length > 0);
    assert.ok(Array.isArray(beachJson.tourismHotspots.items[0].details.galleryImageUrls) && beachJson.tourismHotspots.items[0].details.galleryImageUrls.length >= 1);

    const searchFilterRes = await fetch(
      `${baseUrl}/api/v1/mobile/balasore/tourism/hotspots?category=TEMPLE&q=remuna`
    );
    assert.equal(searchFilterRes.status, 200);
    const searchFilterJson = await searchFilterRes.json();
    assert.ok(searchFilterJson.tourismHotspots.totalCount >= 1);
    assert.ok(
      searchFilterJson.tourismHotspots.items.every(
        (item) =>
          item.category === 'TEMPLE' &&
          /remuna/i.test(`${item.name} ${item.details.address} ${item.details.shortDescription} ${item.details.tags.join(' ')}`)
      )
    );

    // 4. Invalid query parameters return HTTP 400
    const badLimitRes = await fetch(`${baseUrl}/api/v1/mobile/balasore/bundle?limit=999`);
    assert.equal(badLimitRes.status, 400);

    const badCoordRes = await fetch(`${baseUrl}/api/v1/mobile/balasore/tourism/hotspots?lat=abc&lon=86.9`);
    assert.equal(badCoordRes.status, 400);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('4-hour automated task runner persists Balasore RSS/NewsAPI articles and OpenWeatherMap snapshots to SQL schema and serves HTTP endpoints', async () => {
  assert.equal(FOUR_HOURS_MS, 4 * 60 * 60 * 1000);
  assert.equal(FOUR_HOUR_CRON_EXPRESSION, '0 */4 * * *');

  const server = createServer({
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      source: 'OpenWeatherMap Live Telemetry',
      temperatureC: 29.5,
      feelsLikeC: 31.8,
      humidityPercent: 80,
      windSpeedKmh: 28.4,
      windDirectionCardinal: 'SE',
      rainfall1hMm: 16.5,
      condition: 'Heavy Rain & Coastal Breeze',
      alert: {
        isSevere: true,
        level: 'WARNING',
        category: 'HEAVY_RAIN',
        title: 'Heavy Rainfall Advisory — Balasore',
      },
      dailyForecast: [
        { date: '2026-12-02', tempMaxC: 30.2, tempMinC: 22.0, precipitationProbPercent: 70 },
      ],
    }),
    newsFetcher: async () => ({
      provider: 'NewsAPI + Multi-Source RSS',
      articles: [
        {
          id: 'bls-4h-1',
          title: 'Chandipur Promenade Solar Lighting Completed',
          summary: 'New promenade lighting and tide signboards installed.',
          source: 'Balasore Bureau',
          category: 'Tourism',
          url: 'https://example.com/news/chandipur-solar',
          publishedAt: '2026-12-02T08:00:00Z',
          isBreaking: true,
        },
        {
          id: 'bls-4h-2',
          title: 'Balasore Coastal Wind Watch Issued',
          summary: 'OpenWeatherMap & IMD advise small boats to stay anchored.',
          source: 'Odisha Weather Desk',
          category: 'Weather',
          url: 'https://example.com/news/coastal-wind',
          publishedAt: '2026-12-02T09:00:00Z',
        },
      ],
    }),
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // Trigger 4-hour refresh cycle twice to confirm idempotent article deduplication
    const run1Res = await fetch(`${baseUrl}/api/pipeline/four-hour/run`, { method: 'POST' });
    assert.equal(run1Res.status, 200);
    const run1Json = await run1Res.json();
    assert.equal(run1Json.executed, true);
    assert.equal(run1Json.run.status, 'SUCCESS');
    assert.equal(run1Json.run.cronExpression, '0 */4 * * *');
    assert.equal(run1Json.run.intervalHours, 4);
    assert.equal(run1Json.run.newsUpserted, 2);
    assert.equal(run1Json.run.weatherSaved, 1);

    const run2Res = await fetch(`${baseUrl}/api/pipeline/four-hour/run`, { method: 'POST' });
    assert.equal(run2Res.status, 200);
    const run2Json = await run2Res.json();
    assert.equal(run2Json.runner.totalRuns, 2);
    assert.equal(run2Json.runner.storageStats.newsCount, 2);
    assert.equal(run2Json.runner.storageStats.weatherCount, 2);
    assert.equal(run2Json.runner.storageStats.runCount, 2);

    // Status endpoint reports 4-hour interval schedule
    const statusRes = await fetch(`${baseUrl}/api/pipeline/four-hour`);
    assert.equal(statusRes.status, 200);
    const statusJson = await statusRes.json();
    assert.equal(statusJson.intervalMinutes, 240);
    assert.equal(statusJson.intervalHours, 4);

    // Stored SQL updates endpoint returns filtered news and weather snapshots
    const storedRes = await fetch(`${baseUrl}/api/updates/stored?category=Tourism`);
    assert.equal(storedRes.status, 200);
    const storedJson = await storedRes.json();
    assert.equal(storedJson.newsArticles.length, 1);
    assert.equal(storedJson.newsArticles[0].category, 'Tourism');
    assert.equal(storedJson.weatherSnapshots.length, 2);
    assert.equal(storedJson.weatherSnapshots[0].alertLevel, 'WARNING');
    assert.equal(storedJson.taskRuns.length, 2);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('Cheerio news scraper parses local Balasore portal HTML into normalized {title, summary, category, timestamp} schema and caches API responses', async () => {
  assert.deepEqual(SCRAPED_NEWS_SCHEMA.requiredFields, ['title', 'summary', 'category', 'timestamp']);
  assert.ok(BALASORE_PORTAL_SOURCES.length >= 4);

  const mockOdishatvHtml = `
    <html><body>
      <article class="story-card">
        <h2><a href="/news/balasore-cyclone-prep">Balasore Administration Activates Cyclone Shelters Ahead of Bay Squall</a></h2>
        <p class="excerpt">District Collector reviewed Chandipur and Bhograi cyclone shelter readiness with IMD rainfall advisories.</p>
        <time datetime="2026-12-02T09:15:00Z">Dec 2, 2026</time>
        <img data-src="https://cdn.example.org/chandipur-alert.jpg" />
      </article>
      <article class="story-card">
        <h3><a href="/news/remuna-temple-festival">Khirachora Gopinatha Temple at Remuna Draws Pilgrims for Winter Festival</a></h3>
        <p class="summary">Heritage devotees visited Remuna temple in Balasore for morning darshan and Amruta Keli bhog.</p>
        <time datetime="2026-12-02T07:45:00Z">Dec 2, 2026</time>
      </article>
      <article class="story-card">
        <h3><a href="javascript:alert(1)">Balasore District Cricket League Opens at Barabati Maidan</a></h3>
        <p>Local youth cricket teams from Soro, Jaleswar, and Balasore town kicked off the championship.</p>
        <time datetime="2026-12-02T06:00:00Z">Dec 2, 2026</time>
      </article>
    </body></html>
  `;

  const parsed = scrapePortalHtmlWithCheerio(mockOdishatvHtml, {
    sourceId: 'odishatv_balasore',
    sourceName: 'OdishaTV Balasore',
    baseOrigin: 'https://odishatv.in',
    alwaysDistrictRelevant: true,
  });

  assert.equal(parsed.length, 3);
  assert.equal(parsed[0].title, 'Balasore Administration Activates Cyclone Shelters Ahead of Bay Squall');
  assert.ok(parsed[0].summary.includes('Chandipur and Bhograi'));
  assert.equal(parsed[0].category, 'Weather');
  assert.equal(parsed[0].timestamp, '2026-12-02T09:15:00.000Z');
  assert.equal(parsed[0].url, 'https://odishatv.in/news/balasore-cyclone-prep');
  assert.equal(parsed[0].imageUrl, 'https://cdn.example.org/chandipur-alert.jpg');
  assert.equal(parsed[0].ingestionMethod, 'CHEERIO_HTML_SCRAPER');
  assert.equal(parsed[1].category, 'Tourism');
  assert.equal(parsed[2].category, 'Sports');
  assert.equal(parsed[2].url, ''); // javascript: URL sanitized away

  let upstreamFetchCalls = 0;
  const cheerioService = createCheerioBalasoreNewsService({
    portals: [
      {
        id: 'odishatv_balasore',
        name: 'OdishaTV Balasore',
        type: 'HTML',
        url: 'https://odishatv.in/tag/balasore',
        baseOrigin: 'https://odishatv.in',
        alwaysDistrictRelevant: true,
      },
    ],
    fetchImpl: async () => {
      upstreamFetchCalls += 1;
      return {
        ok: true,
        status: 200,
        text: async () => mockOdishatvHtml,
      };
    },
  });

  const server = createServer({
    cheerioNewsService: cheerioService,
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Initial scrape misses cache and scrapes portal
    const firstRes = await fetch(`${baseUrl}/api/news/scraped`);
    assert.equal(firstRes.status, 200);
    const firstJson = await firstRes.json();
    assert.equal(firstJson.cacheHit, false);
    assert.equal(firstJson.count, 3);
    assert.equal(upstreamFetchCalls, 1);
    assert.deepEqual(firstJson.schema.requiredFields, ['title', 'summary', 'category', 'timestamp']);

    // 2. Subsequent filtered GET hits local cache without re-fetching portal
    const filteredRes = await fetch(`${baseUrl}/api/news/scraped?category=Weather&q=cyclone`);
    assert.equal(filteredRes.status, 200);
    const filteredJson = await filteredRes.json();
    assert.equal(filteredJson.cacheHit, true);
    assert.equal(filteredJson.count, 1);
    assert.equal(filteredJson.articles[0].category, 'Weather');
    assert.equal(upstreamFetchCalls, 1);

    // 3. Explicit POST refresh bypasses cache and re-scrapes portal
    const refreshRes = await fetch(`${baseUrl}/api/news/scraped/refresh`, { method: 'POST' });
    assert.equal(refreshRes.status, 200);
    const refreshJson = await refreshRes.json();
    assert.equal(refreshJson.refreshed, true);
    assert.equal(refreshJson.cacheHit, false);
    assert.equal(upstreamFetchCalls, 2);

    // 4. Invalid limit parameter returns HTTP 400
    const badRes = await fetch(`${baseUrl}/api/news/scraped?limit=500`);
    assert.equal(badRes.status, 400);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('GET /api/news/daily-feed fetches Balasore regional articles, categorizes, stores in DB, and filters cleanly', async () => {
  const sampleFeedItems = [
    {
      id: 'df_wx_1',
      title: 'IMD Issues Heavy Rainfall Warning for Balasore and Chandipur Coast',
      summary: 'Strong coastal gusts and monsoon rain forecast across Remuna and Bhograi.',
      source: 'OdishaTV Balasore',
      url: 'https://odishatv.in/news/balasore-rain',
      publishedAt: '2026-12-03T06:00:00.000Z',
    },
    {
      id: 'df_tour_2',
      title: 'Chandipur Beach & Panchalingeswar Heritage Temple Draw Record Visitors',
      summary: 'Weekend tourists and pilgrims flocked to Chandipur Beach, Kuldiha sanctuary, and Panchalingeswar.',
      source: 'Sambad English',
      url: 'https://sambadenglish.com/news/chandipur-tourism',
      publishedAt: '2026-12-03T05:30:00.000Z',
    },
    {
      id: 'df_civic_3',
      title: 'Balasore Municipality Expands Drainage & Streetlight Drive in Town Wards',
      summary: 'Civic teams inspected Barabati and Station Square drainage lines.',
      source: 'Pragativadi',
      url: 'https://pragativadi.com/news/balasore-civic',
      publishedAt: '2026-12-03T05:00:00.000Z',
    },
  ];

  let fetchCalls = 0;
  const server = createServer({
    newsFetcher: async () => {
      fetchCalls += 1;
      return {
        provider: 'Test Regional Aggregator',
        sourcesUsed: ['OdishaTV Balasore', 'Sambad English', 'Pragativadi'],
        fetchedAt: '2026-12-03T06:30:00.000Z',
        articles: sampleFeedItems,
      };
    },
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Initial call fetches, categorizes, stores in DB, and returns grouped daily feed
    const res1 = await fetch(`${baseUrl}/api/news/daily-feed`);
    assert.equal(res1.status, 200);
    const body1 = await res1.json();
    assert.equal(body1.collection, 'NewsArticles');
    assert.equal(body1.refreshed, true);
    assert.equal(body1.totalCount, 3);
    assert.equal(body1.count, 3);
    assert.equal(fetchCalls, 1);
    assert.ok(Array.isArray(body1.categorizedFeed.Weather) && body1.categorizedFeed.Weather.length === 1);
    assert.ok(Array.isArray(body1.categorizedFeed.Tourism) && body1.categorizedFeed.Tourism.length === 1);

    // 2. Subsequent filtered call reads from DB without re-fetching upstream
    const res2 = await fetch(`${baseUrl}/api/news/daily-feed?category=Tourism&q=Chandipur`);
    assert.equal(res2.status, 200);
    const body2 = await res2.json();
    assert.equal(body2.refreshed, false);
    assert.equal(fetchCalls, 1);
    assert.equal(body2.count, 1);
    assert.equal(body2.articles[0].category, 'Tourism');

    // 3. Explicit refresh=true triggers upstream fetch again
    const res3 = await fetch(`${baseUrl}/api/news/daily-feed?refresh=true`);
    assert.equal(res3.status, 200);
    const body3 = await res3.json();
    assert.equal(body3.refreshed, true);
    assert.equal(fetchCalls, 2);

    // 4. Invalid limit returns 400
    const badRes = await fetch(`${baseUrl}/api/news/daily-feed?limit=999`);
    assert.equal(badRes.status, 400);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('POST /api/tourism/hotspots/:id/rate persists star rating and increments reviewCount', async () => {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    const beforeRes = await fetch(`${baseUrl}/api/tourism/hotspots/chandipur_beach`);
    assert.equal(beforeRes.status, 200);
    const beforeJson = await beforeRes.json();
    const initialCount = Number(beforeJson.hotspot.reviewCount || 0);

    const rateRes = await fetch(`${baseUrl}/api/tourism/hotspots/chandipur_beach/rate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ rating: 5 }),
    });
    assert.equal(rateRes.status, 200);
    const rateJson = await rateRes.json();
    assert.equal(rateJson.rated, true);
    assert.equal(rateJson.submittedRating, 5);
    assert.equal(rateJson.hotspot.reviewCount, initialCount + 1);
    assert.ok(rateJson.hotspot.rating >= 1 && rateJson.hotspot.rating <= 5);

    const badRatingRes = await fetch(`${baseUrl}/api/tourism/locations/chandipur_beach/rate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ rating: 8 }),
    });
    assert.equal(badRatingRes.status, 400);

    const missingRes = await fetch(`${baseUrl}/api/tourism/hotspots/nonexistent_spot/rate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ rating: 4 }),
    });
    assert.equal(missingRes.status, 404);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('evaluateChandipurTideReminders triggers low-tide seabed walk alert when recession exceeds 3.5 km', () => {
  const { DEEP_RECESSION_WALK_THRESHOLD_KM } = require('./tide_alerts');
  assert.equal(DEEP_RECESSION_WALK_THRESHOLD_KM, 3.5);

  const nowMs = Date.parse('2026-12-08T08:00:00.000Z');
  const futureHighMs = nowMs + 4 * 60 * 60 * 1000;
  const futureLowMs = nowMs + 10 * 60 * 60 * 1000;
  const baseExtrema = [
    {
      type: 'HIGH',
      timestampMs: futureHighMs,
      timestampIso: new Date(futureHighMs).toISOString(),
      time12: '07:00 PM',
      heightMeters: 4.3,
      recessionKm: 0.2,
    },
    {
      type: 'LOW',
      timestampMs: futureLowMs,
      timestampIso: new Date(futureLowMs).toISOString(),
      time12: '01:00 AM',
      heightMeters: 0.7,
      recessionKm: 4.4,
    },
  ];

  // Exactly 3.5 km does not trigger (> 3.5 required)
  const atBoundary = evaluateChandipurTideReminders(
    {
      current: { heightMeters: 0.95, recessionKm: 3.5 },
      extrema: baseExtrema,
    },
    { nowMs }
  );
  assert.equal(atBoundary.deepRecessionWalkAlert, null);
  assert.equal(atBoundary.dueReminders.length, 0);

  // Strictly > 3.5 km triggers deepRecessionWalkAlert and queues dueReminders
  const exceeded = evaluateChandipurTideReminders(
    {
      current: { heightMeters: 0.82, recessionKm: 3.9 },
      extrema: baseExtrema,
    },
    { nowMs }
  );
  assert.ok(exceeded.deepRecessionWalkAlert);
  assert.equal(exceeded.deepRecessionWalkAlert.tideType, 'LOW_TIDE');
  assert.equal(exceeded.deepRecessionWalkAlert.triggerReason, 'RECESSION_EXCEEDS_3_5_KM');
  assert.equal(exceeded.deepRecessionWalkAlert.recessionKm, 3.9);
  assert.equal(exceeded.deepRecessionWalkAlert.isDueNow, true);
  assert.equal(exceeded.dueReminders.length, 1);
  assert.equal(exceeded.dueReminders[0].triggerReason, 'RECESSION_EXCEEDS_3_5_KM');
});

test('Dashboard UI includes #weatherAlert pulsing badge, severity counter, fade-out dismiss button, and tide extrema animations', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ location: 'Balasore, Odisha', temperatureC: 30 }),
    newsFetcher: async () => ({ provider: 'MockRSS', count: 0, articles: [] }),
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const res = await fetch(`http://127.0.0.1:${port}/`);
    assert.equal(res.status, 200);
    const html = await res.text();

    assert.ok(html.includes('id="weatherAlert"'));
    assert.ok(html.includes('#weatherAlert.severe'));
    assert.ok(html.includes('@keyframes weatherAlertAuraGlow'));
    assert.ok(html.includes('@keyframes weatherAlertPulse'));
    assert.ok(html.includes('var(--weather-alert-pulse-duration, 0.95s)'));
    assert.ok(html.includes('.weather-alert-badge'));
    assert.ok(html.includes('.weather-alert-severity-counter'));
    assert.ok(html.includes('weatherAlertImpactRadiusBadge'));
    assert.ok(html.includes('resolveWeatherImpactRadiusKm'));
    assert.ok(html.includes('weatherAlertPulseSlider'));
    assert.ok(html.includes('applyWeatherAlertPulseFrequency'));
    assert.ok(html.includes('.alert-box.is-dismissing'));
    assert.ok(html.includes('dismissWeatherAlertBtn'));
    assert.ok(html.includes('renderWeatherAlertBanner'));
    assert.ok(html.includes('@keyframes tideExtremaEnter'));
    assert.ok(html.includes('.tide-event-card'));
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('GET /api/v1/balasore/live-hub aggregates real-time weather alerts, daily local news, and tourism hotspots with validation', async () => {
  const server = createServer({
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      temperatureC: 34.5,
      windSpeedKmh: 58.0,
      humidityPercent: 82,
      weatherCode: 95,
      condition: 'Thunderstorm',
      alert: {
        isSevere: true,
        level: 'CRITICAL',
        title: 'IMD Coastal Squall Warning',
        message: 'Gusty winds up to 60 km/h along Chandipur coast.',
      },
    }),
    newsFetcher: async () => ({
      provider: 'Balasore Live RSS + NewsAPI',
      count: 2,
      articles: [
        { id: 'n1', title: 'Chandipur Beach Safety Advisory Issued', category: 'Weather', source: 'Odisha TV' },
        { id: 'n2', title: 'Remuna Khirachora Temple Heritage Corridor Upgrade', category: 'Local News', source: 'Sambad' },
      ],
    }),
  });

  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const res = await fetch(`http://127.0.0.1:${port}/api/v1/balasore/live-hub?category=BEACH&newsLimit=1&hotspotLimit=5`);
    assert.equal(res.status, 200);
    const data = await res.json();

    assert.equal(data.schemaVersion, '1.0.0');
    assert.equal(data.district.name, 'Balasore (Baleshwar)');
    assert.equal(data.weatherAlerts.hasActiveSevereAlert, true);
    assert.equal(data.weatherAlerts.primaryAlert.level, 'CRITICAL');
    assert.equal(data.dailyNews.count, 1);
    assert.equal(data.dailyNews.articles[0].id, 'n1');
    assert.ok(Array.isArray(data.tourismHotspots.items));
    assert.ok(data.tourismHotspots.items.length >= 1);
    assert.ok(data.tourismHotspots.items.every((h) => h.category === 'BEACH'));

    const invalidRes = await fetch(`http://127.0.0.1:${port}/api/v1/balasore/live-hub?newsLimit=999`);
    assert.equal(invalidRes.status, 400);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('#chandipurTidesSection .tide-stat-card.high has smooth hover scale and box-shadow transition and /api/v1/balasore/district-suites returns all 7 modules', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ location: 'Balasore, Odisha', temperatureC: 29, windSpeedKmh: 16 }),
    newsFetcher: async () => ({ provider: 'MockRSS', count: 0, articles: [] }),
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const htmlRes = await fetch(`http://127.0.0.1:${port}/`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.ok(html.includes('#chandipurTidesSection .tide-stat-card.high'));
    assert.ok(html.includes('#chandipurTidesSection .tide-stat-card.high:hover'));
    assert.ok(html.includes('#chandipurTidesSection .tide-stat-card.high:hover::after'));
    assert.ok(html.includes('@keyframes highTidePeakBorderGlow'));
    assert.ok(html.includes('@keyframes peakTideBadgeTextGlow'));
    assert.ok(html.includes('transform: translateY(-2px) scale(1.03)'));
    assert.ok(html.includes('box-shadow: 0 14px 30px'));
    assert.ok(html.includes('0 0 18px rgba(2, 132, 199, 0.32)'));
    assert.ok(html.includes('tide-high-peak-badge-pill'));
    assert.ok(html.includes('highTidePeakBadgePill'));
    assert.ok(html.includes('>PEAK TIDE<'));
    assert.ok(html.includes('buildLast6HourHighTideSparklineHtml'));
    assert.ok(html.includes('tide-high-sparkline-svg'));
    assert.ok(html.includes('highTideProjectionSelect'));
    assert.ok(html.includes('highTideProjectionToggleSwitch'));
    assert.ok(html.includes('toggleHighTideProjectionCurve'));
    assert.ok(html.includes('highTideCoastalSafetyWarning'));
    assert.ok(html.includes('highTideHarmonicHoverTooltip'));
    assert.ok(html.includes('computeHighTideMinuteHarmonicTelemetry'));
    assert.ok(html.includes('buildHighTideHarmonicHoverTooltipHtml'));
    assert.ok(html.includes('highTideMinuteSeries'));
    assert.ok(html.includes('highTideWindVectorRow'));
    assert.ok(html.includes('highTideAudioSummaryBtn'));
    assert.ok(html.includes('playHighTideAudioSummaryAdvisory'));
    assert.ok(html.includes('setHighTideProjectionMode'));
    assert.ok(html.includes('highTideFactorsAccordionBtn'));
    assert.ok(html.includes('highTideFactorsAccordionPanel'));
    assert.ok(html.includes('toggleHighTideFactorsAccordion'));
    assert.ok(html.includes('buildHighTideMetOceanAccordionHtml'));
    assert.ok(html.includes('computeRegionalMetOceanFactors'));
    assert.ok(html.includes('tide-high-accordion-panel'));
    assert.ok(html.includes('transform: scale(0.98)'));
    assert.ok(html.includes('@keyframes highTideTapRipple'));
    assert.ok(html.includes('tide-high-tap-ripple'));
    assert.ok(html.includes('triggerHighTideTapHapticRipple'));
    assert.ok(html.includes('@keyframes highTideCardCascadeEnter'));
    assert.ok(html.includes('@keyframes highTideChildCascadeSlide'));
    assert.ok(html.includes('is-cascade-enter'));
    assert.ok(html.includes('scale(0.92)'));
    assert.ok(html.includes('highTidePushReminderPicker'));
    assert.ok(html.includes('highTideReminderLeadSelect'));
    assert.ok(html.includes('highTideReminderToggleBtn'));
    assert.ok(html.includes('setHighTidePushReminderState'));
    assert.ok(html.includes('45 min before peak surge (Default)'));
    assert.ok(html.includes('let selectedHighTideReminderLeadMinutes = 45;'));

    // Verify backend tide reminder subscription endpoint accepts 45-minute pre-surge reminder
    const remRes = await fetch(`http://127.0.0.1:${port}/api/alerts/tides/subscriptions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        subscriberName: 'Chandipur High Tide Surge Reminder',
        channel: 'SSE',
        notifyHighTide: true,
        notifyLowTide: false,
        leadMinutes: 45,
      }),
    });
    assert.equal(remRes.status, 201);
    const remJson = await remRes.json();
    assert.equal(remJson.subscription.leadMinutes, 45);
    assert.equal(remJson.subscription.notifyHighTide, true);
    assert.equal(remJson.subscription.notifyLowTide, false);

    const suitesRes = await fetch(`http://127.0.0.1:${port}/api/v1/balasore/district-suites`);
    assert.equal(suitesRes.status, 200);
    const suitesJson = await suitesRes.json();
    assert.equal(suitesJson.autoUpdateIntervalSeconds, 3600);
    assert.ok(suitesJson.data.mandi.length >= 3);
    assert.ok(suitesJson.data.beach.goldenHourEvening);
    assert.ok(suitesJson.data.outages.length >= 2);
    assert.ok(suitesJson.data.students.length >= 2);
    assert.ok(suitesJson.data.blood.length >= 2);
    assert.ok(suitesJson.data.temples.length >= 2);
    assert.ok(suitesJson.data.fares.length >= 2);

    const badRes = await fetch(`http://127.0.0.1:${port}/api/v1/balasore/district-suites?module=invalid`);
    assert.equal(badRes.status, 400);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('HTTP server serves exact AdMob /app-ads.txt record, /privacy, and /data-deletion without redirects', async () => {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const adsGetRes = await fetch(`http://127.0.0.1:${port}/app-ads.txt`, { redirect: 'manual' });
    assert.equal(adsGetRes.status, 200);
    assert.match(adsGetRes.headers.get('content-type') || '', /text\/plain/i);
    assert.equal(adsGetRes.headers.get('access-control-allow-origin'), '*');
    const adsBody = (await adsGetRes.text()).trim();
    assert.equal(adsBody, 'google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0');

    const adsHeadRes = await fetch(`http://127.0.0.1:${port}/app-ads.txt`, { method: 'HEAD', redirect: 'manual' });
    assert.equal(adsHeadRes.status, 200);
    assert.match(adsHeadRes.headers.get('content-type') || '', /text\/plain/i);

    const rootHeadRes = await fetch(`http://127.0.0.1:${port}/`, { method: 'HEAD', redirect: 'manual' });
    assert.equal(rootHeadRes.status, 200);

    const privacyRes = await fetch(`http://127.0.0.1:${port}/privacy`, { redirect: 'manual' });
    assert.equal(privacyRes.status, 200);
    const privacyHtml = await privacyRes.text();
    assert.ok(privacyHtml.includes('com.niharsales.baleshwar360'));
    assert.ok(!privacyHtml.includes('ais-pre-'));

    const deletionRes = await fetch(`http://127.0.0.1:${port}/data-deletion`, { redirect: 'manual' });
    assert.equal(deletionRes.status, 200);
    const deletionHtml = await deletionRes.text();
    assert.ok(deletionHtml.includes('Account &amp; Data Deletion'));
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('GET /api/v1/balasore/pulse-pro-suite returns all 11 auto-updating features and 12 Balasore blocks', async () => {
  const server = createServer({
    weatherFetcher: async () => ({ temperatureC: 29.5, windSpeedKmh: 14.0 }),
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();

  try {
    const res = await fetch(`http://127.0.0.1:${port}/api/v1/balasore/pulse-pro-suite?block=remuna`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.autoUpdateIntervalSeconds, 3600);
    assert.equal(body.activeBlock.id, 'remuna');
    assert.equal(body.modules.blocks.length, 12);
    assert.ok(body.modules.morningBrief.headlines.length === 3);
    assert.ok(body.modules.tpnodlFeeders.length >= 6);
    assert.ok(body.modules.bazaarPrices.length >= 5);
    assert.ok(body.modules.sunsetPhotoPlan.overlapScorePercent > 0);
    assert.ok(body.modules.streetFoodTrail.length >= 4);
    assert.ok(body.modules.localJobs.length >= 3);
    assert.ok(body.modules.communityBoard.length >= 2);
    assert.equal(body.modules.heritagePassport.totalStamps, 8);
    assert.equal(body.modules.offlineEmergencyPack.ready, true);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});




