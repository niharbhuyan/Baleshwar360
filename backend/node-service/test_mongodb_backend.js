'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  createMongoDataStore,
  normalizeOwmOfficialAlerts,
  fetchOpenWeatherMapBalasore,
  registerMongooseModels,
  TOURISM_HOTSPOTS_MONGO_SCHEMA,
  NEWS_ARTICLES_MONGO_SCHEMA,
  WEATHER_ALERTS_MONGO_SCHEMA,
  createServer,
} = require('./server');

test('MongoDB store persists Balasore news articles and syncs via Mongoose models when MONGODB_URI is set', async () => {
  const registeredSchemas = [];
  const upsertedDocs = [];

  class FakeSchema {
    constructor(definition, options) {
      this.definition = definition;
      this.options = options;
      this.indexes = [];
    }
    index(spec) {
      this.indexes.push(spec);
    }
  }
  FakeSchema.Types = { Mixed: 'Mixed' };

  const fakeMongoose = {
    Schema: FakeSchema,
    connection: { readyState: 0 },
    models: {},
    connectCalledWith: null,
    async connect(uri) {
      this.connectCalledWith = uri;
      this.connection.readyState = 1;
    },
    model(name, schema) {
      registeredSchemas.push({ name, collection: schema.options?.collection });
      const createdModel = {
        modelName: name,
        schema,
        async updateOne(filter, update) {
          upsertedDocs.push({ name, filter, doc: update.$set });
          return { acknowledged: true };
        },
      };
      this.models[name] = createdModel;
      return createdModel;
    },
  };

  const models = registerMongooseModels(fakeMongoose);
  assert.ok(models.TourismHotspot && models.NewsArticle && models.WeatherAlert && models.DailyNewsWeatherUpdate);

  const store = createMongoDataStore({
    dbPath: ':memory:',
    mongoUri: 'mongodb+srv://demo-cluster.example.net/baleshwar360',
    mongooseDriver: fakeMongoose,
  });

  try {
    const newsResult = await store.upsertNewsArticles([
      {
        id: 'bls_rss_1',
        title: 'Balasore Coastal Erosion Protection Wall Approved at Chandipur',
        summary: 'Odisha water resources department clears coastal embankment plan near Chandipur.',
        source: 'Sambad English',
        url: 'https://sambadenglish.com/chandipur-embankment',
        category: 'Local News',
        region: 'CHANDIPUR',
        isBreaking: false,
        ingestionMethod: 'RSS',
        publishedAt: '2026-11-30T06:00:00Z',
      },
      {
        id: 'bls_rss_2',
        title: 'Heavy Rainfall Alert Issued for Balasore and Bhograi Blocks',
        summary: 'IMD warns of 40mm/hr rain spells across Subarnarekha basin.',
        source: 'OdishaTV',
        url: 'https://odishatv.in/balasore-rain-alert',
        category: 'Weather',
        region: 'BHOGRAI',
        isBreaking: true,
        ingestionMethod: 'RSS',
        publishedAt: '2026-11-30T07:00:00Z',
      },
    ]);

    assert.equal(newsResult.collection, 'NewsArticles');
    assert.equal(newsResult.upsertedCount, 2);
    assert.equal(newsResult.totalStored, 2);
    assert.equal(fakeMongoose.connectCalledWith, 'mongodb+srv://demo-cluster.example.net/baleshwar360');
    assert.equal(upsertedDocs.filter((d) => d.name === 'NewsArticle').length, 2);

    const weatherFilter = store.queryStoredNews({ category: 'WEATHER' });
    assert.equal(weatherFilter.count, 1);
    assert.equal(weatherFilter.articles[0].id, 'bls_rss_2');

    const alertDoc = await store.upsertWeatherAlert({
      id: 'walt_balasore_1',
      location: 'Balasore, Odisha',
      severity: 'CRITICAL',
      category: 'SEVERE_WEATHER',
      title: 'Coastal Squall Warning',
      message: 'Wind speed 64 km/h near Chandipur coast.',
      temperatureC: 27.5,
      windSpeedKmh: 64,
    });
    assert.equal(alertDoc.collection, 'WeatherAlerts');
    assert.equal(upsertedDocs.filter((d) => d.name === 'WeatherAlert').length, 1);
    assert.equal(store.listStoredWeatherAlerts({ severity: 'CRITICAL' }).count, 1);
  } finally {
    store.close();
  }
});

test('OpenWeatherMap module normalizes OneCall official IMD alerts alongside 2.5 current/forecast warnings', async () => {
  const normalized = normalizeOwmOfficialAlerts([
    {
      sender_name: 'IMD Bhubaneswar',
      event: 'Orange Alert: Heavy Thunderstorm & Squall',
      start: 1796000000,
      end: 1796021600,
      description: 'Thunderstorm accompanied with gusty wind 50-60 kmph likely over Balasore district.',
      tags: ['Thunderstorm', 'Wind'],
    },
  ]);
  assert.equal(normalized.length, 1);
  assert.equal(normalized[0].severity, 'URGENT');
  assert.equal(normalized[0].category, 'SEVERE_WEATHER');
  assert.equal(normalized[0].senderName, 'IMD Bhubaneswar');

  const owmPayload = await fetchOpenWeatherMapBalasore({
    apiKey: 'test-owm-key-abc',
    fetchImpl: async (url) => {
      if (url.includes('/data/2.5/weather')) {
        return {
          ok: true,
          json: async () => ({
            name: 'Balasore',
            main: { temp: 30.1, feels_like: 34.0, humidity: 82, pressure: 1005 },
            wind: { speed: 6.0, deg: 140 },
            weather: [{ id: 802, description: 'scattered clouds' }],
          }),
        };
      }
      if (url.includes('/data/2.5/forecast')) {
        return { ok: true, json: async () => ({ list: [] }) };
      }
      if (url.includes('/data/3.0/onecall')) {
        return {
          ok: true,
          json: async () => ({
            alerts: [
              {
                sender_name: 'IMD Bhubaneswar',
                event: 'Cyclone Red Alert for Balasore Coast',
                start: 1796000000,
                end: 1796040000,
                description: 'Evacuate low-lying Chandipur coastal wards immediately.',
              },
            ],
          }),
        };
      }
      return { ok: false, status: 404 };
    },
  });

  assert.equal(owmPayload.alert.isSevere, true);
  assert.equal(owmPayload.alert.level, 'CRITICAL');
  assert.equal(owmPayload.alert.category, 'SEVERE_WEATHER');
  assert.equal(owmPayload.alert.officialAlerts.length, 1);
});

test('HTTP server serves /api/news, /api/news/stored, /api/news/refresh, /api/weather/alerts, /api/tourism, and /api/tourism/schema', async () => {
  let newsPulls = 0;
  const server = createServer({
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      coordinates: { lat: 21.4934, lon: 86.9135 },
      provider: 'OpenWeatherMap Live API',
      temperatureC: 28.4,
      feelsLikeC: 31.8,
      humidityPercent: 89,
      windSpeedKmh: 52.0,
      rainfall1hMm: 24.5,
      weatherCode: 82,
      owmWeatherId: 502,
      condition: 'Heavy Intensity Rain',
      alert: {
        isSevere: true,
        level: 'WARNING',
        category: 'HEAVY_RAINFALL',
        title: 'Heavy Rainfall Warning for Balasore',
        advisory: '24.5 mm/h rain detected near Chandipur and Balasore town.',
        officialAlerts: [
          {
            id: 'owm_official_0',
            sourceType: 'OWM_OFFICIAL_ALERT',
            senderName: 'IMD Odisha',
            event: 'Coastal Rain Watch',
            severity: 'WARNING',
            category: 'HEAVY_RAINFALL',
            title: 'Coastal Rain Watch',
            advisory: 'IMD watches North Odisha coast.',
          },
        ],
      },
      fetchedAt: '2026-11-30T08:00:00Z',
    }),
    newsFetcher: async () => {
      newsPulls += 1;
      return {
        provider: 'Balasore RSS',
        count: 2,
        articles: [
          {
            id: `news_bls_${newsPulls}_a`,
            title: 'Balasore Town Smart LED Streetlight Upgrade Completed',
            summary: 'Municipal wards along Station Square get new LED corridors.',
            source: 'Sambad English',
            url: 'https://sambadenglish.com/bls-led',
            category: 'Local News',
            publishedAt: '2026-11-30T07:30:00Z',
            ingestionMethod: 'RSS',
          },
          {
            id: `news_bls_${newsPulls}_b`,
            title: 'Kuldiha Sanctuary Winter Nature Trail Opens for Tourists',
            summary: 'Eco-tourism bookings open in Nilagiri range.',
            source: 'Pragativadi',
            url: 'https://pragativadi.com/kuldiha-winter',
            category: 'Tourism',
            publishedAt: '2026-11-30T06:45:00Z',
            ingestionMethod: 'RSS',
          },
        ],
        fetchedAt: '2026-11-30T08:00:00Z',
      };
    },
  });

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. News endpoints persist to NewsArticles & query back cleanly
    const newsRes = await fetch(`${baseUrl}/api/news?category=TOURISM`);
    assert.equal(newsRes.status, 200);
    const newsJson = await newsRes.json();
    assert.equal(newsJson.collection, 'NewsArticles');
    assert.equal(newsJson.totalStored, 2);
    assert.equal(newsJson.count, 1);
    assert.equal(newsJson.articles[0].category, 'Tourism');

    const refreshNewsRes = await fetch(`${baseUrl}/api/news/refresh`, { method: 'POST' });
    assert.equal(refreshNewsRes.status, 200);
    const refreshNewsJson = await refreshNewsRes.json();
    assert.equal(refreshNewsJson.refreshed, true);
    assert.equal(refreshNewsJson.upsertedCount, 2);

    const storedNewsRes = await fetch(`${baseUrl}/api/news/stored?q=Kuldiha`);
    assert.equal(storedNewsRes.status, 200);
    const storedNewsJson = await storedNewsRes.json();
    assert.equal(storedNewsJson.collection, 'NewsArticles');
    assert.ok(storedNewsJson.count >= 1);

    // 2. OpenWeatherMap Live Weather Alerts endpoint
    const weatherAlertsRes = await fetch(`${baseUrl}/api/weather/alerts`);
    assert.equal(weatherAlertsRes.status, 200);
    const weatherAlertsJson = await weatherAlertsRes.json();
    assert.equal(weatherAlertsJson.activeAlert.isSevere, true);
    assert.equal(weatherAlertsJson.activeAlert.category, 'HEAVY_RAINFALL');
    assert.equal(weatherAlertsJson.officialAlerts.length, 1);
    assert.ok(weatherAlertsJson.totalStoredAlerts >= 1);

    const checkAlertsRes = await fetch(`${baseUrl}/api/weather/alerts/check`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ forceNotify: true }),
    });
    assert.equal(checkAlertsRes.status, 200);
    const checkAlertsJson = await checkAlertsRes.json();
    assert.equal(checkAlertsJson.dispatched, true);
    assert.equal(checkAlertsJson.collection, 'WeatherAlerts');

    // 3. Tourism schema, categories & categorized hotspots with descriptions + image URLs
    const schemaRes = await fetch(`${baseUrl}/api/tourism/schema`);
    assert.equal(schemaRes.status, 200);
    const schemaJson = await schemaRes.json();
    assert.equal(schemaJson.collection, 'TourismHotspots');
    assert.ok(schemaJson.schema.jsonSchemaValidator.$jsonSchema.properties.imageUrl);
    assert.ok(schemaJson.schema.jsonSchemaValidator.$jsonSchema.properties.category);
    assert.ok(schemaJson.categories.some((c) => c.id === 'BEACH'));

    const catsRes = await fetch(`${baseUrl}/api/tourism/categories`);
    assert.equal(catsRes.status, 200);
    const catsJson = await catsRes.json();
    assert.ok(catsJson.totalHotspots >= 10);

    const tourismRes = await fetch(`${baseUrl}/api/tourism`);
    assert.equal(tourismRes.status, 200);
    const tourismJson = await tourismRes.json();
    assert.equal(tourismJson.collection, 'TourismHotspots');
    assert.ok(Array.isArray(tourismJson.groupedByCategory.BEACH) && tourismJson.groupedByCategory.BEACH.length >= 2);
    for (const spot of tourismJson.hotspots) {
      assert.ok(spot.shortDescription && spot.shortDescription.length > 5);
      assert.ok(spot.imageUrl && spot.imageUrl.length > 5);
    }

    // 4. Hosted Privacy Policy route (/privacy and /privacy-policy)
    const privacyRes = await fetch(`${baseUrl}/privacy`);
    assert.equal(privacyRes.status, 200);
    assert.match(privacyRes.headers.get('content-type') || '', /text\/html/i);
    const privacyHtml = await privacyRes.text();
    assert.ok(privacyHtml.includes('Privacy Policy for Baleshwar 360'));
    assert.ok(privacyHtml.includes('com.niharsales.baleshwar360'));

    const privacyAliasRes = await fetch(`${baseUrl}/privacy-policy`);
    assert.equal(privacyAliasRes.status, 200);

    // 4b. Hosted AdMob /app-ads.txt verification route (GET & HEAD)
    const appAdsRes = await fetch(`${baseUrl}/app-ads.txt`);
    assert.equal(appAdsRes.status, 200);
    assert.match(appAdsRes.headers.get('content-type') || '', /text\/plain/i);
    const appAdsText = (await appAdsRes.text()).trim();
    assert.equal(appAdsText, 'google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0');

    const appAdsHeadRes = await fetch(`${baseUrl}/app-ads.txt`, { method: 'HEAD' });
    assert.equal(appAdsHeadRes.status, 200);

    // 5. Hourly MongoDB Data Pipeline status & trigger endpoints (/api/pipeline/hourly & /api/pipeline/hourly/run)
    const pipelineStatusRes = await fetch(`${baseUrl}/api/pipeline/hourly`);
    assert.equal(pipelineStatusRes.status, 200);
    const pipelineStatusJson = await pipelineStatusRes.json();
    assert.equal(pipelineStatusJson.pipeline, 'balasore-hourly-mongodb-sync-pipeline');
    assert.equal(pipelineStatusJson.intervalMinutes, 60);

    const pipelineRunRes = await fetch(`${baseUrl}/api/pipeline/hourly/run`, { method: 'POST' });
    assert.equal(pipelineRunRes.status, 200);
    const pipelineRunJson = await pipelineRunRes.json();
    assert.equal(pipelineRunJson.executed, true);
    assert.equal(pipelineRunJson.run.status, 'SUCCESS');
    assert.equal(pipelineRunJson.run.newsUpserted, 2);
    assert.ok(pipelineRunJson.run.alertsUpserted >= 1);

    // 6. Regional Balasore News Sources catalog & Daily Curated News MongoDB pipeline (/api/news/sources & /api/news/curated/daily)
    const sourcesRes = await fetch(`${baseUrl}/api/news/sources`);
    assert.equal(sourcesRes.status, 200);
    const sourcesJson = await sourcesRes.json();
    assert.ok(sourcesJson.totalRegionalSources >= 8);
    assert.ok(sourcesJson.sources.some((s) => s.id === 'sambad_odisha_rss' && s.reliabilityTier === 'TIER_1_REGIONAL_DAILY'));
    assert.ok(sourcesJson.sources.some((s) => s.id === 'pragativadi_odisha_rss'));
    assert.ok(sourcesJson.sources.some((s) => s.id === 'orissapost_odisha_rss'));
    assert.ok(sourcesJson.sources.some((s) => s.id === 'odishatv_balasore_html' && s.type === 'HTML'));
    assert.ok(sourcesJson.sources.some((s) => s.id === 'kalingatv_balasore_html' && s.type === 'HTML'));

    const curatedGetRes = await fetch(`${baseUrl}/api/news/curated/daily`);
    assert.equal(curatedGetRes.status, 200);
    const curatedGetJson = await curatedGetRes.json();
    assert.equal(curatedGetJson.collection, 'NewsArticles');
    assert.equal(curatedGetJson.curatedCount, 2);
    assert.ok(curatedGetJson.articles.every((a) => a.isCurated === true && a.curationScore >= 60));

    const curatedRunRes = await fetch(`${baseUrl}/api/news/curated/daily/run`, { method: 'POST' });
    assert.equal(curatedRunRes.status, 200);
    const curatedRunJson = await curatedRunRes.json();
    assert.equal(curatedRunJson.executed, true);
    assert.equal(curatedRunJson.trigger, 'MANUAL_DAILY_CURATION_TRIGGER');
    assert.equal(curatedRunJson.upsertedCount, 2);
    assert.ok(curatedRunJson.totalStoredInMongo >= 2);

    assert.ok(TOURISM_HOTSPOTS_MONGO_SCHEMA && NEWS_ARTICLES_MONGO_SCHEMA && WEATHER_ALERTS_MONGO_SCHEMA);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

