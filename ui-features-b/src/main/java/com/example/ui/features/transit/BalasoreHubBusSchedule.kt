package com.example.ui.features.transit

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar
import java.util.Locale

/**
 * Major district transit hubs across Balasore (Baleshwar), Odisha.
 */
data class BalasoreTransitHub(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val shortName: String,
    val zone: String,
    val aliases: List<String> = emptyList()
)

enum class BusTimeWindow(val labelEn: String, val labelOd: String, val startMin: Int, val endMin: Int) {
    ALL("All Day", "ସମସ୍ତ ସମୟ", 0, 24 * 60),
    MORNING("Morning", "ସକାଳ", 5 * 60, 11 * 60 + 59),
    AFTERNOON("Afternoon", "ଅପରାହ୍ନ", 12 * 60, 16 * 60 + 59),
    EVENING("Evening", "ସନ୍ଧ୍ୟା", 17 * 60, 23 * 60 + 59)
}

enum class BusServiceCategory(val labelEn: String, val labelOd: String) {
    ALL("All Buses", "ସମସ୍ତ ବସ୍"),
    MO_BUS("CRUT Mo Bus", "ମୋ ବସ୍"),
    OSRTC("OSRTC", "OSRTC"),
    PRIVATE("District Express", "ଘରୋଇ ଏକ୍ସପ୍ରେସ୍")
}

data class HubStopOffset(
    val hubId: String,
    val offsetMinutes: Int,
    val fareFromStartInr: Int
)

data class BalasoreBusCorridorTemplate(
    val corridorId: String,
    val routeNumber: String,
    val serviceNameEn: String,
    val serviceNameOd: String,
    val category: BusServiceCategory,
    val busTypeLabel: String,
    val bayPlatform: String,
    val frequencyLabel: String,
    val stops: List<HubStopOffset>,
    val forwardDeparturesMinutes: List<Int>,
    val reverseDeparturesMinutes: List<Int>
)

data class ScheduledStopTiming(
    val hub: BalasoreTransitHub,
    val timeMinutesOfDay: Int,
    val formattedTime: String,
    val isOrigin: Boolean,
    val isDestination: Boolean
)

data class BalasoreBusScheduleMatch(
    val tripId: String,
    val corridorId: String,
    val routeNumber: String,
    val serviceNameEn: String,
    val serviceNameOd: String,
    val category: BusServiceCategory,
    val busTypeLabel: String,
    val bayPlatform: String,
    val frequencyLabel: String,
    val originHub: BalasoreTransitHub,
    val destinationHub: BalasoreTransitHub,
    val departureMinutesOfDay: Int,
    val arrivalMinutesOfDay: Int,
    val departureTimeFormatted: String,
    val arrivalTimeFormatted: String,
    val durationMinutes: Int,
    val fareInr: Int,
    val stopTimings: List<ScheduledStopTiming>,
    val isReturnTrip: Boolean
) {
    val intermediateStopsCount: Int
        get() = (stopTimings.size - 2).coerceAtLeast(0)

    val formattedDuration: String
        get() {
            val hrs = durationMinutes / 60
            val mins = durationMinutes % 60
            return when {
                hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
                hrs > 0 -> "${hrs}h"
                else -> "${mins}m"
            }
        }
}

enum class DepartureLiveBadge {
    BOARDING_NOW,
    DEPARTING_SOON,
    UPCOMING,
    DEPARTED
}

data class PopularBusCorridor(
    val id: String,
    val fromHubId: String,
    val toHubId: String,
    val labelEn: String,
    val labelOd: String
)

object BalasoreHubBusScheduleEngine {

    val HUBS: List<BalasoreTransitHub> = listOf(
        BalasoreTransitHub(
            id = "sahadevkhunta",
            nameEn = "Sahadevkhunta Bus Stand",
            nameOd = "ସହଦେବଖୁଣ୍ଟା ବସ୍ ଷ୍ଟାଣ୍ଡ",
            shortName = "Sahadevkhunta",
            zone = "Balasore Town HQ",
            aliases = listOf("balasore", "baleshwar", "central bus stand", "town", "sahadevkhunta")
        ),
        BalasoreTransitHub(
            id = "bls_station",
            nameEn = "Balasore Railway Station",
            nameOd = "ବାଲେଶ୍ୱର ରେଳ ଷ୍ଟେସନ",
            shortName = "BLS Station",
            zone = "Station Square",
            aliases = listOf("station", "bls", "railway", "station chhak", "ot road")
        ),
        BalasoreTransitHub(
            id = "chandipur",
            nameEn = "Chandipur Sea Beach",
            nameOd = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି",
            shortName = "Chandipur",
            zone = "Coastal East",
            aliases = listOf("chandipur", "otdc", "panthanivas", "drdo", "beach")
        ),
        BalasoreTransitHub(
            id = "remuna",
            nameEn = "Remuna Bazar (Khirachora)",
            nameOd = "ରେମୁଣା ବଜାର",
            shortName = "Remuna",
            zone = "North-West",
            aliases = listOf("remuna", "khirachora", "gopinath", "fm mch", "medical")
        ),
        BalasoreTransitHub(
            id = "nilagiri",
            nameEn = "Nilagiri Bus Stand",
            nameOd = "ନୀଳଗିରି ବସ୍ ଷ୍ଟାଣ୍ଡ",
            shortName = "Nilagiri",
            zone = "West Foothills",
            aliases = listOf("nilagiri", "nilgiri", "panchalingeswar", "palace", "kuldiha")
        ),
        BalasoreTransitHub(
            id = "fmu_nuapadhi",
            nameEn = "FM University (Nuapadhi)",
            nameOd = "ଏଫ୍.ଏମ୍. ବିଶ୍ୱବିଦ୍ୟାଳୟ",
            shortName = "FMU Nuapadhi",
            zone = "University Bypass",
            aliases = listOf("fmu", "university", "nuapadhi", "januganj", "chhanpur")
        ),
        BalasoreTransitHub(
            id = "bahanaga",
            nameEn = "Bahanaga Bazar",
            nameOd = "ବାହାନଗା ବଜାର",
            shortName = "Bahanaga",
            zone = "NH-16 South",
            aliases = listOf("bahanaga", "khantapara", "gopalpur")
        ),
        BalasoreTransitHub(
            id = "soro",
            nameEn = "Soro Bus Stand",
            nameOd = "ସୋର ବସ୍ ଷ୍ଟାଣ୍ଡ",
            shortName = "Soro",
            zone = "South Sub-Division",
            aliases = listOf("soro", "simulia", "nh16")
        ),
        BalasoreTransitHub(
            id = "basta",
            nameEn = "Basta Bus Stand",
            nameOd = "ବସ୍ତା ବସ୍ ଷ୍ଟାଣ୍ଡ",
            shortName = "Basta",
            zone = "NH-60 North",
            aliases = listOf("basta", "rupsa", "amarda")
        ),
        BalasoreTransitHub(
            id = "jaleswar",
            nameEn = "Jaleswar Bus Stand",
            nameOd = "ଜଳେଶ୍ୱର ବସ୍ ଷ୍ଟାଣ୍ଡ",
            shortName = "Jaleswar",
            zone = "North Border Hub",
            aliases = listOf("jaleswar", "laxmannath", "subarnarekha")
        ),
        BalasoreTransitHub(
            id = "baliapal",
            nameEn = "Baliapal Bus Stand",
            nameOd = "ବାଲିଆପାଳ ବସ୍ ଷ୍ଟାଣ୍ଡ",
            shortName = "Baliapal",
            zone = "North-East Coastal",
            aliases = listOf("baliapal", "chaumukh", "dagara")
        ),
        BalasoreTransitHub(
            id = "bhograi",
            nameEn = "Bhograi / Talasari",
            nameOd = "ଭୋଗରାଇ / ତାଳସାରୀ",
            shortName = "Bhograi",
            zone = "Far North-East",
            aliases = listOf("bhograi", "talasari", "chandaneshwar", "kamarda", "bhusandeswar")
        )
    )

    private val hubsById: Map<String, BalasoreTransitHub> = HUBS.associateBy { it.id }

    val POPULAR_CORRIDORS: List<PopularBusCorridor> = listOf(
        PopularBusCorridor("pop_bls_chd", "sahadevkhunta", "chandipur", "Balasore ➔ Chandipur", "ବାଲେଶ୍ୱର ➔ ଚାନ୍ଦିପୁର"),
        PopularBusCorridor("pop_bls_nlg", "sahadevkhunta", "nilagiri", "Balasore ➔ Nilagiri", "ବାଲେଶ୍ୱର ➔ ନୀଳଗିରି"),
        PopularBusCorridor("pop_bls_soro", "sahadevkhunta", "soro", "Balasore ➔ Soro", "ବାଲେଶ୍ୱର ➔ ସୋର"),
        PopularBusCorridor("pop_bls_jls", "sahadevkhunta", "jaleswar", "Balasore ➔ Jaleswar", "ବାଲେଶ୍ୱର ➔ ଜଳେଶ୍ୱର"),
        PopularBusCorridor("pop_bls_bhg", "sahadevkhunta", "bhograi", "Balasore ➔ Bhograi", "ବାଲେଶ୍ୱର ➔ ଭୋଗରାଇ"),
        PopularBusCorridor("pop_rmn_bls", "remuna", "sahadevkhunta", "Remuna ➔ Balasore", "ରେମୁଣା ➔ ବାଲେଶ୍ୱର"),
        PopularBusCorridor("pop_bst_blp", "basta", "baliapal", "Basta ➔ Baliapal", "ବସ୍ତା ➔ ବାଲିଆପାଳ")
    )

    val CORRIDORS: List<BalasoreBusCorridorTemplate> = listOf(
        BalasoreBusCorridorTemplate(
            corridorId = "route_71_chandipur",
            routeNumber = "Mo Bus 71",
            serviceNameEn = "Coastal Sea Beach Express",
            serviceNameOd = "ଚାନ୍ଦିପୁର ଉପକୂଳ ଏକ୍ସପ୍ରେସ୍",
            category = BusServiceCategory.MO_BUS,
            busTypeLabel = "AC Electric",
            bayPlatform = "Bay 3",
            frequencyLabel = "Every 30–45 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("bls_station", 10, 10),
                HubStopOffset("chandipur", 35, 25)
            ),
            forwardDeparturesMinutes = listOf(
                360, 410, 465, 525, 600, 690, 780, 870, 960, 1035, 1110, 1170
            ),
            reverseDeparturesMinutes = listOf(
                405, 460, 515, 580, 655, 745, 835, 925, 1015, 1090, 1165, 1215
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "route_72_remuna_nilagiri",
            routeNumber = "Mo Bus 72",
            serviceNameEn = "Remuna – Nilagiri Heritage Link",
            serviceNameOd = "ରେମୁଣା – ନୀଳଗିରି ଐତିହ୍ୟ ବସ୍",
            category = BusServiceCategory.MO_BUS,
            busTypeLabel = "Clean CNG",
            bayPlatform = "Bay 4",
            frequencyLabel = "Every 35–50 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("bls_station", 8, 10),
                HubStopOffset("remuna", 24, 15),
                HubStopOffset("nilagiri", 58, 35)
            ),
            forwardDeparturesMinutes = listOf(
                345, 405, 465, 540, 630, 720, 810, 900, 990, 1065, 1140
            ),
            reverseDeparturesMinutes = listOf(
                415, 475, 535, 610, 700, 790, 880, 970, 1055, 1135, 1195
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "route_73_fmu_campus",
            routeNumber = "Mo Bus 73",
            serviceNameEn = "FM University Academic Shuttle",
            serviceNameOd = "ଏଫ୍.ଏମ୍. ବିଶ୍ୱବିଦ୍ୟାଳୟ ସଟଲ୍",
            category = BusServiceCategory.MO_BUS,
            busTypeLabel = "AC Electric",
            bayPlatform = "Bay 5",
            frequencyLabel = "Every 40 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("bls_station", 10, 10),
                HubStopOffset("fmu_nuapadhi", 32, 20),
                HubStopOffset("remuna", 46, 25)
            ),
            forwardDeparturesMinutes = listOf(
                420, 460, 505, 555, 630, 720, 810, 900, 975, 1050, 1125
            ),
            reverseDeparturesMinutes = listOf(
                475, 520, 565, 620, 695, 785, 875, 965, 1035, 1110, 1180
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "route_74_soro_nh16",
            routeNumber = "Mo Bus 74",
            serviceNameEn = "NH-16 Bahanaga – Soro Express",
            serviceNameOd = "ବାହାନଗା – ସୋର ଏକ୍ସପ୍ରେସ୍",
            category = BusServiceCategory.MO_BUS,
            busTypeLabel = "Regional AC",
            bayPlatform = "Bay 1",
            frequencyLabel = "Every 45 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("bls_station", 12, 10),
                HubStopOffset("bahanaga", 42, 30),
                HubStopOffset("soro", 68, 45)
            ),
            forwardDeparturesMinutes = listOf(
                360, 420, 480, 555, 630, 720, 810, 900, 990, 1080, 1155
            ),
            reverseDeparturesMinutes = listOf(
                440, 500, 565, 640, 715, 805, 895, 985, 1075, 1150, 1210
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "osrtc_104_jaleswar",
            routeNumber = "OSRTC 104",
            serviceNameEn = "Subarnarekha North Express",
            serviceNameOd = "ସୁବର୍ଣ୍ଣରେଖା ଉତ୍ତର ଏକ୍ସପ୍ରେସ୍",
            category = BusServiceCategory.OSRTC,
            busTypeLabel = "OSRTC Deluxe",
            bayPlatform = "Bay 2",
            frequencyLabel = "Every 60 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("fmu_nuapadhi", 25, 20),
                HubStopOffset("basta", 55, 45),
                HubStopOffset("jaleswar", 92, 75)
            ),
            forwardDeparturesMinutes = listOf(
                330, 405, 495, 585, 675, 765, 855, 945, 1035, 1110
            ),
            reverseDeparturesMinutes = listOf(
                435, 510, 600, 690, 780, 870, 960, 1050, 1135, 1190
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "osrtc_108_bhograi",
            routeNumber = "OSRTC 108",
            serviceNameEn = "Talasari – Chandaneshwar Coastal",
            serviceNameOd = "ତାଳସାରୀ – ଚନ୍ଦନେଶ୍ୱର କୋଷ୍ଟାଲ୍",
            category = BusServiceCategory.OSRTC,
            busTypeLabel = "OSRTC Express",
            bayPlatform = "Bay 6",
            frequencyLabel = "Every 75 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("basta", 52, 45),
                HubStopOffset("jaleswar", 86, 75),
                HubStopOffset("bhograi", 132, 110)
            ),
            forwardDeparturesMinutes = listOf(
                340, 435, 540, 660, 780, 900, 1005
            ),
            reverseDeparturesMinutes = listOf(
                480, 585, 690, 810, 930, 1045, 1140
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "bls_baliapal_coastal",
            routeNumber = "BLS-BLP 22",
            serviceNameEn = "Basta – Baliapal – Bhograi Link",
            serviceNameOd = "ବସ୍ତା – ବାଲିଆପାଳ – ଭୋଗରାଇ ବସ୍",
            category = BusServiceCategory.PRIVATE,
            busTypeLabel = "Non-AC Express",
            bayPlatform = "Bay 7",
            frequencyLabel = "Every 60–75 min",
            stops = listOf(
                HubStopOffset("sahadevkhunta", 0, 0),
                HubStopOffset("basta", 50, 40),
                HubStopOffset("baliapal", 95, 75),
                HubStopOffset("bhograi", 135, 105)
            ),
            forwardDeparturesMinutes = listOf(
                375, 465, 570, 690, 810, 930, 1020
            ),
            reverseDeparturesMinutes = listOf(
                520, 615, 720, 840, 960, 1065, 1150
            )
        ),
        BalasoreBusCorridorTemplate(
            corridorId = "bls_nilagiri_soro_direct",
            routeNumber = "BLS-NLG 18",
            serviceNameEn = "Nilagiri – Bahanaga – Soro Link",
            serviceNameOd = "ନୀଳଗିରି – ବାହାନଗା – ସୋର ବସ୍",
            category = BusServiceCategory.PRIVATE,
            busTypeLabel = "District Shuttle",
            bayPlatform = "Bay 8",
            frequencyLabel = "Every 90 min",
            stops = listOf(
                HubStopOffset("nilagiri", 0, 0),
                HubStopOffset("sahadevkhunta", 48, 35),
                HubStopOffset("bahanaga", 82, 55),
                HubStopOffset("soro", 108, 70)
            ),
            forwardDeparturesMinutes = listOf(
                390, 510, 645, 780, 915, 1035
            ),
            reverseDeparturesMinutes = listOf(
                510, 630, 765, 900, 1020, 1125
            )
        )
    )

    fun formatMinutes12h(totalMinutes: Int): String {
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        val hour24 = wrapped / 60
        val minute = wrapped % 60
        val amPm = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:%02d %s", hour12, minute, amPm)
    }

    fun currentMinutesOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun evaluateLiveBadge(departureMinutesOfDay: Int, nowMinutes: Int = currentMinutesOfDay()): DepartureLiveBadge {
        val diff = departureMinutesOfDay - nowMinutes
        return when {
            diff in -5..12 -> DepartureLiveBadge.BOARDING_NOW
            diff in 13..45 -> DepartureLiveBadge.DEPARTING_SOON
            diff > 45 -> DepartureLiveBadge.UPCOMING
            else -> DepartureLiveBadge.DEPARTED
        }
    }

    fun hubById(id: String?): BalasoreTransitHub? = id?.let { hubsById[it] }

    /**
     * Queries all direct scheduled bus departures between the requested origin and destination hubs,
     * computing exact departure/arrival times, segment duration, fare, and intermediate stop timeline.
     */
    fun search(
        originHubId: String? = null,
        destinationHubId: String? = null,
        query: String = "",
        timeWindow: BusTimeWindow = BusTimeWindow.ALL,
        category: BusServiceCategory = BusServiceCategory.ALL,
        upcomingOnly: Boolean = false,
        nowMinutes: Int = currentMinutesOfDay()
    ): List<BalasoreBusScheduleMatch> {
        val cleanOrigin = originHubId?.takeIf { it.isNotBlank() }
        val cleanDest = destinationHubId?.takeIf { it.isNotBlank() }
        val cleanQuery = query.trim().lowercase(Locale.US)

        if (cleanOrigin != null && cleanDest != null && cleanOrigin == cleanDest) {
            return emptyList()
        }

        val matches = mutableListOf<BalasoreBusScheduleMatch>()

        for (corridor in CORRIDORS) {
            if (category != BusServiceCategory.ALL && corridor.category != category) continue

            val forwardStops = corridor.stops
            val totalTime = forwardStops.last().offsetMinutes
            val totalFare = forwardStops.last().fareFromStartInr
            val reverseStops = forwardStops.reversed().map { stop ->
                HubStopOffset(
                    hubId = stop.hubId,
                    offsetMinutes = totalTime - stop.offsetMinutes,
                    fareFromStartInr = totalFare - stop.fareFromStartInr
                )
            }

            evaluateDirection(
                corridor = corridor,
                orderedStops = forwardStops,
                departures = corridor.forwardDeparturesMinutes,
                isReturn = false,
                originHubId = cleanOrigin,
                destinationHubId = cleanDest,
                queryLower = cleanQuery,
                timeWindow = timeWindow,
                upcomingOnly = upcomingOnly,
                nowMinutes = nowMinutes,
                out = matches
            )

            evaluateDirection(
                corridor = corridor,
                orderedStops = reverseStops,
                departures = corridor.reverseDeparturesMinutes,
                isReturn = true,
                originHubId = cleanOrigin,
                destinationHubId = cleanDest,
                queryLower = cleanQuery,
                timeWindow = timeWindow,
                upcomingOnly = upcomingOnly,
                nowMinutes = nowMinutes,
                out = matches
            )
        }

        return matches.sortedWith(
            compareBy<BalasoreBusScheduleMatch> { it.departureMinutesOfDay }
                .thenBy { it.durationMinutes }
                .thenBy { it.routeNumber }
        )
    }

    private fun evaluateDirection(
        corridor: BalasoreBusCorridorTemplate,
        orderedStops: List<HubStopOffset>,
        departures: List<Int>,
        isReturn: Boolean,
        originHubId: String?,
        destinationHubId: String?,
        queryLower: String,
        timeWindow: BusTimeWindow,
        upcomingOnly: Boolean,
        nowMinutes: Int,
        out: MutableList<BalasoreBusScheduleMatch>
    ) {
        val startIdx = if (originHubId != null) {
            orderedStops.indexOfFirst { it.hubId == originHubId }
        } else {
            0
        }
        val endIdx = if (destinationHubId != null) {
            orderedStops.indexOfFirst { it.hubId == destinationHubId }
        } else {
            orderedStops.lastIndex
        }

        if (startIdx < 0 || endIdx < 0 || startIdx >= endIdx) return

        val segmentStops = orderedStops.subList(startIdx, endIdx + 1)
        val originOffset = segmentStops.first().offsetMinutes
        val destOffset = segmentStops.last().offsetMinutes
        val durationMins = (destOffset - originOffset).coerceAtLeast(10)
        val fareInr = (segmentStops.last().fareFromStartInr - segmentStops.first().fareFromStartInr).coerceAtLeast(10)

        val originHub = hubsById[segmentStops.first().hubId] ?: return
        val destHub = hubsById[segmentStops.last().hubId] ?: return

        if (queryLower.isNotEmpty()) {
            val haystack = buildString {
                append(corridor.routeNumber).append(' ')
                append(corridor.serviceNameEn).append(' ')
                append(corridor.serviceNameOd).append(' ')
                append(corridor.busTypeLabel).append(' ')
                append(corridor.category.labelEn).append(' ')
                segmentStops.forEach { stop ->
                    hubsById[stop.hubId]?.let { hub ->
                        append(hub.nameEn).append(' ')
                        append(hub.nameOd).append(' ')
                        append(hub.shortName).append(' ')
                        append(hub.aliases.joinToString(" ")).append(' ')
                    }
                }
            }.lowercase(Locale.US)
            if (!haystack.contains(queryLower)) return
        }

        for (baseDeparture in departures) {
            val depMin = baseDeparture + originOffset
            val arrMin = baseDeparture + destOffset
            if (depMin < timeWindow.startMin || depMin > timeWindow.endMin) continue
            if (upcomingOnly && depMin < nowMinutes - 5) continue

            val stopTimings = segmentStops.mapIndexedNotNull { idx, stop ->
                val hub = hubsById[stop.hubId] ?: return@mapIndexedNotNull null
                val stopTimeMin = baseDeparture + stop.offsetMinutes
                ScheduledStopTiming(
                    hub = hub,
                    timeMinutesOfDay = stopTimeMin,
                    formattedTime = formatMinutes12h(stopTimeMin),
                    isOrigin = idx == 0,
                    isDestination = idx == segmentStops.lastIndex
                )
            }

            out += BalasoreBusScheduleMatch(
                tripId = "${corridor.corridorId}_${if (isReturn) "ret" else "fwd"}_${depMin}_${originHub.id}_${destHub.id}",
                corridorId = corridor.corridorId,
                routeNumber = corridor.routeNumber,
                serviceNameEn = corridor.serviceNameEn,
                serviceNameOd = corridor.serviceNameOd,
                category = corridor.category,
                busTypeLabel = corridor.busTypeLabel,
                bayPlatform = corridor.bayPlatform,
                frequencyLabel = corridor.frequencyLabel,
                originHub = originHub,
                destinationHub = destHub,
                departureMinutesOfDay = depMin,
                arrivalMinutesOfDay = arrMin,
                departureTimeFormatted = formatMinutes12h(depMin),
                arrivalTimeFormatted = formatMinutes12h(arrMin),
                durationMinutes = durationMins,
                fareInr = fareInr,
                stopTimings = stopTimings,
                isReturnTrip = isReturn
            )
        }
    }
}

data class BusScheduleSearchUiState(
    val originHubId: String? = "sahadevkhunta",
    val destinationHubId: String? = "chandipur",
    val searchQuery: String = "",
    val selectedTimeWindow: BusTimeWindow = BusTimeWindow.ALL,
    val selectedCategory: BusServiceCategory = BusServiceCategory.ALL,
    val upcomingOnly: Boolean = false,
    val results: List<BalasoreBusScheduleMatch> = emptyList(),
    val nextDepartureTripId: String? = null
)

class BalasoreBusScheduleSearchViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(computeState(BusScheduleSearchUiState()))
    val uiState: StateFlow<BusScheduleSearchUiState> = _uiState.asStateFlow()

    fun selectOrigin(hubId: String?) {
        _uiState.update { state ->
            val adjustedDest = if (hubId != null && hubId == state.destinationHubId) null else state.destinationHubId
            computeState(state.copy(originHubId = hubId, destinationHubId = adjustedDest))
        }
    }

    fun selectDestination(hubId: String?) {
        _uiState.update { state ->
            val adjustedOrigin = if (hubId != null && hubId == state.originHubId) null else state.originHubId
            computeState(state.copy(originHubId = adjustedOrigin, destinationHubId = hubId))
        }
    }

    fun swapHubs() {
        _uiState.update { state ->
            computeState(
                state.copy(
                    originHubId = state.destinationHubId,
                    destinationHubId = state.originHubId
                )
            )
        }
    }

    fun updateQuery(query: String) {
        _uiState.update { state -> computeState(state.copy(searchQuery = query)) }
    }

    fun selectTimeWindow(window: BusTimeWindow) {
        _uiState.update { state -> computeState(state.copy(selectedTimeWindow = window)) }
    }

    fun selectCategory(category: BusServiceCategory) {
        _uiState.update { state -> computeState(state.copy(selectedCategory = category)) }
    }

    fun toggleUpcomingOnly() {
        _uiState.update { state -> computeState(state.copy(upcomingOnly = !state.upcomingOnly)) }
    }

    fun applyPopularCorridor(corridor: PopularBusCorridor) {
        _uiState.update { state ->
            computeState(
                state.copy(
                    originHubId = corridor.fromHubId,
                    destinationHubId = corridor.toHubId,
                    searchQuery = ""
                )
            )
        }
    }

    fun resetFilters() {
        _uiState.update {
            computeState(
                BusScheduleSearchUiState(
                    originHubId = "sahadevkhunta",
                    destinationHubId = null,
                    searchQuery = "",
                    selectedTimeWindow = BusTimeWindow.ALL,
                    selectedCategory = BusServiceCategory.ALL,
                    upcomingOnly = false
                )
            )
        }
    }

    private fun computeState(draft: BusScheduleSearchUiState): BusScheduleSearchUiState {
        val nowMins = BalasoreHubBusScheduleEngine.currentMinutesOfDay()
        val matches = BalasoreHubBusScheduleEngine.search(
            originHubId = draft.originHubId,
            destinationHubId = draft.destinationHubId,
            query = draft.searchQuery,
            timeWindow = draft.selectedTimeWindow,
            category = draft.selectedCategory,
            upcomingOnly = draft.upcomingOnly,
            nowMinutes = nowMins
        )
        val nextId = matches.firstOrNull { it.departureMinutesOfDay >= nowMins - 5 }?.tripId
        return draft.copy(
            results = matches,
            nextDepartureTripId = nextId
        )
    }
}
