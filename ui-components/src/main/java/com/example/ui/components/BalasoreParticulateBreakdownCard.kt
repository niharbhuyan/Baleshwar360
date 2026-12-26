package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.AqiHourlyTrendPoint
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class ParticulateBreakdownSummary(
    val pm25Current: Double,
    val pm10Current: Double,
    val pm25Avg24h: Double,
    val pm10Avg24h: Double,
    val pm25Peak24h: Double,
    val pm10Peak24h: Double,
    val pm25SharePercent: Int,
    val pm10SharePercent: Int,
    val fineToCoarseRatio: Double,
    val pm25WhoMultiplier: Double,
    val pm10WhoMultiplier: Double,
    val pm25CpcbFraction: Float,
    val pm10CpcbFraction: Float,
    val dominantLabel: String
)

/**
 * Pure, unit-testable calculator for PM2.5 and PM10 particulate matter breakdown metrics.
 */
object BalasoreParticulateBreakdownHelper {
    const val WHO_PM25_24H_LIMIT = 15.0
    const val WHO_PM10_24H_LIMIT = 45.0
    const val CPCB_PM25_24H_LIMIT = 60.0
    const val CPCB_PM10_24H_LIMIT = 100.0

    fun summarize(
        points: List<AqiHourlyTrendPoint>,
        overridePm25: Double? = null,
        overridePm10: Double? = null
    ): ParticulateBreakdownSummary {
        val lastPt = points.lastOrNull()
        val pm25Curr = (overridePm25 ?: lastPt?.pm25 ?: 0.0).coerceAtLeast(0.0)
        val pm10Curr = (overridePm10 ?: lastPt?.pm10 ?: 0.0).coerceAtLeast(0.0)

        val pm25Values = if (points.isNotEmpty()) points.map { it.pm25.coerceAtLeast(0.0) } else listOf(pm25Curr)
        val pm10Values = if (points.isNotEmpty()) points.map { it.pm10.coerceAtLeast(0.0) } else listOf(pm10Curr)

        val pm25Avg = pm25Values.average()
        val pm10Avg = pm10Values.average()
        val pm25Peak = max(pm25Values.maxOrNull() ?: 0.0, pm25Curr)
        val pm10Peak = max(pm10Values.maxOrNull() ?: 0.0, pm10Curr)

        val totalMass = (pm25Curr + pm10Curr).coerceAtLeast(0.001)
        val pm25Share = ((pm25Curr / totalMass) * 100.0).roundToInt().coerceIn(0, 100)
        val pm10Share = (100 - pm25Share).coerceIn(0, 100)
        val ratio = if (pm10Curr > 0.01) (pm25Curr / pm10Curr).coerceIn(0.0, 1.0) else 0.0

        val pm25WhoMult = pm25Curr / WHO_PM25_24H_LIMIT
        val pm10WhoMult = pm10Curr / WHO_PM10_24H_LIMIT

        val dominant = when {
            pm25WhoMult >= pm10WhoMult + 0.15 -> "PM2.5"
            pm10WhoMult >= pm25WhoMult + 0.15 -> "PM10"
            else -> "Balanced"
        }

        return ParticulateBreakdownSummary(
            pm25Current = pm25Curr,
            pm10Current = pm10Curr,
            pm25Avg24h = pm25Avg,
            pm10Avg24h = pm10Avg,
            pm25Peak24h = pm25Peak,
            pm10Peak24h = pm10Peak,
            pm25SharePercent = pm25Share,
            pm10SharePercent = pm10Share,
            fineToCoarseRatio = ratio,
            pm25WhoMultiplier = pm25WhoMult,
            pm10WhoMultiplier = pm10WhoMult,
            pm25CpcbFraction = (pm25Curr / CPCB_PM25_24H_LIMIT).toFloat().coerceIn(0.04f, 1f),
            pm10CpcbFraction = (pm10Curr / CPCB_PM10_24H_LIMIT).toFloat().coerceIn(0.04f, 1f),
            dominantLabel = dominant
        )
    }

    fun formatUg(value: Double): String = String.format(Locale.US, "%.1f", value)
}

/**
 * Paired responsive layout presenting the 24-hour AQI Recharts AreaChart alongside the
 * PM2.5 / PM10 particulate matter breakdown summary card. Side-by-side on wide screens
 * (`>= 600.dp`) and cleanly stacked on compact phones, sharing a single live Open-Meteo fetch.
 */
@Composable
fun BalasoreAqiTrendAndParticulateSection(
    language: AppLanguage,
    refreshKey: Int = 0,
    chartTestTag: String = "aqi_24h_recharts_card",
    breakdownTestTag: String = "particulate_breakdown_summary_card",
    modifier: Modifier = Modifier
) {
    var sharedPoints by remember { mutableStateOf(BalasoreAqi24hChartHelper.buildOfflineDiurnalSeries()) }
    var sharedIsLive by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 600.dp
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                BalasoreAqi24hTrendRechartsCard(
                    language = language,
                    refreshKey = refreshKey,
                    onPointsUpdated = { pts, live ->
                        sharedPoints = pts
                        sharedIsLive = live
                    },
                    modifier = Modifier
                        .weight(1.45f)
                        .testTag(chartTestTag)
                )
                BalasoreParticulateBreakdownCard(
                    points = sharedPoints,
                    isLive = sharedIsLive,
                    language = language,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(breakdownTestTag)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BalasoreAqi24hTrendRechartsCard(
                    language = language,
                    refreshKey = refreshKey,
                    onPointsUpdated = { pts, live ->
                        sharedPoints = pts
                        sharedIsLive = live
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(chartTestTag)
                )
                BalasoreParticulateBreakdownCard(
                    points = sharedPoints,
                    isLive = sharedIsLive,
                    language = language,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(breakdownTestTag)
                )
            }
        }
    }
}

/**
 * Summary card displaying Fine (PM2.5) and Coarse (PM10) particulate matter breakdown,
 * composition donut chart, WHO 24h guideline comparison, and India CPCB limit progress bars.
 */
@Composable
fun BalasoreParticulateBreakdownCard(
    points: List<AqiHourlyTrendPoint>,
    isLive: Boolean,
    language: AppLanguage,
    overridePm25: Double? = null,
    overridePm10: Double? = null,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia
    val colorScheme = MaterialTheme.colorScheme
    val summary = remember(points, overridePm25, overridePm10) {
        BalasoreParticulateBreakdownHelper.summarize(points, overridePm25, overridePm10)
    }

    val pm25Sweep by animateFloatAsState(
        targetValue = (summary.pm25SharePercent / 100f) * 360f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "pm25_donut_sweep"
    )
    val pm25BarProgress by animateFloatAsState(
        targetValue = summary.pm25CpcbFraction,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "pm25_cpcb_bar"
    )
    val pm10BarProgress by animateFloatAsState(
        targetValue = summary.pm10CpcbFraction,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "pm10_cpcb_bar"
    )

    val dominantAccent by animateColorAsState(
        targetValue = when (summary.dominantLabel) {
            "PM2.5" -> CoralOrange
            "PM10" -> OceanBlue
            else -> EmeraldGreen
        },
        animationSpec = tween(260),
        label = "pm_dominant_accent"
    )

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("balasore_particulate_breakdown_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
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
                        shape = RoundedCornerShape(12.dp),
                        color = CoralOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CoralOrange.copy(alpha = 0.30f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.Air,
                                contentDescription = "Particulate Matter Breakdown",
                                tint = CoralOrange,
                                iconSize = 20.dp,
                                floatAmplitudeDp = 1.8f
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isOdia) "କଣିକା ବିଭାଜନ (PM)" else "PM2.5 & PM10 Breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isLive) {
                                if (isOdia) "ଲାଇଭ୍ ୨୪-ଘଣ୍ଟା ସାରାଂଶ" else "Live 24h mass composition"
                            } else {
                                if (isOdia) "ଅଫଲାଇନ୍ ବେସଲାଇନ୍" else "Cached baseline composition"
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
                    color = dominantAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, dominantAccent.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = if (summary.dominantLabel == "Balanced") {
                            if (isOdia) "ସନ୍ତୁଳିତ" else "Balanced"
                        } else {
                            "${summary.dominantLabel} Lead"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = dominantAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 2. Composition Donut + Share Summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Canvas(modifier = Modifier.size(72.dp)) {
                            val strokeW = 9.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            val topLeft = Offset(inset, inset)
                            // Coarse PM10 full ring base
                            drawArc(
                                color = OceanBlue,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                            )
                            // Fine PM2.5 slice overlay
                            drawArc(
                                color = CoralOrange,
                                startAngle = -90f,
                                sweepAngle = pm25Sweep.coerceIn(0f, 360f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = String.format(Locale.US, "%.2f", summary.fineToCoarseRatio),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "PM ratio",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ParticulateShareLegendRow(
                            dotColor = CoralOrange,
                            label = if (isOdia) "PM2.5 ସୂକ୍ଷ୍ମ କଣିକା" else "PM2.5 Fine",
                            percent = summary.pm25SharePercent
                        )
                        ParticulateShareLegendRow(
                            dotColor = OceanBlue,
                            label = if (isOdia) "PM10 ସ୍ଥୂଳ କଣିକା" else "PM10 Coarse",
                            percent = summary.pm10SharePercent
                        )
                        Text(
                            text = if (isOdia) {
                                "ମୋଟ କଣିକା ଭାର: ${BalasoreParticulateBreakdownHelper.formatUg(summary.pm25Current + summary.pm10Current)} µg/m³"
                            } else {
                                "Total PM Load: ${BalasoreParticulateBreakdownHelper.formatUg(summary.pm25Current + summary.pm10Current)} µg/m³"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3. Detailed PM2.5 & PM10 Metric Rows
            ParticulateMetricRow(
                title = if (isOdia) "PM2.5 (ସୂକ୍ଷ୍ମ)" else "PM2.5 (Fine ≤2.5µm)",
                currentUg = summary.pm25Current,
                avg24hUg = summary.pm25Avg24h,
                peak24hUg = summary.pm25Peak24h,
                whoLimit = BalasoreParticulateBreakdownHelper.WHO_PM25_24H_LIMIT,
                cpcbLimit = BalasoreParticulateBreakdownHelper.CPCB_PM25_24H_LIMIT,
                progress = pm25BarProgress,
                accentColor = CoralOrange,
                isOdia = isOdia
            )

            ParticulateMetricRow(
                title = if (isOdia) "PM10 (ସ୍ଥୂଳ)" else "PM10 (Coarse ≤10µm)",
                currentUg = summary.pm10Current,
                avg24hUg = summary.pm10Avg24h,
                peak24hUg = summary.pm10Peak24h,
                whoLimit = BalasoreParticulateBreakdownHelper.WHO_PM10_24H_LIMIT,
                cpcbLimit = BalasoreParticulateBreakdownHelper.CPCB_PM10_24H_LIMIT,
                progress = pm10BarProgress,
                accentColor = OceanBlue,
                isOdia = isOdia
            )

            // 4. Compact Health Interpretation Note
            val adviceColor = when {
                summary.pm25Current > BalasoreParticulateBreakdownHelper.CPCB_PM25_24H_LIMIT ||
                    summary.pm10Current > BalasoreParticulateBreakdownHelper.CPCB_PM10_24H_LIMIT -> Color(0xFFDC2626)
                summary.pm25Current > BalasoreParticulateBreakdownHelper.WHO_PM25_24H_LIMIT -> AmberGold
                else -> EmeraldGreen
            }
            val adviceText = when {
                summary.pm25Current > BalasoreParticulateBreakdownHelper.CPCB_PM25_24H_LIMIT ->
                    if (isOdia) "ସୂକ୍ଷ୍ମ PM2.5 CPCB ସୀମା ଅତିକ୍ରମ କରିଛି। ବାହାରେ N95 ମାସ୍କ ପିନ୍ଧନ୍ତୁ।"
                    else "Fine PM2.5 exceeds India CPCB 24h safe limit. Consider an N95 mask outdoors."
                summary.pm25Current > BalasoreParticulateBreakdownHelper.WHO_PM25_24H_LIMIT ->
                    if (isOdia) "PM2.5 ସୁରକ୍ଷିତ CPCB ସୀମାରେ ଅଛି, କିନ୍ତୁ WHO ସ୍ତରଠାରୁ ଅଧିକ।"
                    else "PM2.5 is within CPCB safe limit, slightly above WHO 24h guideline."
                else ->
                    if (isOdia) "PM2.5 ଓ PM10 ଉଭୟ WHO ଏବଂ CPCB ସୁରକ୍ଷିତ ସ୍ତର ଭିତରେ ଅଛନ୍ତି।"
                    else "Both PM2.5 and PM10 are well within WHO and CPCB safe guidelines."
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = adviceColor.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, adviceColor.copy(alpha = 0.24f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = adviceColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = adviceText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ParticulateShareLegendRow(
    dotColor: Color,
    label: String,
    percent: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = dotColor
        )
    }
}

@Composable
private fun ParticulateMetricRow(
    title: String,
    currentUg: Double,
    avg24hUg: Double,
    peak24hUg: Double,
    whoLimit: Double,
    cpcbLimit: Double,
    progress: Float,
    accentColor: Color,
    isOdia: Boolean
) {
    val withinWho = currentUg <= whoLimit
    val statusColor = when {
        currentUg > cpcbLimit -> Color(0xFFDC2626)
        withinWho -> EmeraldGreen
        else -> AmberGold
    }
    val statusText = when {
        currentUg > cpcbLimit -> if (isOdia) "CPCB+" else "Above CPCB"
        withinWho -> if (isOdia) "WHO ସୁରକ୍ଷିତ" else "WHO Safe"
        else -> String.format(Locale.US, "%.1fx WHO", currentUg / whoLimit)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = BalasoreParticulateBreakdownHelper.formatUg(currentUg),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accentColor
                    )
                    Text(
                        text = "µg/m³",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Text(
                    text = "Avg ${BalasoreParticulateBreakdownHelper.formatUg(avg24hUg)} • Peak ${BalasoreParticulateBreakdownHelper.formatUg(peak24hUg)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = if (currentUg > cpcbLimit) Color(0xFFDC2626) else accentColor,
                trackColor = accentColor.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "WHO ${whoLimit.toInt()} µg/m³",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "CPCB ${cpcbLimit.toInt()} µg/m³",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
