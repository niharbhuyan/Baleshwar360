package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.AqiHourlyTrendPoint
import com.example.data.repository.OpenWeatherRepository
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AqiChartSeries(
    val label: String,
    val unit: String,
    val referenceValue: Double,
    val referenceLabel: String
) {
    AQI("AQI", "CPCB", 100.0, "100 Safe"),
    PM25("PM2.5", "µg/m³", 15.0, "15 WHO"),
    PM10("PM10", "µg/m³", 45.0, "45 WHO")
}

data class AqiTrendSummaryStats(
    val minValue: Double,
    val avgValue: Double,
    val maxValue: Double,
    val latestValue: Double,
    val deltaFromStart: Double,
    val trendDirection: String // "IMPROVING", "STABLE", "RISING"
)

/**
 * Pure, unit-testable math & fallback generator for [BalasoreAqi24hTrendRechartsCard].
 */
object BalasoreAqi24hChartHelper {

    fun valueForSeries(point: AqiHourlyTrendPoint, series: AqiChartSeries): Double = when (series) {
        AqiChartSeries.AQI -> point.aqiCpcb.toDouble()
        AqiChartSeries.PM25 -> point.pm25
        AqiChartSeries.PM10 -> point.pm10
    }

    fun computeStats(points: List<AqiHourlyTrendPoint>, series: AqiChartSeries): AqiTrendSummaryStats {
        if (points.isEmpty()) {
            return AqiTrendSummaryStats(0.0, 0.0, 0.0, 0.0, 0.0, "STABLE")
        }
        val values = points.map { valueForSeries(it, series) }
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 0.0
        val avgVal = values.average()
        val firstVal = values.first()
        val lastVal = values.last()
        val delta = lastVal - firstVal
        val threshold = if (series == AqiChartSeries.AQI) 4.0 else 2.0
        val direction = when {
            delta <= -threshold -> "IMPROVING"
            delta >= threshold -> "RISING"
            else -> "STABLE"
        }
        return AqiTrendSummaryStats(
            minValue = minVal,
            avgValue = avgVal,
            maxValue = maxVal,
            latestValue = lastVal,
            deltaFromStart = delta,
            trendDirection = direction
        )
    }

    fun computeYAxisDomain(
        points: List<AqiHourlyTrendPoint>,
        series: AqiChartSeries
    ): Pair<Double, Double> {
        val values = points.map { valueForSeries(it, series) }
        val rawMax = max(values.maxOrNull() ?: series.referenceValue, series.referenceValue * 1.15)
        val rawMin = (values.minOrNull() ?: 0.0).coerceAtLeast(0.0)
        val paddedMin = (rawMin * 0.78).coerceAtLeast(0.0)
        val paddedMax = (rawMax * 1.15).coerceAtLeast(paddedMin + 10.0)
        return paddedMin to paddedMax
    }

    /**
     * Generates a realistic 24-hour diurnal coastal curve anchored to the last known reading
     * strictly for offline display when live Open-Meteo historical data cannot be reached.
     */
    fun buildOfflineDiurnalSeries(
        anchorPm25: Double = 18.4,
        anchorPm10: Double = 36.2
    ): List<AqiHourlyTrendPoint> {
        val labelFmt = SimpleDateFormat("ha", Locale.US)
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
        val safePm25 = anchorPm25.coerceIn(6.0, 180.0)
        val safePm10 = anchorPm10.coerceIn(12.0, 320.0)
        val result = mutableListOf<AqiHourlyTrendPoint>()

        for (i in 23 downTo 0) {
            val cal = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, -i) }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            // Slight coastal morning/evening traffic peak, cleaner afternoon sea breeze
            val wave = 0.92 + 0.18 * sin(((hour - 4) / 24.0) * 2.0 * PI) +
                (if (hour in 7..10 || hour in 18..21) 0.12 else 0.0) -
                (if (hour in 12..16) 0.10 else 0.0)
            val pm25 = (safePm25 * wave).coerceAtLeast(4.0)
            val pm10 = (safePm10 * wave).coerceAtLeast(8.0)
            val aqi = BalasoreLiveAqiEstimator.computeIndiaCpcbAqi(pm25, pm10)
            result.add(
                AqiHourlyTrendPoint(
                    hourLabel = labelFmt.format(cal.time).replace("AM", "a").replace("PM", "p"),
                    isoTime = isoFmt.format(cal.time),
                    aqiCpcb = aqi,
                    pm25 = pm25,
                    pm10 = pm10,
                    isLive = false
                )
            )
        }
        return result
    }

    fun formatValue(value: Double, series: AqiChartSeries): String = when (series) {
        AqiChartSeries.AQI -> value.roundToInt().toString()
        AqiChartSeries.PM25, AqiChartSeries.PM10 -> String.format(Locale.US, "%.1f", value)
    }
}

private fun AqiChartSeries.accentColor(): Color = when (this) {
    AqiChartSeries.AQI -> EmeraldGreen
    AqiChartSeries.PM25 -> CoralOrange
    AqiChartSeries.PM10 -> OceanBlue
}

/**
 * Interactive 24-hour historical Air Quality Index (AQI) Recharts-style AreaChart card
 * for the Balasore Live Weather dashboard section. Fetches real past-24h hourly PM2.5,
 * PM10, and CPCB AQI data via Open-Meteo Air Quality API with tap/drag crosshair tooltip.
 */
@Composable
fun BalasoreAqi24hTrendRechartsCard(
    language: AppLanguage,
    refreshKey: Int = 0,
    onPointsUpdated: ((List<AqiHourlyTrendPoint>, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { OpenWeatherRepository(context) }
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia

    var points by remember { mutableStateOf(BalasoreAqi24hChartHelper.buildOfflineDiurnalSeries()) }
    var isLiveSeries by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedSeries by remember { mutableStateOf(AqiChartSeries.AQI) }
    var selectedPointIndex by remember { mutableIntStateOf(23) }

    val loadHistory: () -> Unit = remember(repository, onPointsUpdated) {
        {
            scope.launch {
                isLoading = true
                val fetched = repository.fetchAirQuality24hHistory().getOrNull()
                if (!fetched.isNullOrEmpty()) {
                    points = fetched
                    isLiveSeries = true
                    selectedPointIndex = fetched.lastIndex
                    onPointsUpdated?.invoke(fetched, true)
                } else {
                    val baseline = repository.createBaselineAirPollution().list.firstOrNull()?.components
                    val fallbackPts = BalasoreAqi24hChartHelper.buildOfflineDiurnalSeries(
                        anchorPm25 = baseline?.pm2_5 ?: 18.4,
                        anchorPm10 = baseline?.pm10 ?: 36.2
                    )
                    points = fallbackPts
                    isLiveSeries = false
                    selectedPointIndex = points.lastIndex
                    onPointsUpdated?.invoke(fallbackPts, false)
                }
                isLoading = false
            }
        }
    }

    LaunchedEffect(refreshKey) {
        loadHistory()
    }

    val safeSelectedIdx = selectedPointIndex.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val activePoint = points.getOrNull(safeSelectedIdx)
    val stats = remember(points, selectedSeries) {
        BalasoreAqi24hChartHelper.computeStats(points, selectedSeries)
    }
    val (yMin, yMax) = remember(points, selectedSeries) {
        BalasoreAqi24hChartHelper.computeYAxisDomain(points, selectedSeries)
    }

    val seriesAccent by animateColorAsState(
        targetValue = selectedSeries.accentColor(),
        animationSpec = tween(260),
        label = "aqi_24h_series_accent"
    )
    var sweepTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(selectedSeries, points.size, isLiveSeries) {
        sweepTrigger++
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (sweepTrigger >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "aqi_24h_reveal"
    )

    val spinTransition = rememberInfiniteTransition(label = "aqi_24h_refresh_spin")
    val refreshSpin by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isLoading) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aqi_24h_spin_deg"
    )

    val refreshInteraction = remember { MutableInteractionSource() }
    val colorScheme = MaterialTheme.colorScheme

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DashboardSpringSpecs.cardExpandSizeSpring())
            .testTag("balasore_aqi_24h_recharts_card"),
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
            // 1. Header with Recharts badge & Live Status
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
                        color = seriesAccent.copy(alpha = 0.14f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.Timeline,
                                contentDescription = "24-Hour AQI Trend",
                                tint = seriesAccent,
                                iconSize = 20.dp,
                                floatAmplitudeDp = 1.6f,
                                cycleDurationMs = 2300
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isOdia) "୨୪-ଘଣ୍ଟା AQI ଧାରା" else "24-Hour AQI Trend",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "Recharts",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isLiveSeries) {
                                if (isOdia) "● Open-Meteo ୨୪-ଘଣ୍ଟା ଲାଇଭ୍ ଇତିହାସ" else "● Live past-24h hourly history"
                            } else {
                                if (isOdia) "● ଅଫଲାଇନ୍ ଆନୁମାନିକ ଧାରା" else "● Offline diurnal baseline"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLiveSeries) EmeraldGreen else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { if (!isLoading) loadHistory() },
                    interactionSource = refreshInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .dashboardPressFeedback(refreshInteraction, pressedScale = 0.88f)
                        .testTag("aqi_24h_chart_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh 24-hour AQI history",
                        tint = seriesAccent,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(if (isLoading) refreshSpin else 0f)
                    )
                }
            }

            // 2. Series Selector Pills (AQI / PM2.5 / PM10)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AqiChartSeries.entries.forEach { series ->
                    val active = series == selectedSeries
                    val pillInteraction = remember(series) { MutableInteractionSource() }
                    val bgColor by animateColorAsState(
                        targetValue = if (active) series.accentColor() else colorScheme.surfaceContainerLow,
                        animationSpec = tween(200),
                        label = "aqi_series_bg_${series.name}"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (active) Color.White else colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "aqi_series_fg_${series.name}"
                    )
                    Surface(
                        onClick = { selectedSeries = series },
                        interactionSource = pillInteraction,
                        shape = RoundedCornerShape(999.dp),
                        color = bgColor,
                        border = BorderStroke(
                            1.dp,
                            if (active) series.accentColor() else colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .dashboardPressFeedback(pillInteraction, pressedScale = 0.92f)
                            .testTag("aqi_24h_series_tab_${series.name.lowercase()}")
                    ) {
                        Text(
                            text = series.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = fgColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // 3. Interactive Tooltip Readout Strip
            if (activePoint != null) {
                AnimatedContent(
                    targetState = Triple(activePoint.hourLabel, selectedSeries, safeSelectedIdx),
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                    label = "aqi_24h_tooltip"
                ) { _ ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = seriesAccent.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, seriesAccent.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("aqi_24h_selected_tooltip")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(seriesAccent)
                                )
                                Text(
                                    text = if (safeSelectedIdx == points.lastIndex) {
                                        if (isOdia) "ବର୍ତ୍ତମାନ (${activePoint.hourLabel})" else "Now (${activePoint.hourLabel})"
                                    } else {
                                        activePoint.hourLabel
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    ),
                                    color = colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "AQI ${activePoint.aqiCpcb} • PM2.5 ${String.format(Locale.US, "%.1f", activePoint.pm25)} • PM10 ${String.format(Locale.US, "%.0f", activePoint.pm10)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = seriesAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 4. Recharts-Style Smooth AreaChart Canvas with Dashed Grid, Reference Line & Crosshair
            val gridLineColor = colorScheme.outlineVariant.copy(alpha = 0.45f)
            val surfaceColor = colorScheme.surface
            val refLineColor = AmberGold.copy(alpha = 0.85f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .padding(top = 4.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Y-Axis Ticks
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .height(150.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = yMax.roundToInt().toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ((yMax + yMin) / 2.0).roundToInt().toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = yMin.roundToInt().toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .pointerInput(points.size) {
                                    detectTapGestures { offset ->
                                        if (points.size > 1 && size.width > 0) {
                                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedPointIndex = (ratio * (points.size - 1)).roundToInt()
                                        }
                                    }
                                }
                                .pointerInput(points.size) {
                                    detectHorizontalDragGestures { change, _ ->
                                        if (points.size > 1 && size.width > 0) {
                                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedPointIndex = (ratio * (points.size - 1)).roundToInt()
                                        }
                                    }
                                }
                                .testTag("aqi_24h_recharts_canvas")
                        ) {
                            val w = size.width
                            val h = size.height
                            val padTop = 10f
                            val padBottom = 10f
                            val plotH = (h - padTop - padBottom).coerceAtLeast(10f)
                            val span = (yMax - yMin).coerceAtLeast(1.0)

                            fun yFor(value: Double): Float {
                                val ratio = ((value - yMin) / span).toFloat().coerceIn(0f, 1f)
                                return padTop + plotH * (1f - ratio)
                            }

                            // Dashed horizontal CartesianGrid
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            listOf(0f, 0.5f, 1f).forEach { f ->
                                val gy = padTop + plotH * f
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(0f, gy),
                                    end = Offset(w, gy),
                                    strokeWidth = 1.2f,
                                    pathEffect = dashEffect
                                )
                            }

                            // Reference Threshold Line (CPCB 100 / WHO PM2.5 15 / WHO PM10 45)
                            if (selectedSeries.referenceValue in yMin..yMax) {
                                val ry = yFor(selectedSeries.referenceValue)
                                drawLine(
                                    color = refLineColor,
                                    start = Offset(0f, ry),
                                    end = Offset(w, ry),
                                    strokeWidth = 2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                                )
                            }

                            if (points.size >= 2) {
                                val coords = points.mapIndexed { idx, pt ->
                                    val x = (idx.toFloat() / (points.size - 1).toFloat()) * w
                                    val y = yFor(BalasoreAqi24hChartHelper.valueForSeries(pt, selectedSeries))
                                    Offset(x, y)
                                }

                                val linePath = Path().apply {
                                    moveTo(coords.first().x, coords.first().y)
                                    for (i in 1 until coords.size) {
                                        val prev = coords[i - 1]
                                        val curr = coords[i]
                                        val midX = (prev.x + curr.x) / 2f
                                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                    }
                                }
                                val areaPath = Path().apply {
                                    addPath(linePath)
                                    lineTo(coords.last().x, h)
                                    lineTo(coords.first().x, h)
                                    close()
                                }

                                clipRect(right = w * revealProgress.coerceIn(0.05f, 1f)) {
                                    drawPath(
                                        path = areaPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                seriesAccent.copy(alpha = 0.34f),
                                                seriesAccent.copy(alpha = 0.03f)
                                            ),
                                            startY = padTop,
                                            endY = h
                                        )
                                    )
                                    drawPath(
                                        path = linePath,
                                        color = seriesAccent,
                                        style = Stroke(
                                            width = 3.2.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }

                                // Crosshair vertical line & active dot
                                val activeCoord = coords[safeSelectedIdx.coerceIn(0, coords.lastIndex)]
                                drawLine(
                                    color = seriesAccent.copy(alpha = 0.5f),
                                    start = Offset(activeCoord.x, padTop),
                                    end = Offset(activeCoord.x, h),
                                    strokeWidth = 1.6f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                )
                                drawCircle(
                                    color = seriesAccent.copy(alpha = 0.25f),
                                    radius = 10.dp.toPx(),
                                    center = activeCoord
                                )
                                drawCircle(
                                    color = surfaceColor,
                                    radius = 6.dp.toPx(),
                                    center = activeCoord
                                )
                                drawCircle(
                                    color = seriesAccent,
                                    radius = 4.dp.toPx(),
                                    center = activeCoord
                                )
                            }
                        }

                        // X-Axis Hour Labels
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val tickIndices = if (points.size >= 5) {
                                listOf(0, points.size / 4, points.size / 2, (points.size * 3) / 4, points.lastIndex)
                            } else {
                                points.indices.toList()
                            }
                            tickIndices.distinct().forEach { idx ->
                                Text(
                                    text = if (idx == points.lastIndex) "Now" else points[idx].hourLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (idx == safeSelectedIdx) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (idx == safeSelectedIdx) seriesAccent else colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 5. Summary Stats Row (24h Low / Avg / Peak / Trend)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AqiStatCell(
                    label = if (isOdia) "ସର୍ବନିମ୍ନ" else "24h Low",
                    value = BalasoreAqi24hChartHelper.formatValue(stats.minValue, selectedSeries),
                    color = EmeraldGreen,
                    modifier = Modifier.weight(1f)
                )
                AqiStatCell(
                    label = if (isOdia) "ହାରାହାରି" else "24h Avg",
                    value = BalasoreAqi24hChartHelper.formatValue(stats.avgValue, selectedSeries),
                    color = OceanBlue,
                    modifier = Modifier.weight(1f)
                )
                AqiStatCell(
                    label = if (isOdia) "ସର୍ବାଧିକ" else "24h Peak",
                    value = BalasoreAqi24hChartHelper.formatValue(stats.maxValue, selectedSeries),
                    color = CoralOrange,
                    modifier = Modifier.weight(1f)
                )
                val (trendLabel, trendColor) = when (stats.trendDirection) {
                    "IMPROVING" -> (if (isOdia) "↓ ଉନ୍ନତି" else "↓ Better") to EmeraldGreen
                    "RISING" -> (if (isOdia) "↑ ବୃଦ୍ଧି" else "↑ Rising") to CoralOrange
                    else -> (if (isOdia) "→ ସ୍ଥିର" else "→ Steady") to AmberGold
                }
                AqiStatCell(
                    label = if (isOdia) "ଧାରା" else "Trend",
                    value = trendLabel,
                    color = trendColor,
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }
}

@Composable
private fun AqiStatCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
