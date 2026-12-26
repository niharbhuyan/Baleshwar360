package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Formats [lastSyncedAtMs] into a concise, localized human-readable sync timestamp
 * suitable for display inside the top app bar.
 */
fun formatTopBarLastSyncTime(
    lastSyncedAtMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
    language: AppLanguage = AppLanguage.ENGLISH
): String {
    if (lastSyncedAtMs == null || lastSyncedAtMs <= 0L) {
        return when (language) {
            AppLanguage.ODIA -> "ଏପର୍ଯ୍ୟନ୍ତ ସିଙ୍କ୍ ହୋଇନି"
            AppLanguage.HINDI -> "अभी सिंक नहीं हुआ"
            AppLanguage.BENGALI -> "এখনও সিঙ্ক হয়নি"
            else -> "Not synced yet"
        }
    }

    val diffMs = (nowMs - lastSyncedAtMs).coerceAtLeast(0L)
    val locale = Locale.getDefault()
    val clockStr = SimpleDateFormat("hh:mm a", locale).format(Date(lastSyncedAtMs))

    val syncCal = Calendar.getInstance().apply { timeInMillis = lastSyncedAtMs }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val isSameDay = syncCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        syncCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

    return when {
        diffMs < 60_000L -> when (language) {
            AppLanguage.ODIA -> "ଏବେ • $clockStr"
            AppLanguage.HINDI -> "अभी • $clockStr"
            AppLanguage.BENGALI -> "এইমাত্র • $clockStr"
            else -> "Just now • $clockStr"
        }
        diffMs < 3_600_000L -> {
            val mins = (diffMs / 60_000L).toInt().coerceAtLeast(1)
            when (language) {
                AppLanguage.ODIA -> "${mins}ମି ପୂର୍ବେ • $clockStr"
                AppLanguage.HINDI -> "${mins}मि पहले • $clockStr"
                AppLanguage.BENGALI -> "${mins}মি আগে • $clockStr"
                else -> "${mins}m ago • $clockStr"
            }
        }
        isSameDay -> when (language) {
            AppLanguage.ODIA -> "ଆଜି $clockStr"
            AppLanguage.HINDI -> "आज $clockStr"
            AppLanguage.BENGALI -> "আজ $clockStr"
            else -> "Today, $clockStr"
        }
        else -> SimpleDateFormat("MMM d, hh:mm a", locale).format(Date(lastSyncedAtMs))
    }
}

/**
 * Integrated Top App Bar synchronization status component displaying:
 * - Real-time network connectivity status (Online / Offline / Syncing)
 * - Last successful sync timestamp
 * - One-tap sync trigger & sync-center inspection action
 */
@Composable
fun TopAppBarSyncStatusBar(
    isOnline: Boolean,
    isSyncing: Boolean,
    lastSuccessfulSyncTimestamp: Long?,
    language: AppLanguage,
    onOpenSyncCenter: () -> Unit,
    onTriggerSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "top_bar_sync_transition")
    val spinDegrees by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "top_bar_sync_spin"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "top_bar_sync_pulse"
    )

    val containerBg by animateColorAsState(
        targetValue = when {
            isSyncing -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            isOnline -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "top_bar_sync_bg"
    )

    val pillBg by animateColorAsState(
        targetValue = when {
            isSyncing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            isOnline -> EmeraldGreen.copy(alpha = 0.14f)
            else -> CoralOrange.copy(alpha = 0.16f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "top_bar_pill_bg"
    )

    val statusColor by animateColorAsState(
        targetValue = when {
            isSyncing -> MaterialTheme.colorScheme.primary
            isOnline -> EmeraldGreen
            else -> CoralOrange
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "top_bar_status_color"
    )

    val statusText = when {
        isSyncing -> when (language) {
            AppLanguage.ODIA -> "ସିଙ୍କ୍ ଚାଲିଛି"
            AppLanguage.HINDI -> "सिंक हो रहा है"
            AppLanguage.BENGALI -> "সিঙ্ক হচ্ছে"
            else -> "Syncing"
        }
        isOnline -> when (language) {
            AppLanguage.ODIA -> "ଅନଲାଇନ୍"
            AppLanguage.HINDI -> "ऑनलाइन"
            AppLanguage.BENGALI -> "অনলাইন"
            else -> "Online"
        }
        else -> when (language) {
            AppLanguage.ODIA -> "ଅଫଲାଇନ୍"
            AppLanguage.HINDI -> "ऑफ़लाइन"
            AppLanguage.BENGALI -> "অফলাইন"
            else -> "Offline"
        }
    }

    val formattedSyncTime = formatTopBarLastSyncTime(
        lastSyncedAtMs = lastSuccessfulSyncTimestamp,
        language = language
    )
    val lastSyncLabel = when (language) {
        AppLanguage.ODIA -> "ଶେଷ ସିଙ୍କ୍: $formattedSyncTime"
        AppLanguage.HINDI -> "अंतिम सिंक: $formattedSyncTime"
        AppLanguage.BENGALI -> "শেষ সিঙ্ক: $formattedSyncTime"
        else -> "Last sync: $formattedSyncTime"
    }

    val barAccessibilityDescription = "$statusText. $lastSyncLabel"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = barAccessibilityDescription }
            .testTag("top_bar_sync_status_bar"),
        color = containerBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left clickable zone: Connectivity Badge + Last Sync Time (opens Sync/Offline Center)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenSyncCenter)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = pillBg,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("top_bar_sync_connectivity_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(if (isOnline || isSyncing) pulseAlpha else 1f)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Icon(
                            imageVector = when {
                                isSyncing -> Icons.Default.Sync
                                isOnline -> Icons.Default.CloudDone
                                else -> Icons.Default.CloudOff
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier
                                .size(13.dp)
                                .then(if (isSyncing) Modifier.rotate(spinDegrees) else Modifier)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = statusColor,
                            maxLines = 1,
                            modifier = Modifier.testTag("top_bar_sync_connectivity_label")
                        )
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = lastSyncLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("top_bar_last_sync_time_text")
                    )
                }
            }

            // Right compact Sync Now button with guaranteed 48dp touch target
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = !isSyncing, onClick = onTriggerSyncNow)
                    .testTag("top_bar_sync_now_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (language == AppLanguage.ODIA) "ଏବେ ସିଙ୍କ୍ କରନ୍ତୁ" else "Sync Now",
                            tint = if (isOnline) MaterialTheme.colorScheme.primary else CoralOrange,
                            modifier = Modifier
                                .size(13.dp)
                                .then(if (isSyncing) Modifier.rotate(spinDegrees) else Modifier)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = when {
                                isSyncing -> "..."
                                !isOnline -> if (language == AppLanguage.ODIA) "ପୁନଃଚେଷ୍ଟା" else "Retry"
                                else -> if (language == AppLanguage.ODIA) "ସିଙ୍କ୍" else "Sync"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    }
}
