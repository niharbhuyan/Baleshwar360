# Balasore Real-Time RSS News & Severe Weather Push Architecture (Node.js)

This document details the Node.js backend architecture powering **Baleshwar 360**'s local Balasore RSS news aggregation and automated OpenWeatherMap severe weather push notification system.

## High-Level Architecture

```
                         ┌──────────────────────────────────────────────┐
                         │      Allowlisted Balasore / Odisha RSS       │
                         │  Google News RSS • Sambad • Pragativadi      │
                         │  OrissaPOST • OdishaBytes (HTTPS only)       │
                         └──────────────────────┬───────────────────────┘
                                                │ 15-min Cron / TTL Refresh
                                                ▼
┌────────────────────────────┐   ┌──────────────────────────────────────────────────┐
│   OpenWeatherMap API       │   │   Node.js Service (backend/node-service/)        │
│ • Current Weather (2.5)    ├──►│                                                  │
│ • 5-Day / 3h Forecast      │   │ 1. RSS Ingestion & Curation Engine               │
│ • One Call 3.0 IMD Alerts  │   │    • Allowlisted HTTPS host validation           │
│   (5-min Monitor Poll)     │   │    • XML parser, HTML stripping, URL sanitizer   │
└────────────────────────────┘   │    • Balasore block tagger & deduplication       │
                                 │                                                  │
                                 │ 2. Severe Weather Rule & Alert Evaluator         │
                                 │    • Cyclone / Squall (>=60 km/h, gusts >=75)    │
                                 │    • Heavy / Extreme Rain (>=15 / >=35 mm/h)     │
                                 │    • Thunderstorm OWM 2xx & Heatwave (>=40°C)    │
                                 │    • Official IMD One Call alerts[]              │
                                 │    • Fingerprint 30-min deduplication cooldown   │
                                 │                                                  │
                                 │ 3. SQLite Persistence (node:sqlite)              │
                                 │    • balasore_rss_articles                       │
                                 │    • weather_push_devices                        │
                                 │    • weather_push_dispatch_log                   │
                                 └───────────────────────┬──────────────────────────┘
                                                         │ Fan-Out Dispatch
                         ┌───────────────────────────────┼────────────────────────────┐
                         ▼                               ▼                            ▼
            ┌─────────────────────────┐    ┌──────────────────────────┐   ┌───────────────────────┐
            │ Expo Push API (Batched) │    │ Firebase Cloud Messaging │   │ HTTPS Alert Webhooks  │
            │ React Native / Expo App │    │ Android / iOS Native App │   │ SSRF-Validated Hosts  │
            └─────────────────────────┘    └──────────────────────────┘   └───────────────────────┘
```

## Core Modules

| File | Responsibility |
| --- | --- |
| `backend/node-service/rss_weather_push_architecture.js` | Unified Balasore RSS aggregator, OpenWeatherMap severe alert evaluator, Expo/FCM/Webhook push dispatcher, and scheduler lifecycle. |
| `backend/node-service/schema/rss_weather_push.sql` | Normalized SQLite schema for cached RSS articles, registered push tokens, and dispatch audit logs. |
| `backend/node-service/news_scraper.js` | Allowlisted Balasore/Odisha RSS sources, block detection (`Chandipur`, `Remuna`, `Nilagiri`, `Bhograi`, `Jaleswar`, `Soro`, etc.), and section classification. |
| `backend/node-service/weather_alerts.js` | OpenWeatherMap 2.5 + One Call 3.0 fetcher, threshold engine, SSE alert streaming, and SSRF webhook validator. |
| `backend/node-service/server.js` | HTTP API server wiring REST routes, persistent SQLite stores, and background schedulers. |

## REST API Contract

- `GET /api/rss/balasore?category=ALL&region=ALL&q=&limit=20&refresh=1`
  - Returns cached and curated Balasore local news from allowlisted RSS feeds, filterable by section (`Local News`, `Weather`, `Politics`, `Tourism`, `Community Updates`, `Sports`) and Balasore block.
- `GET /api/architecture/rss-weather-push`
  - Returns the live architecture blueprint, feed sync status, OpenWeatherMap configuration status, registered device breakdown, and recent push dispatch audit logs.
- `POST /api/alerts/expo-push/register`
  - Registers a mobile push token (`EXPO`, `FCM`, or `WEBHOOK`) with regional block (`BALASORE_DISTRICT`, `CHANDIPUR`, `REMUNA`, etc.), minimum severity (`WARNING`, `URGENT`, `CRITICAL`), and custom rainfall threshold (`mm/h`).
- `GET /api/alerts/expo-push/devices`
  - Lists active registered devices with masked/redacted tokens.
- `POST /api/alerts/weather/evaluate-push`
  - Evaluates current OpenWeatherMap conditions (or a supplied test payload) and triggers deduplicated push notifications across Expo Push, FCM, and HTTPS webhooks.
- `GET /api/news/stored` & `GET /api/pipeline/hourly` / `POST /api/pipeline/hourly/run`
  - Retrieves stored `NewsArticles` from MongoDB (`mongo_store.js`) and manages automated hourly background syncing of NewsAPI/RSS + OpenWeatherMap alerts.
- `GET /api/firebase/sync/status`, `POST /api/firebase/sync/run`, `GET /api/firebase/synced-data`
  - Runs and inspects automated Node.js -> Firebase Firestore (`news`, `weather_snapshots`, `weather_alerts`) and FCM (`balasore_severe_weather` topic) sync using NewsAPI, Balasore scrapers, and OpenWeatherMap APIs (`firebase_news_weather_sync.js`).

## React Native Frontend Architecture (`react-native-app/`)

| Module | Responsibility |
| --- | --- |
| `src/screens/BalasoreDashboardScreen.tsx` | Unified dashboard showing live OpenWeatherMap weather & severe weather alerts, GPS-ranked top tourism spots in Balasore, and district headlines. |
| `src/components/BalasoreTourismHotspotsMapList.tsx` | Interactive Google Maps view + searchable/filterable hotspot cards with live GPS tracking (`onUserLocationChange`), custom markers/callouts, and origin-to-destination Google Maps navigation. |
| `src/screens/HotspotDetailScreen.tsx` | Full landmark showcase with images, historical background (`historicalDescription` & era), live GPS distance, mini-map, and turn-by-turn GPS navigation button. |
| `src/services/gpsLocationService.ts` | Android/iOS GPS permission request, device coordinate acquisition, and Haversine distance calculation. |
| `src/navigation/RootNavigator.tsx` | Bottom tab navigation hosting Dashboard, Local News, Weather & Tide Alerts, and Interactive Tourism Map stacks. |

## Environment & Secret Configuration

Configure all secrets via the **Secrets panel** (or server-side environment variables) — never hardcode keys in source files:

- `OPENWEATHERMAP_API_KEY`: Required for live OpenWeatherMap Current, Forecast, and One Call 3.0 alert polling.
- `NEWS_API_KEY`: Optional NewsAPI key powering Balasore district news aggregation alongside allowlisted RSS & Cheerio HTML scrapers.
- `MONGODB_URI`: Optional MongoDB Atlas connection string (`mongo_store.js` falls back cleanly to SQLite document storage if unset).
- `FIREBASE_SERVICE_ACCOUNT_PATH` / `GOOGLE_APPLICATION_CREDENTIALS`: Server-side Firebase Admin SDK credentials for Firestore & FCM (`firebase-admin-init.js`).
- `FCM_SERVER_KEY`: Required for direct Firebase Cloud Messaging push fan-out.
- `EXPO_ACCESS_TOKEN`: Optional Bearer token for authenticated Expo Push API delivery.
- `GOOGLE_MAPS_API_KEY` / `MAPS_API_KEY`: Injected into React Native (`react-native-app/app.config.js`) for Google Maps markers and navigation.

