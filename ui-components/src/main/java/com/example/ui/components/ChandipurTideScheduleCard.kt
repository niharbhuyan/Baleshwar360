package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.AppLanguage
import com.example.data.notification.ChandipurTideNotificationScheduler
import com.example.data.notification.ChandipurTideType
import com.example.data.notification.UpcomingTideEvent
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Interactive Material 3 Coastal Editorial card allowing users to schedule local push notifications
 * for upcoming High & Low Tides at Chandipur Beach computed directly from tidal telemetry data.
 */
@Composable
fun ChandipurTideScheduleCard(
    language: AppLanguage = AppLanguage.ENGLISH,
    maxVisibleEvents: Int = 6,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val state by ChandipurTideNotificationScheduler.scheduleState.collectAsState()
    val clockFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(Unit) {
        ChandipurTideNotificationScheduler.refreshState(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingActionAfterPermission?.invoke()
            pendingActionAfterPermission = null
        } else {
            pendingActionAfterPermission = null
            Toast.makeText(
                context,
                if (isOdia) "ଜୁଆର ଆଲର୍ଟ ପାଇଁ ନୋଟିଫିକେସନ୍ ଅନୁମତି ଆବଶ୍ୟକ"
                else "Allow notification permission to receive Chandipur tide alerts",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingActionAfterPermission = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        action()
    }

    val visibleEvents = remember(state.upcomingEvents, maxVisibleEvents) {
        state.upcomingEvents.take(maxVisibleEvents)
    }
    val scheduledCount = state.scheduledByEventId.size

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chandipur_tide_scheduler_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Coastal Deep Gradient Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(OceanBlueDark, OceanBlue)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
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
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = "Chandipur Tide Scheduler",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = if (isOdia) "ଚାନ୍ଦିପୁର ଜୁଆର ଆଲର୍ଟ ସିଡ୍ୟୁଲର୍" else "Chandipur Tide Push Scheduler",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.telemetrySource,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (scheduledCount > 0) EmeraldGreen else Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.testTag("tide_scheduler_active_count_badge")
                    ) {
                        Text(
                            text = if (isOdia) "$scheduledCount ସକ୍ରିୟ" else "$scheduledCount active",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Lead Time Selector Row
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isOdia) "ଜୁଆର ପୂର୍ବରୁ କେତେ ସମୟ ଆଗରୁ ଆଲର୍ଟ ପାଇବେ:"
                            else "Notify before each High / Low Tide:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChandipurTideNotificationScheduler.AVAILABLE_LEAD_MINUTES.forEach { mins ->
                            val selected = state.leadMinutes == mins
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    ChandipurTideNotificationScheduler.setLeadMinutes(context, mins)
                                    Toast.makeText(
                                        context,
                                        if (isOdia) "ଆଲର୍ଟ ସମୟ $mins ମିନିଟ୍ ପୂର୍ବରୁ ସେଟ୍ ହେଲା"
                                        else "Tide alerts set to $mins min before peak",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                label = {
                                    Text(
                                        text = if (isOdia) "$mins ମି. ପୂର୍ବରୁ" else "$mins min before",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tide_scheduler_lead_${mins}m_chip")
                            )
                        }
                    }
                }

                // Bulk Actions: Schedule All 48h Tides / Clear All
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            runWithNotificationPermission {
                                val scheduled = ChandipurTideNotificationScheduler.scheduleAllUpcomingTides(
                                    context = context,
                                    leadMinutes = state.leadMinutes
                                )
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ଆଗାମୀ ${scheduled.size} ଟି ଜୁଆର/ଭଟ୍ଟା ଆଲର୍ଟ ସିଡ୍ୟୁଲ୍ ହେଲା!"
                                    else "Scheduled ${scheduled.size} upcoming Chandipur tide push alerts!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("tide_scheduler_schedule_all_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOdia) "ସବୁ ସିଡ୍ୟୁଲ୍ କରନ୍ତୁ" else "Schedule All (48h)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            ChandipurTideNotificationScheduler.cancelAllScheduledTides(context)
                            Toast.makeText(
                                context,
                                if (isOdia) "ସମସ୍ତ ସିଡ୍ୟୁଲ୍ ଆଲର୍ଟ ବାତିଲ୍ ହେଲା"
                                else "Cleared all scheduled tide notifications",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        enabled = scheduledCount > 0,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tide_scheduler_clear_all_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOdia) "ବାତିଲ୍" else "Clear",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                // Upcoming High & Low Tide Telemetry Events List
                if (visibleEvents.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Waves,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isOdia) "ଜୁଆର ଟେଲିମେଟ୍ରି ଲୋଡ୍ ହେଉଛି..."
                            else "Calculating upcoming Chandipur tidal extrema...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        visibleEvents.forEachIndexed { index, event ->
                            val scheduledRecord = state.scheduledByEventId[event.eventId]
                            val isScheduled = scheduledRecord != null
                            val triggerEpoch = scheduledRecord?.triggerEpochMs
                                ?: event.computeTriggerEpochMs(state.leadMinutes)
                            val triggerClock = clockFmt.format(Date(triggerEpoch))

                            UpcomingTideScheduleRow(
                                event = event,
                                isOdia = isOdia,
                                isScheduled = isScheduled,
                                triggerClockLabel = triggerClock,
                                leadMinutes = scheduledRecord?.leadMinutes ?: state.leadMinutes,
                                rowIndex = index,
                                onToggleSchedule = {
                                    runWithNotificationPermission {
                                        val nowScheduled = ChandipurTideNotificationScheduler
                                            .toggleNotificationForEvent(context, event, state.leadMinutes)
                                        val msg = if (nowScheduled) {
                                            if (isOdia) "${event.tideType.labelOr} (${event.peakTimeLabel}) ପାଇଁ ଆଲର୍ଟ ସେଟ୍ ହେଲା"
                                            else "Scheduled ${event.tideType.labelEn} push alert at $triggerClock"
                                        } else {
                                            if (isOdia) "${event.tideType.labelOr} ଆଲର୍ଟ ବାତିଲ୍ ହେଲା"
                                            else "Cancelled ${event.tideType.labelEn} alert (${event.peakTimeLabel})"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingTideScheduleRow(
    event: UpcomingTideEvent,
    isOdia: Boolean,
    isScheduled: Boolean,
    triggerClockLabel: String,
    leadMinutes: Int,
    rowIndex: Int,
    onToggleSchedule: () -> Unit
) {
    val isHigh = event.tideType == ChandipurTideType.HIGH_TIDE
    val accentColor = if (isHigh) CoralOrange else EmeraldGreen
    val containerColor = if (isScheduled) {
        accentColor.copy(alpha = 0.11f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = if (isScheduled) {
        accentColor.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    var hasEntered by remember(event.eventId) { mutableStateOf(false) }
    LaunchedEffect(event.eventId) {
        val delayMs = rowIndex.coerceIn(0, 6) * 55L
        if (delayMs > 0L) kotlinx.coroutines.delay(delayMs)
        hasEntered = true
    }

    val rowAlpha by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "tide_row_alpha_$rowIndex"
    )
    val rowSlideY by animateDpAsState(
        targetValue = if (hasEntered) 0.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tide_row_slide_$rowIndex"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = rowAlpha
                translationY = rowSlideY.toPx()
            }
            .testTag("tide_scheduler_event_row_$rowIndex")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isHigh) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = event.tideType.labelEn,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isOdia) event.tideType.labelOr else event.tideType.labelEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${if (isOdia) event.dayLabelOr else event.dayLabelEn} • ${event.peakTimeLabel}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isHigh) {
                            if (isOdia) "ଉଚ୍ଚତା ${String.format(Locale.US, "%.2f", event.predictedHeightMeters)} ମି • ଆଲର୍ଟ $triggerClockLabel (${leadMinutes}ମି ପୂର୍ବରୁ)"
                            else "Peak ${String.format(Locale.US, "%.2f", event.predictedHeightMeters)}m • Alert at $triggerClockLabel (-${leadMinutes}m)"
                        } else {
                            if (isOdia) "ଭଟ୍ଟା ~${String.format(Locale.US, "%.1f", event.estimatedRecessionKm)} କିମି • ଆଲର୍ଟ $triggerClockLabel (${leadMinutes}ମି ପୂର୍ବରୁ)"
                            else "Recedes ~${String.format(Locale.US, "%.1f", event.estimatedRecessionKm)} km • Alert at $triggerClockLabel (-${leadMinutes}m)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isScheduled) {
                Button(
                    onClick = onToggleSchedule,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tide_scheduler_toggle_btn_$rowIndex")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Scheduled",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isOdia) "ସେଟ୍" else "Set",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onToggleSchedule,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tide_scheduler_toggle_btn_$rowIndex")
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Notify me",
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isOdia) "ଆଲର୍ଟ" else "Notify",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }
    }
}
