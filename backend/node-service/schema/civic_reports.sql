-- Balasore (Baleshwar) Civic Eye Community Reports Schema
-- Compatible with SQLite 3.35+ (Node.js node:sqlite) and PostgreSQL 15+

CREATE TABLE IF NOT EXISTS civic_eye_reports (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    category VARCHAR(32) NOT NULL CHECK (
        category IN ('POTHOLES', 'SANITATION', 'LIGHTING', 'DRAINAGE', 'WATER_SUPPLY')
    ),
    description TEXT NOT NULL,
    ward VARCHAR(80) NOT NULL DEFAULT 'Balasore Municipality',
    address VARCHAR(240) NOT NULL DEFAULT 'Balasore, Odisha',
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90.0 AND 90.0),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180.0 AND 180.0),
    status VARCHAR(24) NOT NULL DEFAULT 'REPORTED' CHECK (
        status IN ('REPORTED', 'IN_PROGRESS', 'RESOLVED')
    ),
    photo_url TEXT DEFAULT '',
    upvotes INTEGER NOT NULL DEFAULT 1 CHECK (upvotes >= 0),
    reporter_name VARCHAR(80) NOT NULL DEFAULT 'Balasore Citizen',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_civic_reports_category
    ON civic_eye_reports (category);

CREATE INDEX IF NOT EXISTS idx_civic_reports_status
    ON civic_eye_reports (status);

CREATE INDEX IF NOT EXISTS idx_civic_reports_upvotes
    ON civic_eye_reports (upvotes DESC);

INSERT OR IGNORE INTO civic_eye_reports (
    id, title, category, description, ward, address, latitude, longitude,
    status, photo_url, upvotes, reporter_name
) VALUES
(
    'civic_station_sq_pothole',
    'Deep Pothole Near Balasore Station Square',
    'POTHOLES',
    'Waterlogged pothole near the auto-rickshaw bay slows peak evening commuters heading toward Sahadevkhunta.',
    'Ward 14 - Station Square',
    'Station Square Approach Road, Balasore',
    21.4945, 86.9212,
    'IN_PROGRESS', '', 19, 'S. Mohanty'
),
(
    'civic_motiganj_sanitation',
    'Overflowing Waste Bin Behind Motiganj Market',
    'SANITATION',
    'Evening vegetable market waste bin needs extra municipal clearance ahead of weekend haat.',
    'Ward 08 - Motiganj',
    'Motiganj Bazar Lane, Balasore',
    21.4911, 86.9334,
    'REPORTED', '', 14, 'P. Behera'
),
(
    'civic_chandipur_road_lights',
    'Four Streetlights Out Along Chandipur Road',
    'LIGHTING',
    'LED streetlight stretch near Proof Road junction has been flickering and dark after 7 PM.',
    'Ward 21 - Proof Road',
    'Chandipur Road, Balasore',
    21.4776, 86.9562,
    'REPORTED', '', 27, 'R. Nayak'
),
(
    'civic_ot_road_drainage',
    'Storm Drain Desilting Needed at OT Road',
    'DRAINAGE',
    'Culvert grating near FM College crossing accumulates rainwater during coastal squalls.',
    'Ward 19 - FM College',
    'OT Road, Balasore',
    21.4864, 86.9178,
    'RESOLVED', '', 32, 'A. Panda'
),
(
    'civic_sahadevkhunta_water',
    'Low Drinking Water Pressure Near Bus Stand',
    'WATER_SUPPLY',
    'Morning municipal supply pressure drops after 7:30 AM in the eastern lane behind Sahadevkhunta.',
    'Ward 12 - Sahadevkhunta',
    'Sahadevkhunta Bus Stand Road, Balasore',
    21.4988, 86.9249,
    'IN_PROGRESS', '', 11, 'M. Das'
);
