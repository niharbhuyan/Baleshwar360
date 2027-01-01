package com.example.ui.viewmodel

sealed interface CivicEyeSubmitStatus {
    data object Idle : CivicEyeSubmitStatus
    data object Submitting : CivicEyeSubmitStatus
    data class SyncedToFirestore(
        val reportId: String,
        val latitude: Double?,
        val longitude: Double?,
        val hasPhoto: Boolean
    ) : CivicEyeSubmitStatus
    data class SavedOffline(
        val reportId: String,
        val message: String
    ) : CivicEyeSubmitStatus
    data class Error(val message: String) : CivicEyeSubmitStatus
}

enum class AppTab {
    HOTSPOTS,
    NEWS,
    WEATHER,
    ESSENTIALS
}

enum class UniqueFeatureSheetType {
    HORSESHOE_CRAB,
    DEFENSE_TRAIL,
    REMUNA_PRASAD_ARTISANS,
    CYCLONE_RESILIENCE,
    HARBOR_CATCH_RATES,
    ELEPHANT_PASSPORT,
    // 8 Core Feature Hubs:
    CHANDIPUR_TIDE_TIMER,
    OFFLINE_TIDE_DASHBOARD,
    CYCLONE_SHELTER_FINDER,
    BALASORE_FOOD_TRAIL,
    BILINGUAL_HERITAGE_AUDIO,
    TRANSIT_FARE_ESTIMATOR,
    KULDIHA_SAFARI_COMPANION,
    TRAVEL_JOURNAL,
    BLOOD_AND_DIALYSIS_DIRECTORY,
    // 7 Daily Auto-Updated Features:
    KASAFAL_RED_CRABS,
    NILAGIRI_STONE_SABAI,
    BALARAMGADI_ESTUARY,
    COLONIAL_HERITAGE_WALK,
    TALASARI_AUCTION_MONITOR,
    BALESWARIYA_DIALECT_PROVERBS,
    PAN_BARAJA_AGRO,
    // 10 Next-Gen Daily Auto-Updated Features:
    BICHITRAPUR_MANGROVE_BOATING,
    CHANDANESWAR_CHADAK_MELA,
    PANCHALINGESWAR_STREAM_SAFETY,
    DARK_SKY_BIOLUMINESCENCE,
    BELL_METAL_ARTISANS,
    BUDDHIST_JAIN_CIRCUIT,
    HEIRLOOM_RICE_AGRO,
    LAKHANNATH_ZAMINDARI,
    BUDHABALANGA_RIVER_ANGLING,
    CYCLONE_ORAL_HISTORY,
    // Healthcare & Medical Daily Auto-Updated Suites:
    DOCTORS_DIRECTORY,
    MEDICINE_STORES_DIRECTORY,
    POLYCLINIC_DIRECTORY,
    PATHOLOGY_LAB_DIRECTORY,
    PRIVATE_HOSPITAL_DIRECTORY,
    // Hydrology & Artisan Marketplace Sheets:
    RIVER_FLOOD_TELEMETRY,
    MATI_MANISHA_ARTISANS,
    // Google Maps Explorer (Hotspots & Cyclone Shelters)
    BALASORE_MAP_EXPLORER,
    // Dedicated Baleshwar Road Map (NH-16, NH-18, SH-57, SH-19, Coastal & Town Corridors)
    BALESHWAR_ROAD_MAP,
    // Unified Balasore Tourism Hotspots Hub (Attractions, Historical Sites & Restaurants + Interactive Map)
    BALASORE_TOURISM_HOTSPOTS_HUB,
    // 6 Extended Unique Suites with Auto-Updating Telemetry
    SALT_PAN_HERITAGE,
    HILSA_MIGRATION,
    KULDIHA_ELEPHANT_CORRIDOR,
    CHHENA_GAJA_HOT_BATCH,
    RIVER_FERRY_SCHEDULE,
    ODIA_SAHITYA_REVIVAL,
    // Suggested Innovations:
    ASK_BALASORE_AI,
    INCOIS_OCEAN_ADVISORY,
    ODIA_PANJIKA_CALENDAR,
    RAIBANIA_AUDIO_WALK,
    BLOOD_AND_BED_PULSE,
    CITIZEN_CIVIC_EYE,
    // Next Generation Auto-Update Suites
    TOTO_AUTO_FARE_CARD,
    BALASORE_CAMPUS_CAREER_BOARD,
    BALASORE_AUTO_UPDATE_CENTER,
    BALASORE_SMART_CITIZEN_HUB,
    BALASORE_CITIZEN_PLUS_HUB,
    // 7 New Suites with Live Telemetry & Auto-Updates
    BALASORE_JUNCTION_RADAR,
    BALESWARI_PAAN_KRUSHI_MANDI,
    NIGHT_CHEMIST_SANJEEVANI,
    BALESWAR_MAHOTSAV_CHADAK,
    NILAGIRI_STONE_ARTISAN,
    TPNODL_WATCO_MONITOR,
    TALASARI_MANGROVE_EXPLORER,
    // 7 Citizen, Maritime, Nature & Healthcare Suites
    MO_SEVA_KENDRA_CITIZEN,
    MARINE_FISHERMEN_SAFETY,
    KULDIHA_ECO_CAMP_SAFARI,
    FM_MCH_MEDICAL_COLLEGE_OPD,
    SABAI_GRASS_MISSION_SHAKTI,
    BALASORE_MARITIME_COLONIAL,
    BALASORE_STUDENT_CAREER_SCHOLARSHIP,
    // 7 Advanced Coastal, Safety, Culture, Health, Agro, Civic & Highway Suites
    DRDO_CHANDIPUR_SAFETY_RADAR,
    SUBARNAREKHA_SLUICE_FLOOD_RADAR,
    NILAGIRI_CHHAU_CULTURAL_GUILD,
    DHH_BLOOD_BANK_LIVE_RADAR,
    PAN_BARAJA_AQUA_SHRIMP_DESK,
    BALASORE_COURT_LEGAL_AID_DESK,
    NH16_HIGHWAY_PATROL_TRAUMA_SOS,
    // 7 Special Automated Hubs with Live Telemetry
    PANCHALINGESWAR_KULDIHA_SAFARI,
    SER_BALASORE_RAILWAY_JUNCTION,
    NOCCI_INDUSTRIAL_B2B_SKILL,
    TALSARI_BICHITRAPUR_MANGROVE_PILOT,
    FAKIR_MOHAN_BHASHA_LITERATURE,
    BALESWARI_CUISINE_SWEET_HERITAGE,
    TPNODL_WATCO_UTILITY_HOTLINE,
    // 7 Features with Auto Updates:
    DHAN_MANDI_MSP_PROCUREMENT,
    NILAGIRI_GRANITE_STONEWARE_GUILD,
    BAHANAGA_NHAI_RAPID_TRAUMA_NETWORK,
    BHUSANDESWAR_CHANDANESWAR_PILGRIMAGE,
    SENIOR_CITIZEN_SEVA_SETU,
    BALASORE_HIGHER_EDUCATION_HUB,
    BALASORE_MO_BUS_CRUT_NAVIGATOR,
    // 7 Coastal, Resilience, Heritage, Health, Agro, Transit & Nature Auto-Updated Suites:
    AQUA_SHRIMP_HATCHERY_RADAR,
    COASTAL_CYCLONE_SHELTER_NETWORK,
    MARITIME_FOREIGN_LOGE_TRAIL,
    RURAL_MOBILE_TELEMEDICINE_NETWORK,
    BALESWARI_BETEL_PADDY_COOPERATIVE,
    COASTAL_CRUT_INTERDISTRICT_BUS_RADAR,
    HORSESHOE_CRAB_INTERTIDAL_PROTECTION,
    CITIZEN_FEEDBACK_PORTAL,
    FCM_SEVERE_WEATHER_ALERT,
    // 6 Next-Gen Auto-Updated Suites:
    COASTAL_MARINE_AUDIO_RADIO,
    CYCLONE_SURGE_EVACUATION_ROUTER,
    BALARAMGADI_MANDI_PRICE_INDEX,
    TEMPLE_AARTI_KHIRA_BHOG_COMPANION,
    FM_MCH_EMERGENCY_BLOOD_NETWORK,
    MO_BALASORE_CIVIC_STORM_REPORTER,
    // 6 Defense, Agro, Transit, Campus, Culinary & Energy Suites:
    ITR_MISSILE_COASTAL_TRACKER,
    SUBARNAREKHA_CROP_ADVISORY,
    BALASORE_SMART_TRANSIT_TRACKER,
    FAKIR_MOHAN_STUDENT_HUB,
    BALESWARI_CUISINE_EXPLORER,
    TPNODL_POWER_OUTAGE_RADAR,
    // 6 Coastal Nocturnal, Medical Emergency, Tribal Craft, Freedom Trail, Eco-Corridor & Cashew Mandi Suites:
    CHANDIPUR_BIOLUMINESCENCE_EXPLORER,
    BALASORE_SNAKEBITE_ANTI_VENOM,
    NILAGIRI_DOKRA_CRAFT_GUILD,
    BAGHA_JATIN_FREEDOM_TRAIL,
    KULDIHA_ECO_CORRIDOR_FIRE_RADAR,
    BHOGRAI_CASHEW_GROUNDNUT_MANDI,
    // 6 Medieval Heritage, Deep-Sea Trawlers, Lacquer Guild, Blood Grid, River Sluice & Youth Wellness Suites:
    RAIBANIA_FORTRESS_VAULT,
    BALARAMGADI_TRAWLER_FLEET_RADAR,
    NILAGIRI_LACQUER_BAMBOO_GUILD,
    BALASORE_DISTRICT_BLOOD_DONOR_GRID,
    SUBARNAREKHA_FLOOD_SLUICE_TELEMETRY,
    BALASORE_YOUTH_WELLNESS_STUDY_CIRCLE,
    // Google Maps Pre-cached Offline Map Tiles & Outage Navigation
    BALASORE_OFFLINE_MAP_TILES,
    // 6 Coastal SOS, Culinary GI, Micro-Ward Flood, Elephant Sentinel, Student Career & Solar Radar Suites:
    MARINE_FISHERMEN_HIGH_SEAS_SOS,
    BALESWARI_CULINARY_GI_TRAIL,
    WARD_FLOOD_EVACUATION_ROUTER,
    KULDIHA_ELEPHANT_CORRIDOR_SENTINEL,
    STUDENT_CAREER_LIBRARY_PULSE,
    ROOFTOP_SOLAR_TPNODL_RADAR,
    // 8 Eco-Tourism, Sanctum, Fish Mandi, Transit, Civic Sanitation, Industrial Jobs & Krushak PACS Suites:
    TALASARI_UDAYPUR_RED_CRAB_SAFARI,
    PANCHALINGESWAR_WATERFALL_TREK_MONITOR,
    EMAMI_JAGANNATH_REMUNA_HERITAGE,
    BALARAMGADI_FISH_MANDI_RATES,
    TOWN_AUTO_RICKSHAW_FARE_CALCULATOR,
    WARD_SANITATION_GARBAGE_VEHICLE_TRACKER,
    BALASORE_INDUSTRIAL_JOB_APPRENTICE_BOARD,
    KRUSHAK_PACS_MANDI_GRAIN_RADAR,
    // Auto-Updated New Features Suite
    OLIVE_RIDLEY_MARINE_WILDLIFE,
    AIIMS_DHH_OPD_BED_TRACKER,
    OFFLINE_CYCLONE_SAFETY_TOOLKIT,
    // Offline Room Database Civic Reports Suite
    MY_CIVIC_REPORTS,
    // OpenWeatherMap Real-Time Telemetry & 3-Day Forecast Suite
    OPEN_WEATHER_MAP,
    // Google Maps Coastal Precipitation Radar & Storm Tracking Suite
    COASTAL_WEATHER_RADAR_MAP,
    // Odia Culture & Daily Horoscope Astrology Suite
    ODIA_CULTURE_SECTION,
    // Odia Festivals & Important Cultural Dates Room Suite
    ODIA_FESTIVALS,
    // Google Maps Tourism Hotspots & Distance Markers Carousel
    TOURISM_HOTSPOTS,
    // Live Balasore City Bus & Public Transit API Suite
    LOCAL_TRANSPORT,
    // Live Balasore Bus Stand (Sahadevkhunta) Room Database Schedules
    BALASORE_BUS_STAND_LIVE_SCHEDULES,
    // Nearest Emergency Services Map relative to user position
    NEAREST_EMERGENCY_SERVICES_MAP,
    // 5 New Features Suite:
    CHANDIPUR_VANISHING_SEA_CLOCK,
    COASTAL_CYCLONE_PREPAREDNESS,
    BALASORE_DAY_TRIP_PLANNER,
    BALARAMGADI_SEAFOOD_INDEX,
    BALASORE_PHOTO_SPOTS_CHECKLIST,
    // Real-Time Balasore Train Running Status & Push Notification Alerts Suite
    BALASORE_LIVE_TRAIN_STATUS,
    // Location-Based Cyclone Shelter & Block Helpline Home Screen Widget Manager
    CYCLONE_SHELTER_WIDGET_MANAGER,
    // OSMDroid Offline Tourism Map & Tiles Provider Suite
    OSM_OFFLINE_TOURISM_MAP,
    // D3 Historical Weather and Tidal Trends Analytics Suite
    HISTORICAL_D3_WEATHER_TIDAL_TRENDS,
    // ML Kit Official Balasore Tourism & Event Information Posters QR Scanner Suite
    OFFICIAL_TOURISM_EVENT_POSTER_SCANNER,
    // Offline-first Coil Zoomable Gallery & Travel Itinerary Suite
    BALASORE_TOURISM_GALLERY,
    // WorkManager Battery & Data Sync Health Dashboard with Smart Sync mode
    APP_HEALTH_DASHBOARD,
    // Battery Health Monitor & Background Services Energy Longevity Dashboard
    BATTERY_HEALTH_MONITOR,
    // Google Play Store Verified In-App Privacy Policy & User Data Compliance
    PRIVACY_POLICY,
    // Real-Time Transport Alerts (Train & Bus Room Database Cache + FCM Delay Push)
    TRANSPORT_ALERTS,
    // Interactive Tourism Map with Hotspot Pins, Timings, Contact Info & Community Reviews
    TOURISM_INTERACTIVE_MAP,
    // User Authentication & Profile (Google Sign-In, Cloud Favorites, Weather Prefs & Bookmarks)
    USER_PROFILE_AUTH,
    // Real-Time Push Notification Alert Center & Live Simulator
    PUSH_NOTIFICATION_CENTER,
    // Offline Mode & Data Hub (News, Weather Forecasts, Tourism Caching & Smart Storage)
    OFFLINE_MODE_MANAGER,
    // Text-To-Speech Historical Landmarks Audio Guide Engine
    HISTORICAL_LANDMARK_AUDIO_GUIDE,
    // Offline OSMDroid Civic Issues Map & Proximity Radar
    CIVIC_ISSUES_MAP,
    // Dedicated OSMDroid Balasore Civic Eye Incident Layers Map (toggle Potholes, Sanitation, Drainage, Water, Lights)
    CIVIC_EYE_LAYERS_MAP,
    // Chronological scrollable history list of all Civic Eye incidents with timestamps and status indicators
    CIVIC_EYE_HISTORY,
    // Balasore Municipality All 31 Administrative Wards Directory & Sanitation Hub
    MUNICIPAL_WARDS_DIRECTORY,
    // Administrative Moderator Panel (Add, Edit & Remove Local News, Weather & Tourism Hotspots)
    ADMIN_MODERATOR_PANEL,
    // Augmented Reality (AR) Historical Landmark Camera Overlay
    AR_LANDMARK_CAMERA,
    // Citizen Contribution Leaderboard (Civic Eye reports, resolutions, impact points & tiers)
    CITIZEN_CONTRIBUTION_LEADERBOARD,
    // Balasore Movie Theatres, Multiplexes & Live Showtimes Directory
    BALASORE_MOVIE_THEATRES,
    // Balasore Community Forum (Create posts, reply to discussions, Local News, Events & Tourism)
    COMMUNITY_FORUM,
    // Balasore Real-Time Local Bus Tracker (Static Route JSON + Mock API Live Arrivals)
    LOCAL_BUS_TRACKER,
    // Chandipur Vanishing Sea 30-Min Tide Reminder & Custom Alert Sound Settings Screen
    CHANDIPUR_TIDE_REMINDER_SETTINGS,
    // Smart Commute (BLS-BBS/HWH Trains & Local Buses) + Balaramgadi Harbor & Motiganj Mandi Price Board
    SMART_COMMUTE_MANDI_BOARD,
    // Odia & English Voice News Reader & Audio Briefings ("Listen to Balasore Today")
    BALASORE_AUDIO_BRIEFING,
    // Subarnarekha & Budhabalanga Flood & Cyclone Early-Warning Tracker
    SUBARNAREKHA_BUDHABALANGA_EARLY_WARNING,
    // Balasore Local Haat, GI Crafts & Culinary Guide
    BALASORE_HAAT_GI_CRAFTS_CULINARY,
    // Citizen Ward Scorecard & Before/After Resolution Wall
    CITIZEN_WARD_SCORECARD_RESOLUTION_WALL,
    // Interactive Heritage Audio Walking Tours & Passport Stamps
    HERITAGE_AUDIO_WALKING_PASSPORT,
    // 6 New Smart AI, Widget, Carpool, Cloud Passport & Offline SOS Suites:
    AI_CIVIC_GRIEVANCE_DRAFTER,
    TIDE_WEATHER_GLANCE_WIDGET_HUB,
    AI_ODIA_SIGNBOARD_TRANSLATOR,
    BALASORE_CARPOOL_SHARE,
    CLOUD_HERITAGE_PASSPORT_SYNC,
    OFFLINE_CYCLONE_SOS_BEACON,
    // Balasore District Gas Agencies (Indane, Bharatgas, HP Gas), Petrol Pumps, CNG & EV Charging Hubs
    BALASORE_FUEL_GAS_UTILITIES,
    // Complete District Directory (Schools, Colleges, Universities, Engineering, Medical, Anganwadi, Temples, Hospitals, Clinics, Pathology)
    BALASORE_INSTITUTION_DIRECTORY,
    // 7 Auto-Updating Balasore Live Suites (Mandi & Fish, Safe-Beach Companion, TPNODL/BMC Outages, Student/Jobs, Blood & 24x7 Services, Temple Darshan & Festivals, Commuter Fare Estimator)
    LIVE_MANDI_FISH_TRACKER,
    CHANDIPUR_SAFE_BEACH_COMPANION,
    TPNODL_BMC_OUTAGE_TRACKER,
    STUDENT_EXAM_JOB_HUB,
    VERIFIED_SERVICES_BLOOD_DIRECTORY,
    TEMPLE_DARSHAN_FESTIVAL_GUIDE,
    COMMUTER_CARPOOL_FARE_ESTIMATOR,
    // 11 New Auto-Updating Baleshwar 360 Smart Suite Features:
    SMART_MORNING_BRIEF,
    TPNODL_FEEDER_TRACKER,
    DAILY_BAZAAR_FISH_BOARD,
    AI_BALASORE_TRIP_BUILDER,
    CHANDIPUR_PHOTO_PLANNER,
    BALASORE_STREET_FOOD_TRAIL,
    LOCAL_JOBS_SKILL_ALERTS,
    LOST_FOUND_COMMUNITY_BOARD,
    BLOCK_GRAM_PANCHAYAT_TRACKER,
    EXPLORE_BALASORE_PASSPORT,
    OFFLINE_EMERGENCY_PACK,
    // Unified 8-Feature Auto-Updating Citizen Innovation Suite
    BALASORE_ALL_FEATURES_SUITE
}
