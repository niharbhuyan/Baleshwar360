-- Balasore News & OpenWeatherMap Updates Relational Database Schema
-- Compatible with SQLite 3.35+ (node:sqlite) and PostgreSQL 15+
-- Stores RSS / NewsAPI articles, OpenWeatherMap telemetry snapshots, and 4-hour task runner logs.

CREATE TABLE IF NOT EXISTS balasore_news_articles (
  id TEXT PRIMARY KEY,
  fingerprint TEXT NOT NULL UNIQUE,
  title TEXT NOT NULL,
  summary TEXT NOT NULL DEFAULT '',
  source TEXT NOT NULL,
  category TEXT NOT NULL DEFAULT 'Local News',
  section TEXT NOT NULL DEFAULT 'LOCAL_NEWS',
  article_url TEXT NOT NULL DEFAULT '',
  image_url TEXT NOT NULL DEFAULT '',
  published_at TEXT NOT NULL,
  fetched_at TEXT NOT NULL,
  is_breaking INTEGER NOT NULL DEFAULT 0 CHECK (is_breaking IN (0, 1))
);

CREATE INDEX IF NOT EXISTS idx_bls_news_category ON balasore_news_articles (category, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_bls_news_fetched ON balasore_news_articles (fetched_at DESC);

CREATE TABLE IF NOT EXISTS balasore_weather_snapshots (
  id TEXT PRIMARY KEY,
  location TEXT NOT NULL DEFAULT 'Balasore, Odisha',
  provider TEXT NOT NULL DEFAULT 'OpenWeatherMap',
  temperature_c REAL NOT NULL,
  feels_like_c REAL,
  humidity_percent INTEGER,
  wind_speed_kmh REAL,
  wind_direction_cardinal TEXT DEFAULT 'SE',
  rainfall_1h_mm REAL DEFAULT 0.0,
  condition_label TEXT NOT NULL,
  alert_level TEXT NOT NULL DEFAULT 'NORMAL' CHECK (alert_level IN ('NORMAL', 'ADVISORY', 'WARNING', 'URGENT', 'CRITICAL')),
  alert_headline TEXT DEFAULT '',
  forecast_json TEXT NOT NULL DEFAULT '[]',
  fetched_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_bls_weather_fetched ON balasore_weather_snapshots (fetched_at DESC);

CREATE TABLE IF NOT EXISTS balasore_sync_task_runs (
  run_id TEXT PRIMARY KEY,
  trigger_source TEXT NOT NULL,
  cron_expression TEXT NOT NULL DEFAULT '0 */4 * * *',
  interval_minutes INTEGER NOT NULL DEFAULT 240,
  status TEXT NOT NULL CHECK (status IN ('SUCCESS', 'PARTIAL', 'FAILED')),
  news_upserted INTEGER NOT NULL DEFAULT 0,
  weather_saved INTEGER NOT NULL DEFAULT 0,
  error_summary TEXT NOT NULL DEFAULT '',
  ran_at TEXT NOT NULL,
  next_run_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_bls_sync_runs_time ON balasore_sync_task_runs (ran_at DESC);
