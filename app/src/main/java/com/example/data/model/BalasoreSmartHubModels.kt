package com.example.data.model

import java.util.Locale

enum class SmartCitizenHubTab(
    val key: String,
    val titleEn: String,
    val titleOd: String,
    val shortLabel: String
) {
    TRAIN_TRACKER("trains", "BLS Train & Platform", "ବାଲେଶ୍ୱର ଟ୍ରେନ୍", "Trains"),
    MANDI_PRICES("mandi", "Mandi & Bazaar Rates", "ମଣ୍ଡି ଓ ବଜାର ଦର", "Mandi"),
    BLOOD_MEDICINE("blood_med", "Blood & 24x7 Meds", "ରକ୍ତ ଓ ଔଷଧ", "Blood/Meds"),
    POWER_WATER("utilities", "Power, Water & Wards", "ବିଜୁଳି ଓ ପାଣି", "Utilities"),
    JOBS_RENTALS("jobs", "Jobs, PG & Techs", "ଚାକିରି ଓ ଭଡ଼ା", "Jobs/PG"),
    FOOD_CRAFT("food_craft", "Food & GI Craft Trail", "ଖାଦ୍ୟ ଓ ହସ୍ତଶିଳ୍ପ", "Food/GI"),
    COASTAL_CYCLONE("coastal", "Fishing & Cyclone", "ମତ୍ସ୍ୟ ଓ ବାତ୍ୟା", "Cyclone")
}

data class BlsTrainEntry(
    val trainNumber: String,
    val trainName: String,
    val route: String,
    val direction: String, // "UP_TO_HWH", "DOWN_TO_BBS"
    val scheduledHourIst: Int,
    val scheduledMinuteIst: Int,
    val platform: String,
    val statusLabel: String,
    val delayMinutes: Int = 0
) {
    fun formattedSchedule(): String = String.format(Locale.US, "%02d:%02d IST", scheduledHourIst, scheduledMinuteIst)
}

data class StationAutoFareDestination(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val distanceKm: Double,
    val sharedAutoInr: Int,
    val reservedAutoInr: Int,
    val eRickshawInr: Int,
    val latitude: Double,
    val longitude: Double
)

data class MandiCommodityPrice(
    val id: String,
    val itemEn: String,
    val itemOd: String,
    val category: String, // "Vegetables", "Rice", "Betel Leaf (Paan)", "Fish & Prawns"
    val marketName: String, // "Station Bazaar", "Motiganj", "Balaramgadi Harbor", "Bhograi / Baliapal"
    val minPriceInr: Int,
    val maxPriceInr: Int,
    val unit: String,
    val trendDeltaPct: Int, // negative = cheaper, positive = up
    val qualityNote: String
)

data class BloodDonorProfile(
    val id: String,
    val userId: String = "",
    val name: String,
    val bloodGroup: String,
    val hospitalPreference: String, // "FMMCH", "DHH Balasore", "Both FMMCH & DHH"
    val locality: String,
    val phone: String,
    val isAvailableNow: Boolean = true,
    val lastDonatedLabel: String = "Eligible Now",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class NightPharmacyRosterItem(
    val id: String,
    val storeName: String,
    val area: String,
    val dutyWindow: String,
    val phone: String,
    val hasGenericJanAushadhi: Boolean,
    val latitude: Double,
    val longitude: Double
)

data class GenericMedicineGuideItem(
    val genericName: String,
    val commonUse: String,
    val janAushadhiApproxInr: String,
    val brandedApproxInr: String
)

data class WardUtilityNotice(
    val id: String,
    val wardOrBlock: String,
    val utilityType: String, // "TPNODL_POWER", "MUNICIPAL_WATER"
    val title: String,
    val scheduleWindow: String,
    val status: String, // "ACTIVE", "SCHEDULED", "RESTORED"
    val details: String,
    val helpline: String
)

data class LocalOpportunityItem(
    val id: String,
    val userId: String = "",
    val category: String, // "PG_HOSTEL", "LOCAL_JOB", "TECHNICIAN"
    val title: String,
    val locality: String,
    val priceOrSalary: String,
    val contactName: String,
    val phone: String,
    val details: String,
    val latitude: Double = 21.4934,
    val longitude: Double = 86.9335,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class FoodCraftTrailStop(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val category: String, // "GI_CRAFT", "SWEET_PRASAD", "SEAFOOD", "STREET_FOOD"
    val locality: String,
    val signatureItem: String,
    val priceRange: String,
    val bestHours: String,
    val preOrderPhone: String,
    val latitude: Double,
    val longitude: Double
)

data class MarineFishingAdvisory(
    val harborName: String,
    val windSpeedKmh: Double,
    val windGustKmh: Double,
    val waveHeightMeters: Double,
    val seaTempC: Double,
    val safetyVerdict: String, // "SAFE_TO_VENTURE", "CAUTION_NEARSHORE", "NO_FISHING_WARNING"
    val advisoryMessageEn: String,
    val advisoryMessageOd: String,
    val sourceLabel: String,
    val updatedAtMs: Long
)

data class CycloneShelterRouteItem(
    val id: String,
    val name: String,
    val blockName: String,
    val capacityPeople: Int,
    val latitude: Double,
    val longitude: Double,
    val emergencyPhone: String
)

data class CycloneChecklistItem(
    val id: String,
    val titleEn: String,
    val titleOd: String,
    val isChecked: Boolean = false
)

data class SmartCitizenHubState(
    val trains: List<BlsTrainEntry> = emptyList(),
    val autoFares: List<StationAutoFareDestination> = emptyList(),
    val mandiPrices: List<MandiCommodityPrice> = emptyList(),
    val bloodDonors: List<BloodDonorProfile> = emptyList(),
    val nightPharmacies: List<NightPharmacyRosterItem> = emptyList(),
    val genericMedicines: List<GenericMedicineGuideItem> = emptyList(),
    val utilityNotices: List<WardUtilityNotice> = emptyList(),
    val localOpportunities: List<LocalOpportunityItem> = emptyList(),
    val foodCraftStops: List<FoodCraftTrailStop> = emptyList(),
    val marineAdvisory: MarineFishingAdvisory? = null,
    val cycloneShelters: List<CycloneShelterRouteItem> = emptyList(),
    val checklist: List<CycloneChecklistItem> = emptyList(),
    val watchedWard: String = "Ward 14 - OT Road / Phandi Chhak",
    val isAutoUpdateEnabled: Boolean = true,
    val isSyncing: Boolean = false,
    val lastUpdatedAtMs: Long = System.currentTimeMillis(),
    val syncStatusLabel: String = "Auto-updates active (Hourly + Live)"
)
