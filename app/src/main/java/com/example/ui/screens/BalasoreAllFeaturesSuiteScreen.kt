package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.sync.BalasoreAllFeaturesAutoUpdateEngine
import com.example.data.sync.BalasoreSuiteTab
import com.example.data.sync.HeritageAudioStop
import com.example.data.sync.MorningAudioBriefing
import com.example.data.sync.RiverGaugeReading
import com.example.data.sync.SeabedWalkScore
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-screen ModalBottomSheet hosting all 8 auto-updating Baleshwar 360 Smart Suite modules:
 * River Floods, Chandipur Seabed Walk Planner, Odia/English Audio Brief, Heritage Audio Tours,
 * Mandi & Fish Prices, Smart Trip Builder, Community Blood & Lost/Found, and Cyclone Kit.
 */
@Composable
fun BalasoreAllFeaturesSuiteScreen(
    language: AppLanguage,
    initialTab: BalasoreSuiteTab = BalasoreSuiteTab.RIVER_FLOOD,
    onClose: () -> Unit,
    onOpenLegacySheet: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val snapshot by BalasoreAllFeaturesAutoUpdateEngine.snapshot.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var speakingId by remember { mutableStateOf<String?>(null) }

    // Real Android TextToSpeech controller for Morning Briefings & Heritage Audio Tours
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context.applicationContext) { /* Ready callback */ }
        ttsEngine = engine
        onDispose {
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
        }
    }

    val speakText: (String, String, Boolean) -> Unit = { id, text, useOdia ->
        val engine = ttsEngine
        if (engine == null) {
            Toast.makeText(context, "Voice engine initializing...", Toast.LENGTH_SHORT).show()
        } else if (speakingId == id) {
            runCatching { engine.stop() }
            speakingId = null
        } else {
            runCatching {
                val targetLocale = if (useOdia) Locale("or", "IN") else Locale("en", "IN")
                val res = engine.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale("en", "IN"))
                }
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
                speakingId = id
            }.onFailure {
                Toast.makeText(context, "Unable to play voice briefing on this device.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (snapshot.lastSyncedAtMs == 0L) {
            BalasoreAllFeaturesAutoUpdateEngine.refreshAll(context, forceRefresh = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .testTag("balasore_all_features_suite_screen")
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ସ୍ମାର୍ଟ ସୁଇଟ୍" else "Balasore Smart Suite",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ ୬-ଘଣ୍ଟା ଅପଡେଟ୍ • ଅଫଲାଇନ୍ ରେଡି" else "Auto-updated every 6h • Offline Ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        scope.launch {
                            BalasoreAllFeaturesAutoUpdateEngine.refreshAll(context, forceRefresh = true)
                            Toast.makeText(context, if (isOdia) "ସମସ୍ତ ତଥ୍ୟ ଅପଡେଟ୍ ହେଲା" else "All 8 modules refreshed", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !snapshot.isSyncing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("suite_header_refresh_btn")
                ) {
                    if (snapshot.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh all modules")
                    }
                }
                IconButton(
                    onClick = {
                        runCatching { ttsEngine?.stop() }
                        onClose()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("suite_header_close_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close suite")
                }
            }
        }

        // Scrollable 8-Module Tab Bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(BalasoreSuiteTab.entries, key = { it.name }) { tab ->
                val selected = activeTab == tab
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (speakingId != null && tab != BalasoreSuiteTab.AUDIO_BRIEF && tab != BalasoreSuiteTab.HERITAGE_WALK) {
                            runCatching { ttsEngine?.stop() }
                            speakingId = null
                        }
                        activeTab = tab
                    },
                    label = {
                        Text(
                            text = "${tab.emoji} ${if (isOdia) tab.labelOd else tab.labelEn}",
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OceanBlueDark,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("suite_tab_chip_${tab.name.lowercase(Locale.US)}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                BalasoreSuiteTab.RIVER_FLOOD -> {
                    items(snapshot.rivers, key = { it.id }) { river ->
                        RiverGaugeCard(
                            river = river,
                            isOdia = isOdia,
                            onNavigate = { openSuiteGeoDirections(context, river.lat, river.lon, river.riverNameEn) }
                        )
                    }
                }
                BalasoreSuiteTab.SEABED_WALK -> {
                    item {
                        snapshot.seabedWalk?.let { score ->
                            SeabedWalkPlannerCard(
                                data = score,
                                isOdia = isOdia,
                                onShare = { shareSuiteText(context, "Chandipur Seabed Walk Plan", score.shareText) }
                            )
                        }
                    }
                }
                BalasoreSuiteTab.AUDIO_BRIEF -> {
                    item {
                        snapshot.audioBriefing?.let { briefing ->
                            MorningAudioBriefingCard(
                                briefing = briefing,
                                isOdiaDefault = isOdia,
                                isPlayingEn = speakingId == "brief_en",
                                isPlayingOd = speakingId == "brief_od",
                                onToggleEn = { speakText("brief_en", briefing.scriptEn, false) },
                                onToggleOd = { speakText("brief_od", briefing.scriptOd, true) },
                                onShare = {
                                    shareSuiteText(context, "Balasore Morning Briefing", briefing.scriptEn)
                                }
                            )
                        }
                    }
                }
                BalasoreSuiteTab.HERITAGE_WALK -> {
                    items(snapshot.heritageStops, key = { it.id }) { stop ->
                        HeritageAudioStopCard(
                            stop = stop,
                            isOdia = isOdia,
                            isPlaying = speakingId == stop.id,
                            onTogglePlay = {
                                val script = if (isOdia) stop.storyOd else stop.storyEn
                                speakText(stop.id, script, isOdia)
                            },
                            onNavigate = { openSuiteGeoDirections(context, stop.lat, stop.lon, stop.titleEn) }
                        )
                    }
                }
                BalasoreSuiteTab.MANDI_FISH -> {
                    item {
                        MandiFishMarketSection(
                            prices = snapshot.mandiPrices,
                            isOdia = isOdia
                        )
                    }
                }
                BalasoreSuiteTab.TRIP_BUILDER -> {
                    item {
                        SmartTripBuilderSection(
                            isOdia = isOdia,
                            onNavigate = { lat, lon, name -> openSuiteGeoDirections(context, lat, lon, name) },
                            onShare = { summary -> shareSuiteText(context, "Balasore Trip Itinerary", summary) }
                        )
                    }
                }
                BalasoreSuiteTab.BLOOD_LOST_FOUND -> {
                    item {
                        CommunityBloodAndLostFoundSection(
                            posts = snapshot.communityPosts,
                            isOdia = isOdia,
                            onAddPost = { type, title, details, loc, group, phone ->
                                BalasoreAllFeaturesAutoUpdateEngine.addCommunityPost(
                                    context, type, title, details, loc, group, phone
                                )
                            },
                            onToggleResolved = { postId ->
                                BalasoreAllFeaturesAutoUpdateEngine.togglePostResolved(context, postId)
                            },
                            onDial = { phone -> dialSuitePhone(context, phone) },
                            onShare = { txt -> shareSuiteText(context, "Baleshwar Community Alert", txt) }
                        )
                    }
                }
                BalasoreSuiteTab.CYCLONE_KIT -> {
                    item {
                        CyclonePreparednessSection(
                            items = snapshot.checklistItems,
                            checkedIds = snapshot.checkedChecklistIds,
                            alertLevel = snapshot.activeWeatherAlertLevel,
                            weatherSummary = snapshot.activeWeatherSummary,
                            isOdia = isOdia,
                            onToggleItem = { id -> BalasoreAllFeaturesAutoUpdateEngine.toggleChecklistItem(context, id) },
                            onReset = { BalasoreAllFeaturesAutoUpdateEngine.resetChecklist(context) },
                            onDial = { phone -> dialSuitePhone(context, phone) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RiverGaugeCard(
    river: RiverGaugeReading,
    isOdia: Boolean,
    onNavigate: () -> Unit
) {
    val accent = when (river.status) {
        "DANGER" -> Color(0xFFDC2626)
        "WARNING" -> Color(0xFFEA580C)
        "WATCH" -> AmberGold
        else -> EmeraldGreen
    }
    val fillRatio = (river.currentLevelM / (river.dangerLevelM + 0.5)).toFloat().coerceIn(0.08f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) river.riverNameOd else river.riverNameEn,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${river.stationEn} • ${river.affectedBlocks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = RoundedCornerShape(999.dp), color = accent) {
                    Text(
                        text = "${river.status} • ${river.trend}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Current: ${river.currentLevelM} m", fontWeight = FontWeight.ExtraBold, color = accent)
                Text("Warn: ${river.warningLevelM} m  |  Danger: ${river.dangerLevelM} m", style = MaterialTheme.typography.labelSmall)
            }
            LinearProgressIndicator(
                progress = { fillRatio },
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            Text(
                text = "Dam Release: ${river.damReleaseCusecs} cusecs • ${river.safeEvacNote}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onNavigate,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isOdia) "ମ୍ୟାପରେ ଗେଜ୍ ଦେଖନ୍ତୁ" else "View Gauge & Route")
            }
        }
    }
}

@Composable
private fun SeabedWalkPlannerCard(
    data: SeabedWalkScore,
    isOdia: Boolean,
    onShare: () -> Unit
) {
    val accent = when {
        data.score >= 80 -> EmeraldGreen
        data.score >= 55 -> AmberGold
        else -> Color(0xFFDC2626)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(OceanBlueDark, OceanBlue)))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isOdia) "ଚାନ୍ଦିପୁର ବେଳାଭୂମି ସୁରକ୍ଷିତ ଚାଲ" else "Chandipur Seabed Walk Score",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${data.score}/100",
                        color = Color.White,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp
                    )
                    Surface(shape = RoundedCornerShape(999.dp), color = accent) {
                        Text(
                            text = if (isOdia) data.ratingLabelOd else data.ratingLabelEn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "Best Safe Window: ${data.bestWindowLabel} (IST)",
                    color = Color(0xFFFDE047),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Recession: ${String.format(Locale.US, "%.1f", data.recessionKm)} km • Wind: ${data.windKmh.roundToInt()} km/h • Rain: ${data.rainMm} mm • Sunset: ${data.sunsetLabel}",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = if (isOdia) data.adviceOd else data.adviceEn,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Button(
            onClick = onShare,
            colors = ButtonDefaults.buttonColors(containerColor = OceanBlueDark),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isOdia) "ଭ୍ରମଣ ପ୍ଲାନ୍ ସେୟାର୍ କରନ୍ତୁ" else "Share Outing Card")
        }
    }
}

@Composable
private fun MorningAudioBriefingCard(
    briefing: MorningAudioBriefing,
    isOdiaDefault: Boolean,
    isPlayingEn: Boolean,
    isPlayingOd: Boolean,
    onToggleEn: () -> Unit,
    onToggleOd: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (isOdiaDefault) "୬୦-ସେକେଣ୍ଡ ପ୍ରଭାତ ଅଡିଓ ବୁଲେଟିନ୍ (${briefing.generatedDateLabel})" else "60-Second Morning Briefing (${briefing.generatedDateLabel})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = if (isOdiaDefault) briefing.scriptOd else briefing.scriptEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onToggleOd,
                    colors = ButtonDefaults.buttonColors(containerColor = if (isPlayingOd) Color(0xFFDC2626) else Color(0xFF7C3AED)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(if (isPlayingOd) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPlayingOd) "Stop Odia" else "Play Odia")
                }
                Button(
                    onClick = onToggleEn,
                    colors = ButtonDefaults.buttonColors(containerColor = if (isPlayingEn) Color(0xFFDC2626) else OceanBlueDark),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(if (isPlayingEn) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPlayingEn) "Stop English" else "Play English")
                }
            }
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isOdiaDefault) "ସ୍କ୍ରିପ୍ଟ ସେୟାର୍ କରନ୍ତୁ" else "Share Digest Text")
            }
        }
    }
}

@Composable
private fun HeritageAudioStopCard(
    stop: HeritageAudioStop,
    isOdia: Boolean,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onNavigate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) stop.titleOd else stop.titleEn,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${stop.eraLabel} • ${stop.durationMin} min audio • ${stop.distanceKmFromTown} km • Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = if (isOdia) stop.storyOd else stop.storyEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTogglePlay,
                    colors = ButtonDefaults.buttonColors(containerColor = if (isPlaying) Color(0xFFDC2626) else AmberGold),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPlaying) "Stop Story" else "Listen Story")
                }
                OutlinedButton(
                    onClick = onNavigate,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Go")
                }
            }
        }
    }
}

private fun openSuiteGeoDirections(context: Context, lat: Double, lon: Double, label: String) {
    val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }.onFailure {
        Toast.makeText(context, "Coordinates: $lat, $lon ($label)", Toast.LENGTH_SHORT).show()
    }
}

private fun dialSuitePhone(context: Context, phone: String) {
    val clean = phone.filter { it.isDigit() || it == '+' }
    if (clean.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }
}

private fun shareSuiteText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, subject))
    }
}
