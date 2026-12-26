package com.example.data.model

import java.util.Locale

enum class CitizenPlusTab(
    val key: String,
    val titleEn: String,
    val titleOd: String,
    val shortLabel: String
) {
    RIVER_FLOOD("rivers", "River & Flood Watch", "ନଦୀ ଓ ବନ୍ୟା ସତର୍କତା", "Rivers"),
    OPD_AMBULANCE("opd", "FMMCH OPD & Ambulance", "ଓପିଡି ଓ ଆମ୍ବୁଲାନ୍ସ", "OPD"),
    BUS_TIMETABLE("buses", "Sahadevkhunta Buses", "ବସ୍ ସମୟସାରଣୀ", "Buses"),
    GOVT_SCHEMES("schemes", "Odisha Schemes & CSC", "ସରକାରୀ ଯୋଜନା", "Schemes"),
    KRISHI_DESK("krishi", "Krishi & Pan Baraja", "କୃଷି ଓ ପାନ ବରଜ", "Krishi"),
    EDU_SCHOLARSHIP("edu", "FMU & Scholarships", "ଶିକ୍ଷା ଓ ବୃତ୍ତି", "Study"),
    COMMUNITY_BOARD("community", "Carpool & Lost/Found", "କାରପୁଲ୍ ଓ ହଜିଲା ଖବର", "Community")
}

data class RiverFloodGaugeItem(
    val id: String,
    val riverNameEn: String,
    val riverNameOd: String,
    val stationName: String,
    val currentLevelMeters: Double,
    val warningLevelMeters: Double,
    val dangerLevelMeters: Double,
    val rainfall24hMm: Double,
    val trend: String, // "STEADY", "RISING", "RECEDING"
    val alertStatus: String, // "SAFE", "WARNING", "DANGER"
    val impactedBlocks: String,
    val latitude: Double,
    val longitude: Double,
    val sourceLabel: String
)

data class HospitalOpdClinicItem(
    val id: String,
    val hospitalName: String,
    val departmentEn: String,
    val departmentOd: String,
    val daysOpen: String,
    val morningWindow: String,
    val afternoonWindow: String,
    val roomOrBlock: String,
    val freeDiagnosticsNote: String,
    val isOpenNow: Boolean
)

data class AmbulanceContactItem(
    val id: String,
    val serviceName: String,
    val coverageArea: String,
    val vehicleType: String,
    val phone: String,
    val responseNote: String
)

data class InterCityBusTrip(
    val id: String,
    val routeName: String,
    val destinationCity: String,
    val operatorName: String,
    val serviceType: String, // "OSRTC AC", "Express", "Volvo AC", "Morning Local"
    val boardingPoint: String,
    val departureHourIst: Int,
    val departureMinuteIst: Int,
    val approxDurationLabel: String,
    val fareInr: Int,
    val helpline: String,
    val liveStatusLabel: String
) {
    fun formattedDeparture(): String = String.format(Locale.US, "%02d:%02d IST", departureHourIst, departureMinuteIst)
}

data class OdishaGovtSchemeItem(
    val id: String,
    val titleEn: String,
    val titleOd: String,
    val beneficiaryGroup: String, // "Women", "Farmer", "Health", "Senior & Citizen", "Student"
    val benefitSummary: String,
    val eligibilityHint: String,
    val requiredDocuments: List<String>,
    val portalOrOffice: String
)

data class MoSevaKendraPoint(
    val id: String,
    val name: String,
    val blockName: String,
    val servicesNote: String,
    val timing: String,
    val latitude: Double,
    val longitude: Double
)

data class KrishiAdvisoryItem(
    val id: String,
    val cropNameEn: String,
    val cropNameOd: String,
    val seasonTag: String, // "Kharif", "Rabi", "Perennial"
    val blockFocus: String,
    val advisoryText: String,
    val pestOrFertilizerTip: String,
    val mandiOrPacsNote: String
)

data class EducationCalendarItem(
    val id: String,
    val institution: String,
    val titleEn: String,
    val titleOd: String,
    val category: String, // "Scholarship", "Exam", "Admission", "Study Hub"
    val deadlineLabel: String,
    val eligibilityOrVenue: String,
    val helplineOrUrl: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class CommuterCarpoolItem(
    val id: String,
    val userId: String,
    val driverName: String,
    val origin: String,
    val destination: String,
    val corridor: String, // STATION_REMUNA, BALGOPALPUR_INDUSTRIAL, FM_UNIVERSITY, NH16_CUTTACK_BBSR, CHANDIPUR_COAST
    val departureWindow: String,
    val seatsAvailable: Int,
    val fareContributionInr: Int,
    val vehicleType: String,
    val contactHint: String,
    val status: String // OPEN, FULL, CANCELLED
)

data class LostAndFoundItem(
    val id: String,
    val userId: String,
    val postType: String, // "LOST", "FOUND"
    val itemTitle: String,
    val locality: String,
    val details: String,
    val contactName: String,
    val contactHint: String,
    val status: String, // "OPEN", "RESOLVED"
    val createdAtMs: Long
)

data class CitizenPlusState(
    val riverGauges: List<RiverFloodGaugeItem> = emptyList(),
    val opdClinics: List<HospitalOpdClinicItem> = emptyList(),
    val ambulances: List<AmbulanceContactItem> = emptyList(),
    val busTrips: List<InterCityBusTrip> = emptyList(),
    val govtSchemes: List<OdishaGovtSchemeItem> = emptyList(),
    val moSevaKendras: List<MoSevaKendraPoint> = emptyList(),
    val checkedSchemeDocs: Set<String> = emptySet(),
    val krishiAdvisories: List<KrishiAdvisoryItem> = emptyList(),
    val educationItems: List<EducationCalendarItem> = emptyList(),
    val carpoolRides: List<CommuterCarpoolItem> = emptyList(),
    val lostAndFoundItems: List<LostAndFoundItem> = emptyList(),
    val isAutoUpdateEnabled: Boolean = true,
    val isSyncing: Boolean = false,
    val lastUpdatedAtMs: Long = System.currentTimeMillis(),
    val syncStatusLabel: String = "Auto-updates active"
)
