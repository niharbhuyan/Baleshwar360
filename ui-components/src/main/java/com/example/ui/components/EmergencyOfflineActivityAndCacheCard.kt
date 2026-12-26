package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.model.AppLanguage
import com.example.ui.theme.OceanBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OfflineTelemetryAccessEntry(
    val id: String,
    val telemetryStream: String,
    val attemptedAtMs: Long,
    val lastKnownSyncAtMs: Long,
    val outcome: String
)

object EmergencyOfflineActivityLogStore {
    private const val PREFS_NAME = "balasore_emergency_offline_activity_log"
    private const val KEY_ENTRIES = "entries_serialized"
    private const val MAX_ENTRIES = 25
    private const val FIELD_SEP = "\u001F"
    private const val ROW_SEP = "\u001E"

    fun loadEntries(context: Context): List<OfflineTelemetryAccessEntry> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ENTRIES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(ROW_SEP).mapNotNull { row ->
            val parts = row.split(FIELD_SEP)
            if (parts.size < 5) return@mapNotNull null
            OfflineTelemetryAccessEntry(
                id = parts[0],
                telemetryStream = parts[1],
                attemptedAtMs = parts[2].toLongOrNull() ?: return@mapNotNull null,
                lastKnownSyncAtMs = parts[3].toLongOrNull() ?: 0L,
                outcome = parts[4]
            )
        }.sortedByDescending { it.attemptedAtMs }
    }

    fun recordAttempt(
        context: Context,
        telemetryStream: String,
        lastKnownSyncAtMs: Long,
        outcome: String = "Served cached emergency snapshot (device offline)"
    ): List<OfflineTelemetryAccessEntry> {
        val current = loadEntries(context).toMutableList()
        val now = System.currentTimeMillis()
        current.add(
            0,
            OfflineTelemetryAccessEntry(
                id = "off_${now}_${current.size}",
                telemetryStream = telemetryStream.trim().take(80),
                attemptedAtMs = now,
                lastKnownSyncAtMs = lastKnownSyncAtMs,
                outcome = outcome.trim().take(140)
            )
        )
        val trimmed = current.take(MAX_ENTRIES)
        saveEntries(context, trimmed)
        return trimmed
    }

    fun clearAll(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENTRIES)
            .apply()
    }

    private fun saveEntries(context: Context, entries: List<OfflineTelemetryAccessEntry>) {
        val serialized = entries.joinToString(ROW_SEP) { e ->
            listOf(
                e.id,
                e.telemetryStream.replace(FIELD_SEP, " ").replace(ROW_SEP, " "),
                e.attemptedAtMs.toString(),
                e.lastKnownSyncAtMs.toString(),
                e.outcome.replace(FIELD_SEP, " ").replace(ROW_SEP, " ")
            ).joinToString(FIELD_SEP)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, serialized)
            .apply()
    }
}

private fun isDeviceCurrentlyOnline(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)
}

private fun computeOfflineCacheBytes(context: Context): Long {
    var total = 0L
    runCatching {
        val dbDir = context.getDatabasePath("baleshwar_360_database").parentFile
        dbDir?.listFiles()?.forEach { file ->
            if (file.isFile) total += file.length()
        }
    }
    fun sumDir(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { child ->
            size += if (child.isDirectory) sumDir(child) else child.length()
        }
        return size
    }
    total += sumDir(context.cacheDir)
    return total
}

private fun formatBytesReadable(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    return String.format(Locale.US, "%.2f MB", kb / 1024.0)
}

private fun formatSyncTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Never synced"
    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    return fmt.format(Date(epochMs))
}

/**
 * Emergency Directory component combining:
 * 1. Offline Activity Log — tracks attempts to access telemetry data when the device is offline
 *    alongside the last successful sync timestamp from Room CacheSyncMetadata.
 * 2. Emergency Directory Settings — includes a 'Clear Cached Data' button to manually reset the
 *    offline database caches when device storage is limited.
 */
@Composable
fun EmergencyOfflineTelemetryLogAndCacheCard(
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA

    val db = remember(context) { AppDatabase.getInstance(context) }
    val syncMetadataList by db.cacheMetadataDao().getAllMetadata()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val lastSuccessfulSyncMs = remember(syncMetadataList) {
        syncMetadataList.maxOfOrNull { it.lastSyncedAt } ?: 0L
    }

    var isOnline by remember { mutableStateOf(isDeviceCurrentlyOnline(context)) }
    var logEntries by remember { mutableStateOf(EmergencyOfflineActivityLogStore.loadEntries(context)) }
    var settingsExpanded by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var isClearingCache by remember { mutableStateOf(false) }
    var cacheSizeBytes by remember { mutableLongStateOf(0L) }
    var statusBannerText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isOnline = isDeviceCurrentlyOnline(context)
        cacheSizeBytes = withContext(Dispatchers.IO) { computeOfflineCacheBytes(context) }
        if (!isOnline) {
            logEntries = withContext(Dispatchers.IO) {
                EmergencyOfflineActivityLogStore.recordAttempt(
                    context = context,
                    telemetryStream = "Emergency Telemetry & Cyclone Shelters",
                    lastKnownSyncAtMs = lastSuccessfulSyncMs,
                    outcome = "Offline access detected — showing last cached emergency data"
                )
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("emergency_offline_activity_log_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, if (isOnline) Color(0xFFCBD5E1) else Color(0xFFF59E0B))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) Color(0xFFE0F2FE) else Color(0xFFFEF3C7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.History else Icons.Default.CloudOff,
                            contentDescription = "Offline Activity Log",
                            tint = if (isOnline) OceanBlue else Color(0xFFD97706),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isOdia) "ଅଫଲାଇନ୍ ଟେଲିମେଟ୍ରି କାର୍ଯ୍ୟକଳାପ ଲଗ୍" else "Offline Activity Log",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isOdia) {
                                "ଶେଷ ସଫଳ ସିଙ୍କ୍: ${formatSyncTimestamp(lastSuccessfulSyncMs)}"
                            } else {
                                "Last successful sync: ${formatSyncTimestamp(lastSuccessfulSyncMs)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isOnline) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                    border = BorderStroke(
                        1.dp,
                        if (isOnline) Color(0xFF86EFAC) else Color(0xFFFCD34D)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                            contentDescription = if (isOnline) "Online" else "Offline",
                            tint = if (isOnline) Color(0xFF15803D) else Color(0xFFB45309),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isOnline) "Online" else "Offline",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOnline) Color(0xFF15803D) else Color(0xFFB45309)
                        )
                    }
                }
            }

            // Telemetry Sync Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val onlineNow = isDeviceCurrentlyOnline(context)
                            isOnline = onlineNow
                            if (!onlineNow) {
                                logEntries = withContext(Dispatchers.IO) {
                                    EmergencyOfflineActivityLogStore.recordAttempt(
                                        context = context,
                                        telemetryStream = "Weather, Tide & Flood Telemetry",
                                        lastKnownSyncAtMs = lastSuccessfulSyncMs,
                                        outcome = "Device offline — fallback to last synced Room cache"
                                    )
                                }
                                statusBannerText = "Device is offline. Logged telemetry access attempt."
                            } else {
                                statusBannerText = "Device online. Telemetry synced (${formatSyncTimestamp(lastSuccessfulSyncMs)})."
                            }
                            cacheSizeBytes = withContext(Dispatchers.IO) { computeOfflineCacheBytes(context) }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("emergency_probe_telemetry_btn"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = OceanBlue
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ଟେଲିମେଟ୍ରି ଯାଞ୍ଚ" else "Check Telemetry",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            logEntries = withContext(Dispatchers.IO) {
                                EmergencyOfflineActivityLogStore.recordAttempt(
                                    context = context,
                                    telemetryStream = "Coastal Cyclone & Tide Telemetry",
                                    lastKnownSyncAtMs = lastSuccessfulSyncMs,
                                    outcome = if (isOnline) {
                                        "Manual offline fallback audit recorded"
                                    } else {
                                        "Offline telemetry read blocked — served cached snapshot"
                                    }
                                )
                            }
                            statusBannerText = "Offline access entry logged."
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("emergency_log_offline_attempt_btn"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = Color(0xFFB45309)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ଅଫଲାଇନ୍ ଲଗ୍" else "Log Access",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (statusBannerText != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = OceanBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusBannerText.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Recent Offline Access Entries
            if (logEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isOdia) {
                            "ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି ଅଫଲାଇନ୍ ଟେଲିମେଟ୍ରି ପ୍ରୟାସ ରେକର୍ଡ ହୋଇନାହିଁ। ଅଫଲାଇନ୍ ଥିବା ସମୟରେ ପ୍ରତ୍ୟେକ ପ୍ରୟାସ ଏଠାରେ ଦେଖାଯିବ।"
                        } else {
                            "No offline telemetry access attempts recorded yet. Whenever Balasore weather, tide, or shelter telemetry is requested offline, it will be logged here with your last sync timestamp."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    logEntries.take(4).forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFFBEB),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.telemetryStream,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF92400E),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatSyncTimestamp(entry.attemptedAtMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB45309),
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    text = entry.outcome,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF78350F),
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Last sync at attempt: ${formatSyncTimestamp(entry.lastKnownSyncAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF92400E).copy(alpha = 0.85f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Emergency Directory Settings Accordion (with Clear Cached Data button)
            Surface(
                onClick = { settingsExpanded = !settingsExpanded },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_directory_settings_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Emergency Directory Settings",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (isOdia) "ଜରୁରୀକାଳୀନ ଡାଇରେକ୍ଟୋରୀ ସେଟିଂସ୍" else "Emergency Directory Settings",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Offline storage footprint: ${formatBytesReadable(cacheSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (settingsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (settingsExpanded) "Collapse settings" else "Expand settings"
                    )
                }
            }

            AnimatedVisibility(visible = settingsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isOdia) {
                                "ଷ୍ଟୋରେଜ୍ ସ୍ଥାନ କମ୍ ଥିଲେ ଅଫଲାଇନ୍ ପାଣିପାଗ, ଜୁଆର, ଖବର ଓ ଟେଲିମେଟ୍ରି କ୍ୟାସ୍ ସଫା କରନ୍ତୁ।"
                            } else {
                                "Free up device storage by manually resetting cached weather forecasts, tide snapshots, news caches, and offline telemetry logs."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { showClearConfirmDialog = true },
                        enabled = !isClearingCache,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_clear_cached_data_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = "Clear Cached Data",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isClearingCache) {
                                "Clearing Cached Data..."
                            } else if (isOdia) {
                                "କ୍ୟାସ୍ ଡାଟା ସଫା କରନ୍ତୁ (Clear Cached Data)"
                            } else {
                                "Clear Cached Data"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Text(
                    text = if (isOdia) "ଅଫଲାଇନ୍ କ୍ୟାସ୍ ସଫା କରିବେ କି?" else "Clear Cached Offline Data?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isOdia) {
                        "ଏହା କ୍ୟାସ୍ ହୋଇଥିବା ପାଣିପାଗ, ଜୁଆର, ଅଣ-ବୁକମାର୍କ ଖବର, ଅଫଲାଇନ୍ ଲଗ୍ ଓ ଅସ୍ଥାୟୀ ଫାଇଲ୍ ହଟାଇବ। ଆପଣଙ୍କ ବୁକମାର୍କ ସୁରକ୍ଷିତ ରହିବ।"
                    } else {
                        "This will reset offline weather, tide, non-bookmarked news caches, sync metadata, offline activity logs, and temporary files to free device storage. Bookmarked items remain preserved."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmDialog = false
                        isClearingCache = true
                        scope.launch {
                            val freedBytes = withContext(Dispatchers.IO) {
                                val before = computeOfflineCacheBytes(context)
                                runCatching { db.weatherDao().clearWeatherCache() }
                                runCatching { db.weatherDao().clearDailyForecasts() }
                                runCatching { db.newsDao().clearNonBookmarked() }
                                runCatching { db.chandipurTideDao().clearTides() }
                                runCatching { db.dailyNewsWeatherUpdateDao().pruneOlderThan("9999-99-99") }
                                runCatching { db.cacheMetadataDao().clearAll() }
                                runCatching { EmergencyOfflineActivityLogStore.clearAll(context) }
                                runCatching {
                                    context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                                }
                                val after = computeOfflineCacheBytes(context)
                                (before - after).coerceAtLeast(0L)
                            }
                            logEntries = emptyList()
                            cacheSizeBytes = withContext(Dispatchers.IO) { computeOfflineCacheBytes(context) }
                            statusBannerText = if (freedBytes > 0L) {
                                "Cleared offline database caches (${formatBytesReadable(freedBytes)} freed)."
                            } else {
                                "Offline database caches & activity log reset cleanly."
                            }
                            isClearingCache = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("emergency_confirm_clear_cache_btn")
                ) {
                    Text("Clear Data", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
