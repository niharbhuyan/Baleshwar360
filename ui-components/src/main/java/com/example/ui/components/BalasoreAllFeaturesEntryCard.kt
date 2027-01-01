package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SuiteTileData(
    val tab: BalasoreSuiteTab,
    val badgeText: String,
    val accentColor: Color
)

/**
 * Interactive 8-tile dashboard launcher for the auto-updating Baleshwar Smart Suite
 * (River Floods, Chandipur Seabed Walk, Odia Audio Brief, Heritage Walk, Mandi & Fish,
 * Trip Builder, Blood & Lost/Found, and Cyclone Preparedness Checklist).
 */
@Composable
fun BalasoreAllFeaturesEntryCard(
    language: AppLanguage,
    onOpenModule: (BalasoreSuiteTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val snapshot by BalasoreAllFeaturesAutoUpdateEngine.snapshot.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        BalasoreAllFeaturesAutoUpdateEngine.scheduleAutoUpdates(context)
        if (snapshot.lastSyncedAtMs == 0L) {
            BalasoreAllFeaturesAutoUpdateEngine.refreshAll(context, forceRefresh = false)
        }
    }

    val pulse = rememberInfiniteTransition(label = "suite_entry_pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "suite_entry_dot_scale"
    )

    val riverColor = when (snapshot.worstRiverStatus) {
        "DANGER" -> Color(0xFFDC2626)
        "WARNING" -> Color(0xFFEA580C)
        "WATCH" -> AmberGold
        else -> EmeraldGreen
    }
    val walkScoreText = snapshot.seabedWalk?.let { "${it.score}/100" } ?: "--/100"
    val tiles = listOf(
        SuiteTileData(BalasoreSuiteTab.RIVER_FLOOD, snapshot.worstRiverStatus, riverColor),
        SuiteTileData(BalasoreSuiteTab.SEABED_WALK, walkScoreText, OceanBlue),
        SuiteTileData(BalasoreSuiteTab.AUDIO_BRIEF, if (isOdia) "୬୦ ସେ. ରେଡି" else "60s Ready", Color(0xFF7C3AED)),
        SuiteTileData(BalasoreSuiteTab.HERITAGE_WALK, "${snapshot.heritageStops.size} Stops", AmberGold),
        SuiteTileData(BalasoreSuiteTab.MANDI_FISH, "${snapshot.mandiPrices.size} Rates", EmeraldGreen),
        SuiteTileData(BalasoreSuiteTab.TRIP_BUILDER, if (isOdia) "ଅଟୋ ରୁଟ୍" else "Auto Route", Color(0xFF0891B2)),
        SuiteTileData(
            BalasoreSuiteTab.BLOOD_LOST_FOUND,
            "${snapshot.openBloodAlertsCount} Blood",
            Color(0xFFE11D48)
        ),
        SuiteTileData(
            BalasoreSuiteTab.CYCLONE_KIT,
            snapshot.checklistProgressText,
            if (snapshot.activeWeatherAlertLevel in setOf("CYCLONE_ALERT", "WARNING", "CRITICAL")) {
                Color(0xFFDC2626)
            } else {
                Color(0xFF475569)
            }
        )
    )

    val syncedLabel = if (snapshot.lastSyncedAtMs > 0L) {
        runCatching {
            SimpleDateFormat("hh:mm a", Locale.US).format(Date(snapshot.lastSyncedAtMs))
        }.getOrDefault("Synced")
    } else {
        if (isOdia) "ସିଙ୍କ୍ ହେଉଛି..." else "Syncing..."
    }

    val colorScheme = MaterialTheme.colorScheme

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("all_features_smart_suite_entry_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(dotScale)
                                .clip(CircleShape)
                                .background(EmeraldGreen)
                        )
                        Text(
                            text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ ୬-ଘଣ୍ଟା ସିଙ୍କ୍ • $syncedLabel" else "AUTO-SYNC 6H • $syncedLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ସ୍ମାର୍ଟ ସୁଇଟ୍ (୮ ସେବା)" else "Balasore Smart Suite",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isOdia) {
                            "ବନ୍ୟା, ଚାନ୍ଦିପୁର ଚାଲ, ଅଡିଓ ଖବର, ମଣ୍ଡି, ରକ୍ତ ଓ ବାତ୍ୟା କିଟ୍"
                        } else {
                            "Floods, Seabed, Voice, Tours, Mandi, Trips, Blood & Safety"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        scope.launch {
                            BalasoreAllFeaturesAutoUpdateEngine.refreshAll(context, forceRefresh = true)
                        }
                    },
                    enabled = !snapshot.isSyncing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("all_features_suite_refresh_btn")
                ) {
                    if (snapshot.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isOdia) "ସମସ୍ତ ୮ ସେବା ରିଫ୍ରେସ୍ କରନ୍ତୁ" else "Refresh all 8 smart modules",
                            tint = colorScheme.primary
                        )
                    }
                }
            }

            // 2-column × 4-row interactive launcher grid
            tiles.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { tile ->
                        Surface(
                            onClick = { onOpenModule(tile.tab) },
                            shape = RoundedCornerShape(16.dp),
                            color = colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, tile.accentColor.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("suite_tile_${tile.tab.name.lowercase(Locale.US)}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = tile.tab.emoji, fontSize = 20.sp)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = tile.accentColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = tile.badgeText,
                                            color = tile.accentColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isOdia) tile.tab.labelOd else tile.tab.labelEn,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
