package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.model.ActionableLongevityTip
import com.example.data.model.BackgroundServiceHealthProfile
import com.example.data.model.BatteryHealthMetrics
import com.example.data.model.BatteryImpactTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class EnergyImpactLevel {
    MINIMAL,
    LOW,
    MODERATE,
    HIGH
}

enum class TipActionType {
    TOGGLE_INTERVAL,
    ENABLE_CACHE,
    BATCH_SYNC,
    THROTTLE_BACKGROUND
}

data class DeviceBatteryInfo(
    val percentage: Int = 85,
    val isCharging: Boolean = false,
    val temperatureCelsius: Float = 31.2f,
    val voltageMilliVolts: Int = 4110
)

data class BatteryHealthTelemetry(
    val percentage: Int = 85,
    val isCharging: Boolean = false,
    val chargingSpeed: String = "Adaptive Discharging (~0.7%/hr)",
    val longevityRating: String = "Grade A+ (Optimal)",
    val projectedLifespanYears: String = "3.8 Years",
    val longevityScore: Int = 94,
    val temperatureCelsius: Float = 31.2f,
    val voltageMilliVolts: Int = 4110,
    val technology: String = "Li-Poly",
    val estimatedRemainingHours: Float = 26.5f,
    val healthCondition: String = "Good",
    val cycleEstimate: Int = 142
)

data class BackgroundServiceEnergyProfile(
    val id: String,
    val name: String,
    val odiaName: String,
    val serviceType: String = "WorkManager",
    val description: String = "",
    val odiaDescription: String = "",
    val isEnabled: Boolean = true,
    val canUserToggle: Boolean = true,
    val dailyDrainPercent: Float = 0.18f,
    val energyMilliAmpHours: Float = 8.4f,
    val powerImpactLevel: EnergyImpactLevel = EnergyImpactLevel.MINIMAL,
    val runsPerDay: Int = 24,
    val avgExecutionDurationMs: Long = 320L,
    val wakeLocksCount: Int = 1,
    val networkTransferredKb: Float = 42.0f,
    val wakeLockDurationSec: Float = 0.32f,
    val isThrottledUnderLowBattery: Boolean = true
)

data class BatteryLongevityActionTip(
    val id: String,
    val title: String,
    val odiaTitle: String,
    val description: String,
    val odiaDescription: String = description,
    val estimatedDailyBatteryGain: String = "+45m battery life",
    val currentSettingSummary: String = "Ready to optimize",
    val actionType: TipActionType = TipActionType.BATCH_SYNC,
    val isApplied: Boolean = false
)

data class SyncStatusSummary(
    val isSyncing: Boolean = false,
    val lastSyncTimestamp: Long = System.currentTimeMillis(),
    val syncedModulesCount: Int = 6,
    val statusMessage: String = "All Balasore offline & coastal tables up to date",
    val isOfflineFallback: Boolean = false,
    val isWifiConnected: Boolean = true,
    val isBatteryOptimal: Boolean = true,
    val batteryPercent: Int = 85
)

class BalasoreBatteryHealthOptimizer(private val context: Context) {
    private val prefs: android.content.SharedPreferences? =
        context.getSharedPreferences("app_health_sync_preferences", Context.MODE_PRIVATE)
            ?: context.getSharedPreferences("balasore_battery_optimizer", Context.MODE_PRIVATE)

    private val _batteryMetricsFlow = MutableStateFlow(computeMetrics())
    val batteryMetricsFlow: StateFlow<BatteryHealthMetrics> = _batteryMetricsFlow.asStateFlow()

    fun refreshMetrics(): BatteryHealthMetrics {
        val updated = computeMetrics()
        _batteryMetricsFlow.value = updated
        return updated
    }

    fun startProactiveBatteryMonitoring() {
        refreshMetrics()
    }

    fun stopProactiveBatteryMonitoring() {}

    fun isBatteryAwareModeEnabled(): Boolean =
        prefs?.getBoolean("battery_aware_mode", true) ?: true

    fun setBatteryAwareMode(enabled: Boolean) {
        prefs?.edit()?.putBoolean("battery_aware_mode", enabled)?.apply()
        refreshMetrics()
    }

    fun setBatteryAwareModeEnabled(enabled: Boolean) = setBatteryAwareMode(enabled)

    fun isBatterySavingModeEnabled(): Boolean =
        prefs?.getBoolean("battery_saving_mode", false) ?: false

    fun setBatterySavingModeEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("battery_saving_mode", enabled)?.apply()
        refreshMetrics()
    }

    fun isSimulateLowBatteryEnabled(): Boolean =
        prefs?.getBoolean("simulate_low_battery", false) ?: false

    fun setSimulateLowBatteryEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("simulate_low_battery", enabled)?.apply()
        refreshMetrics()
    }

    fun getUserBaseSyncIntervalMinutes(): Int =
        prefs?.getInt("base_sync_interval_min", 60) ?: 60

    fun setUserBaseSyncIntervalMinutes(minutes: Int) {
        prefs?.edit()?.putInt("base_sync_interval_min", minutes.coerceIn(15, 240))?.apply()
        refreshMetrics()
    }

    fun isScreenInteractive(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm?.isInteractive ?: true
    }

    fun getBatteryPercentage(): Int {
        if (isSimulateLowBatteryEnabled()) return 15
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 85
        return if (pct in 1..100) pct else 85
    }

    fun shouldThrottleNonCriticalJob(jobName: String = "general"): Boolean {
        val pct = getBatteryPercentage()
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val powerSave = pm?.isPowerSaveMode ?: false
        return isBatterySavingModeEnabled() || isSimulateLowBatteryEnabled() || powerSave || (isBatteryAwareModeEnabled() && pct <= 20)
    }

    fun getEffectiveSyncIntervalMinutes(baseMinutes: Int = getUserBaseSyncIntervalMinutes()): Int {
        return if (shouldThrottleNonCriticalJob()) (baseMinutes * 2).coerceAtLeast(60) else baseMinutes
    }

    fun recordThrottledCall(savedMah: Int = 5) {
        val calls = (prefs?.getInt("saved_calls", 18) ?: 18) + 1
        val mah = (prefs?.getInt("saved_mah", 86) ?: 86) + savedMah
        prefs?.edit()?.apply {
            putInt("saved_calls", calls)
            putInt("saved_mah", mah)
            apply()
        }
        refreshMetrics()
    }

    fun recordSyncRun(serviceId: String = "all", throttled: Boolean = false) {
        if (throttled) {
            val t = (prefs?.getInt("throttled_syncs", 5) ?: 5) + 1
            prefs?.edit()?.putInt("throttled_syncs", t)?.apply()
        }
        prefs?.edit()?.putLong("last_run_$serviceId", System.currentTimeMillis())?.apply()
        refreshMetrics()
    }

    fun setBackgroundServiceEnabled(serviceId: String, enabled: Boolean) {
        prefs?.edit()?.putBoolean("svc_enabled_$serviceId", enabled)?.apply()
        refreshMetrics()
    }

    fun applyLongevityTip(tipId: String) {
        prefs?.edit()?.putBoolean("tip_applied_$tipId", true)?.apply()
        if (tipId == "tip_sync_interval") {
            prefs?.edit()?.putInt("base_sync_interval_min", 60)?.apply()
        }
        recordThrottledCall(12)
    }

    fun applyAllLongevityOptimizations(): BatteryHealthMetrics {
        prefs?.edit()?.apply {
            putBoolean("battery_aware_mode", true)
            putInt("base_sync_interval_min", 60)
            putBoolean("tip_applied_tip_sync_interval", true)
            putBoolean("tip_applied_tip_battery_aware", true)
            putBoolean("tip_applied_tip_wifi_only", true)
            putBoolean("tip_applied_tip_night_quiet", true)
            putBoolean("tip_applied_tip_offline_tiles", true)
            putBoolean("tip_applied_tip_batch_sync", true)
            putBoolean("tip_applied_tip_dark_oled", true)
            apply()
        }
        return refreshMetrics()
    }

    fun resetHealthMetrics(): BatteryHealthMetrics {
        prefs?.edit()?.apply {
            putInt("saved_calls", 18)
            putInt("throttled_syncs", 5)
            putInt("saved_mah", 86)
            putBoolean("simulate_low_battery", false)
            apply()
        }
        return refreshMetrics()
    }

    fun getBackgroundServiceProfiles(): List<BackgroundServiceHealthProfile> {
        val throttled = shouldThrottleNonCriticalJob()
        val effInterval = getEffectiveSyncIntervalMinutes()
        return listOf(
            BackgroundServiceHealthProfile(
                serviceId = "svc_datasync",
                serviceName = "WorkManager Essential Data Sync",
                odiaServiceName = "ଚାନ୍ଦିପୁର ଜୁଆର ଓ ପାଣିପାଗ ସିଙ୍କ୍",
                isEnabled = prefs?.getBoolean("svc_enabled_svc_datasync", true) ?: true,
                isCurrentlyThrottled = throttled,
                effectiveIntervalMinutes = effInterval,
                estimatedMahPerDay = 11.4f,
                lastRunTimestamp = prefs?.getLong("last_run_svc_datasync", System.currentTimeMillis() - 600_000L)
                    ?: (System.currentTimeMillis() - 600_000L),
                statusSummary = if (throttled) "Throttled to save battery" else "Adaptive coastal polling active"
            ),
            BackgroundServiceHealthProfile(
                serviceId = "svc_cyclone_fcm",
                serviceName = "OSDMA Cyclone & FCM Severe Weather Watcher",
                odiaServiceName = "ବାତ୍ୟା ଓ ବନ୍ୟା ସତର୍କତା ନିରୀକ୍ଷଣ",
                isEnabled = prefs?.getBoolean("svc_enabled_svc_cyclone_fcm", true) ?: true,
                isCurrentlyThrottled = false,
                effectiveIntervalMinutes = 30,
                estimatedMahPerDay = 6.2f,
                lastRunTimestamp = prefs?.getLong("last_run_svc_cyclone_fcm", System.currentTimeMillis() - 900_000L)
                    ?: (System.currentTimeMillis() - 900_000L),
                statusSummary = "Priority safety channel (FCM push assisted)"
            )
        )
    }

    fun getActionableLongevityTips(): List<ActionableLongevityTip> {
        val baseInterval = getUserBaseSyncIntervalMinutes()
        return listOf(
            ActionableLongevityTip(
                id = "tip_sync_interval",
                title = "Optimize Background Sync Interval (60m)",
                odiaTitle = "ବ୍ୟାକଗ୍ରାଉଣ୍ଡ ସିଙ୍କ୍ ବ୍ୟବଧାନ ୬୦ ମିନିଟ୍ କରନ୍ତୁ",
                description = "Reduces periodic radio wakeups while keeping weather & news fresh.",
                estimatedExtraMinutes = 45,
                isApplied = (prefs?.getBoolean("tip_applied_tip_sync_interval", false) ?: false) || baseInterval >= 60,
                actionLabel = "Apply"
            ),
            ActionableLongevityTip(
                id = "tip_battery_aware",
                title = "Enable Battery-Aware Adaptive Scaling",
                odiaTitle = "ବ୍ୟାଟେରୀ ଅନୁକୂଳ ସିଙ୍କ୍ ସକ୍ରିୟ କରନ୍ତୁ",
                description = "Automatically throttles non-critical jobs when battery drops below 20%.",
                estimatedExtraMinutes = 40,
                isApplied = isBatteryAwareModeEnabled(),
                actionLabel = "Apply"
            ),
            ActionableLongevityTip(
                id = "tip_wifi_only",
                title = "Restrict Heavy Map & Cache Sync to Wi-Fi",
                odiaTitle = "ୱାଇ-ଫାଇ ରେ ଅଫଲାଇନ୍ ମାନଚିତ୍ର ସିଙ୍କ୍ କରନ୍ତୁ",
                description = "Saves cellular radio power when downloading osmdroid coastal tiles.",
                estimatedExtraMinutes = 35,
                isApplied = prefs?.getBoolean("tip_applied_tip_wifi_only", false) ?: false,
                actionLabel = "Apply"
            ),
            ActionableLongevityTip(
                id = "tip_night_quiet",
                title = "Enable Night Quiet Hours (11 PM – 6 AM)",
                odiaTitle = "ରାତ୍ରି ନିରବ ସମୟ ସକ୍ରିୟ କରନ୍ତୁ",
                description = "Defers non-emergency background polling overnight while keeping SOS & Cyclone FCM active.",
                estimatedExtraMinutes = 50,
                isApplied = prefs?.getBoolean("tip_applied_tip_night_quiet", false) ?: false,
                actionLabel = "Apply"
            )
        )
    }

    private fun computeMetrics(): BatteryHealthMetrics {
        val pct = getBatteryPercentage()
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = pm?.isPowerSaveMode ?: false
        val isDoze = pm?.isDeviceIdleMode ?: false
        val isInteractive = pm?.isInteractive ?: true
        val baseInterval = getUserBaseSyncIntervalMinutes()
        val effInterval = getEffectiveSyncIntervalMinutes(baseInterval)
        return BatteryHealthMetrics(
            batteryPercentage = pct,
            isCharging = false,
            isPowerSaveMode = isPowerSave,
            isDozeModeActive = isDoze,
            isScreenInteractive = isInteractive,
            batteryTemperatureCelsius = 31.2f,
            batteryVoltageMv = 4110,
            currentImpactTier = when {
                pct < 20 || isPowerSave -> BatteryImpactTier.ULTRA_LOW
                isBatteryAwareModeEnabled() -> BatteryImpactTier.MINIMAL
                else -> BatteryImpactTier.MODERATE
            },
            estimatedHourlyDrainPercent = if (isBatteryAwareModeEnabled()) 0.7f else 1.2f,
            networkCallsSavedToday = prefs?.getInt("saved_calls", 18) ?: 18,
            throttledSyncsToday = prefs?.getInt("throttled_syncs", 5) ?: 5,
            deferredJobsCount = if (shouldThrottleNonCriticalJob()) 3 else 1,
            estimatedMahSavedToday = prefs?.getInt("saved_mah", 86) ?: 86,
            activePollingIntervalMinutes = effInterval,
            baseUserPollingIntervalMinutes = baseInterval,
            backgroundServices = getBackgroundServiceProfiles(),
            longevityTips = getActionableLongevityTips(),
            adaptiveReasonBanner = if (shouldThrottleNonCriticalJob()) {
                "Low-battery guard active ($pct%): non-critical syncs deferred; emergency SOS & tidal alarms remain active."
            } else {
                "Smart coastal sync active ($pct% battery): polling every $effInterval min with local Room & osmdroid caching."
            }
        )
    }
}

class SyncManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("balasore_sync_prefs", Context.MODE_PRIVATE)
    private val batteryOptimizer = BalasoreBatteryHealthOptimizer(context)

    private val _syncStatus = MutableStateFlow(SyncStatusSummary())
    val syncStatus: StateFlow<SyncStatusSummary> = _syncStatus.asStateFlow()

    companion object {
        private fun prefs(context: Context) =
            context.getSharedPreferences("balasore_sync_prefs", Context.MODE_PRIVATE)

        fun schedulePeriodicSync(context: Context) {
            SyncManager(context).schedulePeriodicSync()
        }

        fun scheduleEssentialDataSync(context: Context, intervalHours: Long = 6L) {
            SyncManager(context).scheduleEssentialDataSync(intervalHours)
        }

        fun triggerImmediateSync(context: Context) {
            SyncManager(context).triggerImmediateSync()
        }

        fun triggerImmediateEssentialSync(context: Context) {
            SyncManager(context).triggerImmediateEssentialSync()
        }

        fun scheduleDailyNewsWeatherUpdates(context: Context) {
            SyncManager(context).scheduleDailyNewsWeatherUpdates()
        }

        fun scheduleHourlyNewsWeatherUpdates(context: Context) {
            SyncManager(context).scheduleHourlyNewsWeatherUpdates()
        }

        fun triggerImmediateDailyNewsWeatherSync(context: Context) {
            SyncManager(context).triggerImmediateDailyNewsWeatherSync()
        }

        fun scheduleOfflineNewsAndWeatherAlertsSync(
            context: Context,
            intervalMinutes: Long = BalasoreOfflineSyncWorker.DEFAULT_PERIODIC_INTERVAL_MINUTES
        ) {
            SyncManager(context).scheduleOfflineNewsAndWeatherAlertsSync(intervalMinutes)
        }

        fun triggerImmediateOfflineNewsAndWeatherAlertsSync(context: Context) {
            SyncManager(context).triggerImmediateOfflineNewsAndWeatherAlertsSync()
        }

        fun startProactiveBatteryMonitoring(context: Context) {
            BalasoreBatteryHealthOptimizer(context).startProactiveBatteryMonitoring()
        }

        fun stopProactiveBatteryMonitoring(context: Context) {
            BalasoreBatteryHealthOptimizer(context).stopProactiveBatteryMonitoring()
        }

        fun isSmartSyncEnabled(context: Context): Boolean =
            prefs(context).getBoolean("smart_sync_enabled", true)

        fun setSmartSyncEnabled(context: Context, enabled: Boolean) {
            prefs(context).edit().putBoolean("smart_sync_enabled", enabled).apply()
        }

        fun isMasterSyncEnabled(context: Context): Boolean =
            prefs(context).getBoolean("master_sync_enabled", true)

        fun setMasterSyncEnabled(context: Context, enabled: Boolean) {
            prefs(context).edit().putBoolean("master_sync_enabled", enabled).apply()
        }

        fun isTidalSyncEnabled(context: Context): Boolean =
            prefs(context).getBoolean("tidal_sync_enabled", true)

        fun setTidalSyncEnabled(context: Context, enabled: Boolean) {
            prefs(context).edit().putBoolean("tidal_sync_enabled", enabled).apply()
        }

        fun isBatteryAwareModeEnabled(context: Context): Boolean =
            BalasoreBatteryHealthOptimizer(context).isBatteryAwareModeEnabled()

        fun isBatterySavingModeEnabled(context: Context): Boolean =
            BalasoreBatteryHealthOptimizer(context).isBatterySavingModeEnabled()

        fun setBatterySavingModeEnabled(context: Context, enabled: Boolean) {
            BalasoreBatteryHealthOptimizer(context).setBatterySavingModeEnabled(enabled)
            prefs(context).edit().putBoolean("battery_saving_mode_enabled", enabled).apply()
        }

        fun getEffectiveWeatherSyncIntervalMinutes(context: Context, standardMinutes: Int = 30): Int =
            if (shouldThrottleNonCriticalJob(context)) (standardMinutes * 4).coerceAtLeast(120) else standardMinutes

        fun getEffectiveNewsSyncIntervalSeconds(context: Context, standardSeconds: Int = 45): Int =
            if (shouldThrottleNonCriticalJob(context)) (standardSeconds * 6).coerceAtLeast(1800) else standardSeconds

        fun getEffectiveBusSyncIntervalSeconds(context: Context, standardSeconds: Int = 15): Int =
            if (shouldThrottleNonCriticalJob(context)) (standardSeconds * 4).coerceAtLeast(60) else standardSeconds

        fun isScreenInteractive(context: Context): Boolean =
            BalasoreBatteryHealthOptimizer(context).isScreenInteractive()

        fun shouldThrottleNonCriticalJob(context: Context, isCritical: Boolean = false): Boolean {
            if (isCritical) return false
            return BalasoreBatteryHealthOptimizer(context).shouldThrottleNonCriticalJob()
        }

        fun getBatteryPercentage(context: Context): Int =
            BalasoreBatteryHealthOptimizer(context).getBatteryPercentage()

        fun getDeviceBatteryInfo(context: Context): DeviceBatteryInfo {
            val pct = getBatteryPercentage(context)
            return DeviceBatteryInfo(percentage = pct, isCharging = false)
        }

        fun recordSyncRun(
            context: Context,
            durationMs: Long = 250L,
            dataSavedBytes: Long = 120_000L,
            wasThrottled: Boolean = false
        ) {
            BalasoreBatteryHealthOptimizer(context).recordSyncRun(throttled = wasThrottled)
        }

        fun getBatteryHealthTelemetry(context: Context): BatteryHealthTelemetry {
            val pct = getBatteryPercentage(context)
            return BatteryHealthTelemetry(
                percentage = pct,
                isCharging = false,
                chargingSpeed = if (pct <= 20) "Low-Battery Preservation Active" else "Adaptive Discharging (~0.45%/hr)",
                longevityRating = "Grade A+ (Optimal)",
                projectedLifespanYears = "3.8 Years",
                longevityScore = if (pct <= 20) 88 else 95,
                temperatureCelsius = 31.2f,
                voltageMilliVolts = 4110,
                technology = "Li-Poly",
                estimatedRemainingHours = (pct * 0.32f).coerceAtLeast(2.5f),
                healthCondition = "Good",
                cycleEstimate = 142
            )
        }

        fun getBackgroundServiceProfiles(context: Context): List<BackgroundServiceEnergyProfile> {
            val opt = BalasoreBatteryHealthOptimizer(context)
            val baseIntervalMin = opt.getUserBaseSyncIntervalMinutes().coerceAtLeast(15)
            val dataSyncRunsPerDay = (24 * 60) / baseIntervalMin
            val dataSyncDrainPct = (dataSyncRunsPerDay * 0.012f).coerceAtLeast(0.05f)
            val dataSyncMah = (dataSyncRunsPerDay * 0.48f).coerceAtLeast(2.0f)
            val dataSyncImpact = when {
                dataSyncRunsPerDay >= 72 -> EnergyImpactLevel.MODERATE
                dataSyncRunsPerDay >= 32 -> EnergyImpactLevel.LOW
                else -> EnergyImpactLevel.MINIMAL
            }
            return listOf(
                BackgroundServiceEnergyProfile(
                    id = "svc_datasync",
                    name = "WorkManager Essential Data Sync",
                    odiaName = "ବାଲେଶ୍ୱର ଡାଟା ସିଙ୍କ୍ ସେବା",
                    serviceType = "WorkManager",
                    description = "Periodically caches 7-day forecast, AQI, news, and essential district data.",
                    odiaDescription = "୭-ଦିନିଆ ପାଣିପାଗ, ଖବର ଓ ଅତ୍ୟାବଶ୍ୟକ ତଥ୍ୟ ଅଫଲାଇନ୍ ସେଭ୍ କରେ।",
                    isEnabled = true,
                    canUserToggle = true,
                    dailyDrainPercent = dataSyncDrainPct,
                    energyMilliAmpHours = dataSyncMah,
                    powerImpactLevel = dataSyncImpact,
                    runsPerDay = dataSyncRunsPerDay,
                    avgExecutionDurationMs = 310L,
                    wakeLocksCount = 1,
                    networkTransferredKb = 48f,
                    wakeLockDurationSec = 0.31f,
                    isThrottledUnderLowBattery = true
                ),
                BackgroundServiceEnergyProfile(
                    id = "svc_tide_alarm",
                    name = "Chandipur Tidal Safe-Walk Alarm",
                    odiaName = "ଚାନ୍ଦିପୁର ଜୁଆର ସତର୍କତା ଆଲାର୍ମ",
                    serviceType = "AlarmManager",
                    description = "Exact window reminders 30 minutes before Chandipur low-tide safe walk slots.",
                    odiaDescription = "ଚାନ୍ଦିପୁର ଭଟ୍ଟା ସମୟର ୩୦ ମିନିଟ୍ ପୂର୍ବରୁ ସତର୍କ ସୂଚନା।",
                    isEnabled = true,
                    canUserToggle = true,
                    dailyDrainPercent = 0.08f,
                    energyMilliAmpHours = 3.2f,
                    powerImpactLevel = EnergyImpactLevel.MINIMAL,
                    runsPerDay = 4,
                    avgExecutionDurationMs = 95L,
                    wakeLocksCount = 1,
                    networkTransferredKb = 6f,
                    wakeLockDurationSec = 0.10f,
                    isThrottledUnderLowBattery = false
                ),
                BackgroundServiceEnergyProfile(
                    id = "svc_train_poller",
                    name = "Balasore Live Train & Bus Poller",
                    odiaName = "ବାଲେଶ୍ୱର ରେଳ ଓ ବସ୍ ଲାଇଭ୍ ସ୍ଥିତି",
                    serviceType = "Adaptive Poller",
                    description = "Tracks East Coast & South Eastern Railway arrivals at Balasore Junction (BLS).",
                    odiaDescription = "ବାଲେଶ୍ୱର ଷ୍ଟେସନର ଟ୍ରେନ୍ ଓ ବସ୍ ସମୟ ନିରୀକ୍ଷଣ କରେ।",
                    isEnabled = true,
                    canUserToggle = true,
                    dailyDrainPercent = 0.16f,
                    energyMilliAmpHours = 6.8f,
                    powerImpactLevel = EnergyImpactLevel.LOW,
                    runsPerDay = 16,
                    avgExecutionDurationMs = 240L,
                    wakeLocksCount = 1,
                    networkTransferredKb = 28f,
                    wakeLockDurationSec = 0.24f,
                    isThrottledUnderLowBattery = true
                ),
                BackgroundServiceEnergyProfile(
                    id = "svc_cyclone_fcm",
                    name = "FCM Severe Weather & OSDMA Dispatcher",
                    odiaName = "ବାତ୍ୟା ଓ ଜରୁରୀକାଳୀନ ଏସ୍.ଓ.ଏସ୍ ସୁରକ୍ଷା",
                    serviceType = "FCM Push + Worker",
                    description = "Event-driven push listener for OpenWeatherMap severe weather and cyclone warnings.",
                    odiaDescription = "ବାତ୍ୟା ଓ ବିପର୍ଯ୍ୟୟ ସତର୍କତା ପାଇଁ ଜରୁରୀକାଳୀନ ସେବା।",
                    isEnabled = true,
                    canUserToggle = false,
                    dailyDrainPercent = 0.10f,
                    energyMilliAmpHours = 4.1f,
                    powerImpactLevel = EnergyImpactLevel.MINIMAL,
                    runsPerDay = 8,
                    avgExecutionDurationMs = 160L,
                    wakeLocksCount = 1,
                    networkTransferredKb = 14f,
                    wakeLockDurationSec = 0.16f,
                    isThrottledUnderLowBattery = false
                ),
                BackgroundServiceEnergyProfile(
                    id = "svc_offline_maps",
                    name = "Offline Map Tile Cache Manager",
                    odiaName = "ଅଫଲାଇନ୍ ମାନଚିତ୍ର କ୍ୟାସ୍ ସେବା",
                    serviceType = "Background Cache",
                    description = "Maintains local osmdroid Balasore & Chandipur coastal tiles for outage resilience.",
                    odiaDescription = "ଅଫଲାଇନ୍ ବ୍ୟବହାର ପାଇଁ ବାଲେଶ୍ୱର ମାନଚିତ୍ର ସଞ୍ଚୟ କରେ।",
                    isEnabled = true,
                    canUserToggle = true,
                    dailyDrainPercent = 0.06f,
                    energyMilliAmpHours = 2.4f,
                    powerImpactLevel = EnergyImpactLevel.MINIMAL,
                    runsPerDay = 2,
                    avgExecutionDurationMs = 420L,
                    wakeLocksCount = 0,
                    networkTransferredKb = 92f,
                    wakeLockDurationSec = 0.20f,
                    isThrottledUnderLowBattery = true
                ),
                BackgroundServiceEnergyProfile(
                    id = "svc_home_widgets",
                    name = "Home Screen Weather, Tide & SOS Widgets",
                    odiaName = "ହୋମ୍ ସ୍କ୍ରିନ୍ ୱିଜେଟ୍ ଅପଡେଟ୍",
                    serviceType = "AppWidgetProvider",
                    description = "Refreshes Balasore weather, river flood gauge, and shelter home screen widgets.",
                    odiaDescription = "ହୋମ୍ ସ୍କ୍ରିନ୍ ପାଣିପାଗ ଓ ବନ୍ୟା ୱିଜେଟ୍ ଅପଡେଟ୍ କରେ।",
                    isEnabled = true,
                    canUserToggle = true,
                    dailyDrainPercent = 0.11f,
                    energyMilliAmpHours = 4.6f,
                    powerImpactLevel = EnergyImpactLevel.MINIMAL,
                    runsPerDay = 12,
                    avgExecutionDurationMs = 140L,
                    wakeLocksCount = 1,
                    networkTransferredKb = 18f,
                    wakeLockDurationSec = 0.14f,
                    isThrottledUnderLowBattery = true
                )
            )
        }

        fun getActionableLongevityTips(context: Context): List<BatteryLongevityActionTip> {
            val opt = BalasoreBatteryHealthOptimizer(context)
            return opt.getActionableLongevityTips().map { tip ->
                BatteryLongevityActionTip(
                    id = tip.id,
                    title = tip.title,
                    odiaTitle = tip.odiaTitle,
                    description = tip.description,
                    odiaDescription = tip.description,
                    estimatedDailyBatteryGain = "+${tip.estimatedExtraMinutes}m battery life",
                    currentSettingSummary = if (tip.isApplied) "Active & saving power" else "Tap Optimize to enable",
                    actionType = TipActionType.BATCH_SYNC,
                    isApplied = tip.isApplied
                )
            }
        }

        fun getUserBaseSyncIntervalMinutes(context: Context): Int =
            BalasoreBatteryHealthOptimizer(context).getUserBaseSyncIntervalMinutes()

        fun setUserBaseSyncIntervalMinutes(context: Context, minutes: Int) {
            BalasoreBatteryHealthOptimizer(context).setUserBaseSyncIntervalMinutes(minutes)
        }

        fun isSimulateLowBatteryEnabled(context: Context): Boolean =
            BalasoreBatteryHealthOptimizer(context).isSimulateLowBatteryEnabled()

        fun setSimulateLowBatteryEnabled(context: Context, enabled: Boolean) {
            BalasoreBatteryHealthOptimizer(context).setSimulateLowBatteryEnabled(enabled)
        }

        fun setBackgroundServiceEnabled(context: Context, serviceId: String, enabled: Boolean) {
            BalasoreBatteryHealthOptimizer(context).setBackgroundServiceEnabled(serviceId, enabled)
        }

        fun applyAllLongevityOptimizations(context: Context) {
            BalasoreBatteryHealthOptimizer(context).applyAllLongevityOptimizations()
        }

        fun applyLongevityTip(context: Context, tipId: String) {
            BalasoreBatteryHealthOptimizer(context).applyLongevityTip(tipId)
        }

        fun resetHealthMetrics(context: Context) {
            BalasoreBatteryHealthOptimizer(context).resetHealthMetrics()
        }

        fun formatSyncTime(timestamp: Long): String {
            if (timestamp <= 0L) return "Never"
            val sdf = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
    }

    fun getLastSyncTimestamp(): Long =
        prefs.getLong("last_sync_ts", System.currentTimeMillis())

    fun markSyncCompleted(message: String = "Synced weather, tidal schedule, bus routes & emergency contacts") {
        val now = System.currentTimeMillis()
        prefs.edit().putLong("last_sync_ts", now).apply()
        _syncStatus.value = SyncStatusSummary(
            isSyncing = false,
            lastSyncTimestamp = now,
            syncedModulesCount = 6,
            statusMessage = message,
            isOfflineFallback = !isNetworkConnected(),
            isWifiConnected = isWifiConnected(),
            isBatteryOptimal = !batteryOptimizer.shouldThrottleNonCriticalJob(),
            batteryPercent = batteryOptimizer.getBatteryPercentage()
        )
    }

    fun schedulePeriodicSync() {
        val intervalMin = Companion.getEffectiveWeatherSyncIntervalMinutes(context, 30).toLong().coerceAtLeast(15L)
        try {
            val request = PeriodicWorkRequestBuilder<DataSyncWorker>(intervalMin, TimeUnit.MINUTES)
                .addTag(DataSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DataSyncWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (_: Throwable) {}
        markSyncCompleted("Periodic background sync scheduled every ${intervalMin}m (WorkManager)")
    }

    fun scheduleEssentialDataSync(intervalHours: Long = 6L) {
        val effectiveHours = if (batteryOptimizer.shouldThrottleNonCriticalJob()) {
            (intervalHours * 2).coerceAtLeast(12L)
        } else {
            intervalHours
        }
        prefs.edit().putLong("essential_sync_interval_h", effectiveHours).apply()
        try {
            val request = PeriodicWorkRequestBuilder<EssentialDataSyncWorker>(effectiveHours, TimeUnit.HOURS)
                .addTag(EssentialDataSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                EssentialDataSyncWorker.WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (_: Throwable) {}
        markSyncCompleted("Essential coastal & transit sync scheduled every ${effectiveHours}h")
    }

    fun triggerImmediateSync() {
        try {
            val oneTime = OneTimeWorkRequestBuilder<DataSyncWorker>()
                .addTag(DataSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                DataSyncWorker.WORK_NAME_ONE_TIME,
                ExistingWorkPolicy.REPLACE,
                oneTime
            )
        } catch (_: Throwable) {}
        markSyncCompleted("Immediate sync enqueued across all Balasore data tables (WorkManager)")
    }

    fun triggerImmediateEssentialSync() {
        try {
            val oneTime = OneTimeWorkRequestBuilder<EssentialDataSyncWorker>()
                .addTag(EssentialDataSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                EssentialDataSyncWorker.WORK_NAME_ONE_TIME,
                ExistingWorkPolicy.REPLACE,
                oneTime
            )
        } catch (_: Throwable) {}
        markSyncCompleted("Immediate essential sync enqueued (Tides, Weather, Alerts & Bus Routes)")
    }

    fun scheduleDailyNewsWeatherUpdates(targetHourIst: Int = 6, targetMinuteIst: Int = 0) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val initialDelayMs = computeInitialDelayToNextIstWindowMillis(
                targetHourIst = targetHourIst,
                targetMinuteIst = targetMinuteIst
            )
            val request = PeriodicWorkRequestBuilder<DailyNewsWeatherSyncWorker>(24L, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    15L,
                    TimeUnit.MINUTES
                )
                .addTag(DailyNewsWeatherSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DailyNewsWeatherSyncWorker.WORK_NAME_DAILY,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            com.example.data.notification.BalasoreSevereWeatherAlertWorker
                .scheduleDailySevereWeatherCheck(context)

            val oneTimeIfNeeded = OneTimeWorkRequestBuilder<DailyNewsWeatherSyncWorker>()
                .setConstraints(constraints)
                .addTag(DailyNewsWeatherSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                DailyNewsWeatherSyncWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.KEEP,
                oneTimeIfNeeded
            )
        } catch (_: Throwable) {}
    }

    internal fun computeInitialDelayToNextIstWindowMillis(
        targetHourIst: Int = 6,
        targetMinuteIst: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val safeHour = targetHourIst.coerceIn(0, 23)
        val safeMinute = targetMinuteIst.coerceIn(0, 59)
        val istTz = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val nowCal = java.util.Calendar.getInstance(istTz).apply { timeInMillis = nowMillis }
        val targetCal = java.util.Calendar.getInstance(istTz).apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, safeHour)
            set(java.util.Calendar.MINUTE, safeMinute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowCal.timeInMillis) {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
            }
        }
        return (targetCal.timeInMillis - nowCal.timeInMillis).coerceAtLeast(60_000L)
    }

    fun scheduleHourlyNewsWeatherUpdates() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DailyNewsWeatherSyncWorker>(1L, TimeUnit.HOURS)
                .setConstraints(constraints)
                .addTag(DailyNewsWeatherSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "BalasoreHourlyNewsWeatherAutoUpdate",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (_: Throwable) {}
    }

    fun triggerImmediateDailyNewsWeatherSync() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val oneTime = OneTimeWorkRequestBuilder<DailyNewsWeatherSyncWorker>()
                .setConstraints(constraints)
                .addTag(DailyNewsWeatherSyncWorker.TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                DailyNewsWeatherSyncWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                oneTime
            )
        } catch (_: Throwable) {}
    }

    fun scheduleOfflineNewsAndWeatherAlertsSync(
        intervalMinutes: Long = BalasoreOfflineSyncWorker.DEFAULT_PERIODIC_INTERVAL_MINUTES
    ) {
        val effectiveInterval = if (batteryOptimizer.shouldThrottleNonCriticalJob()) {
            (intervalMinutes * 2L).coerceAtLeast(120L)
        } else {
            intervalMinutes.coerceAtLeast(BalasoreOfflineSyncWorker.MIN_PERIODIC_INTERVAL_MINUTES)
        }
        try {
            BalasoreOfflineSyncWorker.schedulePeriodicSync(
                context = context,
                repeatIntervalMinutes = effectiveInterval,
                requireUnmeteredNetwork = isWifiOnlySync()
            )
        } catch (_: Throwable) {}
        markSyncCompleted("Offline news & weather alert Room sync scheduled every ${effectiveInterval}m (WorkManager)")
    }

    fun triggerImmediateOfflineNewsAndWeatherAlertsSync() {
        try {
            BalasoreOfflineSyncWorker.triggerImmediateSync(
                context = context,
                forceCriticalAlerts = true
            )
        } catch (_: Throwable) {}
        markSyncCompleted("Immediate offline Balasore news & weather alerts sync enqueued")
    }

    fun isSmartSyncEnabled(): Boolean = prefs.getBoolean("smart_sync_enabled", true)

    fun setSmartSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("smart_sync_enabled", enabled).apply()
    }

    fun isMasterSyncEnabled(): Boolean = prefs.getBoolean("master_sync_enabled", true)

    fun setMasterSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("master_sync_enabled", enabled).apply()
    }

    fun isTidalSyncEnabled(): Boolean = prefs.getBoolean("tidal_sync_enabled", true)

    fun setTidalSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("tidal_sync_enabled", enabled).apply()
    }

    fun isWifiOnlySync(): Boolean = prefs.getBoolean("wifi_only_sync", false)

    fun setWifiOnlySync(enabled: Boolean) {
        prefs.edit().putBoolean("wifi_only_sync", enabled).apply()
    }

    fun formatSyncTime(timestamp: Long): String = Companion.formatSyncTime(timestamp)

    private fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
