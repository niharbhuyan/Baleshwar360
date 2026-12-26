package com.example.data.maps

import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreTransitDataSource
import com.example.data.repository.BalasoreDistrictDirectoryRepository
import com.example.data.repository.BalasoreRepository
import com.example.data.repository.DirectoryEntityCategory
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic bounds for the entire Baleshwar (Balasore) District, Odisha:
 * Spans from Khaira / Oupada / Simulia in the south-west to Bhograi / Talsari in the north-east.
 */
object BaleshwarGeoBounds {
    const val MIN_LAT = 21.05
    const val MAX_LAT = 21.75
    const val MIN_LNG = 86.45
    const val MAX_LNG = 87.52
    const val CENTER_LAT = 21.4934
    const val CENTER_LNG = 86.9325
}

/**
 * Administrative Subdivision / C.D. Block region within Baleshwar District.
 */
data class BaleshwarBlockRegion(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val subdivision: String,
    val primaryPin: String,
    val centerLat: Double,
    val centerLng: Double,
    val recommendedZoom: Double,
    val highlightsEn: String,
    val highlightsOd: String
)

/**
 * Layer categories selectable on the unified Baleshwar District Map.
 */
enum class BaleshwarMapLayerFilter(
    val id: String,
    val labelEn: String,
    val labelOd: String,
    val emoji: String,
    val colorHex: Long
) {
    ALL("ALL", "All Baleshwar", "ସମସ୍ତ", "🗺️", 0xFF0284C7),
    SCHOOLS("SCHOOLS", "Schools", "ବିଦ୍ୟାଳୟ", "🏫", 0xFF2563EB),
    COLLEGES_UNIVERSITIES("COLLEGES_UNIVERSITIES", "Colleges & Univ", "କଲେଜ ଓ ବିଶ୍ୱବିଦ୍ୟାଳୟ", "🎓", 0xFF7C3AED),
    ENGINEERING("ENGINEERING", "Engineering", "ଇଞ୍ଜିନିୟରିଂ", "⚙️", 0xFFD97706),
    MEDICAL_COLLEGES("MEDICAL_COLLEGES", "Medical Colleges", "ମେଡିକାଲ କଲେଜ", "🩺", 0xFFDB2777),
    ANGANWADI("ANGANWADI", "Anganwadi", "ଅଙ୍ଗନବାଡ଼ି", "👶", 0xFFEA580C),
    TEMPLES("TEMPLES", "Temples", "ମନ୍ଦିର", "🛕", 0xFFB45309),
    HOSPITALS("HOSPITALS", "Hospitals", "ହସ୍ପିଟାଲ", "🏥", 0xFFDC2626),
    CLINICS("CLINICS", "Clinics", "କ୍ଲିନିକ୍", "🩺", 0xFF0D9488),
    PATHOLOGY("PATHOLOGY", "Pathology", "ପାଥୋଲୋଜି", "🔬", 0xFF4F46E5),
    PHARMACY_MEDICINES("PHARMACY_MEDICINES", "Chemists & Meds", "ଔଷଧ ଓ କେମିଷ୍ଟ", "💊", 0xFF059669),
    SHOPPING_ELECTRONICS("SHOPPING_ELECTRONICS", "Kirana, Malls & Tech", "ବଜାର ଓ ଇଲେକ୍ଟ୍ରୋନିକ୍ସ", "🛍️", 0xFF9333EA),
    GOVT_OFFICES("GOVT_OFFICES", "Govt Offices", "ସରକାରୀ ଅଫିସ୍", "🏛️", 0xFF1D4ED8),
    RESTAURANTS_FOOD("RESTAURANTS_FOOD", "Food & Street Eats", "ଖାଦ୍ୟ ଓ ରେଷ୍ଟୁରାଣ୍ଟ", "🍽️", 0xFFE11D48),
    HOTELS_RESORTS("HOTELS_RESORTS", "Hotels & Resorts", "ହୋଟେଲ୍ ଓ ରିସୋର୍ଟ", "🏨", 0xFF0F766E),
    TOURISM("TOURISM", "Tourism & Coast", "ପର୍ଯ୍ୟଟନ", "🏖️", 0xFF0EA5E9),
    SAFETY_TRANSIT("SAFETY_TRANSIT", "Shelters & Rail", "ଆଶ୍ରୟ ଓ ରେଳ", "🛡️", 0xFF334155);

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.ODIA) labelOd else labelEn

    companion object {
        fun fromDirectoryCategory(category: DirectoryEntityCategory?): BaleshwarMapLayerFilter {
            return when (category) {
                DirectoryEntityCategory.SCHOOLS -> SCHOOLS
                DirectoryEntityCategory.COLLEGES_UNIVERSITIES -> COLLEGES_UNIVERSITIES
                DirectoryEntityCategory.ENGINEERING -> ENGINEERING
                DirectoryEntityCategory.MEDICAL_COLLEGES -> MEDICAL_COLLEGES
                DirectoryEntityCategory.ANGANWADI -> ANGANWADI
                DirectoryEntityCategory.TEMPLES -> TEMPLES
                DirectoryEntityCategory.HOSPITALS -> HOSPITALS
                DirectoryEntityCategory.CLINICS -> CLINICS
                DirectoryEntityCategory.PATHOLOGY -> PATHOLOGY
                DirectoryEntityCategory.PHARMACY_MEDICINES -> PHARMACY_MEDICINES
                DirectoryEntityCategory.SHOPPING_GROCERIES_ELECTRONICS -> SHOPPING_ELECTRONICS
                DirectoryEntityCategory.GOVT_OFFICES -> GOVT_OFFICES
                DirectoryEntityCategory.RESTAURANTS_STREET_FOOD -> RESTAURANTS_FOOD
                DirectoryEntityCategory.HOTELS_LODGES_RESORTS -> HOTELS_RESORTS
                null -> ALL
            }
        }
    }
}

/**
 * Unified map marker model representing any verified location, institution, shrine,
 * healthcare hub, tourism landmark, shelter, or transit station on the Baleshwar Map.
 */
data class BaleshwarMapPin(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val layer: BaleshwarMapLayerFilter,
    val subType: String,
    val blockOrArea: String,
    val address: String,
    val pinCode: String,
    val timingsOrHours: String,
    val affiliationOrAuthority: String,
    val highlights: String,
    val phone: String? = null,
    val websiteUrl: String? = null,
    val latitude: Double,
    val longitude: Double
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.ODIA && nameOd.isNotBlank()) nameOd else nameEn
}

object BaleshwarDistrictMapDataSource {

    /**
     * Balasore Municipality HQ + All 12 C.D. Blocks of Baleshwar District.
     */
    val BALESHWAR_BLOCK_REGIONS: List<BaleshwarBlockRegion> = listOf(
        BaleshwarBlockRegion(
            id = "blk_all",
            nameEn = "Full District",
            nameOd = "ସମ୍ପୂର୍ଣ୍ଣ ଜିଲ୍ଲା",
            subdivision = "Baleshwar District (12 Blocks)",
            primaryPin = "756001",
            centerLat = 21.4850,
            centerLng = 86.9350,
            recommendedZoom = 10.2,
            highlightsEn = "Complete overview from Khaira & Nilagiri hills to Chandipur & Bhograi coast",
            highlightsOd = "ଖଇରା ଓ ନୀଳଗିରିରୁ ଚାନ୍ଦିପୁର ଓ ଭୋଗରାଇ ଉପକୂଳ ପର୍ଯ୍ୟନ୍ତ ସମ୍ପୂର୍ଣ୍ଣ ବାଲେଶ୍ୱର ଜିଲ୍ଲା"
        ),
        BaleshwarBlockRegion(
            id = "blk_town_sadar",
            nameEn = "Balasore Town / Sadar",
            nameOd = "ବାଲେଶ୍ୱର ଟାଉନ୍ / ସଦର",
            subdivision = "Balasore Sadar",
            primaryPin = "756001",
            centerLat = 21.4934,
            centerLng = 86.9325,
            recommendedZoom = 13.4,
            highlightsEn = "FMMCH, FM Autonomous College, Zilla School, Collectorate & BLS Rail Junction",
            highlightsOd = "ଏଫ୍.ଏମ୍. ମେଡିକାଲ କଲେଜ, ଜିଲ୍ଲା ସ୍କୁଲ, କଲେକ୍ଟରେଟ୍ ଓ ରେଳ ଷ୍ଟେସନ"
        ),
        BaleshwarBlockRegion(
            id = "blk_chandipur",
            nameEn = "Chandipur Coast",
            nameOd = "ଚାନ୍ଦିପୁର ଉପକୂଳ",
            subdivision = "Balasore Sadar Coast",
            primaryPin = "756025",
            centerLat = 21.4665,
            centerLng = 87.0185,
            recommendedZoom = 13.6,
            highlightsEn = "Vanishing Sea Beach, Balaramgadi Harbor, DRDO ITR/PXE & Cyclone Shelters",
            highlightsOd = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି, ବଳରାମଗଡ଼ି ମାଛ ଧରା ବନ୍ଦର ଓ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ"
        ),
        BaleshwarBlockRegion(
            id = "blk_remuna",
            nameEn = "Remuna",
            nameOd = "ରେମୁଣା",
            subdivision = "Balasore Sadar",
            primaryPin = "756019",
            centerLat = 21.5255,
            centerLng = 86.8795,
            recommendedZoom = 13.2,
            highlightsEn = "Khirachora Gopinath Temple, FMMCH Remuna Campus, Emami Jagannath & CIPET",
            highlightsOd = "କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର, ଏଫ୍.ଏମ୍. ମେଡିକାଲ କ୍ୟାମ୍ପସ୍ ଓ ଇମାମୀ ଜଗନ୍ନାଥ"
        ),
        BaleshwarBlockRegion(
            id = "blk_nilagiri",
            nameEn = "Nilagiri & Kuldiha",
            nameOd = "ନୀଳଗିରି ଓ କୁଳଡିହା",
            subdivision = "Nilagiri Subdivision",
            primaryPin = "756040",
            centerLat = 21.4545,
            centerLng = 86.7685,
            recommendedZoom = 12.8,
            highlightsEn = "Panchalingeswar Shrine, Kuldiha Sanctuary, Jagannath Palace & SDH Nilagiri",
            highlightsOd = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର, କୁଳଡିହା ଅଭୟାରଣ୍ୟ, ନୀଳଗିରି ରାଜବାଟୀ ଓ ଉପଖଣ୍ଡ ଚିକିତ୍ସାଳୟ"
        ),
        BaleshwarBlockRegion(
            id = "blk_soro",
            nameEn = "Soro",
            nameOd = "ସୋରୋ",
            subdivision = "Balasore Sadar",
            primaryPin = "756045",
            centerLat = 21.2885,
            centerLng = 86.6885,
            recommendedZoom = 13.2,
            highlightsEn = "UN Autonomous College, CHC Soro, Soro Junction & Sri Jagannath Temple",
            highlightsOd = "ୟୁ.ଏନ୍. କଲେଜ, ସୋରୋ ଗୋଷ୍ଠୀ ସ୍ୱାସ୍ଥ୍ୟକେନ୍ଦ୍ର ଓ ଜଗନ୍ନାଥ ମନ୍ଦିର"
        ),
        BaleshwarBlockRegion(
            id = "blk_jaleswar",
            nameEn = "Jaleswar",
            nameOd = "ଜଳେଶ୍ୱର",
            subdivision = "Balasore Sadar (North)",
            primaryPin = "756032",
            centerLat = 21.8150,
            centerLng = 87.2130,
            recommendedZoom = 12.8,
            highlightsEn = "Raibania Fort, Dinakrushna College, GKB Area Hospital & Subarnarekha Bridge",
            highlightsOd = "ରାଇବଣିଆ ଦୁର୍ଗ, ଦୀନକୃଷ୍ଣ କଲେଜ, ଜିକେବି ହସ୍ପିଟାଲ ଓ ସୁବର୍ଣ୍ଣରେଖା"
        ),
        BaleshwarBlockRegion(
            id = "blk_bhograi",
            nameEn = "Bhograi & Talasari",
            nameOd = "ଭୋଗରାଇ ଓ ତାଳସାରୀ",
            subdivision = "Balasore Sadar (North-East)",
            primaryPin = "756036",
            centerLat = 21.6225,
            centerLng = 87.3820,
            recommendedZoom = 12.6,
            highlightsEn = "Chandaneswar & Bhusandeswar Shiva Temples, Talasari-Udayapur Beach, RIHS",
            highlightsOd = "ଚନ୍ଦନେଶ୍ୱର, ଭୂଷଣ୍ଡେଶ୍ୱର, ତାଳସାରୀ-ଉଦୟପୁର ବେଳାଭୂମି ଓ ଆର.ଆଇ.ଏଚ୍.ଏସ୍."
        ),
        BaleshwarBlockRegion(
            id = "blk_basta",
            nameEn = "Basta",
            nameOd = "ବସ୍ତା",
            subdivision = "Balasore Sadar",
            primaryPin = "756029",
            centerLat = 21.6820,
            centerLng = 87.0640,
            recommendedZoom = 13.0,
            highlightsEn = "Basta Railway Station, CHC Basta, LN College & Paan-Betel Agricultural Belt",
            highlightsOd = "ବସ୍ତା ରେଳ ଷ୍ଟେସନ, ବସ୍ତା ସ୍ୱାସ୍ଥ୍ୟକେନ୍ଦ୍ର ଓ ପାନ ବରଜ ଅଞ୍ଚଳ"
        ),
        BaleshwarBlockRegion(
            id = "blk_baliapal",
            nameEn = "Baliapal",
            nameOd = "ବାଲିଆପାଳ",
            subdivision = "Balasore Sadar",
            primaryPin = "756026",
            centerLat = 21.6485,
            centerLng = 87.2795,
            recommendedZoom = 13.0,
            highlightsEn = "Langaleswar Coast, Subarnarekha Mouth, CHC Baliapal & Coastal Shelters",
            highlightsOd = "ଲଙ୍ଗଳେଶ୍ୱର ଉପକୂଳ, ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ ଓ ବାଲିଆପାଳ ବ୍ଲକ"
        ),
        BaleshwarBlockRegion(
            id = "blk_bahanaga",
            nameEn = "Bahanaga",
            nameOd = "ବାହାନଗା",
            subdivision = "Balasore Sadar",
            primaryPin = "756042",
            centerLat = 21.3410,
            centerLng = 86.7525,
            recommendedZoom = 13.0,
            highlightsEn = "NH-16 Trauma Corridor, Gopalpur CHC, JNV Bagudi & Khantapada Belt",
            highlightsOd = "ଏନ୍.ଏଚ୍-୧୬, ଗୋପାଳପୁର ସ୍ୱାସ୍ଥ୍ୟକେନ୍ଦ୍ର ଓ ଖନ୍ତାପଡ଼ା ଅଞ୍ଚଳ"
        ),
        BaleshwarBlockRegion(
            id = "blk_khaira",
            nameEn = "Khaira",
            nameOd = "ଖଇରା",
            subdivision = "Balasore Sadar (South)",
            primaryPin = "756048",
            centerLat = 21.2245,
            centerLng = 86.6095,
            recommendedZoom = 13.0,
            highlightsEn = "Khaira Block HQ, CHC Khaira, ICDS Anganwadi Projects & Paddy Belt",
            highlightsOd = "ଖଇରା ବ୍ଲକ ମୁଖ୍ୟାଳୟ, ସ୍ୱାସ୍ଥ୍ୟକେନ୍ଦ୍ର ଓ ଆଇସିଡିଏସ୍ ପ୍ରକଳ୍ପ"
        ),
        BaleshwarBlockRegion(
            id = "blk_simulia",
            nameEn = "Simulia",
            nameOd = "ସିମୁଳିଆ",
            subdivision = "Balasore Sadar (South)",
            primaryPin = "756126",
            centerLat = 21.1860,
            centerLng = 86.6520,
            recommendedZoom = 13.0,
            highlightsEn = "Markona Junction, Simulia ICDS & NH-16 Southern Gateway of Baleshwar",
            highlightsOd = "ମାର୍କୋଣା ଜଙ୍କସନ୍, ସିମୁଳିଆ ବ୍ଲକ ଓ ଦକ୍ଷିଣ ବାଲେଶ୍ୱର"
        ),
        BaleshwarBlockRegion(
            id = "blk_oupada",
            nameEn = "Oupada",
            nameOd = "ଔପଦା",
            subdivision = "Nilagiri Subdivision",
            primaryPin = "756049",
            centerLat = 21.3510,
            centerLng = 86.6455,
            recommendedZoom = 13.0,
            highlightsEn = "Devgiri Forest Foothills, Kuldiha Southern Buffer & Oupada ICDS",
            highlightsOd = "ଦେବଗିରି ଜଙ୍ଗଲ ପାଦଦେଶ, କୁଳଡିହା ଦକ୍ଷିଣ ସୀମା ଓ ଔପଦା ବ୍ଲକ"
        )
    )

    val allPins: List<BaleshwarMapPin> by lazy { buildAllBaleshwarMapPins() }

    private fun buildAllBaleshwarMapPins(): List<BaleshwarMapPin> {
        val result = mutableListOf<BaleshwarMapPin>()
        val seenIds = mutableSetOf<String>()

        // 1. All 90+ District Directory Entries (Schools, Colleges, Universities, Engineering, Medical, Anganwadi, Temples, Hospitals, Clinics, Pathology)
        BalasoreDistrictDirectoryRepository.getAllEntries().forEach { entry ->
            if (seenIds.add(entry.id)) {
                result.add(
                    BaleshwarMapPin(
                        id = entry.id,
                        nameEn = entry.name,
                        nameOd = entry.odiaName,
                        layer = BaleshwarMapLayerFilter.fromDirectoryCategory(entry.category),
                        subType = entry.subType,
                        blockOrArea = entry.blockOrArea,
                        address = entry.address,
                        pinCode = entry.pinCode,
                        timingsOrHours = entry.timingsOrHours,
                        affiliationOrAuthority = entry.affiliationOrAuthority,
                        highlights = entry.highlights,
                        phone = entry.phone,
                        websiteUrl = entry.websiteUrl,
                        latitude = entry.latitude,
                        longitude = entry.longitude
                    )
                )
            }
        }

        // 2. All Tourism Hotspots (Beaches, Heritage, Nature, Landmarks — temples already covered above, keep non-temples + any distinct landmarks)
        BALASORE_TOURIST_LOCATIONS.forEach { spot ->
            val mapId = "tourism_${spot.id}"
            val alreadyDirectoryTemple = result.any {
                it.id == "tpl_curated_${spot.id}" || it.nameEn.equals(spot.nameEn, ignoreCase = true)
            }
            if (!alreadyDirectoryTemple && seenIds.add(mapId)) {
                result.add(
                    BaleshwarMapPin(
                        id = mapId,
                        nameEn = spot.nameEn,
                        nameOd = spot.nameOr,
                        layer = BaleshwarMapLayerFilter.TOURISM,
                        subType = spot.categoryEn,
                        blockOrArea = inferBlockFromCoordinates(spot.latitude, spot.longitude),
                        address = spot.nearestTransitStop,
                        pinCode = "756001",
                        timingsOrHours = spot.timings,
                        affiliationOrAuthority = "Odisha Tourism • ★ ${spot.rating} (${spot.reviewCount} reviews)",
                        highlights = spot.shortDescEn,
                        phone = null,
                        websiteUrl = null,
                        latitude = spot.latitude,
                        longitude = spot.longitude
                    )
                )
            }
        }

        // 3. Cyclone Shelters, Railway Stations & Emergency Police Nodes
        BalasoreRepository.cycloneShelters.forEachIndexed { index, shelter ->
            val id = "shelter_$index"
            if (seenIds.add(id)) {
                val (lat, lng) = blockCoordinatesForShelter(shelter.block, index)
                result.add(
                    BaleshwarMapPin(
                        id = id,
                        nameEn = shelter.name,
                        nameOd = shelter.name,
                        layer = BaleshwarMapLayerFilter.SAFETY_TRANSIT,
                        subType = "OSDMA Cyclone Shelter",
                        blockOrArea = shelter.block,
                        address = "${shelter.block}, Dist-Balasore",
                        pinCode = "756025",
                        timingsOrHours = "24x7 Disaster Standby",
                        affiliationOrAuthority = "OSDMA • Capacity ${shelter.capacityPeople} people",
                        highlights = "Nodal Contact: ${shelter.nodalContact} • Backup power & water ready",
                        phone = shelter.phone,
                        latitude = lat,
                        longitude = lng
                    )
                )
            }
        }

        BalasoreTransitDataSource.BALASORE_RAILWAY_STATIONS.forEach { station ->
            val id = "rail_${station.stationCode}"
            if (seenIds.add(id)) {
                result.add(
                    BaleshwarMapPin(
                        id = id,
                        nameEn = "${station.nameEn} (${station.stationCode})",
                        nameOd = "${station.nameOr} (${station.stationCode})",
                        layer = BaleshwarMapLayerFilter.SAFETY_TRANSIT,
                        subType = "SER Railway Station",
                        blockOrArea = station.nameEn,
                        address = "${station.nameEn} Railway Station, South Eastern Railway",
                        pinCode = "756001",
                        timingsOrHours = "24x7 Rail Operations",
                        affiliationOrAuthority = "${station.connectingLines} • ${station.platformsCount} Platforms",
                        highlights = "Platforms: ${station.platformsCount} • Daily Trains: ${station.upcomingTrainsCount}+",
                        phone = "139",
                        latitude = station.lat,
                        longitude = station.lng
                    )
                )
            }
        }

        val policeStations = listOf(
            Triple("ps_chandipur", "Chandipur Marine Police Station", Pair(21.4510, 87.0220)),
            Triple("ps_sahadevkhunta", "Sahadevkhunta Model Police Station", Pair(21.4988, 86.9310)),
            Triple("ps_town_bls", "Town Police Station, Balasore", Pair(21.4895, 86.9380)),
            Triple("ps_fire_bls", "Balasore Central Fire & Rescue Station", Pair(21.4955, 86.9335))
        )
        policeStations.forEach { (id, title, coords) ->
            if (seenIds.add(id)) {
                result.add(
                    BaleshwarMapPin(
                        id = id,
                        nameEn = title,
                        nameOd = title,
                        layer = BaleshwarMapLayerFilter.SAFETY_TRANSIT,
                        subType = "Police / Fire & Emergency HQ",
                        blockOrArea = "Balasore Sadar",
                        address = "$title, Dist-Balasore",
                        pinCode = "756001",
                        timingsOrHours = "24x7 Emergency Dispatch",
                        affiliationOrAuthority = "Odisha Police / Odisha Fire Service",
                        highlights = "Rapid emergency response & coastal patrol helpline (Dial 112)",
                        phone = "112",
                        latitude = coords.first,
                        longitude = coords.second
                    )
                )
            }
        }

        return result
    }

    private fun blockCoordinatesForShelter(block: String, idx: Int): Pair<Double, Double> {
        val lower = block.lowercase()
        val matched = BALESHWAR_BLOCK_REGIONS.firstOrNull {
            it.id != "blk_all" && lower.contains(it.nameEn.substringBefore(" ").lowercase())
        }
        val baseLat = matched?.centerLat ?: (21.4550 + idx * 0.015)
        val baseLng = matched?.centerLng ?: (87.0120 + idx * 0.012)
        val offset = ((idx % 4) - 1.5) * 0.008
        return Pair(baseLat + offset, baseLng - offset * 0.6)
    }

    private fun inferBlockFromCoordinates(lat: Double, lng: Double): String {
        val nearest = BALESHWAR_BLOCK_REGIONS
            .filter { it.id != "blk_all" }
            .minByOrNull { haversineDistanceKm(lat, lng, it.centerLat, it.centerLng) }
        return nearest?.nameEn ?: "Baleshwar"
    }

    fun filterPins(
        layer: BaleshwarMapLayerFilter = BaleshwarMapLayerFilter.ALL,
        query: String = "",
        blockRegion: BaleshwarBlockRegion? = null
    ): List<BaleshwarMapPin> {
        val q = query.trim().lowercase()
        return allPins.filter { pin ->
            val matchesLayer = layer == BaleshwarMapLayerFilter.ALL || pin.layer == layer
            val matchesBlock = if (blockRegion == null || blockRegion.id == "blk_all") {
                true
            } else {
                val blockKey = blockRegion.nameEn.substringBefore(" ").substringBefore("/").lowercase()
                pin.blockOrArea.lowercase().contains(blockKey) ||
                    pin.address.lowercase().contains(blockKey) ||
                    haversineDistanceKm(pin.latitude, pin.longitude, blockRegion.centerLat, blockRegion.centerLng) <= 16.0
            }
            val matchesQuery = q.isEmpty() ||
                pin.nameEn.lowercase().contains(q) ||
                pin.nameOd.lowercase().contains(q) ||
                pin.blockOrArea.lowercase().contains(q) ||
                pin.subType.lowercase().contains(q) ||
                pin.address.lowercase().contains(q) ||
                pin.pinCode.contains(q) ||
                pin.highlights.lowercase().contains(q)
            matchesLayer && matchesBlock && matchesQuery
        }
    }

    fun getLayerCounts(): Map<BaleshwarMapLayerFilter, Int> {
        val counts = mutableMapOf<BaleshwarMapLayerFilter, Int>()
        counts[BaleshwarMapLayerFilter.ALL] = allPins.size
        BaleshwarMapLayerFilter.entries
            .filter { it != BaleshwarMapLayerFilter.ALL }
            .forEach { filter ->
                counts[filter] = allPins.count { it.layer == filter }
            }
        return counts
    }

    fun resolveNearestPins(
        originLat: Double,
        originLng: Double,
        pins: List<BaleshwarMapPin> = allPins,
        limit: Int = 8
    ): List<Pair<BaleshwarMapPin, Double>> {
        return pins
            .map { it to haversineDistanceKm(originLat, originLng, it.latitude, it.longitude) }
            .sortedBy { it.second }
            .take(limit)
    }

    fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2.0 * r * asin(sqrt(a))
    }
}
