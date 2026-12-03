-- SQLite schema for Balasore RSS News Ingestion & Severe Weather Push Notification Architecture

CREATE TABLE IF NOT EXISTS balasore_rss_articles (
  id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  summary TEXT NOT NULL,
  source_name TEXT NOT NULL,
  source_id TEXT NOT NULL,
  url TEXT NOT NULL,
  image_url TEXT,
  category TEXT NOT NULL,
  region_block TEXT NOT NULL DEFAULT 'BALASORE_DISTRICT',
  is_breaking INTEGER NOT NULL DEFAULT 0,
  curation_score INTEGER NOT NULL DEFAULT 60,
  published_at TEXT NOT NULL,
  fetched_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_rss_published_at ON balasore_rss_articles(published_at DESC);
CREATE INDEX IF NOT EXISTS idx_rss_category ON balasore_rss_articles(category);
CREATE INDEX IF NOT EXISTS idx_rss_region_block ON balasore_rss_articles(region_block);

CREATE TABLE IF NOT EXISTS weather_push_devices (
  id TEXT PRIMARY KEY,
  device_label TEXT NOT NULL,
  platform TEXT NOT NULL CHECK (platform IN ('EXPO', 'FCM', 'WEBHOOK')),
  push_token TEXT NOT NULL DEFAULT '',
  webhook_url TEXT NOT NULL DEFAULT '',
  region_block TEXT NOT NULL DEFAULT 'BALASORE_DISTRICT',
  min_severity TEXT NOT NULL DEFAULT 'WARNING' CHECK (min_severity IN ('WARNING', 'URGENT', 'CRITICAL')),
  rain_threshold_mm_h REAL NOT NULL DEFAULT 15.0,
  active INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_push_devices_token
  ON weather_push_devices(platform, push_token)
  WHERE push_token != '';

CREATE TABLE IF NOT EXISTS weather_push_dispatch_log (
  id TEXT PRIMARY KEY,
  alert_fingerprint TEXT NOT NULL,
  severity TEXT NOT NULL,
  category TEXT NOT NULL,
  title TEXT NOT NULL,
  body TEXT NOT NULL,
  provider TEXT NOT NULL,
  temperature_c REAL,
  wind_speed_kmh REAL,
  rainfall_1h_mm REAL,
  expo_sent INTEGER NOT NULL DEFAULT 0,
  fcm_sent INTEGER NOT NULL DEFAULT 0,
  webhooks_sent INTEGER NOT NULL DEFAULT 0,
  failed_count INTEGER NOT NULL DEFAULT 0,
  delivery_json TEXT NOT NULL,
  dispatched_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_push_dispatch_fp
  ON weather_push_dispatch_log(alert_fingerprint, dispatched_at DESC);
