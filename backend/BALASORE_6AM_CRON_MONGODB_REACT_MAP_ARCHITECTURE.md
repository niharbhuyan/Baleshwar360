# Balasore 6:00 AM Daily Cron Backend Architecture, MongoDB `Tourism` Schema & React Google Maps Component

## 1. Node.js 6:00 AM Scheduled Backend Architecture

Implemented in `backend/node-service/balasore_morning_cron_service.js`:

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                  SCHEDULED 6:00 AM DAILY CRON JOB (0 6 * * * IST)            │
│       Engine: node-cron (timezone: 'Asia/Kolkata') + IST fallback timer      │
├──────────────────────────────────────┬───────────────────────────────────────┤
│ 1. Balasore Local News (RSS)         │ 2. Weather Data (OpenWeatherMap API)  │
│ • Google News Balasore RSS           │ • GET /data/2.5/weather               │
│ • Sambad English RSS                 │   lat=21.4942, lon=86.9336            │
│ • OTV News Odisha RSS                │ • Reads process.env.OPENWEATHERMAP_   │
│ • Pragativadi & Dharitri RSS         │   API_KEY (fallback: Open-Meteo)      │
│ • Balasore keyword filter + SHA-256  │ • Coastal wind, heatwave & rain alert │
│   URL deduplication + URL validation │   evaluation for Balasore/Chandipur   │
└──────────────────┬───────────────────┴───────────────────┬───────────────────┘
                   ▼                                       ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                          MONGODB DATABASE COLLECTIONS                        │
│ • LocalNewsArticles   — Deduplicated daily RSS articles (`urlHash` unique)   │
│ • WeatherSnapshots    — Daily 6:00 AM weather & severe alert records         │
│ • Tourism             — Balasore tourist sites (`2dsphere` indexed)          │
└──────────────────────────────────────┬───────────────────────────────────────┘
                                       ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                             REST API ENDPOINTS                               │
│ • GET  /api/health              — Cron status, next 6:00 AM IST run & stats  │
│ • GET  /api/news                — Morning-synced Balasore RSS articles       │
│ • GET  /api/weather             — Morning-synced OpenWeatherMap snapshot     │
│ • GET  /api/tourism             — MongoDB 'Tourism' locations for Google Map │
│ • POST /api/cron/run-6am-sync   — Manual sync trigger (optional Bearer auth) │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Environment Variables (Never Hardcoded)
- `OPENWEATHERMAP_API_KEY`: OpenWeatherMap API key (server-side `process.env`).
- `MONGODB_URI`: MongoDB Atlas or local MongoDB connection string (server-side `process.env`).
- `CRON_ADMIN_TOKEN`: Optional bearer token guarding `POST /api/cron/run-6am-sync`.
- `VITE_GOOGLE_MAPS_API_KEY` (or `REACT_APP_GOOGLE_MAPS_API_KEY`): Scoped browser Google Maps JavaScript API key for the React map component.

---

## 2. MongoDB `'Tourism'` Collection Schema

Defined in `backend/node-service/schema/tourism_collection_schema.js` (`TOURISM_COLLECTION_SCHEMA`):

| Field | Type | Constraints / Indexes |
| :--- | :--- | :--- |
| `locationName` | `String` | Required, unique index (`idx_tourism_location_name_unique`), trimmed, 2–160 chars |
| `coordinates` | `GeoJSON Point` | Required `{ type: "Point", coordinates: [longitude, latitude] }`, `2dsphere` geospatial index |
| `description` | `String` | Required, 10–2000 chars, included in text search index |
| `imageUrls` | `[String]` | Required non-empty array of validated `http://` or `https://` URLs |
| `category` | `String` | Enum: `BEACH`, `TEMPLE`, `NATURE`, `HERITAGE`, `ECO_TOURISM`, `CULTURE` |
| `address`, `timings`, `updatedAt` | `String` / `Date` | Visitor metadata and update timestamp |

---

## 3. React Google Maps Component

Implemented in `backend/node-service/web/BalasoreTourismGoogleMap.jsx`:
- Fetches MongoDB `Tourism` documents from `GET /api/tourism` (or accepts a `locations` prop directly).
- Loads the Google Maps JavaScript API with a scoped browser key (`apiKey` prop or `VITE_GOOGLE_MAPS_API_KEY`).
- Renders every Balasore destination as an interactive `google.maps.Marker` centered on Balasore (`21.4942, 86.9336`), with category filtering, clickable marker directory, photo carousel from `imageUrls`, GPS coordinates, `description`, and a direct Google Maps Directions link.
