-- =============================================================================
-- Balasore 360 — Relational Database Schema (PostgreSQL / SQLite / Room-compatible)
-- Feature 1: 'Tourism Highlights' (Map Markers, High-Quality 4K Images,
--            Historical Context & Chronological Timeline, User Review System)
-- Feature 2: News & Weather Aggregator Periodic Storage Tables
-- =============================================================================

-- 1. Core Tourism Highlights Table (Map Coordinates + Historical Context + Aggregated Ratings)
CREATE TABLE IF NOT EXISTS tourism_highlights (
    id                      VARCHAR(64) PRIMARY KEY,
    slug                    VARCHAR(96) NOT NULL UNIQUE,
    name_en                 VARCHAR(160) NOT NULL,
    name_or                 VARCHAR(160) NOT NULL,
    name_hi                 VARCHAR(160) DEFAULT '',
    category                VARCHAR(32) NOT NULL CHECK (category IN ('BEACH', 'TEMPLE', 'NATURE', 'HERITAGE', 'ECO_TOURISM', 'CULTURE')),
    latitude                DOUBLE PRECISION NOT NULL,
    longitude               DOUBLE PRECISION NOT NULL,
    map_marker_label        VARCHAR(80) NOT NULL,
    map_pin_color_hex       VARCHAR(16) NOT NULL DEFAULT '#0284C7',
    distance_km_from_bls    NUMERIC(6, 2) NOT NULL DEFAULT 0.0,
    address                 TEXT NOT NULL,
    timings                 VARCHAR(120) NOT NULL DEFAULT '06:00 AM - 07:00 PM',
    entry_fee               VARCHAR(120) NOT NULL DEFAULT 'Free',
    best_season             VARCHAR(80) NOT NULL DEFAULT 'October - March',
    short_summary           TEXT NOT NULL,
    historical_era          VARCHAR(120) NOT NULL,
    dynasty_or_patron       VARCHAR(160) NOT NULL,
    historical_context_en   TEXT NOT NULL,
    historical_context_or   TEXT NOT NULL,
    architectural_notes     TEXT DEFAULT '',
    hero_image_4k_url       TEXT NOT NULL,
    average_rating          NUMERIC(3, 2) NOT NULL DEFAULT 4.80 CHECK (average_rating >= 1.0 AND average_rating <= 5.0),
    review_count            INTEGER NOT NULL DEFAULT 0 CHECK (review_count >= 0),
    is_featured             BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tourism_highlights_category_rating
    ON tourism_highlights (category, average_rating DESC);

CREATE INDEX IF NOT EXISTS idx_tourism_highlights_coords
    ON tourism_highlights (latitude, longitude);

-- 2. High-Quality 4K Image Gallery per Tourism Highlight
CREATE TABLE IF NOT EXISTS tourism_highlight_images (
    image_id                BIGSERIAL PRIMARY KEY,
    highlight_id            VARCHAR(64) NOT NULL REFERENCES tourism_highlights(id) ON DELETE CASCADE,
    image_url_4k            TEXT NOT NULL,
    drawable_res_name       VARCHAR(96) DEFAULT NULL,
    caption_en              VARCHAR(240) NOT NULL,
    caption_or              VARCHAR(240) DEFAULT '',
    resolution_tier         VARCHAR(24) NOT NULL DEFAULT '3840x2160_4K_UHD',
    photographer_credit     VARCHAR(120) DEFAULT 'Baleshwar 360 Heritage Archive',
    display_order           INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_tourism_images_highlight_order
    ON tourism_highlight_images (highlight_id, display_order ASC);

-- 3. Historical Context Milestones (Chronological Heritage Timeline per Site)
CREATE TABLE IF NOT EXISTS tourism_historical_milestones (
    milestone_id            BIGSERIAL PRIMARY KEY,
    highlight_id            VARCHAR(64) NOT NULL REFERENCES tourism_highlights(id) ON DELETE CASCADE,
    period_label            VARCHAR(64) NOT NULL,
    title_en                VARCHAR(180) NOT NULL,
    title_or                VARCHAR(180) DEFAULT '',
    description_en          TEXT NOT NULL,
    sort_order              INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_tourism_milestones_highlight_order
    ON tourism_historical_milestones (highlight_id, sort_order ASC);

-- 4. User Reviews & Ratings Table for Tourism Highlights
CREATE TABLE IF NOT EXISTS tourism_highlight_reviews (
    review_id               VARCHAR(64) PRIMARY KEY,
    highlight_id            VARCHAR(64) NOT NULL REFERENCES tourism_highlights(id) ON DELETE CASCADE,
    highlight_slug          VARCHAR(96) NOT NULL,
    user_id                 VARCHAR(96) NOT NULL DEFAULT 'guest_explorer',
    reviewer_name           VARCHAR(120) NOT NULL,
    reviewer_locality       VARCHAR(120) NOT NULL DEFAULT 'Balasore, Odisha',
    visit_type              VARCHAR(48) NOT NULL DEFAULT 'FAMILY' CHECK (visit_type IN ('SOLO', 'FAMILY', 'PILGRIMAGE', 'HERITAGE_TRAIL', 'PHOTOGRAPHY')),
    rating                  INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment                 TEXT NOT NULL,
    helpful_votes           INTEGER NOT NULL DEFAULT 0,
    is_verified_visit       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tourism_reviews_highlight_recent
    ON tourism_highlight_reviews (highlight_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tourism_reviews_slug_rating
    ON tourism_highlight_reviews (highlight_slug, rating DESC);

-- 5. Periodic News & Weather Aggregator Snapshot Table
CREATE TABLE IF NOT EXISTS aggregated_news_weather_snapshots (
    snapshot_id             VARCHAR(64) PRIMARY KEY,
    district                VARCHAR(80) NOT NULL DEFAULT 'Balasore, Odisha',
    date_key_ist            CHAR(10) NOT NULL,
    weather_provider        VARCHAR(32) NOT NULL,
    temperature_c           NUMERIC(4, 1) NOT NULL,
    feels_like_c            NUMERIC(4, 1) NOT NULL,
    humidity_pct            INTEGER NOT NULL,
    wind_speed_kmh          NUMERIC(5, 1) NOT NULL,
    condition_summary       VARCHAR(120) NOT NULL,
    forecast_json           JSONB NOT NULL,
    active_alerts_json      JSONB NOT NULL,
    top_news_json           JSONB NOT NULL,
    news_article_count      INTEGER NOT NULL DEFAULT 0,
    fetched_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_aggregator_snapshots_date_recent
    ON aggregated_news_weather_snapshots (date_key_ist DESC, fetched_at DESC);
