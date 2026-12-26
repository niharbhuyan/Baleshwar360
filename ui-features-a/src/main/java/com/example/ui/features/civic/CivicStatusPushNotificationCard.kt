package com.example.ui.features.civic

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.fcm.FcmManager
import com.example.data.local.CivicReportEntity
import com.example.data.notification.CivicIssueStatusPushManager
import com.example.data.notification.CivicStatusAlertEntry
import com.example.data.notification.CivicStatusStage
import com.example.data.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Material 3 Civic Eye Status Push Notification Center card.
 * Lets users opt in/out of push alerts (with Android 13+ POST_NOTIFICATIONS runtime permission),
 * toggle 'Pending -> In-Progress' and 'Resolved' triggers independently, view subscribed reports
 * count, inspect recent status-change alerts, and test live push delivery on their active reports.
 */
@Composable
fun CivicStatusPushNotificationCard(
    reports: List<CivicReportEntity>,
    language: AppLanguage,
    onAdvanceReportStatus: ((String) -> Unit)? = null,
    onFocusReportOnMap: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA

    LaunchedEffect(context) {
        CivicIssueStatusPushManager.initialize(context)
    }

    val prefs by CivicIssueStatusPushManager.prefs.collectAsStateWithLifecycle()
    val recentAlerts by CivicIssueStatusPushManager.recentAlerts.collectAsStateWithLifecycle()
    var hasOsPermission by remember { mutableStateOf(CivicIssueStatusPushManager.hasNotificationPermission(context)) }
    var permissionDeniedBanner by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    val unreadCount = remember(recentAlerts) { recentAlerts.count { !it.isRead } }
    val trackedCount = remember(reports, context) {
        val fcmTracked = FcmManager.getTrackedCivicReportIds(context).size
        maxOf(fcmTracked, reports.count {
            CivicStatusStage.fromRaw(it.status) != CivicStatusStage.RESOLVED
        })
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsPermission = granted
        permissionDeniedBanner = !granted
        if (granted) {
            CivicIssueStatusPushManager.setMasterEnabled(context, true)
            Toast.makeText(
                context,
                if (isOdia) "ସିଭିକ୍ ସ୍ଥିତି ପୁଶ୍ ଆଲର୍ଟ ସକ୍ରିୟ ହୋଇଛି" else "Civic status push alerts enabled",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val ensurePermissionAndEnable: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !CivicIssueStatusPushManager.hasNotificationPermission(context)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasOsPermission = true
            permissionDeniedBanner = false
            CivicIssueStatusPushManager.setMasterEnabled(context, true)
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (prefs.enabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (prefs.enabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("civic_status_push_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expanded = !expanded
                        if (expanded && unreadCount > 0) {
                            CivicIssueStatusPushManager.markAllAlertsRead(context)
                        }
                    }
                    .testTag("civic_status_push_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (prefs.enabled) Color(0xFF0284C7) else MaterialTheme.colorScheme.outline
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (prefs.enabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                        contentDescription = "Civic issue push notifications",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isOdia) "ସ୍ଥିତି ପୁଶ୍ ଆଲର୍ଟ" else "Status Push Alerts",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (unreadCount > 0) {
                            Surface(
                                color = Color(0xFFDC2626),
                                shape = CircleShape,
                                modifier = Modifier.testTag("civic_status_push_unread_badge")
                            ) {
                                Text(
                                    text = "$unreadCount",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isOdia) {
                            "Pending → In-Progress / Resolved • $trackedCount ରିପୋର୍ଟ ଟ୍ରାକ୍"
                        } else {
                            "Pending → In-Progress & Resolved • $trackedCount active tracked"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = prefs.enabled,
                    onCheckedChange = { wantEnabled ->
                        if (wantEnabled) {
                            ensurePermissionAndEnable()
                        } else {
                            CivicIssueStatusPushManager.setMasterEnabled(context, false)
                        }
                    },
                    modifier = Modifier.testTag("civic_status_push_master_switch")
                )

                IconButton(
                    onClick = {
                        expanded = !expanded
                        if (expanded && unreadCount > 0) {
                            CivicIssueStatusPushManager.markAllAlertsRead(context)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("civic_status_push_expand_btn")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse push notification controls" else "Expand push notification controls"
                    )
                }
            }

            // Android 13+ notification permission warning banner
            if (prefs.enabled && !hasOsPermission) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("civic_status_push_perm_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (permissionDeniedBanner) {
                                "System notification permission denied. Enable notifications in App Settings to receive status alerts."
                            } else {
                                "Allow Android notifications to receive real-time alerts when your pothole or drainage report updates."
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (permissionDeniedBanner) {
                                    val settingsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    runCatching { context.startActivity(settingsIntent) }
                                } else {
                                    ensurePermissionAndEnable()
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("civic_status_push_perm_action_btn")
                        ) {
                            Text(
                                text = if (permissionDeniedBanner) "Settings" else "Allow",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text(
                        text = if (isOdia) "ଆଲର୍ଟ ଟ୍ରିଗର ବାଛନ୍ତୁ:" else "Alert me when my reported issue moves to:",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = prefs.enabled && prefs.notifyOnInProgress,
                            enabled = prefs.enabled,
                            onClick = {
                                CivicIssueStatusPushManager.setNotifyOnInProgress(context, !prefs.notifyOnInProgress)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (isOdia) "କାର୍ଯ୍ୟ ଚାଲିଛି (In-Progress)" else "In-Progress",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("civic_push_toggle_in_progress")
                        )

                        FilterChip(
                            selected = prefs.enabled && prefs.notifyOnResolved,
                            enabled = prefs.enabled,
                            onClick = {
                                CivicIssueStatusPushManager.setNotifyOnResolved(context, !prefs.notifyOnResolved)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (isOdia) "ସମାଧାନ (Resolved)" else "Resolved",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("civic_push_toggle_resolved")
                        )
                    }

                    // Live Push Test / Advance next pending report button
                    val pendingOrInProgressReport = remember(reports) {
                        reports.firstOrNull { CivicStatusStage.fromRaw(it.status) == CivicStatusStage.PENDING }
                            ?: reports.firstOrNull { CivicStatusStage.fromRaw(it.status) == CivicStatusStage.IN_PROGRESS }
                    }

                    OutlinedButton(
                        onClick = {
                            if (!prefs.enabled) {
                                ensurePermissionAndEnable()
                            }
                            if (pendingOrInProgressReport != null && onAdvanceReportStatus != null) {
                                onAdvanceReportStatus(pendingOrInProgressReport.id)
                                Toast.makeText(
                                    context,
                                    "Status advanced & push alert dispatched for ${pendingOrInProgressReport.title}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                CivicIssueStatusPushManager.notifyStatusTransition(
                                    context = context,
                                    reportId = "BLS-CIVIC-DEMO",
                                    title = "Deep pothole repair near OT Road Phandi Chhak",
                                    newStatus = "IN_PROGRESS",
                                    previousStatus = "PENDING",
                                    category = "Potholes",
                                    wardLocation = "Ward 14 - OT Road",
                                    remark = "PWD bitumen repair crew dispatched to site.",
                                    bypassDuplicateCheck = true
                                )
                                Toast.makeText(
                                    context,
                                    "Sample pothole status push notification sent",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("civic_push_test_alert_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Send status push alert",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pendingOrInProgressReport != null) {
                                val nextLabel = if (CivicStatusStage.fromRaw(pendingOrInProgressReport.status) == CivicStatusStage.PENDING) {
                                    "In-Progress"
                                } else {
                                    "Resolved"
                                }
                                "Advance Next Issue → $nextLabel & Push Alert"
                            } else {
                                "Send Sample Status Push Alert"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Recent Status Push Alerts Inbox
                    if (recentAlerts.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Recent Status Alerts (${recentAlerts.size})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { CivicIssueStatusPushManager.clearAlertHistory(context) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("civic_push_clear_history_btn")
                            ) {
                                Text("Clear", fontSize = 11.sp)
                            }
                        }

                        recentAlerts.take(4).forEach { entry ->
                            CivicStatusAlertHistoryRow(
                                entry = entry,
                                onClick = { onFocusReportOnMap?.invoke(entry.reportId) }
                            )
                        }
                    } else {
                        Text(
                            text = "No status updates received yet. When a reported pothole, drainage, or streetlight issue moves to In-Progress or Resolved, alerts appear here and in your notification tray.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CivicStatusAlertHistoryRow(
    entry: CivicStatusAlertEntry,
    onClick: () -> Unit
) {
    val badgeColor = when (entry.newStatus) {
        CivicStatusStage.RESOLVED -> Color(0xFF15803D)
        CivicStatusStage.IN_PROGRESS -> Color(0xFF0284C7)
        else -> Color(0xFFD97706)
    }
    val timeText = remember(entry.timestampMillis) {
        SimpleDateFormat("h:mm a, d MMM", Locale.getDefault()).format(Date(entry.timestampMillis))
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("civic_push_alert_row_${entry.reportId}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${entry.previousStatus.displayLabel} → ${entry.newStatus.displayLabel}",
                        color = badgeColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = timeText,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = entry.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.remark.isNotBlank()) {
                Text(
                    text = entry.remark,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
