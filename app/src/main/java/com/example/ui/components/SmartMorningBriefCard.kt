package com.example.ui.components

import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.sync.BalasorePulseProAutoEngine
import com.example.ui.theme.LocalAppTheme
import com.example.ui.viewmodel.UniqueFeatureSheetType
import kotlinx.coroutines.launch
import java.util.Locale

private data class PulseQuickLaunchChip(
    val sheetType: UniqueFeatureSheetType,
    val labelEn: String,
    val labelOd: String,
    val icon: ImageVector,
    val accent: Color
)

/**
 * Dashboard Smart Morning Brief (6:30 AM Audio & Digest Card) + Instant Launcher
 * for all 11 auto-updating Baleshwar 360 Pulse Pro features.
 */
@Composable
fun SmartMorningBriefCard(
    language: AppLanguage,
    onOpenFeatureSheet: (UniqueFeatureSheetType) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by BalasorePulseProAutoEngine.state.collectAsStateWithLifecycle()
    val isOdia = language == AppLanguage.ODIA
    val isDark = LocalAppTheme.current.isDark

    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    LaunchedEffect(Unit) {
        BalasorePulseProAutoEngine.refreshAll(context, forceNetwork = false)
    }

    DisposableEffect(context) {
        val engine = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
        ttsEngine = engine
        onDispose {
            runCatching {
                engine.stop()
                engine.shutdown()
            }
            ttsEngine = null
            isSpeaking = false
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "morning_brief_live_pulse")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "morning_brief_dot_alpha"
    )

    val pinnedBlock = remember(state.blocks, state.pinnedBlockId) {
        state.blocks.firstOrNull { it.id == state.pinnedBlockId } ?: state.blocks.first()
    }

    val quickChips = remember {
        listOf(
            PulseQuickLaunchChip(UniqueFeatureSheetType.SMART_MORNING_BRIEF, "Morning Brief", "ସକାଳ ବ୍ରିଫ୍", Icons.AutoMirrored.Filled.VolumeUp, Color(0xFF0284C7)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.TPNODL_FEEDER_TRACKER, "TPNODL Power", "ବିଦ୍ୟୁତ୍ ଖବର", Icons.Default.Bolt, Color(0xFFD97706)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.DAILY_BAZAAR_FISH_BOARD, "Bazaar & Fish", "ବଜାର ଓ ମାଛ", Icons.Default.Storefront, Color(0xFF059669)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.AI_BALASORE_TRIP_BUILDER, "AI Trip Plan", "AI ଭ୍ରମଣ", Icons.Default.AutoAwesome, Color(0xFF7C3AED)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.CHANDIPUR_PHOTO_PLANNER, "Sunset Photo", "ସୂର୍ଯ୍ୟାସ୍ତ ଫଟୋ", Icons.Default.CameraAlt, Color(0xFFEA580C)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.BALASORE_STREET_FOOD_TRAIL, "Food Trail", "ଖାଦ୍ୟ ପଥ", Icons.Default.Restaurant, Color(0xFFDC2626)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.LOCAL_JOBS_SKILL_ALERTS, "Local Jobs", "ଚାକିରି ସୂଚନା", Icons.Default.Work, Color(0xFF2563EB)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.LOST_FOUND_COMMUNITY_BOARD, "Community", "ସମାଜ ବୋର୍ଡ", Icons.Default.VolunteerActivism, Color(0xFFDB2777)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.BLOCK_GRAM_PANCHAYAT_TRACKER, "12 Blocks", "୧୨ ବ୍ଲକ୍", Icons.Default.LocationCity, Color(0xFF0D9488)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.EXPLORE_BALASORE_PASSPORT, "Passport", "ପାସପୋର୍ଟ", Icons.Default.Explore, Color(0xFF4F46E5)),
            PulseQuickLaunchChip(UniqueFeatureSheetType.OFFLINE_EMERGENCY_PACK, "Offline Pack", "ଅଫଲାଇନ୍ ପ୍ୟାକ୍", Icons.Default.CloudDownload, Color(0xFFB91C1C))
        )
    }

    val headerGradient = if (isDark) {
        Brush.linearGradient(listOf(Color(0xFF0F2942), Color(0xFF1E3A5F), Color(0xFF134E4A)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF0C4A6E), Color(0xFF0369A1), Color(0xFF0F766E)))
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF0F172A) else Color.White
        ),
        border = BorderStroke(
            1.dp,
            if (isDark) Color(0xFF38BDF8).copy(alpha = 0.28f) else Color(0xFFBAE6FD)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_morning_brief_dashboard_card")
    ) {
        Column {
            // Top Gradient Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerGradient)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF34D399).copy(alpha = liveDotAlpha))
                            )
                            Text(
                                text = if (isOdia) "୬:୩୦ ସକାଳ ସ୍ମାର୍ଟ ବ୍ରିଫ୍ • ଅଟୋ-ଅପଡେଟ୍"
                                else "6:30 AM SMART MORNING BRIEF • AUTO-SYNC",
                                color = Color(0xFFBAE6FD),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                scope.launch {
                                    BalasorePulseProAutoEngine.refreshAll(context, forceNetwork = true)
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("morning_brief_refresh_btn")
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Smart Brief",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) "ଆଜିର ବାଲେଶ୍ୱର ୪୫-ସେକେଣ୍ଡ ଅଡିଓ ବ୍ରିଫ୍"
                                else "Balasore Today in 45 Seconds",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isOdia) state.morningBrief.weatherLineOd
                                else state.morningBrief.weatherLineEn,
                                color = Color(0xFFE0F2FE),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = {
                                val engine = ttsEngine
                                if (isSpeaking) {
                                    runCatching { engine?.stop() }
                                    isSpeaking = false
                                } else if (engine != null && ttsReady) {
                                    runCatching {
                                        val targetLocale = if (isOdia) Locale.forLanguageTag("or-IN") else Locale.forLanguageTag("en-IN")
                                        val res = engine.setLanguage(targetLocale)
                                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                            engine.language = Locale.US
                                        }
                                        val script = if (isOdia) state.morningBrief.audioScriptOd
                                        else state.morningBrief.audioScriptEn
                                        engine.speak(script, TextToSpeech.QUEUE_FLUSH, null, "balasore_morning_brief")
                                        isSpeaking = true
                                    }
                                } else {
                                    onOpenFeatureSheet(UniqueFeatureSheetType.SMART_MORNING_BRIEF)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSpeaking) Color(0xFFEF4444) else Color(0xFFF59E0B),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("morning_brief_audio_play_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isSpeaking) "Stop audio brief" else "Play audio brief",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isSpeaking) {
                                        if (isOdia) "ବନ୍ଦ" else "Stop"
                                    } else {
                                        if (isOdia) "ଶୁଣନ୍ତୁ" else "Listen"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Key Brief Pills: Safe Walk Window + Pinned Home Block
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "🌊 ${state.morningBrief.safeWalkWindow}",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            onClick = { onOpenFeatureSheet(UniqueFeatureSheetType.BLOCK_GRAM_PANCHAYAT_TRACKER) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "📍 ${if (isOdia) pinnedBlock.nameOd else pinnedBlock.nameEn}",
                                color = Color(0xFFFEF08A),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Digest Preview + Auto-Sync Metadata
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = isSpeaking) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDark) Color(0xFF064E3B) else Color(0xFFECFDF5),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isOdia) "🔊 ଅଡିଓ ବ୍ରିଫ୍ ଚାଲିଛି... (ବାଲେଶ୍ୱର ୩୬୦ ଭଏସ୍)"
                            else "🔊 Playing 45s Balasore Morning Audio Brief...",
                            color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF047857),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                val topHeadline = if (isOdia) {
                    state.morningBrief.topHeadlinesOd.firstOrNull().orEmpty()
                } else {
                    state.morningBrief.topHeadlinesEn.firstOrNull().orEmpty()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDark) Color(0xFF1E293B) else Color(0xFFF8FAFC))
                        .clickable { onOpenFeatureSheet(UniqueFeatureSheetType.SMART_MORNING_BRIEF) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = topHeadline,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${state.lastUpdatedLabel} • ${state.heritageStamps.count { it.isCollected }}/${state.heritageStamps.size} Passport Stamps",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOdia) "ଖୋଲନ୍ତୁ →" else "Open →",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // 11-Feature Auto-Updated Quick-Launch Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickChips.forEach { chip ->
                        Surface(
                            onClick = { onOpenFeatureSheet(chip.sheetType) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) chip.accent.copy(alpha = 0.2f) else chip.accent.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, chip.accent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pulse_quick_chip_${chip.sheetType.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = chip.icon,
                                    contentDescription = chip.labelEn,
                                    tint = if (isDark) Color.White else chip.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isOdia) chip.labelOd else chip.labelEn,
                                    color = if (isDark) Color.White else chip.accent,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
