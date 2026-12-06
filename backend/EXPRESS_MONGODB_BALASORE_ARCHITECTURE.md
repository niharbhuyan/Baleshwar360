# Balasore 360 — Node.js, Express & MongoDB Backend Architecture

## 1. System Overview

This backend service powers automated real-time updates for **Balasore (Baleshwar), Odisha (`21.4942°N, 86.9336°E`)**:
1. **Regional Local News Aggregator & Filter** (`GET /api/v1/news/daily`): Polls trusted Odisha RSS feeds (Sambad English, OTV, Pragativadi, Dharitri, Google News Balasore) plus optional NewsAPI/GNews, scores district relevance (`Balasore`, `Chandipur`, `Remuna`, `Nilagiri`, `Soro`, `Jaleswar`, `Panchalingeswar`, `Budhabalanga`), deduplicates by SHA-256 `urlHash`, and stores articles in MongoDB `LocalNewsArticles`.
2. **Real-Time Weather & Severe Alerts** (`GET /api/v1/weather/realtime`): Integrates **OpenWeatherMap Current Weather API** (falling back automatically to **Open-Meteo** when no API key is configured), computes coastal wind, heatwave, and heavy rainfall alerts, and stores snapshots in MongoDB `WeatherSnapshots`.
3. **Geospatial Tourist Hotspots Directory** (`GET /api/v1/tourism/hotspots`): Stores **Chandipur Beach**, **Panchalingeswar Temple**, **Remuna (Khirachora Gopinath)**, **Emami Jagannath Temple**, **Kuldiha Wildlife Sanctuary**, **Talsari Beach**, **Bichitrapur Mangrove Eco-Park**, and **Raibania Fort** in MongoDB `TourismHotspots` with a `2dsphere` GeoJSON index supporting distance (`maxDistanceKm`, `lat`, `lon`) and `category` filtering.

---

## 2. MongoDB Schemas (`backend/node-service/schema/mongodb_balasore_schemas.js`)

### Collection 1: `LocalNewsArticles`
- **Unique Index**: `{ urlHash: 1 }` (prevents duplicate inserts across polling cycles)
- **Query Indexes**: `{ publishedAt: -1, relevanceScore: -1 }`, `{ dateKeyIst: -1, category: 1 }`, text index on `title`, `summary`, `tags`.
- **Key Fields**: `urlHash`, `title`, `summary`, `articleUrl`, `imageUrl`, `sourceId`, `sourceName`, `language` (`en|or|hi`), `category`, `districtLocations[]`, `relevanceScore` (`0..100`), `dateKeyIst` (`YYYY-MM-DD`), `publishedAt`.

### Collection 2: `WeatherSnapshots`
- **Indexes**: `{ recordedAt: -1 }`, `{ city: 1, recordedAt: -1 }`, TTL index on `expiresAt`.
- **Key Fields**: `city`, `provider`, `coordinates { lat, lon }`, `current { temperatureC, feelsLikeC, humidityPct, windSpeedKmh, pressureHpa, condition, rainMm1h }`, `alerts[]`, `recordedAt`.

### Collection 3: `TourismHotspots`
- **Geospatial Index**: `{ location: '2dsphere' }` on GeoJSON `{ type: 'Point', coordinates: [longitude, latitude] }`.
- **Compound Index**: `{ category: 1, rating: -1 }`, unique `{ slug: 1 }`.
- **Distance & Category `$geoNear` Query**:
  ```js
  db.TourismHotspots.aggregate([
    {
      $geoNear: {
        near: { type: 'Point', coordinates: [86.9336, 21.4942] }, // [lon, lat]
        distanceField: 'distanceMeters',
        maxDistance: 25 * 1000, // 25 km
        spherical: true,
        query: { category: 'TEMPLE' } // Optional: BEACH, TEMPLE, NATURE, HERITAGE, ECO_TOURISM
      }
    },
    { $addFields: { distanceKm: { $round: [{ $divide: ['$distanceMeters', 1000] }, 2] } } },
    { $sort: { distanceKm: 1, rating: -1 } }
  ]);
  ```

---

## 3. Environment & API Integration Setup

Never hardcode API keys in source code. Configure environment variables (or AI Studio Secrets):

```bash
export PORT=4000
export MONGODB_URI="mongodb+srv://<user>:<password>@cluster.mongodb.net/balasore360"
export OPENWEATHER_API_KEY="<your-openweathermap-api-key>"
export NEWS_API_KEY="<your-newsapi-or-gnews-key>"
```

Install optional production packages and start the Express server:

```bash
cd backend/node-service
npm install express mongoose node-cron
node express_balasore_service.js
```

---

## 4. Automated Sync & Mobile App Endpoints

| Endpoint | Method | Purpose |
| --- | --- | --- |
| `/api/v1/health` | `GET` | Service status, sync timestamp, cached counts |
| `/api/v1/news/daily?category=CIVIC&q=Chandipur&limit=20` | `GET` | Filtered daily Balasore news articles for mobile feed |
| `/api/v1/weather/realtime` | `GET` | Live OpenWeatherMap / Open-Meteo Balasore weather + alerts |
| `/api/v1/tourism/hotspots?category=TEMPLE&maxDistanceKm=30&lat=21.4942&lon=86.9336` | `GET` | Balasore tourist hotspots filtered by distance & category |
| `/api/v1/dashboard/daily` | `GET` | Combined daily mobile payload (weather + news + hotspots) |
| `/api/v1/sync/trigger` | `POST` | Manually trigger immediate RSS + Weather sync cycle |

### Android App Auto-Update Pairing
The Android app (`BalasoreDynamicBackendSyncEngine.kt`, `HourlyMultiSourceNewsSyndicator.kt`, `OdiaCalendarPanjikaAutoUpdateEngine.kt`, and `EnglishHindiCalendarAutoUpdateEngine.kt`) schedules **WorkManager** periodic background tasks (`NetworkType.CONNECTED`, exponential backoff) that pull fresh snapshots and cache them locally in **Room** (`SmartHubSnapshotDao`) for zero-latency offline access.
