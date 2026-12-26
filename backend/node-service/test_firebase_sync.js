'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  FCM_WEATHER_ALERTS_TOPIC,
  FCM_DAILY_UPDATES_TOPIC,
  sanitizeSafeId,
  sanitizeHttpUrl,
} = require('./firebase_news_weather_sync');
const {
  FIREBASE_PROJECT_ID,
  FIREBASE_DATABASE_ID,
  FCM_WEATHER_TOPIC,
  formatNewsForFirestore,
  formatWeatherSnapshotForFirestore,
  formatWeatherAlertsForFirestore,
  createFirebaseNewsWeatherSyncService,
  createMongoDataStore,
  createServer,
} = require('./server');

async function startServerOnEphemeralPort(server) {
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const address = server.address();
  return `http://127.0.0.1:${address.port}`;
}

test('sanitizeSafeId and sanitizeHttpUrl enforce Firestore ID and safe URL rules', () => {
  assert.equal(sanitizeSafeId('news/chandipur?id=1#top'), 'news_chandipur_id=1_top'.replace(/=/g, '_'));
  assert.equal(sanitizeHttpUrl('https://odishabytes.com/balasore-news'), 'https://odishabytes.com/balasore-news');
  assert.equal(sanitizeHttpUrl('javascript:alert(1)'), null);
  assert.equal(sanitizeHttpUrl('file:///etc/passwd'), null);
});

test('Firestore mappers enforce schema fields for news, weather_snapshots, and weather_alerts', () => {
  const nowMs = Date.UTC(2026, 6, 15, 10, 0, 0);
  const newsDoc = formatNewsForFirestore(
    {
      id: 'bls-art-101',
      title: 'Chandipur coastal road upgraded ahead of monsoon season',
      summary: 'PWD completes drainage and solar lamp installation.',
      category: 'Tourism',
      source: 'OdishaBytes',
      imageUrl: 'javascript:evil()',
      isBreaking: true,
      publishedAt: '2026-07-15T09:30:00Z',
    },
    nowMs
  );
  assert.equal(newsDoc.id, 'bls-art-101');
  assert.equal(newsDoc.imageUrl, null);
  assert.equal(newsDoc.isBreaking, true);
  assert.equal(newsDoc.category, 'Tourism');

  const weatherSample = {
    location: 'Balasore, Odisha',
    provider: 'OpenWeatherMap API',
    temperatureC: 31.4,
    feelsLikeC: 36.2,
    humidityPercent: 84,
    windSpeedKmh: 58.5,
    rainfall1hMm: 22.0,
    rainfall3hMm: 48.0,
    weatherCode: 202,
    condition: 'Thunderstorm & Heavy Coastal Rain',
    alert: {
      isSevere: true,
      level: 'CRITICAL',
      category: 'CYCLONE_SQUALL',
      title: 'Severe Coastal Squall Warning for Balasore',
      advisory: 'Wind gusts up to 65 km/h along Chandipur and Balaramgadi.',
      officialAlerts: [
        {
          id: 'imd_bls_01',
          event: 'Heavy Rain & Thunderstorm',
          severity: 'WARNING',
          title: 'IMD Yellow/Orange Warning for Balasore District',
          message: 'Heavy rainfall expected across Remuna and Nilagiri.',
          senderName: 'IMD Bhubaneswar',
        },
      ],
    },
  };

  const snapshot = formatWeatherSnapshotForFirestore(weatherSample, nowMs);
  assert.equal(snapshot.regionCode, 'BALASORE_ODISHA');
  assert.equal(snapshot.floodRiskLevel, 'DANGER');
  assert.equal(snapshot.humidityPct, 84);

  const alerts = formatWeatherAlertsForFirestore(weatherSample, nowMs);
  assert.equal(alerts.length, 2);
  assert.equal(alerts[0].eventType, 'CYCLONE');
  assert.equal(alerts[0].severity, 'EMERGENCY');
  assert.equal(alerts[1].eventType, 'THUNDERSTORM');
  assert.equal(alerts[1].severity, 'WARNING');
});

test('createFirebaseNewsWeatherSyncService syncs NewsAPI + OpenWeatherMap to MongoDB, Firestore, and FCM', async () => {
  const firestoreWrites = [];
  const fcmSent = [];

  const mockFirestore = {
    collection(name) {
      return {
        doc(docId) {
          return {
            async set(data, opts) {
              firestoreWrites.push({ collection: name, docId, data, opts });
            },
          };
        },
      };
    },
  };
  const mockMessaging = {
    async send(message) {
      fcmSent.push(message);
      return 'fcm-msg-balasore-001';
    },
  };

  const mongoStore = createMongoDataStore({ dbPath: ':memory:' });
  const syncService = createFirebaseNewsWeatherSyncService({
    dbPath: ':memory:',
    mongoStore,
    firestoreClient: mockFirestore,
    messagingClient: mockMessaging,
    newsFetcher: async () => ({
      provider: 'NewsAPI.org + Balasore RSS',
      articles: [
        {
          id: 'bls-sync-1',
          title: 'Balasore Collector inspects Subarnarekha embankments before heavy rain',
          summary: 'District administration activates 24x7 flood control room.',
          category: 'Weather',
          source: 'NewsAPI / Sambad',
          isBreaking: true,
          publishedAt: new Date().toISOString(),
        },
      ],
    }),
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      provider: 'OpenWeatherMap API',
      temperatureC: 28.5,
      feelsLikeC: 33.0,
      humidityPercent: 89,
      windSpeedKmh: 52.0,
      rainfall1hMm: 18.0,
      rainfall3hMm: 39.0,
      weatherCode: 502,
      condition: 'Heavy Intensity Rain',
      alert: {
        isSevere: true,
        level: 'WARNING',
        category: 'HEAVY_RAIN',
        title: 'Heavy Rainfall & Gusty Wind Warning — Balasore',
        advisory: 'Avoid coastal roads and low-lying Budhabalanga crossings.',
      },
    }),
  });

  try {
    const run = await syncService.runSyncCycle({ trigger: 'UNIT_TEST' });
    assert.equal(run.status, 'SUCCESS');
    assert.equal(run.firebaseProjectId, FIREBASE_PROJECT_ID);
    assert.equal(run.firestoreDatabaseId, FIREBASE_DATABASE_ID);
    assert.equal(run.newsSyncedCount, 1);
    assert.equal(run.newsRemoteWrites, 1);
    assert.equal(run.snapshotRemoteWrote, true);
    assert.equal(run.alertsRemoteWrites, 1);
    assert.equal(run.fcmBroadcastSent, true);
    assert.equal(run.fcmMessageId, 'fcm-msg-balasore-001');

    assert.equal(firestoreWrites.length, 3);
    assert.deepEqual(
      firestoreWrites.map((w) => w.collection).sort(),
      ['news', 'weather_alerts', 'weather_snapshots']
    );
    assert.equal(fcmSent.length, 2);
    assert.deepEqual(
      fcmSent.map((m) => m.topic).sort(),
      [FCM_WEATHER_ALERTS_TOPIC, FCM_WEATHER_TOPIC].sort()
    );

    const dailyRun = await syncService.runSyncCycle({
      trigger: 'DAILY_CRON_TEST',
      sendDailyDigestPush: true,
    });
    assert.equal(dailyRun.dailyDigestSent, true);
    assert.equal(dailyRun.dailyDigestMessageId, 'fcm-msg-balasore-001');
    const dailyMsg = fcmSent.find((m) => m.topic === FCM_DAILY_UPDATES_TOPIC);
    assert.ok(dailyMsg, 'Expected daily briefing push to balasore_daily_updates');
    assert.equal(dailyMsg.data.type, 'DAILY_UPDATE');

    const mongoNews = mongoStore.queryStoredNews({ limit: 10 });
    assert.equal(mongoNews.articles.length, 1);
    const mongoAlerts = mongoStore.listStoredWeatherAlerts({ limit: 10 });
    assert.equal(mongoAlerts.alerts.length, 2);

    const syncedData = syncService.getSyncedData();
    assert.equal(syncedData.collections.news.length, 1);
    assert.equal(syncedData.collections.weatherAlerts.length, 1);
    assert.equal(syncedData.collections.weatherSnapshot.floodRiskLevel, 'WARNING');
  } finally {
    syncService.close();
    mongoStore.close();
  }
});

test('HTTP endpoints expose /api/firebase/sync/* and /api/news/stored routes cleanly', async () => {
  const server = createServer({
    newsFetcher: async () => ({
      provider: 'NewsAPI + Balasore Scraper',
      articles: [
        {
          id: 'http-bls-1',
          title: 'Balasore Railway Station modernization phase 2 opens',
          summary: 'New foot overbridge and passenger concourse inaugurated.',
          category: 'Local News',
          source: 'OrissaPOST',
          isBreaking: false,
          publishedAt: new Date().toISOString(),
        },
      ],
    }),
    weatherFetcher: async () => ({
      location: 'Balasore, Odisha',
      provider: 'OpenWeatherMap Live API',
      temperatureC: 30.2,
      feelsLikeC: 34.1,
      humidityPercent: 75,
      windSpeedKmh: 16.0,
      rainfall1hMm: 0.4,
      condition: 'Scattered Clouds',
      alert: { isSevere: false, level: 'NORMAL', title: 'Clear Coastal Conditions', advisory: 'Safe travel.' },
    }),
  });

  try {
    const baseUrl = await startServerOnEphemeralPort(server);

    const runRes = await fetch(`${baseUrl}/api/firebase/sync/run`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ trigger: 'HTTP_TEST' }),
    });
    assert.equal(runRes.status, 200);
    const runBody = await runRes.json();
    assert.equal(runBody.executed, true);
    assert.equal(runBody.run.newsSyncedCount, 1);
    assert.equal(runBody.run.snapshotSynced, true);

    const statusRes = await fetch(`${baseUrl}/api/firebase/sync/status`);
    assert.equal(statusRes.status, 200);
    const statusBody = await statusRes.json();
    assert.equal(statusBody.firebaseProjectId, FIREBASE_PROJECT_ID);
    assert.equal(statusBody.storedCounts.newsDocuments, 1);

    const dataRes = await fetch(`${baseUrl}/api/firebase/synced-data`);
    assert.equal(dataRes.status, 200);
    const dataBody = await dataRes.json();
    assert.equal(dataBody.collections.news.length, 1);
    assert.equal(dataBody.collections.weatherSnapshot.regionCode, 'BALASORE_ODISHA');

    const storedNewsRes = await fetch(`${baseUrl}/api/news/stored`);
    assert.equal(storedNewsRes.status, 200);
    const storedNews = await storedNewsRes.json();
    assert.equal(storedNews.collection, 'NewsArticles');
    assert.equal(storedNews.articles.length, 1);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
