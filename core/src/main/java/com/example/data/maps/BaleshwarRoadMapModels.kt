package com.example.data.maps

import com.example.data.model.AppLanguage
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class BaleshwarRoadCategory(
    val id: String,
    val labelEn: String,
    val labelOd: String,
    val colorHex: Long
) {
    ALL("ALL", "All Roads", "ସମସ୍ତ ସଡ଼କ", 0xFF0284C7),
    NATIONAL_HIGHWAY("NH", "National Highways", "ଜାତୀୟ ରାଜପଥ", 0xFFF59E0B),
    STATE_HIGHWAY("SH", "State Highways", "ରାଜ୍ୟ ରାଜପଥ", 0xFF10B981),
    COASTAL_ROAD("COASTAL", "Coastal & Marine", "ଉପକୂଳ ସଡ଼କ", 0xFF06B6D4),
    TOWN_BYPASS("TOWN", "Town & Bypass", "ସହର ଓ ବାଇପାସ୍", 0xFFEC4899),
    INTERBLOCK_LINK("RURAL", "Inter-Block Links", "ବ୍ଲକ ସଂଯୋଗ", 0xFF8B5CF6);

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.ODIA) labelOd else labelEn
}

enum class RoadTrafficStatus(
    val labelEn: String,
    val labelOd: String,
    val colorHex: Long
) {
    CLEAR("Smooth Flow", "ସୁଗମ ଯାତାୟାତ", 0xFF10B981),
    MODERATE("Moderate Peak", "ମଧ୍ୟମ ଭିଡ଼", 0xFFF59E0B),
    COASTAL_CAUTION("Tide / Sea Breeze Watch", "ଉପକୂଳ ସତର୍କତା", 0xFF0EA5E9),
    WORK_ZONE("Widening / Caution", "ସଡ଼କ ମରାମତି", 0xFFEF4444)
}

data class BaleshwarRoadCorridor(
    val id: String,
    val code: String,
    val nameEn: String,
    val nameOd: String,
    val category: BaleshwarRoadCategory,
    val surfaceType: String,
    val lengthKm: Double,
    val avgDriveMins: Int,
    val status: RoadTrafficStatus,
    val statusNoteEn: String,
    val statusNoteOd: String,
    val keyJunctions: List<String>,
    val tollOrBridgeInfo: String,
    val colorHex: Long,
    val polylinePoints: List<Pair<Double, Double>>
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.ODIA) nameOd else nameEn

    fun localizedStatusNote(language: AppLanguage): String =
        if (language == AppLanguage.ODIA) statusNoteOd else statusNoteEn
}

data class BaleshwarRoadJunction(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val typeLabelEn: String,
    val typeLabelOd: String,
    val emoji: String,
    val corridors: List<String>,
    val blockName: String,
    val facilitiesEn: String,
    val latitude: Double,
    val longitude: Double
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.ODIA) nameOd else nameEn
}

data class BaleshwarRoadRouteEstimate(
    val origin: BaleshwarRoadJunction,
    val destination: BaleshwarRoadJunction,
    val straightLineKm: Double,
    val roadDistanceKm: Double,
    val carMins: Int,
    val bikeMins: Int,
    val busMins: Int,
    val recommendedCorridor: String,
    val bridgeOrTollNote: String
)

data class BaleshwarRoadNetworkStats(
    val corridorCount: Int,
    val totalMappedKm: Double,
    val clearCount: Int,
    val cautionCount: Int,
    val junctionCount: Int
)

object BaleshwarRoadMapDataSource {

    val ROAD_CORRIDORS: List<BaleshwarRoadCorridor> = listOf(
        BaleshwarRoadCorridor(
            id = "nh16_golden_quad",
            code = "NH-16",
            nameEn = "NH-16 Golden Quadrilateral (Markona – Soro – Remuna – Jaleswar)",
            nameOd = "NH-16 ଜାତୀୟ ରାଜପଥ (ମାର୍କୋଣା – ସୋରୋ – ରେମୁଣା – ଜଳେଶ୍ୱର)",
            category = BaleshwarRoadCategory.NATIONAL_HIGHWAY,
            surfaceType = "6-Lane Express Asphalt",
            lengthKm = 92.4,
            avgDriveMins = 82,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Smooth expressway cruising across Baleshwar; slight slowing near Remuna Golei & Sergarh Plaza.",
            statusNoteOd = "ଜିଲ୍ଲା ସାରା ସୁଗମ ୬-ଲେନ୍ ଯାତାୟାତ; ରେମୁଣା ଗୋଲେଇ ଓ ସେରଗଡ଼ ଟୋଲ୍ ନିକଟରେ ସାମାନ୍ୟ ଭିଡ଼।",
            keyJunctions = listOf("Markona", "Soro Overbridge", "Bahanaga", "Sergarh Toll", "Remuna Golei", "Basta Turnoff", "Jaleswar"),
            tollOrBridgeInfo = "Sergarh Toll Plaza (NHAI FASTag) • Budhabalanga Expressway Bridge",
            colorHex = 0xFFF59E0B,
            polylinePoints = listOf(
                21.1750 to 86.6250,
                21.2885 to 86.6885,
                21.3455 to 86.7420,
                21.4410 to 86.8140,
                21.4982 to 86.9065,
                21.5180 to 86.8920,
                21.5680 to 86.9480,
                21.6820 to 87.0640,
                21.7450 to 87.2050
            )
        ),
        BaleshwarRoadCorridor(
            id = "nh18_baripada",
            code = "NH-18",
            nameEn = "NH-18 Expressway (Balasore Chhak – Haldipada – Baripada Link)",
            nameOd = "NH-18 ରାଜପଥ (ବାଲେଶ୍ୱର – ହଳଦୀପଦା – ବାରିପଦା ସଂଯୋଗ)",
            category = BaleshwarRoadCategory.NATIONAL_HIGHWAY,
            surfaceType = "4-Lane Divided Highway",
            lengthKm = 24.5,
            avgDriveMins = 28,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Fast northern link connecting NH-16 Chhak & FM University Nuapadhi toward Mayurbhanj.",
            statusNoteOd = "NH-16 ରୁ ନୂଆପାଢ଼ୀ FM ବିଶ୍ୱବିଦ୍ୟାଳୟ ଓ ମୟୂରଭଞ୍ଜ ଆଡ଼କୁ ଦ୍ରୁତ ୪-ଲେନ୍ ରାସ୍ତା।",
            keyJunctions = listOf("Nuapadhi NH Junction", "FM University Gate", "Haldipada", "Rupsa Link"),
            tollOrBridgeInfo = "Zero local toll inside Baleshwar stretch • 24x7 fuel stations",
            colorHex = 0xFFD97706,
            polylinePoints = listOf(
                21.5180 to 86.8920,
                21.5410 to 86.9040,
                21.5890 to 86.8620,
                21.6480 to 86.8240,
                21.7120 to 86.7820
            )
        ),
        BaleshwarRoadCorridor(
            id = "sh57_jaleswar_chandaneswar",
            code = "SH-57",
            nameEn = "SH-57 Coastal Highway (Jaleswar – Bhograi – Chandaneswar – Talasari)",
            nameOd = "SH-57 ରାଜ୍ୟ ରାଜପଥ (ଜଳେଶ୍ୱର – ଭୋଗରାଇ – ଚନ୍ଦନେଶ୍ୱର – ତାଳସାରୀ)",
            category = BaleshwarRoadCategory.STATE_HIGHWAY,
            surfaceType = "2-Lane Reinforced Highway",
            lengthKm = 46.8,
            avgDriveMins = 62,
            status = RoadTrafficStatus.MODERATE,
            statusNoteEn = "Steady agricultural & market traffic near Kamarda and Chandaneswar temple approach.",
            statusNoteOd = "କମର୍ଦା ଓ ଚନ୍ଦନେଶ୍ୱର ମନ୍ଦିର ନିକଟରେ ବଜାର ଓ ପର୍ଯ୍ୟଟକ ଯାନବାହନ ଭିଡ଼।",
            keyJunctions = listOf("Jaleswar NH-16", "Subarnarekha Bridge", "Kamarda", "Bhograi", "Chandaneswar", "Talasari"),
            tollOrBridgeInfo = "Subarnarekha River Bridge • Evening market peak 5 PM – 8 PM",
            colorHex = 0xFF10B981,
            polylinePoints = listOf(
                21.7450 to 87.2050,
                21.7120 to 87.2650,
                21.6620 to 87.3380,
                21.6350 to 87.3880,
                21.6120 to 87.4420,
                21.6080 to 87.4620
            )
        ),
        BaleshwarRoadCorridor(
            id = "sh19_nilagiri_kuldiha",
            code = "SH-19",
            nameEn = "SH-19 Hill Corridor (Balasore – Sergarh – Nilagiri – Kuldiha – Udala)",
            nameOd = "SH-19 ପାହାଡ଼ିଆ ସଡ଼କ (ସେରଗଡ଼ – ନୀଳଗିରି – କୁଳଡିହା – ଉଦଳା)",
            category = BaleshwarRoadCategory.STATE_HIGHWAY,
            surfaceType = "2-Lane Bitumen + Forest Ghat",
            lengthKm = 34.2,
            avgDriveMins = 48,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Scenic foothills drive to Panchalingeswar & Kuldiha Sanctuary; watch for wildlife crossings past dusk.",
            statusNoteOd = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଓ କୁଳଡିହା ପାଇଁ ମନୋରମ ସଡ଼କ; ସନ୍ଧ୍ୟା ପରେ ବନ୍ୟପ୍ରାଣୀ ପ୍ରତି ସତର୍କ ରୁହନ୍ତୁ।",
            keyJunctions = listOf("Sergarh NH-16", "Nilagiri Golei", "Panchalingeswar Turnoff", "Kuldiha Gate"),
            tollOrBridgeInfo = "No toll • Forest checkpoint near Kuldiha Range",
            colorHex = 0xFF059669,
            polylinePoints = listOf(
                21.4410 to 86.8140,
                21.4540 to 86.7880,
                21.4605 to 86.7740,
                21.4290 to 86.7310,
                21.4040 to 86.6950
            )
        ),
        BaleshwarRoadCorridor(
            id = "sh60_soro_kupari",
            code = "SH-60",
            nameEn = "SH-60 West District Highway (Soro – Khaira – Kupari – Anandapur)",
            nameOd = "SH-60 ପଶ୍ଚିମ ଜିଲ୍ଲା ରାଜପଥ (ସୋରୋ – ଖଇରା – କୁପାରୀ – ଆନନ୍ଦପୁର)",
            category = BaleshwarRoadCategory.STATE_HIGHWAY,
            surfaceType = "2-Lane Paved State Highway",
            lengthKm = 38.6,
            avgDriveMins = 52,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Connects Soro NH-16 directly to Khaira, Kupari heritage sites, and Keonjhar border.",
            statusNoteOd = "ସୋରୋ NH-16 ରୁ ଖଇରା, କୁପାରୀ ଓ ଆନନ୍ଦପୁରକୁ ସିଧା ସଂଯୋଗ।",
            keyJunctions = listOf("Soro NH-16", "Khaira Block HQ", "Kupari", "Oupada Junction"),
            tollOrBridgeInfo = "Zero toll • Petrol & EV charging available at Soro & Khaira",
            colorHex = 0xFF0D9488,
            polylinePoints = listOf(
                21.2885 to 86.6885,
                21.2980 to 86.6150,
                21.3090 to 86.5420,
                21.3180 to 86.4750
            )
        ),
        BaleshwarRoadCorridor(
            id = "chandipur_marine_drive",
            code = "MDR-CHD",
            nameEn = "Chandipur Marine Drive (ITI Chhak – Proof Road – Chandipur – Balaramgadi)",
            nameOd = "ଚାନ୍ଦିପୁର ମେରାଇନ୍ ଡ୍ରାଇଭ୍ (ITI ଛକ – ପ୍ରୁଫ୍ ରୋଡ୍ – ଚାନ୍ଦିପୁର – ବଳରାମଗଡ଼ି)",
            category = BaleshwarRoadCategory.COASTAL_ROAD,
            surfaceType = "2-Lane Coastal Asphalt + Promenade",
            lengthKm = 16.4,
            avgDriveMins = 24,
            status = RoadTrafficStatus.COASTAL_CAUTION,
            statusNoteEn = "Clear approach to Vanishing Sea Beach; check DRDO test alerts & high-tide promenade timing.",
            statusNoteOd = "ଚାନ୍ଦିପୁର ଓ ବଳରାମଗଡ଼ି ପାଇଁ ସୁଗମ ରାସ୍ତା; DRDO ପରୀକ୍ଷଣ ଓ ଜୁଆର ସମୟ ଯାଞ୍ଚ କରନ୍ତୁ।",
            keyJunctions = listOf("ITI Chhak", "Station Road", "Proof Road T-Point", "Chandipur Beach", "Balaramgadi Harbor"),
            tollOrBridgeInfo = "DRDO ITR Security Checkpost • Harbor Seafood Hub access",
            colorHex = 0xFF06B6D4,
            polylinePoints = listOf(
                21.4982 to 86.9065,
                21.4934 to 86.9325,
                21.4828 to 86.9585,
                21.4620 to 87.0020,
                21.4545 to 87.0220,
                21.4712 to 87.0480
            )
        ),
        BaleshwarRoadCorridor(
            id = "kasafal_inchudi_coastal",
            code = "COAST-02",
            nameEn = "Inchudi – Kasafal Salt Satyagraha & Red Crab Coast Road",
            nameOd = "ଇଞ୍ଚୁଡ଼ି – କସଫଳ ଲବଣ ସତ୍ୟାଗ୍ରହ ଓ ନାଲି କଙ୍କଡ଼ା ଉପକୂଳ ସଡ଼କ",
            category = BaleshwarRoadCategory.COASTAL_ROAD,
            surfaceType = "Coastal Bitumen + Embankment Drive",
            lengthKm = 27.5,
            avgDriveMins = 44,
            status = RoadTrafficStatus.COASTAL_CAUTION,
            statusNoteEn = "Scenic Budhabalanga delta drive via Srijanga & Inchudi; drive carefully near monsoon tide crossings.",
            statusNoteOd = "ଶ୍ରୀଜଙ୍ଗ ଓ ଇଞ୍ଚୁଡ଼ି ଦେଇ କସଫଳ ବେଳାଭୂମି; ଉଚ୍ଚ ଜୁଆର ସମୟରେ ସତର୍କ ରୁହନ୍ତୁ।",
            keyJunctions = listOf("Balasore Town", "Srijanga", "Inchudi Gandhi Memorial", "Kasafal Beach"),
            tollOrBridgeInfo = "Subarnarekha / Budhabalanga Delta Bridges • Zero toll",
            colorHex = 0xFF0EA5E9,
            polylinePoints = listOf(
                21.4934 to 86.9325,
                21.5150 to 86.9880,
                21.5280 to 87.0420,
                21.5340 to 87.1080
            )
        ),
        BaleshwarRoadCorridor(
            id = "talasari_bichitrapur_marine",
            code = "COAST-03",
            nameEn = "Talasari – Bichitrapur Mangrove Coastal Marine Stretch",
            nameOd = "ତାଳସାରୀ – ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ ଉପକୂଳ ସଡ଼କ",
            category = BaleshwarRoadCategory.COASTAL_ROAD,
            surfaceType = "Coastal Tourist Road",
            lengthKm = 13.8,
            avgDriveMins = 22,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Direct beach-belt connector between Udaypur border, Talasari dunes & Bichitrapur Eco-Boating.",
            statusNoteOd = "ଉଦୟପୁର, ତାଳସାରୀ ଓ ବିଚିତ୍ରପୁର ଇକୋ-ବୋଟିଂ ପଏଣ୍ଟକୁ ସଂଯୋଗ କରୁଥିବା ସଡ଼କ।",
            keyJunctions = listOf("Chandaneswar", "Udaypur Beach Gate", "Talasari Jetty", "Bichitrapur Eco Gate"),
            tollOrBridgeInfo = "Bichitrapur Mangrove Boat Jetty Parking",
            colorHex = 0xFF0284C7,
            polylinePoints = listOf(
                21.6350 to 87.3880,
                21.6120 to 87.4660,
                21.5920 to 87.4480,
                21.5680 to 87.3920
            )
        ),
        BaleshwarRoadCorridor(
            id = "balasore_town_arterial",
            code = "CITY-01",
            nameEn = "Balasore Core Arterial (ITI Chhak – Station Sq – Motiganj – FMMCH)",
            nameOd = "ବାଲେଶ୍ୱର ସହର ମୁଖ୍ୟ ସଡ଼କ (ITI ଛକ – ଷ୍ଟେସନ୍ – ମୋତିଗଞ୍ଜ – FM ମେଡିକାଲ)",
            category = BaleshwarRoadCategory.TOWN_BYPASS,
            surfaceType = "Urban Concrete & Divided Arterial",
            lengthKm = 9.8,
            avgDriveMins = 22,
            status = RoadTrafficStatus.MODERATE,
            statusNoteEn = "Busy urban shopping corridor around Cinema Chhak & Motiganj; use Station Overbridge during peak hours.",
            statusNoteOd = "ସେଣ୍ଟ୍ରାଲ ବଜାର, ସିନେମା ଛକ ଓ ମୋତିଗଞ୍ଜରେ ଦୈନିକ ଭିଡ଼; ସକାଳ/ସନ୍ଧ୍ୟାରେ ଓଭରବ୍ରିଜ୍ ବ୍ୟବହାର କରନ୍ତୁ।",
            keyJunctions = listOf("ITI Chhak", "Sahadevkhunta Bus Stand", "Station Square", "Motiganj Bazaar", "Collectorate", "FMMCH Town Campus"),
            tollOrBridgeInfo = "Station Railway Overbridge • Mo Bus & E-Rickshaw Spine",
            colorHex = 0xFFEC4899,
            polylinePoints = listOf(
                21.4982 to 86.9065,
                21.4976 to 86.9295,
                21.4934 to 86.9325,
                21.4905 to 86.9395,
                21.4870 to 86.9475,
                21.4910 to 86.9540
            )
        ),
        BaleshwarRoadCorridor(
            id = "remuna_balgopalpur_ring",
            code = "RING-02",
            nameEn = "Remuna – Balgopalpur Industrial Estate – Kuruda Ring Bypass",
            nameOd = "ରେମୁଣା – ବାଲଗୋପାଳପୁର ଶିଳ୍ପାଞ୍ଚଳ – କୁରୁଡ଼ା ରିଙ୍ଗ୍ ବାଇପାସ୍",
            category = BaleshwarRoadCategory.TOWN_BYPASS,
            surfaceType = "4-Lane Industrial Corridor",
            lengthKm = 18.2,
            avgDriveMins = 24,
            status = RoadTrafficStatus.WORK_ZONE,
            statusNoteEn = "Heavy freight & Emami / CIPET commuter corridor; junction widening active near Balgopalpur gate.",
            statusNoteOd = "ବାଲଗୋପାଳପୁର ଶିଳ୍ପାଞ୍ଚଳ ଓ ଖୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର ସଂଯୋଗୀକରଣ; ଟ୍ରକ୍ ଯାତାୟାତ ପାଇଁ ସତର୍କ ରୁହନ୍ତୁ।",
            keyJunctions = listOf("Remuna Golei", "Khirachora Gopinath", "Balgopalpur Industrial Estate", "Kuruda Chhak"),
            tollOrBridgeInfo = "Zero toll • 24x7 Industrial Freight & Commuter Link",
            colorHex = 0xFFDB2777,
            polylinePoints = listOf(
                21.5180 to 86.8920,
                21.5255 to 86.8795,
                21.5390 to 86.8620,
                21.5220 to 86.9120,
                21.5040 to 86.9340
            )
        ),
        BaleshwarRoadCorridor(
            id = "basta_baliapal_road",
            code = "MDR-BLP",
            nameEn = "Basta – Baliapal – Subarnarekha Estuary Inter-Block Road",
            nameOd = "ବସ୍ତା – ବାଲିଆପାଳ – ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ ସଡ଼କ",
            category = BaleshwarRoadCategory.INTERBLOCK_LINK,
            surfaceType = "2-Lane Major District Road",
            lengthKm = 32.0,
            avgDriveMins = 45,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Direct link from Basta NH-16 & railway junction into Baliapal agricultural belt and Jamkunda ferry.",
            statusNoteOd = "ବସ୍ତା NH-16 ରୁ ବାଲିଆପାଳ ଓ ଜାମକୁଣ୍ଡା ଘାଟକୁ ସିଧା ସଡ଼କ ସଂଯୋଗ।",
            keyJunctions = listOf("Basta NH-16", "Singla", "Baliapal Block HQ", "Chaumukh"),
            tollOrBridgeInfo = "Zero toll • Connective link to Talasari via ferry/bridge",
            colorHex = 0xFF8B5CF6,
            polylinePoints = listOf(
                21.6820 to 87.0640,
                21.6550 to 87.1320,
                21.6380 to 87.2120,
                21.5920 to 87.2950
            )
        ),
        BaleshwarRoadCorridor(
            id = "jaleswar_raibania_link",
            code = "MDR-RBN",
            nameEn = "Jaleswar – Laxmannath – Raibania Heritage Fort Corridor",
            nameOd = "ଜଳେଶ୍ୱର – ଲକ୍ଷ୍ମଣନାଥ – ରାଇବଣିଆ ଐତିହାସିକ ଦୁର୍ଗ ସଡ଼କ",
            category = BaleshwarRoadCategory.INTERBLOCK_LINK,
            surfaceType = "2-Lane District Road",
            lengthKm = 21.4,
            avgDriveMins = 32,
            status = RoadTrafficStatus.CLEAR,
            statusNoteEn = "Smooth rural route linking Jaleswar NH-16 & West Bengal border toward Raibania medieval fort complex.",
            statusNoteOd = "ଜଳେଶ୍ୱରରୁ ରାଇବଣିଆ ଗଡ଼ ପର୍ଯ୍ୟନ୍ତ ଶାନ୍ତ ଓ ସୁଗମ ଗ୍ରାମୀଣ ସଡ଼କ।",
            keyJunctions = listOf("Jaleswar NH-16", "Laxmannath Checkpost", "Raibania Fort Gate"),
            tollOrBridgeInfo = "Odisha–West Bengal Interstate Border Checkpoint at Laxmannath",
            colorHex = 0xFF7C3AED,
            polylinePoints = listOf(
                21.7450 to 87.2050,
                21.7850 to 87.1850,
                21.8240 to 87.1520
            )
        )
    )

    val ROAD_JUNCTIONS: List<BaleshwarRoadJunction> = listOf(
        BaleshwarRoadJunction(
            id = "jnc_station_sq",
            nameEn = "Balasore Station Square",
            nameOd = "ବାଲେଶ୍ୱର ଷ୍ଟେସନ୍ ଛକ",
            typeLabelEn = "Central City & Rail Hub",
            typeLabelOd = "ସହର କେନ୍ଦ୍ର ଓ ରେଳ ଛକ",
            emoji = "🚉",
            corridors = listOf("CITY-01", "MDR-CHD"),
            blockName = "Balasore Town",
            facilitiesEn = "24x7 Auto/Toto stand • Petrol pump • Traffic Police Aid",
            latitude = 21.4934,
            longitude = 86.9325
        ),
        BaleshwarRoadJunction(
            id = "jnc_remuna_golei",
            nameEn = "Remuna Golei NH-16",
            nameOd = "ରେମୁଣା ଗୋଲେଇ NH-16",
            typeLabelEn = "Major Expressway Interchange",
            typeLabelOd = "ମୁଖ୍ୟ ଜାତୀୟ ରାଜପଥ ଛକ",
            emoji = "🛣️",
            corridors = listOf("NH-16", "NH-18", "RING-02"),
            blockName = "Remuna",
            facilitiesEn = "Highway Patrol • EV Fast Charger • Intercity Bus Halt",
            latitude = 21.5180,
            longitude = 86.8920
        ),
        BaleshwarRoadJunction(
            id = "jnc_iti_chhak",
            nameEn = "ITI Chhak Overbridge",
            nameOd = "ITI ଛକ ଓଭରବ୍ରିଜ୍",
            typeLabelEn = "NH-16 City Entry",
            typeLabelOd = "NH-16 ସହର ପ୍ରବେଶ ଦ୍ୱାର",
            emoji = "🔀",
            corridors = listOf("NH-16", "CITY-01", "MDR-CHD"),
            blockName = "Balasore Sadar",
            facilitiesEn = "Mo Bus hub • Fuel station • Hospital shortcut",
            latitude = 21.4982,
            longitude = 86.9065
        ),
        BaleshwarRoadJunction(
            id = "jnc_sahadevkhunta",
            nameEn = "Sahadevkhunta Bus Stand",
            nameOd = "ସହଦେବଖୁଣ୍ଟା ବସ୍ ଷ୍ଟାଣ୍ଡ",
            typeLabelEn = "Central Inter-District Bus Terminal",
            typeLabelOd = "ମୁଖ୍ୟ ବସ୍ ଟର୍ମିନାଲ୍",
            emoji = "🚌",
            corridors = listOf("CITY-01"),
            blockName = "Balasore Town",
            facilitiesEn = "OSRTC & Mo Bus terminal • Police outpost • Waiting hall",
            latitude = 21.4976,
            longitude = 86.9295
        ),
        BaleshwarRoadJunction(
            id = "jnc_sergarh_toll",
            nameEn = "Sergarh NH-16 Toll Plaza",
            nameOd = "ସେରଗଡ଼ NH-16 ଟୋଲ୍ ପ୍ଲାଜା",
            typeLabelEn = "NHAI FASTag Toll & Nilagiri Exit",
            typeLabelOd = "ଟୋଲ୍ ପ୍ଲାଜା ଓ ନୀଳଗିରି ରାସ୍ତା",
            emoji = "🚧",
            corridors = listOf("NH-16", "SH-19"),
            blockName = "Sergarh / Nilagiri Exit",
            facilitiesEn = "NHAI 1033 Ambulance • Highway Rest Stop • Fuel",
            latitude = 21.4410,
            longitude = 86.8140
        ),
        BaleshwarRoadJunction(
            id = "jnc_chandipur_t",
            nameEn = "Proof Road / Chandipur T-Point",
            nameOd = "ପ୍ରୁଫ୍ ରୋଡ୍ / ଚାନ୍ଦିପୁର ଛକ",
            typeLabelEn = "Coastal Marine Junction",
            typeLabelOd = "ଉପକୂଳ ରାସ୍ତା ଛକ",
            emoji = "🌊",
            corridors = listOf("MDR-CHD", "COAST-02"),
            blockName = "Chandipur",
            facilitiesEn = "Tide clock info • Coastal police patrol • Tourist parking",
            latitude = 21.4828,
            longitude = 86.9585
        ),
        BaleshwarRoadJunction(
            id = "jnc_balaramgadi",
            nameEn = "Balaramgadi Harbor Bridge",
            nameOd = "ବଳରାମଗଡ଼ି ବନ୍ଦର ସେତୁ",
            typeLabelEn = "Estuary Bridge & Harbor End",
            typeLabelOd = "ମୁହାଣ ସେତୁ ଓ ବନ୍ଦର",
            emoji = "⚓",
            corridors = listOf("MDR-CHD"),
            blockName = "Chandipur Coast",
            facilitiesEn = "Marine Fish Harbor • Boat Jetty • Cyclone Shelter",
            latitude = 21.4712,
            longitude = 87.0480
        ),
        BaleshwarRoadJunction(
            id = "jnc_nilagiri_golei",
            nameEn = "Nilagiri Golei (SH-19)",
            nameOd = "ନୀଳଗିରି ଗୋଲେଇ (SH-19)",
            typeLabelEn = "Hill & Sanctuary Gateway",
            typeLabelOd = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ଓ କୁଳଡିହା ଦ୍ୱାର",
            emoji = "⛰️",
            corridors = listOf("SH-19"),
            blockName = "Nilagiri",
            facilitiesEn = "SDH Nilagiri nearby • Fuel • Panchalingeswar turnoff",
            latitude = 21.4605,
            longitude = 86.7740
        ),
        BaleshwarRoadJunction(
            id = "jnc_soro_nh",
            nameEn = "Soro NH-16 Overbridge",
            nameOd = "ସୋରୋ NH-16 ଓଭରବ୍ରିଜ୍",
            typeLabelEn = "South Baleshwar Highway Hub",
            typeLabelOd = "ଦକ୍ଷିଣ ବାଲେଶ୍ୱର ରାଜପଥ ଛକ",
            emoji = "🌉",
            corridors = listOf("NH-16", "SH-60"),
            blockName = "Soro",
            facilitiesEn = "Soro Bus Stand • CHC Trauma • EV Charger & Fuel",
            latitude = 21.2885,
            longitude = 86.6885
        ),
        BaleshwarRoadJunction(
            id = "jnc_bahanaga",
            nameEn = "Bahanaga NH-16 Trauma Aid",
            nameOd = "ବାହାନଗା NH-16 ଟ୍ରମା ସେଣ୍ଟର",
            typeLabelEn = "NH-16 Emergency Corridor",
            typeLabelOd = "NH-16 ଜରୁରୀକାଳୀନ ସେବା",
            emoji = "🚑",
            corridors = listOf("NH-16"),
            blockName = "Bahanaga",
            facilitiesEn = "24x7 NHAI 1033 Trauma Unit • Railway Station nearby",
            latitude = 21.3455,
            longitude = 86.7420
        ),
        BaleshwarRoadJunction(
            id = "jnc_basta_turn",
            nameEn = "Basta NH-16 / Baliapal Turn",
            nameOd = "ବସ୍ତା NH-16 / ବାଲିଆପାଳ ଛକ",
            typeLabelEn = "North-East Coast Exit",
            typeLabelOd = "ଉତ୍ତର-ପୂର୍ବ ଉପକୂଳ ପ୍ରବେଶ",
            emoji = "🌴",
            corridors = listOf("NH-16", "MDR-BLP"),
            blockName = "Basta",
            facilitiesEn = "Basta Rail Junction • Fuel • Baliapal Bus Stand",
            latitude = 21.6820,
            longitude = 87.0640
        ),
        BaleshwarRoadJunction(
            id = "jnc_jaleswar",
            nameEn = "Jaleswar NH-16 / SH-57 Hub",
            nameOd = "ଜଳେଶ୍ୱର NH-16 / SH-57 ଛକ",
            typeLabelEn = "North District & Border Gateway",
            typeLabelOd = "ଉତ୍ତର ବାଲେଶ୍ୱର ସୀମା ଛକ",
            emoji = "🚩",
            corridors = listOf("NH-16", "SH-57", "MDR-RBN"),
            blockName = "Jaleswar",
            facilitiesEn = "Subarnarekha Crossing • Intercity Buses • Petrol & Diner",
            latitude = 21.7450,
            longitude = 87.2050
        ),
        BaleshwarRoadJunction(
            id = "jnc_chandaneswar",
            nameEn = "Chandaneswar / Talasari Gate",
            nameOd = "ଚନ୍ଦନେଶ୍ୱର / ତାଳସାରୀ ଛକ",
            typeLabelEn = "SH-57 Coastal End",
            typeLabelOd = "SH-57 ଉପକୂଳ ଶେଷ ଛକ",
            emoji = "🛕",
            corridors = listOf("SH-57", "COAST-03"),
            blockName = "Bhograi",
            facilitiesEn = "Temple Parking • Mangrove Eco-Center • Tourist Police",
            latitude = 21.6350,
            longitude = 87.3880
        ),
        BaleshwarRoadJunction(
            id = "jnc_fmu_nuapadhi",
            nameEn = "FM Univ Nuapadhi (NH-18)",
            nameOd = "FM ବିଶ୍ୱବିଦ୍ୟାଳୟ ନୂଆପାଢ଼ୀ (NH-18)",
            typeLabelEn = "University & Baripada Corridor",
            typeLabelOd = "ବିଶ୍ୱବିଦ୍ୟାଳୟ ଓ ବାରିପଦା ରାସ୍ତା",
            emoji = "🎓",
            corridors = listOf("NH-18"),
            blockName = "Remuna / Nuapadhi",
            facilitiesEn = "Campus Bus Stop • Haldipada Bypass • Fuel",
            latitude = 21.5410,
            longitude = 86.9040
        )
    )
}

object BaleshwarRoadMapHelper {
    private const val EARTH_RADIUS_KM = 6371.0
    private const val BALASORE_ROAD_CIRCUITY = 1.26

    fun filterCorridors(
        category: BaleshwarRoadCategory = BaleshwarRoadCategory.ALL,
        query: String = ""
    ): List<BaleshwarRoadCorridor> {
        val q = query.trim().lowercase(Locale.ROOT)
        return BaleshwarRoadMapDataSource.ROAD_CORRIDORS.filter { corridor ->
            val catMatch = category == BaleshwarRoadCategory.ALL || corridor.category == category
            val queryMatch = q.isEmpty() ||
                corridor.code.lowercase(Locale.ROOT).contains(q) ||
                corridor.nameEn.lowercase(Locale.ROOT).contains(q) ||
                corridor.nameOd.lowercase(Locale.ROOT).contains(q) ||
                corridor.tollOrBridgeInfo.lowercase(Locale.ROOT).contains(q) ||
                corridor.keyJunctions.any { it.lowercase(Locale.ROOT).contains(q) }
            catMatch && queryMatch
        }
    }

    fun filterJunctions(
        category: BaleshwarRoadCategory = BaleshwarRoadCategory.ALL,
        query: String = ""
    ): List<BaleshwarRoadJunction> {
        val activeCodes = filterCorridors(category, query).map { it.code }.toSet()
        val q = query.trim().lowercase(Locale.ROOT)
        return BaleshwarRoadMapDataSource.ROAD_JUNCTIONS.filter { jnc ->
            val catMatch = category == BaleshwarRoadCategory.ALL || jnc.corridors.any { it in activeCodes }
            val queryMatch = q.isEmpty() ||
                jnc.nameEn.lowercase(Locale.ROOT).contains(q) ||
                jnc.nameOd.lowercase(Locale.ROOT).contains(q) ||
                jnc.blockName.lowercase(Locale.ROOT).contains(q) ||
                jnc.corridors.any { it.lowercase(Locale.ROOT).contains(q) }
            catMatch || (q.isNotEmpty() && queryMatch)
        }
    }

    fun computeNetworkStats(
        corridors: List<BaleshwarRoadCorridor> = BaleshwarRoadMapDataSource.ROAD_CORRIDORS,
        junctions: List<BaleshwarRoadJunction> = BaleshwarRoadMapDataSource.ROAD_JUNCTIONS
    ): BaleshwarRoadNetworkStats {
        val clear = corridors.count { it.status == RoadTrafficStatus.CLEAR }
        val caution = corridors.size - clear
        return BaleshwarRoadNetworkStats(
            corridorCount = corridors.size,
            totalMappedKm = corridors.sumOf { it.lengthKm },
            clearCount = clear,
            cautionCount = caution,
            junctionCount = junctions.size
        )
    }

    fun estimateRouteBetweenJunctions(
        origin: BaleshwarRoadJunction,
        destination: BaleshwarRoadJunction
    ): BaleshwarRoadRouteEstimate {
        if (origin.id == destination.id) {
            return BaleshwarRoadRouteEstimate(
                origin = origin,
                destination = destination,
                straightLineKm = 0.0,
                roadDistanceKm = 0.0,
                carMins = 0,
                bikeMins = 0,
                busMins = 0,
                recommendedCorridor = origin.corridors.firstOrNull() ?: "CITY-01",
                bridgeOrTollNote = "Already at ${origin.nameEn}"
            )
        }
        val straight = haversineKm(origin.latitude, origin.longitude, destination.latitude, destination.longitude)
        val roadKm = (straight * BALASORE_ROAD_CIRCUITY).coerceAtLeast(1.2)

        val shared = origin.corridors.intersect(destination.corridors.toSet()).firstOrNull()
        val recommended = when {
            shared != null -> shared
            roadKm > 18.0 -> "NH-16 / State Highway"
            else -> "${origin.corridors.firstOrNull() ?: "CITY-01"} → ${destination.corridors.firstOrNull() ?: "NH-16"}"
        }

        val speedCarKmh = if (recommended.contains("NH-16") || recommended.contains("NH-18")) 54.0 else 36.0
        val speedBikeKmh = if (recommended.contains("NH-16")) 42.0 else 32.0
        val speedBusKmh = if (recommended.contains("NH-16")) 38.0 else 26.0

        val tollNote = when {
            recommended.contains("NH-16") && ((origin.latitude < 21.441 && destination.latitude > 21.441) || (destination.latitude < 21.441 && origin.latitude > 21.441)) ->
                "Passes Sergarh NH-16 Toll Plaza (FASTag)"
            recommended.contains("MDR-CHD") ->
                "Direct coastal corridor to Chandipur / Balaramgadi"
            recommended.contains("SH-57") ->
                "Crosses Subarnarekha Bridge toward Bhograi & Talasari"
            else ->
                "Toll-free district highway / arterial connection"
        }

        return BaleshwarRoadRouteEstimate(
            origin = origin,
            destination = destination,
            straightLineKm = straight,
            roadDistanceKm = roadKm,
            carMins = ((roadKm / speedCarKmh) * 60.0).roundToInt().coerceAtLeast(4),
            bikeMins = ((roadKm / speedBikeKmh) * 60.0).roundToInt().coerceAtLeast(5),
            busMins = ((roadKm / speedBusKmh) * 60.0).roundToInt().coerceAtLeast(6),
            recommendedCorridor = recommended,
            bridgeOrTollNote = tollNote
        )
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2.0).pow(2.0)
        return 2.0 * EARTH_RADIUS_KM * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}
