package com.example.data.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.data.model.BalasoreWeatherAlert

private fun hasPostNotificationsPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

object CivicIssueNotificationHelper {
    private const val CHANNEL_ID = "balasore_civic_updates_high"
    const val EXTRA_OPEN_CIVIC_EYE = "extra_open_civic_eye"
    const val EXTRA_CIVIC_REPORT_ID = "extra_civic_report_id"

    fun formatCivicStatusLabel(rawStatus: String): String {
        return when (rawStatus.trim().uppercase()) {
            "RESOLVED" -> "Resolved"
            "IN_PROGRESS", "IN PROGRESS" -> "In Progress"
            "REJECTED" -> "Rejected"
            else -> "Pending"
        }
    }

    fun showStatusChangeNotification(
        context: Context,
        reportId: String,
        title: String,
        newStatus: String,
        remark: String = "",
        previousStatus: String? = null,
        category: String = "",
        wardLocation: String = ""
    ) {
        CivicIssueStatusPushManager.notifyStatusTransition(
            context = context,
            reportId = reportId,
            title = title,
            newStatus = newStatus,
            previousStatus = previousStatus,
            category = category,
            wardLocation = wardLocation,
            remark = remark,
            bypassDuplicateCheck = previousStatus != null
        )
    }
}

object CivicNotificationHelper {
    private const val CHANNEL_ID = "balasore_civic_municipal_alerts"

    private fun ensureChannel(context: Context, nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Balasore Municipal & Ward Civic Notifications",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }
    }

    fun notifyCivicReportSynced(
        context: Context,
        reportId: String,
        reportTitle: String,
        wardLocation: String = "Balasore Ward",
        category: String = "Civic Issue"
    ): Boolean {
        if (!hasPostNotificationsPermission(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        ensureChannel(context, nm)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Civic Report Synced: $category")
            .setContentText("$reportTitle ($wardLocation)")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        return try {
            nm.notify(reportId.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun notifyWardMunicipalAlert(
        context: Context,
        wardNumber: String = "1",
        wardName: String = "Balasore Town",
        title: String,
        message: String,
        alertType: String = "MUNICIPAL_UPDATE",
        department: String = "Balasore Municipality"
    ): Boolean {
        if (!hasPostNotificationsPermission(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        ensureChannel(context, nm)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Ward $wardNumber ($wardName): $title")
            .setContentText("$message • $department")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$message ($department • $alertType)"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        return try {
            nm.notify((wardNumber + title).hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun notifyWardMunicipalAlert(
        context: Context,
        wardNumber: Int,
        wardName: String = "Balasore Town",
        title: String,
        message: String,
        alertType: String = "MUNICIPAL_UPDATE",
        department: String = "Balasore Municipality"
    ): Boolean = notifyWardMunicipalAlert(
        context = context,
        wardNumber = wardNumber.toString(),
        wardName = wardName,
        title = title,
        message = message,
        alertType = alertType,
        department = department
    )
}

class LocalAlertNotificationManager(private val context: Context) {
    private val channelId = CHANNEL_ID

    companion object {
        const val CHANNEL_ID = "balasore_coastal_alerts"

        fun createNotificationChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Balasore Severe Weather & Coastal Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun createNotificationChannels() {
        createNotificationChannels(context)
    }

    fun triggerSevereAlertNotification(alert: BalasoreWeatherAlert): Boolean {
        if (!hasPostNotificationsPermission(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        createNotificationChannels()
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(alert.title)
            .setContentText(alert.summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.detailedDescription.ifBlank { alert.summary }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        return try {
            nm.notify(alert.id.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun dispatchAlertNotification(title: String, message: String, alertId: Int = 2001): Boolean {
        if (!hasPostNotificationsPermission(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        createNotificationChannels()
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        return try {
            nm.notify(alertId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
