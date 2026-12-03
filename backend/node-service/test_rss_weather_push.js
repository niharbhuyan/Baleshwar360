'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');

const {
  ALLOWED_RSS_HOSTS,
  EXPO_PUSH_ENDPOINT,
  FCM_LEGACY_ENDPOINT,
  validateAllowlistedRssFeedUrl,
  validatePushDeviceRegistration,
  getBackendArchitectureBlueprint,
  createRssWeatherPushService,
} = require('./rss_weather_push_architecture');
const { createServer } = require('./server');

const SAMPLE_BALASORE_RSS = `<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0">
  <channel>
    <title>Balasore Regional RSS</title>
    <item>
      <title>Chandipur Beach Promenade Opens Sunset Viewing Deck for Tourists in Balasore</title>
      <link>https://sambadenglish.com/balasore-chandipur-watchtower</link>
      <description><![CDATA[<p>Balasore administration inaugurated a coastal viewing deck for visitors at Chandipur Beach.</p>]]></description>
      <pubDate>Thu, 03 Dec 2026 06:00:00 GMT</pubDate>
      <source>Sambad English</source>
    </item>
    <item>
      <title>Heavy Rainfall Warning Issued for Remuna and Nilagiri in Balasore</title>
      <link>https://pragativadi.com/balasore-heavy-rain-alert</link>
      <description>IMD predicts heavy rain showers and coastal squalls across Remuna and Balasore town.</description>
      <pubDate>Thu, 03 Dec 2026 07:30:00 GMT</pubDate>
      <source>Pragativadi</source>
    </item>
    <item>
      <title>Malicious Link Test for Balasore Municipality Notice</title>
      <link>javascript:alert(1)</link>
      <description>Balasore civic update with unsafe scheme that must be stripped.</description>
      <pubDate>Thu, 03 Dec 2026 07:00:00 GMT</pubDate>
    </item>
  </channel>
</rss>`;

function makeRequest(port, method, reqPath, body = null) {
  return new Promise((resolve, reject) => {
    const payload = body ? JSON.stringify(body) : null;
    const req = http.request(
      {
        hostname: '127.0.0.1',
        port,
        path: reqPath,
        method,
        headers: payload
          ? { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(payload) }
          : {},
      },
      (res) => {
        let data = '';
        res.on('data', (chunk) => {
          data += chunk;
        });
        res.on('end', () => {
          try {
            resolve({ status: res.statusCode, json: JSON.parse(data) });
          } catch (_) {
            resolve({ status: res.statusCode, raw: data });
          }
        });
      }
    );
    req.on('error', reject);
    if (payload) req.write(payload);
    req.end();
  });
}

test('validateAllowlistedRssFeedUrl enforces HTTPS and allowlisted Odisha/Balasore hosts', () => {
  assert.equal(validateAllowlistedRssFeedUrl('https://sambadenglish.com/feed/').ok, true);
  assert.equal(validateAllowlistedRssFeedUrl('http://sambadenglish.com/feed/').ok, false);
  assert.equal(validateAllowlistedRssFeedUrl('https://127.0.0.1/feed').ok, false);
  assert.equal(validateAllowlistedRssFeedUrl('https://169.254.169.254/latest/meta-data').ok, false);
  assert.equal(validateAllowlistedRssFeedUrl('https://evil.example.com/rss').ok, false);
  assert.ok(ALLOWED_RSS_HOSTS.includes('news.google.com'));
});

test('validatePushDeviceRegistration validates Expo, FCM, and blocks SSRF webhook URLs', () => {
  const validExpo = validatePushDeviceRegistration({
    platform: 'EXPO',
    pushToken: 'ExponentPushToken[abc123XYZ_balasore99]',
    regionBlock: 'CHANDIPUR',
    minSeverity: 'WARNING',
    rainThresholdMmH: 20,
  });
  assert.equal(validExpo.ok, true);
  assert.equal(validExpo.data.platform, 'EXPO');
  assert.equal(validExpo.data.regionBlock, 'CHANDIPUR');

  const invalidExpo = validatePushDeviceRegistration({
    platform: 'EXPO',
    pushToken: 'not-a-valid-expo-token',
  });
  assert.equal(invalidExpo.ok, false);

  const ssrfWebhook = validatePushDeviceRegistration({
    platform: 'WEBHOOK',
    webhookUrl: 'https://127.0.0.1/internal-hook',
  });
  assert.equal(ssrfWebhook.ok, false);

  const validWebhook = validatePushDeviceRegistration({
    platform: 'WEBHOOK',
    webhookUrl: 'https://alerts.baleshwar360.example.org/weather-hook',
    minSeverity: 'CRITICAL',
  });
  assert.equal(validWebhook.ok, true);
});

test('Balasore RSS ingestion parses XML, sanitizes URLs, tags blocks, and caches in SQLite', async () => {
  let fetchCalls = 0;
  const mockFetch = async (url) => {
    fetchCalls += 1;
    assert.ok(String(url).startsWith('https://'));
    return {
      ok: true,
      status: 200,
      text: async () => SAMPLE_BALASORE_RSS,
    };
  };

  const svc = createRssWeatherPushService({
    dbPath: ':memory:',
    fetchImpl: mockFetch,
    rssFeeds: [
      {
        id: 'sambad_test_rss',
        name: 'Sambad English',
        url: 'https://sambadenglish.com/feed/',
        alwaysDistrictRelevant: true,
        reliabilityTier: 'TIER_1_REGIONAL_DAILY',
      },
    ],
  });

  try {
    const syncRes = await svc.syncBalasoreRssFeeds();
    assert.equal(fetchCalls, 1);
    assert.equal(syncRes.syncedCount, 3);

    const cached = await svc.getBalasoreRssNews({ limit: 10 });
    assert.equal(cached.count, 3);
    assert.equal(fetchCalls, 1, 'Should serve from SQLite cache within TTL');

    const maliciousItem = cached.articles.find((a) => a.title.includes('Malicious Link Test'));
    assert.ok(maliciousItem);
    assert.equal(maliciousItem.url, '', 'javascript: URL must be stripped');

    const chandipurOnly = await svc.getBalasoreRssNews({ region: 'CHANDIPUR' });
    assert.equal(chandipurOnly.count, 1);
    assert.match(chandipurOnly.articles[0].title, /Chandipur Beach/i);

    const weatherOnly = await svc.getBalasoreRssNews({ category: 'Weather' });
    assert.equal(weatherOnly.count, 1);
    assert.equal(weatherOnly.articles[0].region, 'REMUNA');
  } finally {
    svc.close();
  }
});

test('OpenWeatherMap severe alert triggers Expo Push + FCM fan-out and respects cooldown deduplication', async () => {
  const outboundRequests = [];
  const mockFetch = async (url, init = {}) => {
    const target = String(url);
    if (target.includes('api.openweathermap.org/data/2.5/weather')) {
      return {
        ok: true,
        status: 200,
        json: async () => ({
          name: 'Balasore',
          main: { temp: 27.5, feels_like: 30.1, humidity: 92, pressure: 996 },
          wind: { speed: 19.5, gust: 24.0, deg: 140 }, // ~70.2 km/h coastal squall
          rain: { '1h': 42.0 },
          weather: [{ id: 211, description: 'heavy thunderstorm' }],
          clouds: { all: 100 },
          visibility: 2500,
        }),
      };
    }
    if (target.includes('api.openweathermap.org/data/2.5/forecast')) {
      return { ok: true, status: 200, json: async () => ({ list: [] }) };
    }
    if (target.includes('api.openweathermap.org/data/3.0/onecall')) {
      return {
        ok: true,
        status: 200,
        json: async () => ({
          alerts: [
            {
              sender_name: 'IMD Bhubaneswar',
              event: 'Red Alert: Severe Coastal Cyclone Squall',
              description: 'Severe thunderstorm and heavy rainfall expected over Balasore & Chandipur.',
              start: Math.floor(Date.now() / 1000),
              end: Math.floor(Date.now() / 1000) + 10800,
            },
          ],
        }),
      };
    }
    outboundRequests.push({
      url: target,
      headers: init.headers || {},
      body: init.body ? JSON.parse(init.body) : null,
    });
    return { ok: true, status: 200, json: async () => ({ data: [{ status: 'ok' }] }) };
  };

  const svc = createRssWeatherPushService({
    dbPath: ':memory:',
    fetchImpl: mockFetch,
    openWeatherApiKey: () => 'test-owm-key-12345',
    fcmServerKey: () => 'test-fcm-server-key-98765',
    alertCooldownMs: 30 * 60 * 1000,
  });

  try {
    svc.registerPushDevice({
      deviceLabel: 'Chandipur RN Phone',
      platform: 'EXPO',
      pushToken: 'ExponentPushToken[balasore_user_001]',
      regionBlock: 'CHANDIPUR',
      minSeverity: 'WARNING',
    });
    svc.registerPushDevice({
      deviceLabel: 'Balasore Android Native',
      platform: 'FCM',
      pushToken: 'fcm_token_balasore_android_device_1234567890',
      regionBlock: 'BALASORE_TOWN',
      minSeverity: 'CRITICAL',
    });

    const first = await svc.evaluateOpenWeatherAndNotify();
    assert.equal(first.dispatched, true);
    assert.equal(first.alert.severity, 'CRITICAL');
    assert.equal(first.delivery.expoSent, 1);
    assert.equal(first.delivery.fcmSent, 1);

    const expoCall = outboundRequests.find((r) => r.url === EXPO_PUSH_ENDPOINT);
    const fcmCall = outboundRequests.find((r) => r.url === FCM_LEGACY_ENDPOINT);
    assert.ok(expoCall, 'Expected Expo Push API call');
    assert.equal(expoCall.body[0].to, 'ExponentPushToken[balasore_user_001]');
    assert.equal(expoCall.body[0].channelId, 'balasore-severe-weather');
    assert.ok(fcmCall, 'Expected FCM push call');
    assert.equal(fcmCall.body.to, 'fcm_token_balasore_android_device_1234567890');

    // Second immediate run should deduplicate via cooldown
    const second = await svc.evaluateOpenWeatherAndNotify();
    assert.equal(second.dispatched, false);
    assert.equal(second.deduplicated, true);
    assert.equal(second.reason, 'COOLDOWN_ACTIVE');

    const logs = svc.getDispatchLog(5);
    assert.equal(logs.length, 1);
    assert.equal(logs[0].expoSent, 1);
    assert.equal(logs[0].fcmSent, 1);
  } finally {
    svc.close();
  }
});

test('HTTP server exposes RSS, architecture status, Expo push registration & weather push endpoints', async () => {
  const pushCalls = [];
  const customService = createRssWeatherPushService({
    dbPath: ':memory:',
    rssFeeds: [
      {
        id: 'google_news_balasore_rss',
        name: 'Google News Balasore',
        url: 'https://news.google.com/rss/search?q=Balasore',
        alwaysDistrictRelevant: true,
      },
    ],
    fetchImpl: async (url, init = {}) => {
      if (String(url).startsWith('https://news.google.com/')) {
        return { ok: true, status: 200, text: async () => SAMPLE_BALASORE_RSS };
      }
      pushCalls.push({ url: String(url), body: init.body ? JSON.parse(init.body) : null });
      return { ok: true, status: 200, json: async () => ({ status: 'ok' }) };
    },
  });

  const server = createServer({ rssWeatherPushService: customService });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  try {
    const archRes = await makeRequest(port, 'GET', '/api/architecture/rss-weather-push');
    assert.equal(archRes.status, 200);
    assert.equal(archRes.json.blueprint.region.district, getBackendArchitectureBlueprint().region.district);

    const rssRes = await makeRequest(port, 'GET', '/api/rss/balasore?refresh=1');
    assert.equal(rssRes.status, 200);
    assert.equal(rssRes.json.count, 3);

    const regRes = await makeRequest(port, 'POST', '/api/alerts/expo-push/register', {
      deviceLabel: 'Balasore Test iPhone',
      platform: 'EXPO',
      pushToken: 'ExponentPushToken[balasore_http_test_99]',
      regionBlock: 'BALASORE_DISTRICT',
      minSeverity: 'WARNING',
    });
    assert.equal(regRes.status, 201);
    assert.equal(regRes.json.status, 'registered');
    assert.ok(!regRes.json.device.pushToken, 'Raw push token must be redacted in response');

    const evalRes = await makeRequest(port, 'POST', '/api/alerts/weather/evaluate-push', {
      forceNotify: true,
      weatherOverride: {
        location: 'Balasore, Odisha',
        temperatureC: 26,
        windSpeedKmh: 68,
        windGustsKmh: 84,
        rainfall1hMm: 38,
        owmWeatherId: 211,
        provider: 'OpenWeatherMap Test',
      },
    });
    assert.equal(evalRes.status, 200);
    assert.equal(evalRes.json.dispatched, true);
    assert.equal(evalRes.json.delivery.expoSent, 1);
    assert.equal(pushCalls.length, 1);
  } finally {
    await new Promise((resolve) => server.close(resolve));
    customService.close();
  }
});
