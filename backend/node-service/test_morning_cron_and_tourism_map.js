'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {
  TOURISM_COLLECTION_SCHEMA,
  BALASORE_TOURISM_COLLECTION_SEED,
  validateAndNormalizeTourismDocument,
  serializeTourismForGoogleMaps,
} = require('./schema/tourism_collection_schema');
const {
  MORNING_CRON_EXPRESSION,
  MORNING_CRON_TIMEZONE,
  computeNextSixAmIst,
  parseBalasoreRssFeed,
  BalasoreMorningDatabase,
  createBalasoreMorningCronService,
} = require('./balasore_morning_cron_service');

test('MongoDB Tourism collection schema defines locationName, GeoJSON coordinates, description & imageUrls', () => {
  assert.equal(TOURISM_COLLECTION_SCHEMA.collectionName, 'Tourism');
  assert.ok(
    TOURISM_COLLECTION_SCHEMA.indexes.some((idx) => idx.key.coordinates === '2dsphere'),
    'Tourism collection must define a 2dsphere index on coordinates'
  );

  const required = TOURISM_COLLECTION_SCHEMA.jsonSchemaValidator.$jsonSchema.required;
  assert.deepEqual(required, ['locationName', 'coordinates', 'description', 'imageUrls']);
  assert.ok(BALASORE_TOURISM_COLLECTION_SEED.length >= 6);

  for (const doc of BALASORE_TOURISM_COLLECTION_SEED) {
    const normalized = validateAndNormalizeTourismDocument(doc);
    assert.equal(normalized.coordinates.type, 'Point');
    assert.equal(normalized.coordinates.coordinates.length, 2);
    assert.ok(normalized.imageUrls.length >= 1);

    const serialized = serializeTourismForGoogleMaps(normalized);
    assert.equal(typeof serialized.coordinates.lat, 'number');
    assert.equal(typeof serialized.coordinates.lng, 'number');
  }
});

test('Tourism document validator rejects unsafe javascript: image URLs and invalid coordinates', () => {
  assert.throws(
    () =>
      validateAndNormalizeTourismDocument({
        locationName: 'Test Spot',
        coordinates: { lat: 21.49, lng: 86.93 },
        description: 'A valid Balasore tourism description for testing.',
        imageUrls: ['javascript:alert(1)'],
      }),
    /valid http\/https/i
  );

  assert.throws(
    () =>
      validateAndNormalizeTourismDocument({
        locationName: 'Invalid Coords Spot',
        coordinates: { lat: 999, lng: 86.93 },
        description: 'A valid Balasore tourism description for testing.',
        imageUrls: ['https://example.com/photo.jpg'],
      }),
    /finite latitude/i
  );
});

test('6:00 AM IST daily cron schedule computes exact 06:00 IST next run timestamp', () => {
  assert.equal(MORNING_CRON_EXPRESSION, '0 6 * * *');
  assert.equal(MORNING_CRON_TIMEZONE, 'Asia/Kolkata');

  // 2026-12-07 05:00 IST = 2026-12-06T23:30:00Z -> next 6:00 AM IST is 2026-12-07T00:30:00Z (1 hour later)
  const beforeSixAm = computeNextSixAmIst(new Date('2026-12-06T23:30:00.000Z'));
  assert.equal(beforeSixAm.nextRunIsoUtc, '2026-12-07T00:30:00.000Z');
  assert.equal(beforeSixAm.delayMs, 60 * 60 * 1000);

  // 2026-12-07 06:30 IST = 2026-12-07T01:00:00Z -> next 6:00 AM IST is next day 2026-12-08T00:30:00Z
  const afterSixAm = computeNextSixAmIst(new Date('2026-12-07T01:00:00.000Z'));
  assert.equal(afterSixAm.nextRunIsoUtc, '2026-12-08T00:30:00.000Z');
});

test('Node.js 6 AM cron service fetches RSS news & OpenWeatherMap telemetry and serves /api/tourism', async () => {
  const mockFetch = async (url) => {
    if (String(url).includes('openweathermap.org')) {
      return {
        ok: true,
        json: async () => ({
          main: { temp: 28.4, feels_like: 30.1, humidity: 74, pressure: 1011 },
          wind: { speed: 4.5 },
          weather: [{ description: 'clear coastal morning', icon: '01d' }],
        }),
      };
    }
    return {
      ok: true,
      text: async () => `
        <rss><channel>
          <item>
            <title>Balasore Chandipur Coastal Festival Opens Tomorrow Morning</title>
            <link>https://sambadenglish.com/balasore-chandipur-festival-2026</link>
            <description>Tourists gather at Chandipur Beach in Balasore district.</description>
            <pubDate>Mon, 07 Dec 2026 00:30:00 GMT</pubDate>
          </item>
          <item>
            <title>Unsafe Link Article in Balasore</title>
            <link>javascript:alert(1)</link>
            <description>Balasore unsafe scheme should be stripped.</description>
          </item>
        </channel></rss>
      `,
    };
  };

  const parsedRss = parseBalasoreRssFeed(
    `<rss><channel><item><title>Remuna Temple Heritage Walk in Balasore</title><link>https://odishatv.in/remuna-walk</link><description>Heritage walk in Remuna.</description></item></channel></rss>`,
    { id: 'odisha_tv', name: 'OTV Odisha', language: 'en' }
  );
  assert.equal(parsedRss.length, 1);

  const service = createBalasoreMorningCronService({
    db: new BalasoreMorningDatabase(),
    openWeatherApiKey: 'test-owm-key',
    cronAdminToken: 'secret-cron-token',
    fetchImpl: mockFetch,
  });

  const cronState = service.startSixAmCronJob();
  assert.equal(cronState.running, true);
  assert.equal(cronState.schedule.cronExpression, '0 6 * * *');

  const syncSummary = await service.runMorningDatabaseUpdate({ trigger: 'TEST_6AM_RUN' });
  assert.equal(syncSummary.weatherProvider, 'openweathermap');
  assert.equal(syncSummary.temperatureC, 28.4);
  assert.equal(syncSummary.totalNewsStored, 1); // unsafe javascript: link rejected

  const newsResp = await service.handleRequest('GET', '/api/news');
  assert.equal(newsResp.status, 200);
  assert.equal(newsResp.body.count, 1);

  const weatherResp = await service.handleRequest('GET', '/api/weather');
  assert.equal(weatherResp.status, 200);
  assert.equal(weatherResp.body.weather.provider, 'openweathermap');

  const tourismResp = await service.handleRequest('GET', '/api/tourism?category=BEACH');
  assert.equal(tourismResp.status, 200);
  assert.equal(tourismResp.body.collection, 'Tourism');
  assert.ok(tourismResp.body.count >= 2);
  assert.ok(tourismResp.body.locations.every((loc) => typeof loc.locationName === 'string'));
  assert.ok(tourismResp.body.locations.every((loc) => typeof loc.coordinates.lat === 'number'));
  assert.ok(tourismResp.body.locations.every((loc) => Array.isArray(loc.imageUrls) && loc.imageUrls.length >= 1));

  // Verify admin token enforcement on manual cron trigger
  const unauthResp = await service.handleRequest('POST', '/api/cron/run-6am-sync', {});
  assert.equal(unauthResp.status, 401);

  const authResp = await service.handleRequest('POST', '/api/cron/run-6am-sync', {
    authorization: 'Bearer secret-cron-token',
  });
  assert.equal(authResp.status, 200);

  service.stopSixAmCronJob();
});

test('React BalasoreTourismGoogleMap component uses Google Maps API safely without hardcoded keys or raw HTML injection', () => {
  const jsxPath = path.join(__dirname, 'web', 'BalasoreTourismGoogleMap.jsx');
  const source = fs.readFileSync(jsxPath, 'utf8');

  assert.ok(source.includes('maps.googleapis.com/maps/api/js'), 'Loads Google Maps JS API');
  assert.ok(source.includes('window.google.maps.Marker'), 'Renders Google Maps Markers');
  assert.ok(source.includes('locationName'), 'Renders Tourism locationName');
  assert.ok(source.includes('imageUrls'), 'Renders Tourism imageUrls');
  assert.ok(source.includes('description'), 'Renders Tourism description');
  assert.ok(!source.includes('dangerouslySetInnerHTML'), 'Must not use dangerouslySetInnerHTML');
  assert.ok(!/AIza[0-9A-Za-z_-]{35}/.test(source), 'Must never hardcode a Google Maps API key');
});
