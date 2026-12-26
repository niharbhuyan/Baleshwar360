package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.maps.BaleshwarGeoBounds
import com.example.data.maps.BaleshwarRoadCategory
import com.example.data.maps.BaleshwarRoadMapDataSource
import com.example.data.maps.BaleshwarRoadMapHelper
import com.example.data.model.AppLanguage
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlin.math.roundToInt

/**
 * Compact, glanceable dashboard entry card for the dedicated Baleshwar Road Map.
 * Shows an animated schematic vector map of Baleshwar's highways, coastal drives,
 * and town arterials along with mapped corridor totals and one-tap launch.
 */
@Composable
fun BaleshwarRoadMapEntryCard(
    language: AppLanguage,
    onOpenRoadMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia
    val colorScheme = MaterialTheme.colorScheme
    val stats = remember { BaleshwarRoadMapHelper.computeNetworkStats() }
    val corridors = remember { BaleshwarRoadMapDataSource.ROAD_CORRIDORS }
    val junctions = remember { BaleshwarRoadMapDataSource.ROAD_JUNCTIONS }

    val pulseTransition = rememberInfiniteTransition(label = "road_map_preview_pulse")
    val nodePulse by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "road_map_node_pulse"
    )
    val dashPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 32f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "road_map_dash_phase"
    )

    val cardInteraction = remember { MutableInteractionSource() }
    val ctaInteraction = remember { MutableInteractionSource() }

    ElevatedCard(
        onClick = onOpenRoadMap,
        interactionSource = cardInteraction,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .dashboardPressFeedback(cardInteraction, pressedScale = 0.985f)
            .testTag("baleshwar_road_map_entry_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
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
                        shape = RoundedCornerShape(14.dp),
                        color = AmberGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.Route,
                                contentDescription = "Baleshwar Road Map",
                                tint = AmberGold,
                                iconSize = 22.dp,
                                floatAmplitudeDp = 2.0f
                            )
                        }
                    }

                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ସଡ଼କ ମାନଚିତ୍ର" else "Baleshwar Road Map",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOdia) {
                                "${stats.corridorCount} ମୁଖ୍ୟ ସଡ଼କ • ${stats.totalMappedKm.roundToInt()} କି.ମି. ନେଟୱାର୍କ"
                            } else {
                                "${stats.corridorCount} Highways & Drives • ${stats.totalMappedKm.roundToInt()} km Mapped"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EmeraldGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.30f))
                ) {
                    Text(
                        text = if (isOdia) "${stats.clearCount} ସୁଗମ" else "${stats.clearCount} Clear",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldGreen,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // 2. Dark Maritime Road Network Schematic Preview Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0B1528), Color(0xFF0F1E38), Color(0xFF122847))
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val minLat = BaleshwarGeoBounds.MIN_LAT - 0.02
                    val maxLat = BaleshwarGeoBounds.MAX_LAT + 0.10
                    val minLng = BaleshwarGeoBounds.MIN_LNG - 0.03
                    val maxLng = BaleshwarGeoBounds.MAX_LNG + 0.04

                    fun toPoint(lat: Double, lng: Double): Offset {
                        val x = (((lng - minLng) / (maxLng - minLng)) * w).toFloat()
                        val y = ((1.0 - (lat - minLat) / (maxLat - minLat)) * h).toFloat()
                        return Offset(x, y)
                    }

                    // Subtle grid
                    for (i in 1..4) {
                        val gx = (w / 5f) * i
                        val gy = (h / 5f) * i
                        drawLine(Color.White.copy(alpha = 0.05f), Offset(gx, 0f), Offset(gx, h), 1f)
                        drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, gy), Offset(w, gy), 1f)
                    }

                    // Coastline fill on East
                    val coast = listOf(21.68 to 87.48, 21.62 to 87.34, 21.53 to 87.12, 21.45 to 87.02, 21.33 to 86.88, 21.18 to 86.78)
                    val seaPath = Path()
                    val firstC = toPoint(coast.first().first, coast.first().second)
                    seaPath.moveTo(firstC.x, 0f)
                    seaPath.lineTo(firstC.x, firstC.y)
                    coast.drop(1).forEach { (la, ln) ->
                        val p = toPoint(la, ln)
                        seaPath.lineTo(p.x, p.y)
                    }
                    seaPath.lineTo(w, h)
                    seaPath.lineTo(w, 0f)
                    seaPath.close()
                    drawPath(seaPath, Color(0xFF0369A1).copy(alpha = 0.34f))

                    // Draw each corridor polyline
                    corridors.forEach { road ->
                        if (road.polylinePoints.size >= 2) {
                            val roadPath = Path()
                            road.polylinePoints.forEachIndexed { idx, (la, ln) ->
                                val pt = toPoint(la, ln)
                                if (idx == 0) roadPath.moveTo(pt.x, pt.y) else roadPath.lineTo(pt.x, pt.y)
                            }
                            val strokeW = when (road.category) {
                                BaleshwarRoadCategory.NATIONAL_HIGHWAY -> 5.2f
                                BaleshwarRoadCategory.STATE_HIGHWAY -> 3.8f
                                else -> 2.8f
                            }
                            drawPath(
                                path = roadPath,
                                color = Color(road.colorHex).copy(alpha = 0.90f),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            if (road.code == "NH-16") {
                                drawPath(
                                    path = roadPath,
                                    color = Color.White.copy(alpha = 0.55f),
                                    style = Stroke(
                                        width = 1.6f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), dashPhase)
                                    )
                                )
                            }
                        }
                    }

                    // Key Junction Dots
                    junctions.forEachIndexed { idx, jnc ->
                        val pt = toPoint(jnc.latitude, jnc.longitude)
                        val isMajor = idx < 3
                        if (isMajor) {
                            drawCircle(
                                color = Color(0xFF38BDF8).copy(alpha = 0.25f),
                                radius = 7.dp.toPx() * nodePulse,
                                center = pt
                            )
                        }
                        drawCircle(color = Color.White, radius = if (isMajor) 4.2.dp.toPx() else 2.8.dp.toPx(), center = pt)
                        drawCircle(
                            color = if (isMajor) AmberGold else OceanBlue,
                            radius = if (isMajor) 2.6.dp.toPx() else 1.8.dp.toPx(),
                            center = pt
                        )
                    }
                }

                // Floating Highway Badges Overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoadShieldPill("NH-16", AmberGold)
                    RoadShieldPill("NH-18", Color(0xFFD97706))
                    RoadShieldPill("SH-57", EmeraldGreen)
                    RoadShieldPill("SH-19", Color(0xFF06B6D4))
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.52f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${stats.junctionCount} Junctions • Live OSM + Offline",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. Quick Highlight Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BaleshwarRoadCategory.entries
                    .filter { it != BaleshwarRoadCategory.ALL }
                    .forEach { cat ->
                        val count = corridors.count { it.category == cat }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(cat.colorHex).copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, Color(cat.colorHex).copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = "${cat.label(language)} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(cat.colorHex),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
            }

            // 4. Primary Launch CTA
            Button(
                onClick = onOpenRoadMap,
                interactionSource = ctaInteraction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OceanBlueDark,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .dashboardPressFeedback(ctaInteraction, pressedScale = 0.96f)
                    .testTag("open_baleshwar_road_map_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ସଡ଼କ ମାନଚିତ୍ର ଖୋଲନ୍ତୁ" else "Open Baleshwar Road Map",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun RoadShieldPill(code: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
