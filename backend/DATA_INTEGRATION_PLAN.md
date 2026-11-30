# Baleshwar 360 (Balasore, Odisha) — News API, Daily Cron Job, OpenWeatherMap Alerts & Tourism Schema Plan

## 1. Balasore News API Integration Service (`backend/aggregators.py`)

The backend news service (`BalasoreNewsAggregator`) specifically targets **Balasore (Baleshwar), Odisha** using two complementary sources:

1. **NewsAPI (`https://newsapi.org/v2/everything`)**:
   - Sends `q=("Balasore" OR "Baleshwar" OR "Chandipur" OR "Subarnarekha") AND Odisha`, `language=en`, `sortBy=publishedAt`, `pageSize=25`.
   - Authenticates securely via the `X-Api-Key` HTTP header read from `NEWS_API_KEY` (never hardcoded or embedded in URLs).
   - Filters out `[Removed]` items and enforces hyper-local relevance using `BALASORE_KEYWORDS` (Balasore, Baleshwar, Chandipur, Remuna, Soro, Jaleswar, Nilagiri, Bhograi, Baliapal, Subarnarekha, Budhabalanga, ITR/DRDO Chandipur, Panchalingeswar, Kuldiha, etc., in English and Odia).
2. **Google News Regional RSS (Zero-Key Companion / Fallback)**:
   - Polls English (`en-IN`) and Odia (`or`) regional queries for Balasore, Chandipur cyclone/flood updates, and DRDO ITR news.
   - Blocks DTD/ENTITY payloads before XML parsing, strips HTML tags, validates `https://`/`http://` links, and rejects private/loopback URLs.
3. **Automatic Categorization, Region Detection & Deduplication**:
   - Every article is classified into `Weather`, `Defense`, `Heritage`, `Tourism`, `Agriculture`, `Civic`, or `Local`, tagged with `is_breaking` and `priority` (1–5), and mapped to a district block (`BLS_SADAR`, `CHANDIPUR`, `REMUNA`, `JALESWAR`, `NILAGIRI`, `SORO`, `BHOGRAI`, `BALIAPAL`, `BASTA`, `BALARAMAGADI`).
   - Articles are deduplicated via SHA-256 `content_hash` (`title|source_url`) and upserted using parameterized SQL into `news_articles` (and optionally dual-written to Cloud Firestore).

---

## 2. Setting Up the Daily Cron Job (`backend/scheduler.py`)

### Option A: Linux `crontab` (Recommended for VPS / Cloud VM)
1. Store your API keys safely in the server environment or `.env` (via AI Studio Secrets):
   - `NEWS_API_KEY`
   - `OPENWEATHERMAP_API_KEY`
2. Open the user crontab (`crontab -e`) and schedule the one-shot runner daily at **06:00 AM IST** (`00:30 UTC` on UTC servers, or `0 6 * * *` if `CRON_TZ=Asia/Kolkata` is set):

```cron
CRON_TZ=Asia/Kolkata
0 6 * * * cd /path/to/project && /usr/bin/python3 backend/scheduler.py --run-once >> /var/log/baleshwar360_sync.log 2>&1
```

### Option B: Built-In Python Scheduler Daemon (APScheduler / Stdlib Fallback)
Run the long-lived daemon with `Asia/Kolkata` timezone scheduling (and optional read-only local API on port `8090`):

```bash
python3 backend/scheduler.py --hour 6 --minute 0 --run-on-start --serve-port 8090
```

- Uses `APScheduler` `CronTrigger` with `coalesce=True`, `max_instances=1`, and a 1-hour `misfire_grace_time`.
- Falls back automatically to a standard-library daily timer thread if `APScheduler` is not installed.

### Option C: Google Cloud Scheduler / systemd Timer
- **Cloud Scheduler**: Trigger a Cloud Run Job or protected endpoint running `python3 backend/scheduler.py --run-once` with schedule `0 6 * * *` and timezone `Asia/Kolkata`.
- Every run records telemetry (`run_id`, `trigger_type`, `status`, `news_upserted`, `snapshots_saved`, `alerts_upserted`, `alerts_expired`) in the `aggregation_runs` audit table.

---

## 3. OpenWeatherMap API Integration Plan for Real-Time Balasore Weather Alerts

### Architecture & Polling Pipeline
1. **Monitoring Stations (`BALASORE_STATIONS`)**:
   - `BLS_SADAR` (`21.4934, 86.9335`) — District HQ & Budhabalanga urban basin
   - `CHANDIPUR` (`21.4416, 87.0149`) — Vanishing sea coast & tidal surge zone
   - `JALESWAR` (`21.7975, 87.2146`) — Subarnarekha flood watch corridor
   - `SORO` (`21.2882, 86.6915`) — Southern plains & summer heatwave belt
   - `NILAGIRI` (`21.4596, 86.7689`) — Eastern Ghats foothills & thunderstorm zone
2. **Primary Endpoint — OpenWeatherMap One Call API 3.0**:
   - `GET https://api.openweathermap.org/data/3.0/onecall?lat={lat}&lon={lon}&exclude=minutely,hourly&units=metric&appid={OPENWEATHERMAP_API_KEY}`
   - Ingests live `current` conditions AND the official government `alerts[]` array (IMD / NDMA severe bulletins) via `parse_openweathermap_onecall_payload()`.
   - Maps each bulletin into canonical `event_type` (`CYCLONE`, `FLOOD`, `HEATWAVE`, `HEAVY_RAIN`, `THUNDERSTORM`, `HIGH_TIDE`, `COASTAL_WIND`, `ADVISORY`) and `severity` (`INFO`, `ADVISORY`, `WATCH`, `WARNING`, `EMERGENCY`).
3. **Resilient Fallback Chain**:
   - If the configured key is on the free Weather 2.5 plan (One Call 3.0 returns 401/403), the service automatically falls back to `GET https://api.openweathermap.org/data/2.5/weather`.
   - If `OPENWEATHERMAP_API_KEY` is unset, it falls back to the keyless **Open-Meteo WMO API** (`api.open-meteo.com/v1/forecast`).
4. **Balasore Local Hazard Threshold Engine (`derive_balasore_weather_alerts`)**:
   - Evaluates coastal gale winds (`>= 50 km/h` WARNING, `>= 75 km/h` EMERGENCY), Subarnarekha/Budhabalanga heavy rainfall (`>= 30 mm/3h` WARNING, `>= 65 mm/3h` EMERGENCY), Odisha heatwaves (`>= 40°C` or feels-like `>= 44°C`), and Kalbaishakhi thunderstorms.
5. **Real-Time Alert Cadence & Lifecycle**:
   - Run weather alert polling every **15–30 minutes** during cyclone/monsoon seasons (or hourly in normal weather) in addition to the daily 06:00 AM news sync.
   - Deduplicate active alerts via `alert_hash`, automatically deactivate expired alerts (`expires_at_ms < now`), persist to `weather_alerts`, sync to Firestore, and dispatch high-priority FCM push notifications for `WARNING` / `EMERGENCY` alerts.

---

## 4. Structured Database Schema for Tourism Hotspots (`backend/schema.sql`)

Designed for SQLite 3.35+ (and directly portable to PostgreSQL 14+ / PostGIS):

1. **`regions`** — Master table of Balasore administrative blocks and coastal/river zones with canonical `latitude`, `longitude`, bilingual names (`name_en`, `name_or`), `zone_type`, and `river_basin`.
2. **`tourism_hotspots`** — Structured landmark catalog:
   - Identity & localization: `spot_id` (`PK`), `slug` (`UNIQUE`), `region_code` (`FK -> regions`), `name_en`, `name_or`
   - Rich descriptions: `short_description` (`<= 300 chars`), `description` (`<= 4000 chars`)
   - Category enum (`CHECK`): `BEACH`, `HISTORICAL_SITE`, `TEMPLE`, `WILDLIFE`, `HERITAGE`, `ESTUARY`, `HILL_SHRINE`, `WATERFALL`, `PICNIC_SPOT`
   - Geospatial coordinates & map metadata: `latitude` (`-90..90`), `longitude` (`-180..180`), `address`, `distance_from_bls_km`, `map_marker_color`
   - Visitor logistics: `best_season`, `visiting_hours`, `entry_fee_inr`, `rating` (`0..5`), `hero_image_url`, `is_featured`
   - Indexes: `idx_tourism_geo (latitude, longitude)`, `idx_tourism_category_rating (category, rating DESC)`, `idx_tourism_region (region_code, is_featured DESC)`
3. **`tourism_hotspot_images`** — Normalized 1-to-many media gallery (`image_id`, `spot_id FK ON DELETE CASCADE`, `image_url`, `caption_en`, `caption_or`, `credit`, `display_order`, `is_primary`).
4. **Interactive Map & GeoJSON Endpoint (`backend/scheduler.py`)**:
   - `GET /api/balasore/tourism/hotspots?category=HISTORICAL_SITE` or `?category=BEACH&min_lat=21.2&max_lat=21.9&min_lon=86.5&max_lon=87.5&format=geojson`
   - Returns either structured JSON or RFC 7946 GeoJSON `FeatureCollection` ready for Google Maps, MapLibre, or OSMDroid.
