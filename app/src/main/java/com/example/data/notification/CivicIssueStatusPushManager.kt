package com.example.data.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.data.fcm.FcmManager
import com.example.data.firebase.dao.FirestoreUserReportsDao
import com.example.data.local.AppDatabase
import com.example.data.local.CivicReportEntity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Canonical lifecycle stage for a Balasore Civic Eye infrastructure report.
 */
enum class CivicStatusStage(val apiKey: String, val displayLabel: String) {
    PENDING("PENDING", "Pending"),
    IN_PROGRESS("IN_PROGRESS", "In-Progress"),
    RESOLVED("RESOLVED", "Resolved"),
    REJECTED("REJECTED", "Rejected");

    companion object {
        fun fromRaw(raw: String?): CivicStatusStage {
            return when (raw?.trim()?.uppercase(Locale.US)?.replace('-', '_')?.replace(' ', '_')) {
                "IN_PROGRESS", "INPROGRESS", "ASSIGNED", "DISPATCHED" -> IN_PROGRESS
                "RESOLVED", "CLOSED", "COMPLETED", "FIXED" -> RESOLVED
                "REJECTED", "INVALID", "DUPLICATE" -> REJECTED
                else -> PENDING
            }
        }
    }
}

/**
 * User preferences controlling push notifications for Civic Eye report status changes.
 */
data class CivicStatusNotificationPrefs(
    val enabled: Boolean = true,
    val notifyOnInProgress: Boolean = true,
    val notifyOnResolved: Boolean = true
)

/**
 * Represents a validated civic issue status transition eligible for push alerting.
 */
data class CivicStatusTransition(
    val from: CivicStatusStage,
    val to: CivicStatusStage
)

/**
 * User-visible notification inbox item recording a delivered or captured status push alert.
 */
data class CivicStatusAlertEntry(
    val id: String,
    val reportId: String,
    val title: String,
    val category: String,
    val wardLocation: String,
    val previousStatus: CivicStatusStage,
    val newStatus: CivicStatusStage,
    val remark: String,
    val timestampMillis: Long,
    val deliveredToSystemTray: Boolean,
    val isRead: Boolean = false
)

/**
 * Pure, unit-testable engine and Android Notification/WorkManager coordinator that alerts citizens
 * whenever their reported civic issues (e.g., potholes, drainage, street lights) transition from
 * 'Pending' to 'In-Progress' or 'Resolved'.
 */
object CivicIssueStatusPushManager {

    private const val TAG = "CivicStatusPushMgr"
    const val CHANNEL_ID = "balasore_civic_updates_high"
    private const val GROUP_KEY_CIVIC_STATUS = "com.example.CIVIC_EYE_STATUS_UPDATES"
    private const val PREFS_NAME = "balasore_civic_status_push_prefs"
    private const val KEY_NOTIFY_IN_PROGRESS = "notify_on_in_progress"
    private const val KEY_NOTIFY_RESOLVED = "notify_on_resolved"
    private const val KEY_STATUS_PREFIX = "last_status_"
    private const val KEY_ALERT_HISTORY = "recent_alert_history_v1"
    private const val MAX_ALERT_HISTORY = 25

    private val _prefs = MutableStateFlow(CivicStatusNotificationPrefs())
    val prefs: StateFlow<CivicStatusNotificationPrefs> = _prefs.asStateFlow()

    private val _recentAlerts = MutableStateFlow<List<CivicStatusAlertEntry>>(emptyList())
    val recentAlerts: StateFlow<List<CivicStatusAlertEntry>> = _recentAlerts.asStateFlow()

    private fun getPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Initializes notification channel, loads saved preferences and alert history, and seeds
     * baseline status snapshots from local Room reports so existing resolved items do not spam.
     */
    fun initialize(context: Context) {
        val appCtx = context.applicationContext
        ensureNotificationChannel(appCtx)
        val sp = getPrefs(appCtx)
        _prefs.value = CivicStatusNotificationPrefs(
            enabled = FcmManager.isCivicReportUpdatesEnabled(appCtx),
            notifyOnInProgress = sp.getBoolean(KEY_NOTIFY_IN_PROGRESS, true),
            notifyOnResolved = sp.getBoolean(KEY_NOTIFY_RESOLVED, true)
        )
        _recentAlerts.value = loadPersistedAlerts(sp)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun getCurrentPrefs(context: Context): CivicStatusNotificationPrefs {
        val sp = getPrefs(context)
        val current = CivicStatusNotificationPrefs(
            enabled = FcmManager.isCivicReportUpdatesEnabled(context),
            notifyOnInProgress = sp.getBoolean(KEY_NOTIFY_IN_PROGRESS, true),
            notifyOnResolved = sp.getBoolean(KEY_NOTIFY_RESOLVED, true)
        )
        _prefs.value = current
        return current
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        FcmManager.setCivicReportUpdatesEnabled(context, enabled)
        _prefs.value = getCurrentPrefs(context).copy(enabled = enabled)
        if (enabled) {
            CivicIssueStatusPushWorker.schedulePeriodicCheck(context)
        }
    }

    fun setNotifyOnInProgress(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_NOTIFY_IN_PROGRESS, enabled).apply()
        _prefs.value = getCurrentPrefs(context).copy(notifyOnInProgress = enabled)
    }

    fun setNotifyOnResolved(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_NOTIFY_RESOLVED, enabled).apply()
        _prefs.value = getCurrentPrefs(context).copy(notifyOnResolved = enabled)
    }

    fun markAllAlertsRead(context: Context) {
        val updated = _recentAlerts.value.map { it.copy(isRead = true) }
        _recentAlerts.value = updated
        persistAlerts(getPrefs(context), updated)
    }

    fun clearAlertHistory(context: Context) {
        _recentAlerts.value = emptyList()
        getPrefs(context).edit().remove(KEY_ALERT_HISTORY).apply()
    }

    /**
     * Records a baseline status for a report without firing a notification (e.g., on first seed or submission).
     */
    fun recordBaselineStatus(context: Context, reportId: String, rawStatus: String) {
        if (reportId.isBlank()) return
        val stage = CivicStatusStage.fromRaw(rawStatus)
        val sp = getPrefs(context)
        if (!sp.contains(KEY_STATUS_PREFIX + reportId)) {
            sp.edit().putString(KEY_STATUS_PREFIX + reportId, stage.apiKey).apply()
        }
    }

    fun getLastKnownStatus(context: Context, reportId: String): String? {
        if (reportId.isBlank()) return null
        return getPrefs(context).getString(KEY_STATUS_PREFIX + reportId, null)
    }

    fun saveLastKnownStatus(context: Context, reportId: String, rawStatus: String) {
        if (reportId.isBlank()) return
        val stage = CivicStatusStage.fromRaw(rawStatus)
        getPrefs(context).edit().putString(KEY_STATUS_PREFIX + reportId, stage.apiKey).apply()
    }

    /**
     * Pure evaluation function determining whether a status update constitutes an alertable
     * transition ('Pending' -> 'In-Progress', 'Pending' -> 'Resolved', or 'In-Progress' -> 'Resolved')
     * under the user's current notification preferences.
     */
    fun evaluateStatusTransition(
        previousRaw: String?,
        newRaw: String,
        prefs: CivicStatusNotificationPrefs
    ): CivicStatusTransition? {
        if (!prefs.enabled) return null
        val newStage = CivicStatusStage.fromRaw(newRaw)
        val prevStage = if (previousRaw.isNullOrBlank()) {
            when (newStage) {
                CivicStatusStage.IN_PROGRESS -> CivicStatusStage.PENDING
                CivicStatusStage.RESOLVED -> CivicStatusStage.IN_PROGRESS
                else -> newStage
            }
        } else {
            CivicStatusStage.fromRaw(previousRaw)
        }

        if (!previousRaw.isNullOrBlank() && prevStage == newStage) {
            return null
        }

        return when (newStage) {
            CivicStatusStage.IN_PROGRESS -> {
                if (prefs.notifyOnInProgress && prevStage == CivicStatusStage.PENDING) {
                    CivicStatusTransition(prevStage, newStage)
                } else {
                    null
                }
            }
            CivicStatusStage.RESOLVED -> {
                if (prefs.notifyOnResolved &&
                    (prevStage == CivicStatusStage.PENDING || prevStage == CivicStatusStage.IN_PROGRESS)
                ) {
                    CivicStatusTransition(prevStage, newStage)
                } else {
                    null
                }
            }
            else -> null
        }
    }

    /**
     * Pure formatter generating concise, category-aware push notification title and expanded body
     * for pothole, drainage, streetlight, water supply, waste, and general civic reports.
     */
    fun buildStatusAlertCopy(
        reportId: String,
        title: String,
        category: String,
        wardLocation: String,
        transition: CivicStatusTransition,
        remark: String
    ): Pair<String, String> {
        val catLower = category.lowercase(Locale.US)
        val issueLabel = when {
            catLower.contains("pothole") || catLower.contains("road") -> "Pothole / Road"
            catLower.contains("drain") || catLower.contains("waterlog") -> "Drainage"
            catLower.contains("light") || catLower.contains("electric") -> "Street Light"
            catLower.contains("water") || catLower.contains("supply") -> "Water Supply"
            catLower.contains("waste") || catLower.contains("garbage") -> "Sanitation"
            category.isNotBlank() -> category.trim()
            else -> "Civic Issue"
        }

        val notifTitle = when (transition.to) {
            CivicStatusStage.IN_PROGRESS -> "$issueLabel Update: Now In-Progress"
            CivicStatusStage.RESOLVED -> "$issueLabel Resolved • #$reportId"
            else -> "Civic Eye #$reportId: ${transition.to.displayLabel}"
        }

        val transitionBadge = "${transition.from.displayLabel} → ${transition.to.displayLabel}"
        val expandedBody = buildString {
            append("Status changed: ")
            append(transitionBadge)
            if (wardLocation.isNotBlank()) {
                append(" • ")
                append(wardLocation.trim())
            }
            append("\n")
            append(title.ifBlank { "Balasore Civic Report #$reportId" })
            if (remark.isNotBlank()) {
                append("\nMunicipal Note: ")
                append(remark.trim())
            }
        }

        return notifTitle to expandedBody
    }

    /**
     * Evaluates a report status change, persists the updated status snapshot, records an alert
     * entry in the in-app inbox, and dispatches a high-priority Android push notification if permitted.
     *
     * @return true if a status transition alert was triggered.
     */
    fun notifyStatusTransition(
        context: Context,
        reportId: String,
        title: String,
        newStatus: String,
        previousStatus: String? = null,
        category: String = "",
        wardLocation: String = "",
        remark: String = "",
        bypassDuplicateCheck: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        val currentPrefs = getCurrentPrefs(appCtx)
        val effectivePrev = previousStatus?.takeIf { it.isNotBlank() }
            ?: if (bypassDuplicateCheck) null else getLastKnownStatus(appCtx, reportId)

        val transition = evaluateStatusTransition(
            previousRaw = effectivePrev,
            newRaw = newStatus,
            prefs = currentPrefs
        )

        // Always persist latest status so subsequent checks stay deduplicated
        saveLastKnownStatus(appCtx, reportId, newStatus)

        if (transition == null) {
            return false
        }

        val (notifTitle, expandedBody) = buildStatusAlertCopy(
            reportId = reportId,
            title = title,
            category = category,
            wardLocation = wardLocation,
            transition = transition,
            remark = remark
        )

        val delivered = dispatchSystemNotification(
            context = appCtx,
            reportId = reportId,
            notifTitle = notifTitle,
            shortText = "${transition.from.displayLabel} → ${transition.to.displayLabel} • ${title.ifBlank { reportId }}",
            expandedText = expandedBody,
            targetStage = transition.to
        )

        val entry = CivicStatusAlertEntry(
            id = "civic_alert_${reportId}_${transition.to.apiKey}_${System.currentTimeMillis()}",
            reportId = reportId,
            title = title.ifBlank { "Civic Report #$reportId" },
            category = category.ifBlank { "Civic Issue" },
            wardLocation = wardLocation.ifBlank { "Balasore" },
            previousStatus = transition.from,
            newStatus = transition.to,
            remark = remark,
            timestampMillis = System.currentTimeMillis(),
            deliveredToSystemTray = delivered,
            isRead = false
        )
        val updated = (listOf(entry) + _recentAlerts.value).take(MAX_ALERT_HISTORY)
        _recentAlerts.value = updated
        persistAlerts(getPrefs(appCtx), updated)
        return true
    }

    /**
     * Convenience wrapper for local Room [CivicReportEntity] transitions.
     */
    fun notifyEntityStatusTransition(
        context: Context,
        previousEntity: CivicReportEntity,
        updatedEntity: CivicReportEntity
    ): Boolean {
        return notifyStatusTransition(
            context = context,
            reportId = updatedEntity.id,
            title = updatedEntity.title,
            newStatus = updatedEntity.status,
            previousStatus = previousEntity.status,
            category = updatedEntity.category,
            wardLocation = updatedEntity.wardLocation,
            remark = updatedEntity.resolutionNotes
        )
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Civic Eye Report Status Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when your reported potholes, drainage, or street light issues move from Pending to In-Progress or Resolved."
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun dispatchSystemNotification(
        context: Context,
        reportId: String,
        notifTitle: String,
        shortText: String,
        expandedText: String,
        targetStage: CivicStatusStage
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            Log.i(TAG, "POST_NOTIFICATIONS not granted; status alert for $reportId recorded in in-app inbox.")
            return false
        }

        return try {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(CivicIssueNotificationHelper.EXTRA_OPEN_CIVIC_EYE, true)
                putExtra(CivicIssueNotificationHelper.EXTRA_CIVIC_REPORT_ID, reportId)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                (reportId + targetStage.apiKey).hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val accentArgb = when (targetStage) {
                CivicStatusStage.IN_PROGRESS -> 0xFF0284C7.toInt()
                CivicStatusStage.RESOLVED -> 0xFF15803D.toInt()
                else -> 0xFFD97706.toInt()
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setColor(accentArgb)
                .setContentTitle(notifTitle)
                .setContentText(shortText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setGroup(GROUP_KEY_CIVIC_STATUS)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(
                (reportId + "_" + targetStage.apiKey).hashCode(),
                notification
            )
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "System notification blocked by OS permission: ${se.message}")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post civic status notification: ${e.message}")
            false
        }
    }

    private fun persistAlerts(sp: SharedPreferences, entries: List<CivicStatusAlertEntry>) {
        val serialized = entries.joinToString("\n") { e ->
            listOf(
                e.id,
                e.reportId,
                sanitizeField(e.title),
                sanitizeField(e.category),
                sanitizeField(e.wardLocation),
                e.previousStatus.apiKey,
                e.newStatus.apiKey,
                sanitizeField(e.remark),
                e.timestampMillis.toString(),
                e.deliveredToSystemTray.toString(),
                e.isRead.toString()
            ).joinToString("||")
        }
        sp.edit().putString(KEY_ALERT_HISTORY, serialized).apply()
    }

    private fun loadPersistedAlerts(sp: SharedPreferences): List<CivicStatusAlertEntry> {
        val raw = sp.getString(KEY_ALERT_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("||")
                if (parts.size < 11) return@mapNotNull null
                CivicStatusAlertEntry(
                    id = parts[0],
                    reportId = parts[1],
                    title = parts[2],
                    category = parts[3],
                    wardLocation = parts[4],
                    previousStatus = CivicStatusStage.fromRaw(parts[5]),
                    newStatus = CivicStatusStage.fromRaw(parts[6]),
                    remark = parts[7],
                    timestampMillis = parts[8].toLongOrNull() ?: System.currentTimeMillis(),
                    deliveredToSystemTray = parts[9].toBooleanStrictOrNull() ?: false,
                    isRead = parts[10].toBooleanStrictOrNull() ?: false
                )
            }
            .take(MAX_ALERT_HISTORY)
            .toList()
    }

    private fun sanitizeField(value: String): String =
        value.replace("||", " ").replace("\n", " ").trim()
}

/**
 * Background WorkManager worker that periodically checks the user's tracked Civic Eye reports
 * in Cloud Firestore and local Room Database for status transitions ('Pending' -> 'In-Progress'
 * or 'Resolved'), firing Android push notifications even when the app is backgrounded.
 */
class CivicIssueStatusPushWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        CivicIssueStatusPushManager.initialize(ctx)
        if (!FcmManager.isCivicReportUpdatesEnabled(ctx)) {
            return Result.success()
        }

        val db = AppDatabase.getInstance(ctx)
        val dao = db.civicReportDao()
        val trackedIds = FcmManager.getTrackedCivicReportIds(ctx)

        // 1. Check local Room database reports against persisted status snapshots
        try {
            val localReports = dao.getAllReportsSync()
            localReports.forEach { report ->
                val lastKnown = CivicIssueStatusPushManager.getLastKnownStatus(ctx, report.id)
                if (lastKnown == null) {
                    CivicIssueStatusPushManager.recordBaselineStatus(ctx, report.id, report.status)
                } else if (!lastKnown.equals(CivicStatusStage.fromRaw(report.status).apiKey, ignoreCase = true)) {
                    CivicIssueStatusPushManager.notifyStatusTransition(
                        context = ctx,
                        reportId = report.id,
                        title = report.title,
                        newStatus = report.status,
                        previousStatus = lastKnown,
                        category = report.category,
                        wardLocation = report.wardLocation,
                        remark = report.resolutionNotes
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Local Room status check notice: ${e.message}")
        }

        // 2. Check Cloud Firestore user_reports for remote municipal officer updates
        try {
            val currentUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
            if (!currentUid.isNullOrBlank()) {
                val firestoreDao = FirestoreUserReportsDao(ctx)
                val remoteReports = withTimeoutOrNull(8_000L) {
                    firestoreDao.observeUserReports(currentUid).first()
                }.orEmpty()

                remoteReports.forEach { remote ->
                    val isOwnedOrTracked = remote.userId == currentUid || trackedIds.contains(remote.id)
                    if (!isOwnedOrTracked) return@forEach

                    val lastKnown = CivicIssueStatusPushManager.getLastKnownStatus(ctx, remote.id)
                    if (lastKnown == null) {
                        CivicIssueStatusPushManager.recordBaselineStatus(ctx, remote.id, remote.status)
                    } else {
                        val notified = CivicIssueStatusPushManager.notifyStatusTransition(
                            context = ctx,
                            reportId = remote.id,
                            title = remote.title,
                            newStatus = remote.status,
                            previousStatus = lastKnown,
                            category = remote.category,
                            wardLocation = remote.wardLocation,
                            remark = remote.resolutionNotes.orEmpty()
                        )
                        if (notified) {
                            // Keep local Room mirror synchronized
                            val existingLocal = dao.getReportById(remote.id)
                            if (existingLocal != null) {
                                dao.insertOrUpdateReport(
                                    existingLocal.copy(
                                        status = CivicStatusStage.fromRaw(remote.status).apiKey,
                                        lastUpdatedTimestamp = remote.lastUpdatedTimestamp,
                                        resolutionNotes = remote.resolutionNotes?.takeIf { it.isNotBlank() }
                                            ?: existingLocal.resolutionNotes
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firestore background status check notice: ${e.message}")
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "CivicStatusPushWorker"
        private const val PERIODIC_WORK_NAME = "balasore_civic_status_push_periodic"
        private const val IMMEDIATE_WORK_NAME = "balasore_civic_status_push_immediate"

        fun schedulePeriodicCheck(context: Context, repeatIntervalMinutes: Long = 15L) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<CivicIssueStatusPushWorker>(
                repeatIntervalMinutes.coerceAtLeast(15L),
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun triggerImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<CivicIssueStatusPushWorker>().build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
