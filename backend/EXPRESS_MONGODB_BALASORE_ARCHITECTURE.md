# Balasore 360 — News & Weather Aggregator + Tourism Highlights Backend Architecture

## 1. System Overview & Periodic Aggregation Pipeline

The Balasore 360 backend (`backend/node-service/express_balasore_service.js` and `backend/node-service/schema/mongodb_balasore_schemas.js`) powers:
1. **Periodic News & Weather Aggregator**: Polls regional Odisha news feeds and weather forecasting APIs every 15 minutes (`startAutoScheduler({ intervalMs: 15 * 60 * 1000 })`), deduplicates articles via SHA-256 URL fingerprints, scores Balasore geographical relevance (`0–100`), computes 5-day coastal forecasts & severe weather alerts, and exposes a unified frontend-ready feed at `GET /api/v1/aggregator/feed`.
2. **Tourism Highlights & Review System**: Stores Balasore tourist highlights (Chandipur Beach, Panchalingeswar, Remuna Khirachora Gopinath, Raibania Medieval Fort, Emami Jagannath, Kuldiha Wildlife Sanctuary, Talsari Beach, Bichitrapur Mangrove Eco-Park) with GeoJSON `2dsphere` map coordinates, high-quality 4K (`3840x2160`) image galleries, historical context & timelines, and live user reviews (`GET/POST /api/v1/tourism/highlights/:slug/reviews`).

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                     PERIODIC AGGREGATOR SCHEDULER (Every 15m)                │
├──────────────────────────────────────┬───────────────────────────────────────┤
│ 1. Regional News Ingestion           │ 2. Weather Forecasting Ingestion      │
│ • Sambad English RSS                 │ • OpenWeatherMap 2.5 / One Call 3.0   │
│ • OTV News Odisha RSS                │   (Current + 5-Day Forecast)          │
│ • Pragativadi Daily RSS              │ • Open-Meteo Forecast & Marine API    │
│ • Dharitri Odia RSS                  │   (7-Day Max/Min, Rain %, Wind Gusts) │
│ • Google News Balasore Search Feed   │ • Balasore Coastal Alert Evaluator    │
│ • NewsAPI.org / GNews REST API       │   (Cyclone Wind, Heatwave, Flood)     │
└──────────────────┬───────────────────┴───────────────────┬───────────────────┘
                   ▼                                       ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│            NORMALIZATION, DEDUPLICATION & DATABASE PERSISTENCE               │
│ • SHA-256 `urlHash` unique index + 22 Balasore block/town keyword weights    │
│ • MongoDB: `LocalNewsArticles`, `WeatherSnapshots`, `TourismHotspots`,       │
│            `TourismHighlightReviews`                                         │
│ • SQL/Room: `tourism_highlights`, `tourism_highlight_images`,                │
│             `tourism_historical_milestones`, `tourism_highlight_reviews`     │
└──────────────────────────────────────┬───────────────────────────────────────┘
                                       ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                        REST API ENDPOINTS FOR FRONTEND                       │
│ • GET  /api/v1/aggregator/feed                      (Unified News+Weather)   │
│ • GET  /api/v1/tourism/highlights                   (Markers+4K+History)     │
│ • GET  /api/v1/tourism/highlights/:slug/reviews     (Site Reviews & Stats)   │
│ • POST /api/v1/tourism/highlights/:slug/reviews     (Submit 1-5★ Review)     │
│ • GET  /api/v1/news/daily                           (Filtered Daily News)    │
│ • GET  /api/v1/weather/realtime                     (Current + 5-Day + Alert)│
└──────────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Researched APIs for Balasore Local News & Weather Forecasting

### A. Local News APIs & Regional Syndication Feeds
| Source / API | Protocol & Endpoint | Auth | Coverage & Why Chosen for Balasore |
| :--- | :--- | :--- | :--- |
| **Sambad English RSS** | `https://sambadenglish.com/feed/` (RSS 2.0) | Public | Leading Odisha daily covering Balasore civic administration, Fakir Mohan University, and Chandipur DRDO updates. |
| **OTV News Odisha RSS** | `https://odishatv.in/feed` (RSS 2.0) | Public | Fastest breaking news & IMD cyclone/flood bulletins for North Odisha and Subarnarekha/Budhabalanga basins. |
| **Pragativadi & Dharitri RSS** | `https://pragativadi.com/feed/` & `https://www.dharitri.com/feed/` | Public | Bilingual English + Odia (`or`) coverage of Remuna, Nilagiri, Soro, Jaleswar, and Bhograi blocks. |
| **Google News Balasore Feed** | `https://news.google.com/rss/search?q=Balasore+OR+Baleshwar+OR+Chandipur+Odisha` | Public | Multi-publisher district query aggregating verified hyper-local Balasore headlines. |
| **NewsAPI.org / GNews API** | `https://newsapi.org/v2/everything?q=Balasore+OR+Baleshwar+OR+Chandipur` | `NEWS_API_KEY` | Structured JSON metadata with article hero images (`urlToImage`) and publication timestamps. |

### B. Weather Forecasting & Coastal Alert APIs
| Provider / API | Endpoint (`lat=21.4942, lon=86.9336`) | Auth | Telemetry & Forecast Capabilities |
| :--- | :--- | :--- | :--- |
| **OpenWeatherMap API 2.5 / One Call 3.0** | `https://api.openweathermap.org/data/2.5/weather` & `/forecast` | `OPENWEATHER_API_KEY` | Real-time temperature, feels-like, humidity, pressure (hPa), wind speed, 1h rainfall (mm), and 5-day forecast. |
| **Open-Meteo Forecast & Marine API** | `https://api.open-meteo.com/v1/forecast?latitude=21.4942&longitude=86.9336&timezone=Asia/Kolkata` | Zero-Key Public | High-availability 7-day `temperature_2m_max/min`, `precipitation_probability_max`, and `wind_speed_10m_max` without API key rate-limit failures. |

---

## 3. Database Schema for 'Tourism Highlights' & User Reviews

### A. Relational SQL DDL (`backend/node-service/schema/tourism_highlights_and_reviews.sql`)
- `tourism_highlights`: Stores `id`, `slug`, `name_en`, `name_or`, `category`, `latitude`, `longitude`, `map_marker_label`, `map_pin_color_hex`, `historical_era`, `dynasty_or_patron`, `historical_context_en`, `historical_context_or`, `hero_image_4k_url`, `average_rating`, and `review_count`.
- `tourism_highlight_images`: 1-to-many high-resolution 4K (`3840x2160`) photo gallery with bilingual captions and local drawable fallbacks.
- `tourism_historical_milestones`: Ordered chronological timeline milestones (`period_label`, `title_en`, `description_en`) for each site.
- `tourism_highlight_reviews`: User review records (`review_id`, `highlight_id`, `reviewer_name`, `reviewer_locality`, `visit_type`, `rating` 1–5, `comment`, `created_at`).

### B. MongoDB Collections (`backend/node-service/schema/mongodb_balasore_schemas.js`)
- `TourismHotspots` (`TOURISM_HOTSPOTS_SCHEMA`): Indexed with `{ location: '2dsphere' }`, storing `mapMarker`, `images[]` (4K URLs + captions), `historicalContext` (`era`, `dynastyOrPatron`, `narrativeEn`, `narrativeOr`, `timelineMilestones[]`), `rating`, and `reviewCount`.
- `TourismHighlightReviews` (`TOURISM_HIGHLIGHT_REVIEWS_SCHEMA`): Indexed with `{ highlightSlug: 1, createdAt: -1 }`, storing validated user ratings and comments and automatically recalculating the parent site's `rating` and `reviewCount`.
