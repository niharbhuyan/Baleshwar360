package com.example.ui.features.nextgen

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.remote.AiItineraryUiState
import com.example.data.remote.BalasoreAiItineraryService
import com.example.data.sync.BalasorePulseProAutoEngine
import com.example.data.sync.BalasorePulseProState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import java.util.Locale

private val PULSE_PRO_TABS = listOf(
    "☀️ Brief",
    "⚡ Power",
    "🐟 Bazaar",
    "✨ AI Trip",
    "📸 Sunset",
    "🍽️ Food",
    "💼 Jobs",
    "🤝 Board",
    "🏛️ Blocks",
    "🛂 Passport",
    "🛡️ Offline"
)

/**
 * Unified auto-updating bottom sheet hosting all 11 new Baleshwar 360 Pulse Pro features.
 */
@Composable
fun BalasorePulseProSuiteSheet(
    language: AppLanguage,
    initialModuleIndex: Int = 0,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by BalasorePulseProAutoEngine.state.collectAsStateWithLifecycle()
    val isOdia = language == AppLanguage.ODIA

    var selectedTab by remember(initialModuleIndex) {
        mutableIntStateOf(initialModuleIndex.coerceIn(0, PULSE_PRO_TABS.lastIndex))
    }

    LaunchedEffect(Unit) {
        BalasorePulseProAutoEngine.refreshAll(context, forceNetwork = true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .testTag("balasore_pulse_pro_suite_sheet")
    ) {
        // Header with Auto-Update Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ୩୬୦ ସ୍ମାର୍ଟ ସୁଇଟ୍ (୧୧ ଫିଚର୍)"
                    else "Baleshwar 360 Smart Suite (11 Live Hubs)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.isAutoUpdateEnabled) Color(0xFF10B981) else Color(0xFF94A3B8))
                    )
                    Text(
                        text = state.lastUpdatedLabel,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        scope.launch {
                            BalasorePulseProAutoEngine.refreshAll(context, forceNetwork = true)
                            Toast.makeText(context, "All 11 modules auto-synced!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("pulse_pro_refresh_all_btn")
                ) {
                    if (state.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh All")
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("pulse_pro_close_btn")) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        }

        // Auto-Update Toggle Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) "ଅଟୋ-ଅପଡେଟ୍ ସକ୍ରିୟ (ପ୍ରତି ଘଣ୍ଟା)" else "Hourly Background Auto-Updates",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = state.telemetrySource,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.isAutoUpdateEnabled,
                    onCheckedChange = { BalasorePulseProAutoEngine.setAutoUpdateEnabled(context, it) },
                    modifier = Modifier.testTag("pulse_pro_auto_update_switch")
                )
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            PULSE_PRO_TABS.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("pulse_pro_tab_$index")
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            when (selectedTab) {
                0 -> SmartMorningBriefFullSection(context, state, isOdia)
                1 -> TpnodlFeederTrackerSection(context, state, isOdia)
                2 -> DailyBazaarFishSection(state, isOdia)
                3 -> AiBalasoreTripBuilderSection(state, isOdia)
                4 -> ChandipurSunsetPhotoSection(state, isOdia)
                5 -> StreetFoodTrailSection(context, state, isOdia)
                6 -> LocalJobsSkillAlertsSection(context, state, isOdia)
                7 -> LostFoundCommunityBoardSection(context, state, isOdia)
                8 -> BlockGramPanchayatSection(context, state, isOdia)
                9 -> ExploreBalasorePassportSection(context, state, isOdia)
                else -> OfflineEmergencyPackSection(context, state, isOdia)
            }
        }
    }
}

@Composable
private fun SmartMorningBriefFullSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        val engine = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
        tts = engine
        onDispose {
            runCatching {
                engine.stop()
                engine.shutdown()
            }
            tts = null
            isSpeaking = false
        }
    }

    val brief = state.morningBrief
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "☀️ ${brief.generatedAtLabel}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (isOdia) brief.weatherLineOd else brief.weatherLineEn,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "🌊 Chandipur Safe Walk: ${brief.safeWalkWindow}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Button(
                    onClick = {
                        val engine = tts
                        if (isSpeaking) {
                            runCatching { engine?.stop() }
                            isSpeaking = false
                        } else if (engine != null && ttsReady) {
                            runCatching {
                                val locale = if (isOdia) Locale.forLanguageTag("or-IN") else Locale.forLanguageTag("en-IN")
                                val res = engine.setLanguage(locale)
                                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                    engine.language = Locale.US
                                }
                                engine.speak(
                                    if (isOdia) brief.audioScriptOd else brief.audioScriptEn,
                                    TextToSpeech.QUEUE_FLUSH,
                                    null,
                                    "full_morning_brief"
                                )
                                isSpeaking = true
                            }
                        } else {
                            Toast.makeText(context, "Voice engine warming up, tap again.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("full_brief_play_audio_btn")
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSpeaking) {
                            if (isOdia) "ଅଡିଓ ବନ୍ଦ କରନ୍ତୁ" else "Stop 45s Audio Brief"
                        } else {
                            if (isOdia) "୪୫-ସେକେଣ୍ଡ ଓଡ଼ିଆ ବ୍ରିଫ୍ ଶୁଣନ୍ତୁ" else "Play 45s Morning Audio Brief"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Text(
            text = if (isOdia) "ଆଜିର ୩ଟି ମୁଖ୍ୟ ବାଲେଶ୍ୱର ଖବର" else "Top 3 Balasore Headlines Today",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        val headlines = if (isOdia) brief.topHeadlinesOd else brief.topHeadlinesEn
        headlines.forEachIndexed { idx, line ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${idx + 1}. $line",
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
            border = BorderStroke(1.dp, Color(0xFFFCD34D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "⚡ ${if (isOdia) brief.powerTrafficAdvisoryOd else brief.powerTrafficAdvisoryEn}",
                color = Color(0xFF92400E),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun TpnodlFeederTrackerSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isOdia) "⚡ TPNODL ବିଦ୍ୟୁତ୍ ଓ ଫିଡର୍ ଟ୍ରାକର୍" else "⚡ TPNODL Feeder & Power-Cut Tracker",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:1912"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Call, contentDescription = "Call TPNODL 1912", modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("1912", fontSize = 11.5.sp)
            }
        }

        state.tpnodlFeeders.forEach { feeder ->
            val (bg, fg) = when (feeder.status) {
                "Power Restored" -> Color(0xFFD1FAE5) to Color(0xFF065F46)
                "Outage Active" -> Color(0xFFFEE2E2) to Color(0xFFB91C1C)
                else -> Color(0xFFFEF3C7) to Color(0xFF92400E)
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                            Text(feeder.feederName, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                            Text(
                                text = feeder.status,
                                color = fg,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text("Areas: ${feeder.areasCovered}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("🕒 ${feeder.scheduleWindow} • ${feeder.reason}", fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                BalasorePulseProAutoEngine.confirmPowerRestored(context, feeder.id)
                                Toast.makeText(context, "Marked Power Restored for ${feeder.feederName}!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("tpnodl_restored_${feeder.id}")
                        ) {
                            Text("Power Restored (${feeder.restoredConfirmations})", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                BalasorePulseProAutoEngine.reportFeederOutage(feeder.id)
                                Toast.makeText(context, "Outage report logged!", Toast.LENGTH_SHORT).show()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("tpnodl_outage_${feeder.id}")
                        ) {
                            Text("Report Cut (${feeder.outageReports})", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyBazaarFishSection(
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    var selectedMarket by remember { mutableStateOf("All") }
    val markets = listOf("All", "Balaramgadi", "Motiganj", "Nua Bazaar", "Station Square")
    val filtered = remember(state.bazaarPrices, selectedMarket) {
        if (selectedMarket == "All") state.bazaarPrices else state.bazaarPrices.filter { it.marketName == selectedMarket }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "🐟 ଦୈନିକ ବଜାର ଓ ମାଛ ମଣ୍ଡି ଦର ବୋର୍ଡ"
            else "🐟 Daily Bazaar & Fish Market Price Board",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            markets.take(4).forEach { m ->
                FilterChip(
                    selected = selectedMarket == m,
                    onClick = { selectedMarket = m },
                    label = { Text(m, fontSize = 10.5.sp) }
                )
            }
        }
        filtered.forEach { entry ->
            val trendColor = when {
                entry.trendDeltaInr < 0 -> Color(0xFF059669)
                entry.trendDeltaInr > 0 -> Color(0xFFDC2626)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val trendText = when {
                entry.trendDeltaInr < 0 -> "▼ ₹${-entry.trendDeltaInr}"
                entry.trendDeltaInr > 0 -> "▲ ₹${entry.trendDeltaInr}"
                else -> "Steady"
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOdia) entry.itemOd else entry.itemEn,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        Text(
                            text = "${entry.marketName} • ${entry.category} • ${entry.freshnessNote}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${entry.priceInr}${entry.unitLabel}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = trendText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = trendColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiBalasoreTripBuilderSection(
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    val scope = rememberCoroutineScope()
    var duration by remember { mutableStateOf("1-Day") }
    var travelStyle by remember { mutableStateOf("Coastal & Temples") }
    var aiState by remember { mutableStateOf<AiItineraryUiState>(AiItineraryUiState.Idle) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "✨ AI ବାଲେଶ୍ୱର ଭ୍ରମଣ ଓ ସପ୍ତାହାନ୍ତ ପ୍ଲାନର୍"
            else "✨ AI Balasore Trip & Weekend Itinerary Builder",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Text(
            text = if (isOdia) "ଚାନ୍ଦିପୁର ଭଟ୍ଟା ସମୟ ଓ ମନ୍ଦିର ଦର୍ଶନ ଅନୁସାରେ Gemini AI ତୁରନ୍ତ ଯୋଜନା ପ୍ରସ୍ତୁତ କରେ ।"
            else "Powered by Gemini AI — automatically timed around today's live Chandipur low-tide walk (${state.morningBrief.safeWalkWindow}) and temple darshan hours.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Half-Day", "1-Day", "Weekend (2 Days)").forEach { d ->
                FilterChip(
                    selected = duration == d,
                    onClick = { duration = d },
                    label = { Text(d, fontSize = 11.sp) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Coastal & Temples", "Food & Family", "Nature & Wildlife").forEach { style ->
                FilterChip(
                    selected = travelStyle == style,
                    onClick = { travelStyle = style },
                    label = { Text(style, fontSize = 11.sp) }
                )
            }
        }

        Button(
            onClick = {
                scope.launch {
                    aiState = AiItineraryUiState.Loading
                    try {
                        val itinerary = BalasoreAiItineraryService.generateBalasoreItinerary(
                            duration = duration,
                            travelStyle = travelStyle,
                            liveLowTideWindow = state.morningBrief.safeWalkWindow,
                            liveWeatherSummary = state.morningBrief.weatherLineEn,
                            goldenHourWindow = state.photoPlan.goldenHourEvening,
                            isOdia = isOdia
                        )
                        aiState = AiItineraryUiState.Success(itinerary)
                    } catch (e: TimeoutCancellationException) {
                        aiState = AiItineraryUiState.Error("Itinerary generation timed out. Please check your connection and try again.")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        aiState = AiItineraryUiState.Error(e.localizedMessage ?: "Unable to generate AI itinerary right now.")
                    }
                }
            },
            enabled = aiState !is AiItineraryUiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("ai_trip_builder_generate_btn")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (aiState is AiItineraryUiState.Loading) "Planning with Gemini AI..."
                else "Generate Tide-Timed $duration Itinerary",
                fontWeight = FontWeight.Bold
            )
        }

        when (val current = aiState) {
            AiItineraryUiState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Pick your duration and style above, then tap Generate to build a live Chandipur + Panchalingeswar + Emami Jagannath + Remuna itinerary.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            AiItineraryUiState.Loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Calculating optimal tide & darshan sequence...", fontSize = 12.5.sp)
                }
            }
            is AiItineraryUiState.Error -> {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⚠️ ${current.message}",
                        color = Color(0xFFB91C1C),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            is AiItineraryUiState.Success -> {
                val plan = current.itinerary
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(plan.tripTitle, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                        if (plan.summary.isNotBlank()) Text(plan.summary, fontSize = 12.sp)
                        if (plan.tideTimingAdvice.isNotBlank()) {
                            Text("🌊 ${plan.tideTimingAdvice}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text("🍽️ ${plan.localFoodTip}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                plan.stops.forEach { stop ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${stop.dayLabel} • ${stop.timeWindow}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(stop.estimatedCostInr, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                            }
                            Text(stop.placeName, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            if (stop.highlightTip.isNotBlank()) Text(stop.highlightTip, fontSize = 12.sp)
                            if (stop.tideOrDarshanNote.isNotBlank()) {
                                Text("🕒 ${stop.tideOrDarshanNote}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChandipurSunsetPhotoSection(
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    val photo = state.photoPlan
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
            border = BorderStroke(1.dp, Color(0xFFFB923C)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color(0xFFEA580C))
                    Text(
                        text = if (isOdia) "📸 ଚାନ୍ଦିପୁର ସୂର୍ଯ୍ୟାସ୍ତ ଓ ଭଟ୍ଟା ଫଟୋଗ୍ରାଫି ପ୍ଲାନର୍"
                        else "📸 Chandipur Sunset & Tide Photography Planner",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.5.sp,
                        color = Color(0xFF9A3412)
                    )
                }
                Text(
                    text = if (isOdia) photo.overlapVerdictOd else photo.overlapVerdictEn,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFFC2410C)
                )
                Text(
                    text = "Golden-Hour + Low-Tide Overlap Score: ${photo.overlapScorePercent}%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF7C2D12)
                )
                LinearProgressIndicator(
                    progress = { (photo.overlapScorePercent / 100f).coerceIn(0f, 1f) },
                    color = Color(0xFFEA580C),
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🌅 Sunrise: ${photo.sunriseIst}", fontSize = 12.sp, color = Color(0xFF431407))
                    Text("🌇 Sunset: ${photo.sunsetIst}", fontSize = 12.sp, color = Color(0xFF431407))
                }
                Text("✨ Evening Golden Hour: ${photo.goldenHourEvening}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A3412))
                Text("🌌 Blue Hour Reflection: ${photo.blueHourEvening}", fontSize = 12.sp, color = Color(0xFF7C2D12))
                Text("🌊 Safe Seabed Walk: ${photo.nextLowTideWindow}", fontSize = 12.sp, color = Color(0xFF7C2D12))
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🎯 Reflection Composition Tip", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(photo.reflectionTip, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("⚙️ Recommended Exposure", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(photo.cameraSettingsTip, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
