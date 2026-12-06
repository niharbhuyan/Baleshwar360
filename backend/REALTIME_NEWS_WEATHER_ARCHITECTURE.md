# Baleshwar 360 — Real-Time News, Weather & Tourism Backend Architecture

## 1. System Overview & Data Flow

```text
External Public APIs                           Backend Ingestion Layer (`backend/`)                 Cloud & On-Device Storage                    Android Compose Mobile Dashboard
────────────────────                           ────────────────────────────────────                 ─────────────────────────                    ────────────────────────────────
OpenWeatherMap One Call 3.0 / 2.5  ──┐         ┌─ WeatherAggregator (15–30m / 1h)                  ┌─ SQLite WAL / PostgreSQL (`schema.sql`)    ┌─ BalasoreDailyNewsWeatherDashboardCard
Open-Meteo WMO Forecast (Keyless)  ──┼─HTTPS──▶│  • 5 Balasore monitoring stations                 ├─ Cloud Firestore (`weather_snapshots`,     ├─ LiveCoastalPulseStrip & 5-Day Chart
NewsAPI.org (`X-Api-Key` header)   ──┤         │  • Coastal cyclone/flood/heatwave threshold engine│    `weather_alerts`, `news`,               ├─ BalasoreTourismInteractivePinExplorer
Google News EN & Odia RSS Feeds    ──┤         ├─ NewsAggregator (Daily 06:00 IST + Hourly sync)   │    `tourism_hotspots`)                     └─ HotspotDetailScreen + Google Maps
Sambad / OdishaBytes Local RSS     ──┘         │  • DTD-safe XML parser & HTML sanitizer           └─ Android Room SQLite offline-first cache      Directions API ("Get Directions")
                                               │  • Block geo-tagger & SHA-256 deduplication
                                               └─ GeoJSON / REST Read API (`scheduler.py`)
```

---

## 2. API Selection Plan (Balasore, Odisha)

| Domain | Primary API | Resilient Fallback | Refresh Cadence | Key / Auth Strategy |
| :--- | :--- | :--- | :--- | :--- |
| **Live Weather & Alerts** | OpenWeatherMap One Call 3.0 (`lat, lon, units=metric`) | OpenWeatherMap 2.5 Weather → Open-Meteo WMO API (keyless) | Every 15–30 min during monsoon/cyclone; 1 hr normal | `OPENWEATHERMAP_API_KEY` via Secrets / env |
| **Regional & Hyper-Local News** | NewsAPI `/v2/everything` (`"Balasore" OR "Baleshwar" OR "Chandipur" OR "Subarnarekha"`) | Google News Regional RSS (`en-IN` & `or`), Sambad English & OdishaBytes RSS | Daily 06:00 IST cron + 1-hour client WorkManager sync | `NEWS_API_KEY` in `X-Api-Key` header (never in URL) |
| **Mapping & Turn-by-Turn Directions** | Google Maps SDK + Google Maps Directions URI (`maps/dir/?api=1`) | OSMDroid Offline Tile Provider + universal `geo:lat,lng` intent | On-demand + offline coastal tile pre-warming | `MAPS_API_KEY` + keyless OSM fallback |

### Balasore Monitoring Stations (`backend/config.py`)
- `BLS_SADAR` (`21.4934, 86.9335`) — Urban HQ & Budhabalanga basin
- `CHANDIPUR` (`21.4416, 87.0149`) — Vanishing sea coast & tidal surge corridor
- `JALESWAR` (`21.7975, 87.2146`) — Subarnarekha flood watch station
- `SORO` (`21.2882, 86.6915`) — Southern plains heatwave zone
- `NILAGIRI` (`21.4596, 86.7689`) — Eastern Ghats foothills & thunderstorm corridor

---

## 3. Data Parsing, Validation & Hazard Engine

1. **Strict Outbound Security (`backend/aggregators.py`)**:
   - Enforces HTTPS-only requests to `ALLOWED_EXTERNAL_HOSTS`, caps payloads at `2 MB`, rejects SSRF/private hosts, and strips secrets from logs.
2. **News Parsing & Normalization**:
   - Blocks XML `<!DOCTYPE` / `<!ENTITY` payloads before parsing RSS streams.
   - Sanitizes HTML entities, filters `[Removed]` placeholders, verifies hyper-local Balasore keyword relevance (English + Odia), classifies category (`Weather`, `Defense`, `Heritage`, `Tourism`, `Agriculture`, `Civic`, `Local`), assigns district `region_code`, and deduplicates via SHA-256 `content_hash`.
3. **Weather Parsing & Balasore Coastal Hazard Rules**:
   - Maps WMO/OWM weather codes into normalized bilingual summaries, humidity, wind gusts, 3-hour precipitation, and flood risk levels (`NORMAL`, `WATCH`, `WARNING`, `DANGER`).
   - Derives real-time Balasore advisories: coastal gale wind (`>= 50 km/h` WARNING, `>= 75 km/h` EMERGENCY), Subarnarekha/Budhabalanga rain surge (`>= 30 mm/3h` WARNING, `>= 65 mm/3h` EMERGENCY), and Odisha heatwave (`>= 40°C`).
4. **Offline-First Android Sync (`BalasorePublicNewsWeatherService.kt` + `SyncManager.kt`)**:
   - Executes parallel weather + news fetches via Kotlin Coroutines (`coroutineScope` + `async`), persists snapshots idempotently into Room (`daily_news_weather_updates`, `weather_cache`, `news_articles`), and serves instant cached dashboards when coastal network drops.

---

## 4. Tourism Hotspot Data Schema & Mapping Directions API

Aligned 1:1 across **`TourismHotspotSchema.kt`** (Kotlin `@Serializable`), **Room (`tourism_hotspots`)**, **Cloud Firestore (`/tourism_hotspots/{spotId}`)**, and **SQL (`backend/schema.sql`)**:

| Field | Type | Description |
| :--- | :--- | :--- |
| `spotId` | `String` (PK) | Canonical slug ID (e.g., `chandipur_beach`, `khirachora_gopinath`) |
| `nameEn` / `nameOd` | `String` | Bilingual English & Odia landmark title |
| `category` | `Enum` | `BEACH`, `TEMPLE`, `WILDLIFE`, `HERITAGE`, `PICNIC_SPOT` |
| `shortSummary` / `fullDescription` | `String` | Card preview summary + rich detail history |
| `pin` (`latitude`, `longitude`, `regionCode`, `addressLabel`) | `Object` | Verified GPS coordinates (`-90..90`, `-180..180`) for map pin placement |
| `logistics` (`operatingHours`, `entryFee`, `bestSeason`, `localTip`) | `Object` | Practical visitor planning metadata |
| `distanceFromBlsCenterKm` / `estimatedDriveMinutes` | `Double` / `Int` | Haversine distance & road ETA from Balasore Railway Station |
| `rating` / `reviewCount` | `Double` / `Int` | Aggregated rating & community review volume |
| `heroImageUrl` / `galleryImageUrls` | `String` / `List<String>` | Curated photography with bundled offline drawable fallbacks |

### Mapping Service Directions Integration (`BalasoreMappingDirectionsHelper`)
1. Plots every filtered Balasore hotspot as a tappable, category-colored GPS pin on `BalasoreTourismInteractivePinExplorer` (with route vector from Balasore center and 1-tap `Full Map` escalation to OSM/Google Maps).
2. Tapping **"Get Directions"** dispatches `google.navigation:q={lat},{lng}&mode=d` to Google Maps, gracefully falling back to `geo:{lat},{lng}?q={lat},{lng}({name})` and `https://www.google.com/maps/dir/?api=1&origin=...&destination=...&travelmode=driving`.
