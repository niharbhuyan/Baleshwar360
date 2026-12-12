# Baleshwar 360 — Full-Stack Architecture & Google Play Store Deployment Guide

This workspace includes a **production-ready full-stack platform**:
- **Native Android App (`app/`)**: Kotlin + Jetpack Compose app (`com.niharsales.baleshwar360`, `minSdk 24`, `targetSdk 36`, R8 minification + resource shrinking enabled, signed `app-release.aab`).
- **Node.js Backend (`backend/node-service/`)**: Automated RSS/NewsAPI/Cheerio news ingestion, OpenWeatherMap + Open-Meteo real-time weather alerts, Chandipur harmonic tide calculations, FCM/Expo/Webhook push fan-out, and Balasore tourism APIs backed by SQLite/MongoDB/Firebase.
- **React Native / Expo Client (`react-native-app/`)**: Cross-platform mobile client consuming the Node.js backend with Google Maps (`react-native-maps`), GPS distance tracking, and push notification registration.

---

## 1. Backend & Automated Data Pipelines (`backend/node-service/`)

See [`docs/BALASORE_BACKEND_ARCHITECTURE.md`](docs/BALASORE_BACKEND_ARCHITECTURE.md) for the full architectural diagram and schema contracts.

### Key Automated Schedules
- **Daily Morning & Digest Cron (`daily_scheduler.js`, `balasore_morning_cron_service.js`)**: Runs at `06:00 IST` (`0 6 * * *`) to scrape/parse local Balasore & Odisha news (`Google News RSS`, `Sambad`, `Pragativadi`, `OrissaPOST`, `OdishaBytes`), fetch OpenWeatherMap/Open-Meteo forecasts, and store normalized snapshots.
- **4-Hour & Hourly Pipelines (`four_hour_task_runner.js`, `hourly_pipeline.js`, `firebase_news_weather_sync.js`)**: Keeps news, river gauge/cyclone advisories, and Firestore (`news`, `weather_snapshots`, `weather_alerts`) synchronized automatically.
- **On-Device Android Sync (`DailyNewsWeatherSyncWorker.kt`, `HourlyMultiSourceNewsSyndicator.kt`)**: WorkManager jobs keep local Room caches fresh offline-first.

### Required Environment Secrets
Set these in **AI Studio Secrets** (for Android `BuildConfig`) or your server environment (never commit real keys):
- `OPENWEATHERMAP_API_KEY` — Live OpenWeatherMap weather & One Call alerts (automatic keyless Open-Meteo fallback if unset)
- `NEWS_API_KEY` — Optional NewsAPI key (RSS + Cheerio regional scrapers operate without it)
- `MAPS_API_KEY` / `GOOGLE_MAPS_API_KEY` — Google Maps SDK & `react-native-maps`
- `MONGODB_URI` — Optional MongoDB Atlas cluster (falls back to `node:sqlite`)
- `GOOGLE_APPLICATION_CREDENTIALS` / `FCM_SERVER_KEY` — Firebase Admin & push dispatch

### Run & Test Backend Locally
```bash
npm test --prefix backend/node-service
npm start --prefix backend/node-service
```

---

## 2. Tourism Hotspots Feature (Attractions, Heritage & Beaches)

- **Native Android (`app/src/main/java/com/example/ui/features/tourism/` & `BaleshwarDistrictMapScreen.kt`)**: Interactive category filters (`Beach`, `Temple`, `Heritage`, `Nature`), historical context, photo galleries, ratings/reviews, offline OSMDroid tiles + Google Maps SDK pins, 500m Heritage geofence alerts, and turn-by-turn directions.
- **Backend + React Native (`backend/node-service/tourism_store.js` & `react-native-app/src/components/BalasoreTourismHotspotsMapList.tsx`)**: Full REST CRUD + spatial bounding-box/Haversine search (`/api/tourism/locations`, `/api/tourism/hotspots`), live GPS distance ranking, and `HotspotDetailScreen.tsx`.

---

## 3. Packaging & Publishing to Google Play Store

### A. Native Android App (`com.niharsales.baleshwar360`) — Recommended for Play Console
1. **Verify signing key**: Keep `my-upload-key.jks` (or `my-upload-key.jks.base64` decoded automatically in `app/build.gradle.kts`) in the project root. Reference certificate: `play_store_release_kit/upload_certificate.pem`.
2. **Run full verification & build the signed `.aab`**:
   ```bash
   chmod +x scripts/build_and_verify_release.sh
   ./scripts/build_and_verify_release.sh
   ```
   Output bundle: `app/build/outputs/bundle/release/app-release.aab` (with R8 ProGuard mapping included for Google Play Console deobfuscation).
3. **Complete Play Console Store Listing & App Content**:
   - Store copy, icon (`512x512`), feature graphic (`1024x500`), and screenshots: `play_store_release_kit/PLAY_STORE_LISTING_COPY.md`
   - Data Safety, Advertising ID (`AD_ID`), and content declarations: `play_store_release_kit/DATA_SAFETY_AND_APP_CONTENT_ANSWERS.md`
   - Privacy Policy & Data Deletion pages: `privacy.html`, `data-deletion.html`
   - **Developer Website** (for AdMob `app-ads.txt` verification): Set to `https://niharbhuyan.github.io` in **Play Console -> Store presence -> Store settings -> Developer contact details -> Website**, serving `https://niharbhuyan.github.io/app-ads.txt`.
4. **Upload & Rollout**: In **Google Play Console -> Production -> Create new release**, upload `app-release.aab`, review warnings, and submit for review.

### B. React Native / Expo Client (`react-native-app/`) via EAS Build
If publishing the standalone React Native client (`react-native-app/eas.json`):
```bash
cd react-native-app
npm install
npx eas-cli login
# Build production signed Android App Bundle (.aab)
npx eas build --platform android --profile production
# Submit built .aab to Google Play Store (upload Google Play Service Account JSON via eas credentials)
npx eas submit --platform android --profile production
```
