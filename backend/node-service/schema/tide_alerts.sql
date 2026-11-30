-- Chandipur Beach 30-Minute High & Low Tide Push Reminder Subscriptions & Dispatch History (SQLite)

CREATE TABLE IF NOT EXISTS tide_alert_subscriptions (
  id TEXT PRIMARY KEY,
  subscriber_name TEXT NOT NULL DEFAULT 'Chandipur Visitor',
  channel TEXT NOT NULL CHECK (channel IN ('SSE', 'FCM', 'WEBHOOK')),
  device_token TEXT NOT NULL DEFAULT '',
  webhook_url TEXT NOT NULL DEFAULT '',
  notify_high_tide INTEGER NOT NULL DEFAULT 1,
  notify_low_tide INTEGER NOT NULL DEFAULT 1,
  lead_minutes INTEGER NOT NULL DEFAULT 30 CHECK (lead_minutes >= 5 AND lead_minutes <= 120),
  active INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_tide_subs_active ON tide_alert_subscriptions(active, channel);

CREATE TABLE IF NOT EXISTS tide_alert_history (
  id TEXT PRIMARY KEY,
  event_key TEXT NOT NULL,
  tide_type TEXT NOT NULL CHECK (tide_type IN ('HIGH_TIDE', 'LOW_TIDE')),
  event_iso TEXT NOT NULL,
  event_time_12 TEXT NOT NULL,
  lead_minutes INTEGER NOT NULL DEFAULT 30,
  minutes_remaining INTEGER NOT NULL DEFAULT 30,
  height_meters REAL,
  recession_km REAL,
  title TEXT NOT NULL,
  message TEXT NOT NULL,
  recipients_notified INTEGER NOT NULL DEFAULT 0,
  delivery_summary_json TEXT NOT NULL DEFAULT '{}',
  triggered_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_tide_history_time ON tide_alert_history(triggered_at DESC);
CREATE INDEX IF NOT EXISTS idx_tide_history_event_key ON tide_alert_history(event_key, triggered_at DESC);
