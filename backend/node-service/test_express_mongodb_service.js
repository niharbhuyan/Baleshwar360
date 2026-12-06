'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  BALASORE_TOWN_COORDS,
  LOCAL_NEWS_ARTICLES_SCHEMA,
  TOURISM_HOTSPOTS_SCHEMA,
  BALASORE_TOURISM_SEED_DOCUMENTS,
  buildTourismGeoNearPipeline,
  filterTourismHotspots,
} = require('./schema/mongodb_balasore_schemas');
const {
  parseRegionalRssXml,
  filterAndNormalizeBalasoreNews,
  evaluateBalasoreWeatherAlerts,
  BalasoreMongoServiceStore,
  createBalasoreExpressService,
} = require('./express_balasore_service');

test('MongoDB TourismHotspots schema defines 2dsphere index and includes Chandipur, Panchalingeswar & Remuna', () => {
  assert.equal(TOURISM_HOTSPOTS_SCHEMA.collectionName, 'TourismHotspots');
  assert.ok(TOURISM_HOTSPOTS_SCHEMA.indexes.some((idx) => idx.key.location === '2dsphere'));

  const slugs = BALASORE_TOURISM_SEED_DOCUMENTS.map((d) => d.slug);
  assert.ok(slugs.includes('chandipur-beach'));
  assert.ok(slugs.includes('panchalingeswar-temple'));
  assert.ok(slugs.includes('remuna-khirachora-gopinath'));
});

test('TourismHotspots filters by distance (maxDistanceKm) and category accurately', () => {
  const nearbyTemples = filterTourismHotspots(BALASORE_TOURISM_SEED_DOCUMENTS, {
    lat: BALASORE_TOWN_COORDS.latitude,
    lon: BALASORE_TOWN_COORDS.longitude,
    category: 'TEMPLE',
    maxDistanceKm: 25,
  });

  assert.ok(nearbyTemples.length >= 2);
  assert.ok(nearbyTemples.every((t) => t.category === 'TEMPLE'));
  assert.ok(nearbyTemples.every((t) => t.distanceKm <= 25));
  assert.ok(nearbyTemples.some((t) => t.slug === 'remuna-khirachora-gopinath'));

  // Sorted nearest first
  for (let i = 1; i < nearbyTemples.length; i += 1) {
    assert.ok(nearbyTemples[i].distanceKm >= nearbyTemples[i - 1].distanceKm);
  }

  const pipeline = buildTourismGeoNearPipeline({
    lat: 21.4942,
    lon: 86.9336,
    maxDistanceKm: 20,
    category: 'BEACH',
  });
  assert.equal(pipeline[0].$geoNear.maxDistance, 20000);
  assert.equal(pipeline[0].$geoNear.query.category, 'BEACH');
});

test('Regional news parser & Balasore relevance filter deduplicates and rejects unrelated articles', () => {
  const sampleXml = `
    <rss><channel>
      <item>
        <title>Chandipur Beach Eco-Tourism Walkway Inaugurated in Balasore</title>
        <link>https://sambadenglish.com/balasore-chandipur-walkway</link>
        <description>Balasore district administration launched coastal upgrades at Chandipur.</description>
        <pubDate>Sun, 06 Dec 2026 07:00:00 GMT</pubDate>
      </item>
      <item>
        <title>Chandipur Beach Eco-Tourism Walkway Inaugurated in Balasore</title>
        <link>https://sambadenglish.com/balasore-chandipur-walkway</link>
        <description>Duplicate entry should be deduplicated by urlHash.</description>
      </item>
      <item>
        <title>Unrelated European Football Transfer News</title>
        <link>https://example.com/football-news</link>
        <description>Transfer rumours in Madrid and London.</description>
      </item>
    </channel></rss>
  `;

  const parsed = parseRegionalRssXml(sampleXml, { id: 'sambad_english', name: 'Sambad English', language: 'en' });
  assert.equal(parsed.length, 3);

  const filtered = filterAndNormalizeBalasoreNews(parsed);
  assert.equal(filtered.length, 1);
  assert.equal(filtered[0].category, 'TOURISM');
  assert.ok(filtered[0].relevanceScore >= 60);
  assert.ok(filtered[0].districtLocations.includes('balasore'));
  assert.ok(filtered[0].districtLocations.includes('chandipur'));
});

test('Express Balasore Service endpoints serve daily news, OpenWeatherMap telemetry & filtered hotspots', async () => {
  const mockFetch = async (url) => {
    if (String(url).includes('openweathermap.org')) {
      return {
        ok: true,
        json: async () => ({
          main: { temp: 41.2, feels_like: 44.0, humidity: 65, pressure: 1004 },
          wind: { speed: 14.0 }, // 50.4 km/h
          weather: [{ description: 'hot coastal breeze', icon: '01d' }],
        }),
      };
    }
    return {
      ok: true,
      text: async () => `
        <rss><channel>
          <item>
            <title>Remuna Khirachora Gopinath Temple Festival Draws Devotees in Baleshwar</title>
            <link>https://odishatv.in/remuna-festival-2026</link>
            <description>Grand celebrations held in Remuna, Balasore district.</description>
            <pubDate>Sun, 06 Dec 2026 08:30:00 GMT</pubDate>
          </item>
        </channel></rss>
      `,
    };
  };

  const store = new BalasoreMongoServiceStore();
  const service = createBalasoreExpressService({
    store,
    openWeatherApiKey: 'test-owm-key',
    fetchImpl: mockFetch,
  });

  const syncResult = await service.syncAllNow();
  assert.equal(syncResult.weatherProvider, 'openweathermap');
  assert.ok(syncResult.news.totalStored >= 1);

  const newsResp = await service.handleRequest('GET', '/api/v1/news/daily?q=Remuna');
  assert.equal(newsResp.status, 200);
  assert.equal(newsResp.body.count, 1);
  assert.equal(LOCAL_NEWS_ARTICLES_SCHEMA.collectionName, 'LocalNewsArticles');

  const weatherResp = await service.handleRequest('GET', '/api/v1/weather/realtime');
  assert.equal(weatherResp.status, 200);
  assert.equal(weatherResp.body.weather.provider, 'openweathermap');
  assert.ok(weatherResp.body.weather.alerts.length >= 2); // wind + heatwave alerts

  const hotspotsResp = await service.handleRequest('GET', '/api/v1/tourism/hotspots?category=BEACH&maxDistanceKm=20');
  assert.equal(hotspotsResp.status, 200);
  assert.equal(hotspotsResp.body.count, 1);
  assert.equal(hotspotsResp.body.hotspots[0].slug, 'chandipur-beach');
  assert.ok(Array.isArray(hotspotsResp.body.mongoGeoNearPipeline));

  const alerts = evaluateBalasoreWeatherAlerts({ windSpeedKmh: 70, temperatureC: 32, rainMm1h: 22 });
  assert.equal(alerts.length, 2);
  assert.equal(alerts[0].severity, 'SEVERE');
});
