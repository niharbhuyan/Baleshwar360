'use strict';

/**
 * Standalone Daily Cron Job Runner for Balasore 360 (Node.js Backend).
 *
 * Fetches real-time Balasore weather (OpenWeatherMap with automatic Open-Meteo failover)
 * and Balasore local news (NewsAPI + Odisha regional RSS/HTML sources), persists snapshots
 * and audit logs into SQLite/MongoDB, and evaluates severe weather alerts.
 *
 * Usage:
 *   node backend/node-service/run_daily_cron.js --run-once
 *   node backend/node-service/run_daily_cron.js --status
 *   node backend/node-service/run_daily_cron.js --daemon
 */

const fs = require('node:fs');
const path = require('node:path');
const {
  fetchLiveBalasoreWeather,
  fetchLiveBalasoreNews,
  createWeatherAlertService,
  createMongoDataStore,
  createDailyUpdateService,
} = require('./server');
const { createFirebaseNewsWeatherSyncService } = require('./firebase_news_weather_sync');

function loadEnvFileIfPresent(envPath) {
  if (!fs.existsSync(envPath)) return;
  try {
    const lines = fs.readFileSync(envPath, 'utf8').split(/\r?\n/);
    for (const rawLine of lines) {
      const line = rawLine.trim();
      if (!line || line.startsWith('#') || !line.includes('=')) continue;
      const eqIdx = line.indexOf('=');
      const key = line.slice(0, eqIdx).trim();
      const val = line.slice(eqIdx + 1).trim().replace(/^["']|["']$/g, '');
      if (key && !(key in process.env) && val && !val.startsWith('YOUR_') && !val.startsWith('MY_')) {
        process.env[key] = val;
      }
    }
  } catch (_) {}
}

function resolveSafeDataPath(rawPath, defaultRelative) {
  const projectRoot = path.resolve(__dirname, '..', '..');
  const candidate = String(rawPath || '').trim()
    ? path.resolve(projectRoot, String(rawPath).trim())
    : path.resolve(__dirname, defaultRelative);
  fs.mkdirSync(path.dirname(candidate), { recursive: true });
  return candidate;
}

function createStandaloneDailyCronRunner({
  dbPath = resolveSafeDataPath(process.env.DAILY_UPDATES_DB_PATH || process.env.BALASORE_DAILY_DB_PATH, 'data/balasore_daily_updates.db'),
  mongoDbPath = resolveSafeDataPath(process.env.MONGO_CACHE_DB_PATH || process.env.BALASORE_MONGO_DB_PATH, 'data/balasore_mongodb.db'),
  alertsDbPath = resolveSafeDataPath(process.env.ALERTS_DB_PATH || process.env.BALASORE_ALERTS_DB_PATH, 'data/balasore_alerts.db'),
  weatherFetcher = (opts) => fetchLiveBalasoreWeather(fetch, opts),
  newsFetcher = (opts) => fetchLiveBalasoreNews(fetch, opts),
  cronExpression = process.env.DAILY_CRON_SCHEDULE || '0 6 * * *',
} = {}) {
  const mongoStore = createMongoDataStore({ dbPath: mongoDbPath });
  const weatherAlertService = createWeatherAlertService({
    dbPath: alertsDbPath,
    weatherFetcher: () => weatherFetcher({ bypassCache: true }),
  });
  const dailyService = createDailyUpdateService({
    dbPath,
    weatherFetcher,
    newsFetcher,
    mongoStore,
    weatherAlertService,
    cronExpression,
  });

  const firebaseDbPath = resolveSafeDataPath(
    process.env.FIREBASE_SYNC_DB_PATH,
    'data/balasore_firebase_sync.db'
  );
  const firebaseSyncService = createFirebaseNewsWeatherSyncService({
    dbPath: firebaseDbPath,
    newsFetcher,
    weatherFetcher,
    mongoStore,
  });

  function close() {
    firebaseSyncService.close();
    dailyService.close();
    weatherAlertService.close();
    mongoStore.close();
  }

  return {
    dailyService,
    weatherAlertService,
    mongoStore,
    firebaseSyncService,
    close,
  };
}

async function main(argv = process.argv.slice(2)) {
  loadEnvFileIfPresent(path.resolve(__dirname, '..', '..', '.env'));

  const runOnce = argv.includes('--run-once') || (!argv.includes('--daemon') && !argv.includes('--status'));
  const showStatus = argv.includes('--status');
  const daemonMode = argv.includes('--daemon');

  const runner = createStandaloneDailyCronRunner();

  if (showStatus) {
    const status = runner.dailyService.getSchedulerStatus();
    const recentRuns = runner.dailyService.getCronRunHistory(5);
    console.log(JSON.stringify({ status, recentRuns }, null, 2));
    runner.close();
    return 0;
  }

  if (runOnce) {
    try {
      const digest = await runner.dailyService.runDailySync({
        trigger: 'CLI_DAILY_CRON',
        bypassCache: true,
      });
      const firebaseSummary = await runner.firebaseSyncService
        .runSyncCycle({
          trigger: 'CLI_DAILY_CRON',
          bypassCache: false,
          sendDailyDigestPush: true,
        })
        .catch((err) => ({ status: 'SKIPPED', mode: 'UNAVAILABLE', error: err.message }));

      console.log(
        JSON.stringify(
          {
            ok: true,
            dateKey: digest.dateKey,
            generatedAt: digest.generatedAt,
            weatherProvider: digest.weather?.provider || 'Unavailable',
            temperatureC: digest.weather?.temperatureC ?? null,
            newsCount: digest.news?.totalCount ?? 0,
            sectionCounts: digest.news?.sectionCounts || {},
            severeAlertDispatched: Boolean(
              digest.severeWeatherWorker?.pushNotificationDispatched || firebaseSummary?.fcmBroadcastSent
            ),
            dailyDigestFcmSent: Boolean(firebaseSummary?.dailyDigestSent),
            firebaseSyncMode: firebaseSummary?.mode || 'AUDIT_QUEUE_WITHOUT_CREDENTIALS',
            firebaseSyncStatus: firebaseSummary?.status || 'UNKNOWN',
            nextScheduledAt: digest.nextScheduledAt,
          },
          null,
          2
        )
      );
      runner.close();
      return 0;
    } catch (err) {
      console.error(JSON.stringify({ ok: false, error: err.message }));
      runner.close();
      return 1;
    }
  }

  if (daemonMode) {
    const status = runner.dailyService.startDailyScheduler({ runOnStartIfMissing: true });
    console.log(
      `[Balasore Daily Cron] Running (${status.schedulerEngine}) | schedule=${status.cronExpression} (${status.timezone}) | next=${status.nextScheduledAt}`
    );
    const shutdown = () => {
      runner.close();
      process.exit(0);
    };
    process.on('SIGINT', shutdown);
    process.on('SIGTERM', shutdown);
    // Keep event loop alive in daemon mode
    setInterval(() => {}, 60 * 60 * 1000);
  }
  return 0;
}

if (require.main === module) {
  main().then((code) => {
    if (typeof code === 'number' && code !== 0) {
      process.exit(code);
    }
  });
}

module.exports = {
  loadEnvFileIfPresent,
  createStandaloneDailyCronRunner,
  main,
};
