'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  parseRssFeedXmlSafe,
  parseOpenWeatherMapPayload,
  organizeDailyUpdatePayload,
  sanitizePublicHttpUrl,
} = require('./data_parser');
const {
  getIstDateKey,
  computeNextDailyRunIso,
  createDailyUpdateService,
} = require('./daily_scheduler');
const { createServer } = require('./server');

test('parseRssFeedXmlSafe parses RSS items, extracts media, classifies sections & sub-regions, and deduplicates', () => {
  const sampleRss = `<?xml version="1.0" encoding="UTF-8"?>
  <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
    <channel>
      <title>Balasore Local Feed</title>
      <item>
        <title><![CDATA[Red Alert: Heavy Rainfall Warning Issued for Chandipur and Balasore Coast]]></title>
        <link>https://news.example.org/balasore/chandipur-rain</link>
        <description><![CDATA[<p>IMD predicts intense rainfall over <b>Chandipur</b>.<script>alert(1)</script></p>]]></description>
        <pubDate>Sun, 29 Nov 2026 03:00:00 GMT</pubDate>
        <source>Sambad English</source>
        <media:thumbnail url="https://cdn.example.org/images/chandipur.jpg" />
      </item>
      <item>
        <title>Red Alert: Heavy Rainfall Warning Issued for Chandipur and Balasore Coast</title>
        <link>https://news.example.org/duplicate</link>
        <description>Duplicate entry should be removed</description>
        <pubDate>Sun, 29 Nov 2026 02:30:00 GMT</pubDate>
      </item>
      <item>
        <title>Khirachora Gopinatha Temple Festival Draws Devotees in Remuna</title>
        <link>https://news.example.org/balasore/remuna-festival</link>
        <description>Thousands gathered in Remuna for the annual heritage festival.</description>
        <pubDate>Sun, 29 Nov 2026 01:00:00 GMT</pubDate>
      </item>
      <item>
        <title>Balasore District Cricket Tournament Begins at FM Stadium</title>
        <link>javascript:alert('xss')</link>
        <description>Inter-block cricket league kicked off in Balasore Sadar.</description>
        <pubDate>Sat, 28 Nov 2026 15:00:00 GMT</pubDate>
      </item>
    </channel>
  </rss>`;

  const parsed = parseRssFeedXmlSafe(sampleRss, { sourceId: 'test_rss' });
  assert.equal(parsed.length, 3);

  const weatherItem = parsed.find((i) => i.category === 'Weather');
  assert.ok(weatherItem);
  assert.equal(weatherItem.region, 'CHANDIPUR');
  assert.equal(weatherItem.isBreaking, true);
  assert.equal(weatherItem.imageUrl, 'https://cdn.example.org/images/chandipur.jpg');
  assert.ok(!weatherItem.summary.includes('script'));
  assert.ok(!weatherItem.summary.includes('alert(1)'));

  const tourismItem = parsed.find((i) => i.category === 'Tourism');
  assert.ok(tourismItem);
  assert.equal(tourismItem.region, 'REMUNA');

  const sportsItem = parsed.find((i) => i.category === 'Sports');
  assert.ok(sportsItem);
  assert.equal(sportsItem.url, ''); // javascript: URL rejected
});

test('parseRssFeedXmlSafe rejects XXE DOCTYPE/ENTITY payloads and blocks private/loopback URLs', () => {
  const xxeXml = `<?xml version="1.0"?>
  <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
  <rss><channel><item><title>&xxe; Balasore news</title></item></channel></rss>`;

  assert.throws(() => parseRssFeedXmlSafe(xxeXml), /DOCTYPE or ENTITY/i);
  assert.equal(sanitizePublicHttpUrl('http://127.0.0.1:8080/admin'), '');
  assert.equal(sanitizePublicHttpUrl('http://169.254.169.254/latest/meta-data/'), '');
  assert.equal(sanitizePublicHttpUrl('https://localhost/secret'), '');
  assert.equal(sanitizePublicHttpUrl('https://odishatv.in/news/balasore'), 'https://odishatv.in/news/balasore');
});

test('parseOpenWeatherMapPayload normalizes raw OpenWeatherMap 2.5 current + 5-day forecast', () => {
  const owmCurrent = {
    name: 'Balasore',
    coord: { lat: 21.4934, lon: 86.9135 },
    main: { temp: 31.4, feels_like: 36.2, temp_max: 33.0, temp_min: 26.5, humidity: 84, pressure: 1004 },
    wind: { speed: 12.5, gust: 18.0, deg: 145 },
    rain: { '1h': 22.4 },
    weather: [{ id: 502, main: 'Rain', description: 'heavy intensity rain' }],
    sys: { sunrise: 1764376200, sunset: 1764415800 },
  };
  const owmForecast = {
    list: [
      {
        dt: 1764396000,
        dt_txt: '2026-11-29 06:00:00',
        main: { temp: 31.0, temp_max: 32.5, temp_min: 27.0, humidity: 82 },
        wind: { speed: 10.0, deg: 140 },
        pop: 0.85,
        rain: { '3h': 18.0 },
        weather: [{ id: 502, description: 'heavy intensity rain' }],
      },
      {
        dt: 1764482400,
        dt_txt: '2026-11-30 06:00:00',
        main: { temp: 29.0, temp_max: 30.2, temp_min: 24.8, humidity: 72 },
        wind: { speed: 5.0, deg: 120 },
        pop: 0.25,
        weather: [{ id: 801, description: 'few clouds' }],
      },
    ],
  };

  const digest = parseOpenWeatherMapPayload(owmCurrent, owmForecast);
  assert.equal(digest.location, 'Balasore, Odisha');
  assert.equal(digest.provider, 'OpenWeatherMap Live API');
  assert.equal(digest.temperatureC, 31.4);
  assert.equal(digest.windSpeedKmh, 45);
  assert.equal(digest.windDirectionCardinal, 'SE');
  assert.equal(digest.alert.isSevere, true);
  assert.equal(digest.alert.category, 'HEAVY_RAINFALL');
  assert.equal(digest.dailyForecast.length, 2);
  assert.ok(digest.sunriseIst && digest.sunriseIst.endsWith('IST'));
  assert.ok(digest.sunsetIst && digest.sunsetIst.endsWith('IST'));
});

test('organizeDailyUpdatePayload categorizes, deduplicates, and computes section & region summaries', () => {
  const brief = organizeDailyUpdatePayload({
    dateKey: '2026-11-29',
    weather: {
      location: 'Balasore, Odisha',
      provider: 'OpenWeatherMap Live API',
      temperatureC: 30.5,
      humidityPercent: 76,
      windSpeedKmh: 16,
      windDirectionDeg: 135,
      condition: 'Partly Cloudy',
      weatherCode: 2,
    },
    articles: [
      {
        title: 'Chandipur Beach Coastal Cleanliness Drive by Local Volunteers',
        summary: 'Community volunteers cleaned 4 km of Chandipur beach.',
        source: 'Sambad English',
        url: 'https://sambadenglish.com/chandipur-clean',
        publishedAt: '2026-11-29T04:00:00Z',
      },
      {
        title: 'Breaking: Cyclone Preparedness Mock Drill Held Across Balasore Coast',
        summary: 'ODRAF teams conducted emergency drills.',
        source: 'OdishaTV',
        url: 'https://odishatv.in/balasore-drill',
        publishedAt: '2026-11-29T03:00:00Z',
      },
    ],
  });

  assert.equal(brief.dateKey, '2026-11-29');
  assert.equal(brief.news.totalCount, 2);
  assert.equal(brief.news.breakingCount, 1);
  assert.equal(brief.news.articles[0].isBreaking, true); // breaking prioritized first
  assert.equal(brief.news.sectionCounts.ALL, 2);
  assert.ok(brief.digestHeadline.includes('30.5°C'));
});

test('Daily update service and HTTP API endpoints persist, serve, and refresh daily snapshots', async () => {
  const next = computeNextDailyRunIso(6, 0, new Date('2026-11-29T00:00:00Z'));
  assert.ok(next.delayMs > 0);
  assert.equal(getIstDateKey(new Date('2026-11-29T05:00:00Z')), '2026-11-29');

  let syncCounter = 0;
  const mockWeatherFetcher = async () => ({
    location: 'Balasore, Odisha',
    provider: 'OpenWeatherMap Live API',
    temperatureC: 29.5 + syncCounter,
    feelsLikeC: 32.0,
    humidityPercent: 72,
    windSpeedKmh: 14.2,
    windDirectionDeg: 135,
    windDirectionCardinal: 'SE',
    condition: 'Partly Cloudy',
    weatherCode: 2,
    dailyForecast: [],
    fetchedAt: new Date().toISOString(),
  });
  const mockNewsFetcher = async () => ({
    provider: 'Balasore RSS',
    sources: [{ id: 'google_news_balasore_rss', type: 'RSS', ok: true, count: 2 }],
    articles: [
      {
        id: 'n1',
        title: 'Balasore Municipality Launches Smart Drainage Upgrade in Town Wards',
        summary: 'Civic infrastructure work underway near Station Square.',
        source: 'Sambad English',
        url: 'https://sambadenglish.com/balasore-drainage',
        publishedAt: new Date().toISOString(),
        category: 'Local News',
      },
      {
        id: 'n2',
        title: 'Kuldiha Wildlife Sanctuary Reopens Eco-Tourism Trails for Winter',
        summary: 'Visitors can book guided jungle safaris in Nilagiri.',
        source: 'Pragativadi',
        url: 'https://pragativadi.com/kuldiha-reopens',
        publishedAt: new Date().toISOString(),
        category: 'Tourism',
      },
    ],
  });

  const dailyService = createDailyUpdateService({
    dbPath: ':memory:',
    weatherFetcher: async () => {
      syncCounter += 1;
      return mockWeatherFetcher();
    },
    newsFetcher: mockNewsFetcher,
  });

  const server = createServer({
    weatherFetcher: mockWeatherFetcher,
    newsFetcher: mockNewsFetcher,
    dailyUpdateService: dailyService,
  });

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // Initial GET /api/daily-updates auto-populates today's parsed snapshot
    const initialRes = await fetch(`${baseUrl}/api/daily-updates`);
    assert.equal(initialRes.status, 200);
    const initialBody = await initialRes.json();
    assert.equal(initialBody.city, 'Balasore, Odisha');
    assert.equal(initialBody.weather.temperatureC, 30.5);
    assert.equal(initialBody.news.totalCount, 2);
    assert.ok(initialBody.news.groupedBySection.Tourism.length === 1);
    assert.ok(initialBody.scheduler.nextScheduledAt);

    // History endpoint returns stored snapshot
    const histRes = await fetch(`${baseUrl}/api/daily-updates/history?limit=7`);
    assert.equal(histRes.status, 200);
    const histBody = await histRes.json();
    assert.equal(histBody.count, 1);

    // POST /api/daily-updates/refresh triggers fresh fetch & re-parse
    const refreshRes = await fetch(`${baseUrl}/api/daily-updates/refresh`, { method: 'POST' });
    assert.equal(refreshRes.status, 200);
    const refreshBody = await refreshRes.json();
    assert.equal(refreshBody.refreshed, true);
    assert.equal(refreshBody.trigger, 'MANUAL_REFRESH');
    assert.equal(refreshBody.weather.temperatureC, 31.5);

    // Verify normalized balasore_tourist_images gallery hydration via Tourism API
    const spotRes = await fetch(`${baseUrl}/api/tourism/locations/chandipur_beach`);
    assert.equal(spotRes.status, 200);
    const spotBody = await spotRes.json();
    assert.equal(spotBody.location.id, 'chandipur_beach');
    assert.ok(Array.isArray(spotBody.location.images) && spotBody.location.images.length >= 2);
    assert.equal(spotBody.location.images[0].isPrimary, true);
    assert.ok(spotBody.location.imageUrl.includes('img_chandipur_beach.jpg'));
  } finally {
    await new Promise((resolve) => server.close(resolve));
    dailyService.close();
  }
});
