'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const {
  BALASORE_ANCHOR_ZONES,
  parseRssXmlItems,
  detectOwmZoneAlerts,
  createBalasoreV1AutoPlatform,
} = require('./balasore_v1_auto_platform');
const { createServer } = require('./server');

function httpRequest(port, method, reqPath, { headers = {}, body = null } = {}) {
  return new Promise((resolve, reject) => {
    const payload = body ? JSON.stringify(body) : null;
    const req = http.request(
      {
        hostname: '127.0.0.1',
        port,
        path: reqPath,
        method,
        headers: {
          ...(payload ? { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(payload) } : {}),
          ...headers,
        },
      },
      (res) => {
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          const text = Buffer.concat(chunks).toString('utf8');
          let json = null;
          try {
            json = text ? JSON.parse(text) : null;
          } catch (_) {}
          resolve({ status: res.statusCode, headers: res.headers, text, json });
        });
      },
    );
    req.on('error', reject);
    if (payload) req.write(payload);
    req.end();
  });
}

test('RSS XML ingestion filters Balasore geo-stories, classifies categories, and SHA-256 deduplicates', async () => {
  const sampleRss = `<?xml version="1.0" encoding="UTF-8"?>
    <rss version="2.0"><channel>
      <item>
        <title><![CDATA[Chandipur Beach Low Tide Walk Draws Thousands in Balasore]]></title>
        <link>https://sambadenglish.com/balasore-chandipur-walk</link>
        <description>Tourists enjoyed the 5 km receding sea at Chandipur in Balasore today.</description>
        <pubDate>Sun, 06 Dec 2026 06:30:00 GMT</pubDate>
      </item>
      <item>
        <title>DRDO ITR Chandipur successfully tests missile from Balasore coast</title>
        <link>https://odishabytes.com/drdo-chandipur-test</link>
        <description>Successful trial conducted from Integrated Test Range Chandipur.</description>
        <pubDate>Sun, 06 Dec 2026 05:00:00 GMT</pubDate>
      </item>
      <item>
        <title>Mumbai Stock Exchange closes higher today</title>
        <link>https://example.com/mumbai-markets</link>
        <description>Unrelated national equity markets closing report from Maharashtra.</description>
        <pubDate>Sun, 06 Dec 2026 04:00:00 GMT</pubDate>
      </item>
    </channel></rss>`;

  const parsed = parseRssXmlItems(sampleRss, 'Sambad English');
  assert.equal(parsed.length, 3);

  const mockFetch = async () => ({
    ok: true,
    text: async () => sampleRss,
  });

  const platform = createBalasoreV1AutoPlatform({
    dbPath: ':memory:',
    fetchImpl: mockFetch,
    rssSources: [{ name: 'Sambad English', url: 'https://sambadenglish.com/feed/' }],
  });

  try {
    const nowMs = Date.parse('2026-12-06T08:00:00Z');
    const first = await platform.runNewsAutoSync({ nowMs });
    assert.equal(first.upserted, 2, 'Only the 2 Balasore-relevant stories should be stored');
    assert.equal(platform.listNews({ limit: 10 }).count, 2);

    await platform.runNewsAutoSync({ nowMs: nowMs + 60_000 });
    const listing = platform.listNews({ limit: 10 });
    assert.equal(listing.count, 2, 'Duplicate SHA-256 hashes must not create duplicate rows on subsequent runs');
    assert.ok(listing.articles.every((a) => a.blockTag === 'Chandipur'));
  } finally {
    platform.close();
  }
});

test('OpenWeatherMap multi-zone alert detection, 2-hour deduplication, and keyless Open-Meteo fallback', async () => {
  const chandipurZone = BALASORE_ANCHOR_ZONES[1];
  const nowMs = Date.parse('2026-12-06T10:00:00Z');

  // Test deterministic threshold detection directly
  const detected = detectOwmZoneAlerts(
    chandipurZone,
    {
      current: { temp: 41.2, feels_like: 44.0, wind_speed: 18.0, wind_gust: 21.0 },
      hourly: [{ rain: { '1h': 18 } }, { rain: { '1h': 15 } }, { rain: { '1h': 12 } }],
      alerts: [
        {
          event: 'Cyclonic Storm Warning',
          description: 'IMD coastal red warning for Balasore and Chandipur.',
          start: Math.floor(nowMs / 1000),
          end: Math.floor((nowMs + 4 * 3600 * 1000) / 1000),
        },
      ],
    },
    nowMs,
  );
  const eventTypes = detected.map((a) => a.eventType);
  assert.ok(eventTypes.includes('OFFICIAL_OWM_ALERT'));
  assert.ok(eventTypes.includes('COASTAL_WIND_CYCLONE'));
  assert.ok(eventTypes.includes('HEAVY_RAIN_FLOOD'));
  assert.ok(eventTypes.includes('HEATWAVE'));

  // Test fallback to Open-Meteo when OWM key is blank + 2-hour FCM dedupe
  const dispatched = [];
  const mockOpenMeteoFetch = async (url) => {
    assert.ok(url.includes('api.open-meteo.com'), 'Must fall back to Open-Meteo when OWM key is unset');
    return {
      ok: true,
      json: async () => ({
        current: {
          temperature_2m: 31.0,
          apparent_temperature: 34.0,
          wind_speed_10m: 58.0,
          wind_gusts_10m: 68.0,
          precipitation: 16.0,
        },
        hourly: { precipitation: [16.0, 14.0, 12.0] },
      }),
    };
  };

  const platform = createBalasoreV1AutoPlatform({
    dbPath: ':memory:',
    fetchImpl: mockOpenMeteoFetch,
    owmApiKey: '',
    fcmDispatcher: async (payload) => dispatched.push(payload),
  });

  try {
    const first = await platform.runOwmWeatherAlertsAutoSync({ nowMs });
    assert.ok(first.newAlertsCount >= 3, 'Should create coastal wind & heavy rain alerts across anchor zones');
    const dispatchedAfterFirst = dispatched.length;
    assert.equal(dispatchedAfterFirst, first.newAlertsCount);

    // 2nd run within same 2-hour window must NOT dispatch duplicate FCM pushes
    const second = await platform.runOwmWeatherAlertsAutoSync({ nowMs: nowMs + 15 * 60 * 1000 });
    assert.equal(second.newAlertsCount, 0);
    assert.equal(dispatched.length, dispatchedAfterFirst);
  } finally {
    platform.close();
  }
});

test('HTTP /v1/* dynamic tourism CRUD, admin auth gate, delta sync (?updatedSince), and ETag 304', async () => {
  const testAdminKey = 'test_balasore_admin_secret_987654';
  const v1Platform = createBalasoreV1AutoPlatform({
    dbPath: ':memory:',
    adminApiKey: testAdminKey,
    autoStartSchedulers: false,
  });
  const server = createServer({ v1PlatformService: v1Platform });

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  try {
    // 1. Seeded tourism spots + ETag 304 caching
    const initial = await httpRequest(port, 'GET', '/v1/tourism/spots');
    assert.equal(initial.status, 200);
    assert.ok(initial.json.count >= 6);
    assert.ok(initial.headers.etag, 'Response must include strong ETag');

    const cached = await httpRequest(port, 'GET', '/v1/tourism/spots', {
      headers: { 'If-None-Match': initial.headers.etag },
    });
    assert.equal(cached.status, 304, 'Matching If-None-Match must return 304 Not Modified');

    const baselineVersionMs = initial.json.catalogVersionMs;

    // 2. Unauthorized admin write must be rejected with 401
    const unauth = await httpRequest(port, 'POST', '/v1/admin/tourism', {
      body: { spotId: 'unauth_spot', nameEn: 'Blocked Spot' },
    });
    assert.equal(unauth.status, 401);

    // 3. Authorized admin POST creates a new Balasore spot dynamically
    await new Promise((r) => setTimeout(r, 15));
    const created = await httpRequest(port, 'POST', '/v1/admin/tourism', {
      headers: { 'X-Admin-Key': testAdminKey },
      body: {
        spotId: 'nilagiri_jagannath_temple',
        slug: 'nilagiri-jagannath-temple',
        category: 'TEMPLE',
        blockName: 'Nilagiri',
        nameEn: 'Nilagiri Jagannath Temple',
        nameOr: 'ନୀଳଗିରି ଜଗନ୍ନାଥ ମନ୍ଦିର',
        shortDescEn: 'Historic royal Jagannath temple at the foothills of Nilagiri.',
        latitude: 21.4622,
        longitude: 86.7681,
        distanceFromBlsKm: 20,
        status: 'OPEN',
        visitingHours: '06:00 AM – 08:30 PM',
      },
    });
    assert.equal(created.status, 201);
    assert.equal(created.json.spot.spotId, 'nilagiri_jagannath_temple');

    // 4. Authorized admin PATCH updates live status & note
    await new Promise((r) => setTimeout(r, 15));
    const patched = await httpRequest(port, 'PATCH', '/v1/admin/tourism/nilagiri_jagannath_temple', {
      headers: { 'X-Admin-Key': testAdminKey },
      body: { status: 'WEATHER_ALERT', statusNoteEn: 'Heavy evening rain expected near Nilagiri hills.' },
    });
    assert.equal(patched.status, 200);
    assert.equal(patched.json.spot.status, 'WEATHER_ALERT');

    // 5. Delta sync returns ONLY spots changed since baselineVersionMs
    const delta = await httpRequest(port, 'GET', `/v1/tourism/spots?updatedSince=${baselineVersionMs}`);
    assert.equal(delta.status, 200);
    assert.equal(delta.json.deltaSync, true);
    assert.equal(delta.json.count, 1);
    assert.equal(delta.json.spots[0].spotId, 'nilagiri_jagannath_temple');
    assert.equal(delta.json.spots[0].status, 'WEATHER_ALERT');

    // 6. Soft-delete propagates isActive=false to delta-syncing mobile clients
    await new Promise((r) => setTimeout(r, 15));
    const deleted = await httpRequest(port, 'DELETE', '/v1/admin/tourism/nilagiri_jagannath_temple', {
      headers: { 'X-Admin-Key': testAdminKey },
    });
    assert.equal(deleted.status, 200);
    assert.equal(deleted.json.isActive, false);

    const deltaAfterDelete = await httpRequest(port, 'GET', `/v1/tourism/spots?updatedSince=${baselineVersionMs}`);
    assert.equal(deltaAfterDelete.status, 200);
    assert.equal(deltaAfterDelete.json.spots[0].isActive, false);

    // 7. Sync manifest reflects live catalog metadata
    const manifest = await httpRequest(port, 'GET', '/v1/sync/manifest');
    assert.equal(manifest.status, 200);
    assert.equal(manifest.json.district, 'Balasore (Baleshwar), Odisha');
    assert.ok(manifest.json.tourismCatalogVersionMs > baselineVersionMs);
  } finally {
    await new Promise((resolve) => server.close(resolve));
    v1Platform.close();
  }
});
