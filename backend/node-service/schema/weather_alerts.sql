-- Balasore Automated Weather Push Alert Subscriptions & Dispatch History Schema (SQLite)

CREATE TABLE IF NOT EXISTS weather_alert_subscriptions (
  id TEXT PRIMARY KEY,
  subscriber_name TEXT NOT NULL DEFAULT 'Balasore Resident',
  channel TEXT NOT NULL CHECK (channel IN ('SSE', 'FCM', 'WEBHOOK')),
  device_token TEXT NOT NULL DEFAULT '',
  webhook_url TEXT NOT NULL DEFAULT '',
  min_severity TEXT NOT NULL DEFAULT 'WARNING' CHECK (min_severity IN ('WARNING', 'URGENT', 'CRITICAL')),
  rain_threshold_mm_h REAL NOT NULL DEFAULT 15.0 CHECK (rain_threshold_mm_h >= 1.0 AND rain_threshold_mm_h <= 250.0),
  active INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_weather_subs_active ON weather_alert_subscriptions(active, channel);

CREATE TABLE IF NOT EXISTS weather_alert_history (
  id TEXT PRIMARY KEY,
  alert_fingerprint TEXT NOT NULL,
  severity TEXT NOT NULL CHECK (severity IN ('WARNING', 'URGENT', 'CRITICAL')),
  category TEXT NOT NULL,
  title TEXT NOT NULL,
  message TEXT NOT NULL,
  temperature_c REAL,
  rainfall_mm_h REAL,
  wind_speed_kmh REAL,
  provider TEXT NOT NULL DEFAULT 'OpenWeatherMap',
  recipients_notified INTEGER NOT NULL DEFAULT 0,
  delivery_summary_json TEXT NOT NULL DEFAULT '{}',
  triggered_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_weather_history_time ON weather_alert_history(triggered_at DESC);
CREATE INDEX IF NOT EXISTS idx_weather_history_fingerprint ON weather_alert_history(alert_fingerprint, triggered_at DESC);
