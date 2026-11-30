package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ScheduledTideAlertEntity
import com.example.data.model.AppLanguage
import com.example.data.notification.ChandipurTideType
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.viewmodel.ScheduledTideAlertsViewModel
import com.example.ui.viewmodel.TideAlertListFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reactive SQLite-backed List View displaying all scheduled upcoming High & Low Tide
 * local push notifications for Chandipur Beach.
 */
@Composable
fun UpcomingTideAlertsListView(
    language: AppLanguage = AppLanguage.ENGLISH,
    alertsViewModel: ScheduledTideAlertsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val uiState by alertsViewModel.uiState.collectAsStateWithLifecycle()
    val syncClockFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    var pendingScheduleAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingScheduleAction?.invoke()
        } else {
            Toast.makeText(
                context,
                if (isOdia) "ଜୁଆର ଆଲର୍ଟ ପାଇଁ ନୋଟିଫିକେସନ୍ ଅନୁମତି ଦିଅନ୍ତୁ"
                else "Allow notification permission to schedule tide alerts",
                Toast.LENGTH_SHORT
            ).show()
        }
        pendingScheduleAction = null
    }

    fun runWithPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingScheduleAction = action
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        action()
    }

    val lastSyncedLabel = remember(uiState.lastSyncedAtMs) {
        uiState.lastSyncedAtMs?.let { syncClockFmt.format(Date(it)) } ?: "Just now"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sqlite_upcoming_tide_alerts_list_view"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with SQLite Sync Status & Manual Sync Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = "Local SQLite Database",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isOdia) "ଆଗାମୀ ଜୁଆର ଆଲର୍ଟ ତାଲିକା" else "Upcoming Tide Alerts List",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) {
                                "SQLite ସିଙ୍କ୍ • ${uiState.allUpcomingAlerts.size} ସକ୍ରିୟ • $lastSyncedLabel"
                            } else {
                                "SQLite Synced • ${uiState.allUpcomingAlerts.size} upcoming • $lastSyncedLabel"
                            },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        alertsViewModel.syncFromScheduler()
                        Toast.makeText(
                            context,
                            if (isOdia) "SQLite ଜୁଆର ଆଲର୍ଟ ସିଙ୍କ୍ ହେଲା"
                            else "Synchronized scheduled tide alerts with local SQLite DB",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sqlite_tide_alerts_sync_btn")
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = if (isOdia) "SQLite ସିଙ୍କ୍ କରନ୍ତୁ" else "Sync SQLite database",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Filter Chips Row (All / High Tide / Low Tide)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.selectedFilter == TideAlertListFilter.ALL,
                    onClick = { alertsViewModel.setFilter(TideAlertListFilter.ALL) },
                    label = {
                        Text(
                            text = if (isOdia) "ସବୁ (${uiState.allUpcomingAlerts.size})"
                            else "All (${uiState.allUpcomingAlerts.size})",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sqlite_tide_filter_all")
                )

                FilterChip(
                    selected = uiState.selectedFilter == TideAlertListFilter.HIGH_TIDE,
                    onClick = { alertsViewModel.setFilter(TideAlertListFilter.HIGH_TIDE) },
                    label = {
                        Text(
                            text = if (isOdia) "ଉଚ୍ଚ ଜୁଆର (${uiState.highTideCount})"
                            else "High Tide (${uiState.highTideCount})",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoralOrange.copy(alpha = 0.16f),
                        selectedLabelColor = CoralOrange
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sqlite_tide_filter_high")
                )

                FilterChip(
                    selected = uiState.selectedFilter == TideAlertListFilter.LOW_TIDE,
                    onClick = { alertsViewModel.setFilter(TideAlertListFilter.LOW_TIDE) },
                    label = {
                        Text(
                            text = if (isOdia) "ଭଟ୍ଟା (${uiState.lowTideCount})"
                            else "Low Tide (${uiState.lowTideCount})",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldGreen.copy(alpha = 0.16f),
                        selectedLabelColor = EmeraldGreen
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sqlite_tide_filter_low")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // Alert List or Empty State
            if (uiState.filteredAlerts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                        .testTag("sqlite_tide_alerts_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.NotificationsNone,
                                contentDescription = "No scheduled alerts",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isOdia) "କୌଣସି ଆଗାମୀ ଜୁଆର ଆଲର୍ଟ ସିଡ୍ୟୁଲ୍ ହୋଇନାହିଁ"
                        else "No Upcoming Tide Alerts in SQLite Yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isOdia) {
                            "ଚାନ୍ଦିପୁର ଉଚ୍ଚ ଜୁଆର ଓ ଭଟ୍ଟା ପୁଶ୍ ଆଲର୍ଟ ସିଡ୍ୟୁଲ୍ କଲେ ଏଠାରେ ସ୍ୱୟଂଚାଳିତ ଭାବେ ଦେଖାଯିବ।"
                        } else {
                            "Schedule Chandipur High & Low Tide reminders above or tap below to sync the next 48 hours of tide alerts."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (uiState.allUpcomingAlerts.isEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Button(
                            onClick = {
                                runWithPermission {
                                    alertsViewModel.scheduleAllUpcoming()
                                    Toast.makeText(
                                        context,
                                        if (isOdia) "ଆଗାମୀ ୪୮ ଘଣ୍ଟାର ଜୁଆର ଆଲର୍ଟ SQLite ରେ ସେଭ୍ ହେଲା!"
                                        else "Scheduled & synced 48h Chandipur tide alerts to SQLite!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sqlite_tide_alerts_empty_schedule_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isOdia) "ଆଗାମୀ ୪୮ ଘଣ୍ଟା ସିଡ୍ୟୁଲ୍ କରନ୍ତୁ" else "Schedule & Sync Next 48h",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.filteredAlerts.forEachIndexed { idx, alert ->
                        ScheduledTideAlertListItem(
                            alert = alert,
                            isOdia = isOdia,
                            index = idx,
                            onCancel = {
                                alertsViewModel.cancelAlert(alert.eventId)
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ଆଲର୍ଟ ବାତିଲ୍ ଓ SQLite ରୁ ହଟାଗଲା"
                                    else "Removed ${alert.toTideType().labelEn} alert (${alert.peakTimeLabel})",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }

                if (uiState.allUpcomingAlerts.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                alertsViewModel.clearAllAlerts()
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ସମସ୍ତ ଆଗାମୀ ଜୁଆର ଆଲର୍ଟ ହଟାଗଲା"
                                    else "Cleared all upcoming tide alerts from SQLite",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sqlite_tide_alerts_clear_all_btn")
                        ) {
                            Text(
                                text = if (isOdia) "ସମସ୍ତ ଆଲର୍ଟ ହଟାନ୍ତୁ" else "Clear All Scheduled Alerts",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduledTideAlertListItem(
    alert: ScheduledTideAlertEntity,
    isOdia: Boolean,
    index: Int,
    onCancel: () -> Unit
) {
    val tideType = alert.toTideType()
    val isHigh = tideType == ChandipurTideType.HIGH_TIDE
    val accent = if (isHigh) CoralOrange else EmeraldGreen
    val countdownLabel = remember(alert.triggerEpochMs) {
        formatRelativeCountdown(alert.triggerEpochMs - System.currentTimeMillis(), isOdia)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sqlite_tide_alert_item_$index")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isHigh) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = tideType.labelEn,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isOdia) tideType.labelOr else tideType.labelEn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "-${alert.leadMinutes}m",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "SQLite",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isOdia) {
                            "ପୁଶ୍ ଆଲର୍ଟ: ${alert.triggerTimeLabel} ($countdownLabel)"
                        } else {
                            "Push at ${alert.triggerTimeLabel} ($countdownLabel)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (isHigh) {
                        if (isOdia) {
                            "${alert.dayLabelOr} ${alert.peakTimeLabel} • ଉଚ୍ଚତା ~${String.format(Locale.US, "%.2f", alert.predictedHeightMeters)} ମି"
                        } else {
                            "Peak ${alert.dayLabelEn} ${alert.peakTimeLabel} • Height ~${String.format(Locale.US, "%.2f", alert.predictedHeightMeters)} m"
                        }
                    } else {
                        if (isOdia) {
                            "${alert.dayLabelOr} ${alert.peakTimeLabel} • ଭଟ୍ଟା ~${String.format(Locale.US, "%.1f", alert.estimatedRecessionKm)} କିମି"
                        } else {
                            "Peak ${alert.dayLabelEn} ${alert.peakTimeLabel} • Recedes ~${String.format(Locale.US, "%.1f", alert.estimatedRecessionKm)} km"
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sqlite_tide_alert_delete_btn_$index")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = if (isOdia) "ଆଲର୍ଟ ହଟାନ୍ତୁ" else "Cancel scheduled tide alert",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun formatRelativeCountdown(diffMs: Long, isOdia: Boolean): String {
    if (diffMs <= 60_000L) {
        return if (isOdia) "ଶୀଘ୍ର" else "due soon"
    }
    val totalMins = diffMs / 60_000L
    val hours = totalMins / 60L
    val mins = totalMins % 60L
    return when {
        hours >= 24L -> {
            val days = hours / 24L
            val remHours = hours % 24L
            if (isOdia) "${days}ଦି ${remHours}ଘ ରେ" else "in ${days}d ${remHours}h"
        }
        hours > 0L -> {
            if (isOdia) "${hours}ଘ ${mins}ମି ରେ" else "in ${hours}h ${mins}m"
        }
        else -> {
            if (isOdia) "${mins}ମି ରେ" else "in ${mins}m"
        }
    }
}
