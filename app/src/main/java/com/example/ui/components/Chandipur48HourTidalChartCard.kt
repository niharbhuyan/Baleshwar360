package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Waves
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.service.Chandipur48HourTideEngine
import com.example.data.service.Chandipur48HourTideForecast
import com.example.data.service.ChandipurTidePeak
import com.example.data.service.ChandipurTidePoint
import com.example.data.service.TidePeakType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose 48-Hour Chandipur Tidal Peak Visualization Chart.
 * Renders a Recharts/D3-style smooth cubic-Bezier area curve with:
 * - Explicit High Tide (▲) and Low Tide (▼) peak markers across 48 hours
 * - Safe Seabed Walk Zone shading (<= 1.35 m)
 * - Touch-tap & drag crosshair scrubbing with live tooltip (height, recession km, wave m, IST time)
 * - 48H / 24H window toggle & tappable High/Low Peak quick-jump cards
 */
@Composable
fun Chandipur48HourTidalChartCard(
    language: AppLanguage = LocalAppLanguage.current.currentLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia

    var forecast by remember {
        mutableStateOf(Chandipur48HourTideEngine.compute48HourForecast())
    }
    var isRefreshing by remember { mutableStateOf(false) }
    var showFull48Hours by remember { mutableStateOf(true) }
    var selectedPointIndex by remember { mutableIntStateOf(0) }
    var animateChart by remember { mutableStateOf(false) }

    val drawProgress by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0f,
        animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
        label = "chandipur_48h_tide_progress"
    )
    val cardEntranceAlpha by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "chandipur_48h_tide_entrance_alpha"
    )
    val cardEntranceScale by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_48h_tide_entrance_scale"
    )
    val plotEntranceAlpha by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0f,
        animationSpec = tween(durationMillis = 580, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "chandipur_48h_plot_entrance_alpha"
    )
    val plotEntranceScale by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_48h_plot_entrance_scale"
    )

    // Load live Open-Meteo marine enrichment on mount + auto-refresh every 15 minutes
    LaunchedEffect(Unit) {
        animateChart = true
        isRefreshing = true
        forecast = Chandipur48HourTideEngine.fetchLive48HourForecast(context, forceNetwork = true)
        isRefreshing = false
        while (true) {
            delay(15L * 60L * 1000L)
            forecast = Chandipur48HourTideEngine.fetchLive48HourForecast(context, forceNetwork = true)
        }
    }

    val visiblePoints = remember(forecast, showFull48Hours) {
        if (showFull48Hours) forecast.points else forecast.points.take(49) // 0..24h
    }
    val visiblePeaks = remember(forecast, showFull48Hours) {
        val maxIdx = visiblePoints.lastIndex
        forecast.peaks.filter { it.pointIndex <= maxIdx }
    }
    val safeSelectedIndex = selectedPointIndex.coerceIn(0, (visiblePoints.lastIndex).coerceAtLeast(0))
    val activePoint: ChandipurTidePoint? = visiblePoints.getOrNull(safeSelectedIndex)

    val highPeakColor = MaterialTheme.colorScheme.error
    val lowPeakColor = EmeraldGreen
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val safeBandColor = EmeraldGreen.copy(alpha = 0.11f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = cardEntranceAlpha
                scaleX = cardEntranceScale
                scaleY = cardEntranceScale
            }
            .testTag("chandipur_48h_tidal_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + 24H/48H Window Toggle + Refresh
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(OceanBlueDark, OceanBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Waves,
                            contentDescription = "Chandipur 48-Hour Tidal Chart",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isOdia) "ଚାନ୍ଦିପୁର ୪୮-ଘଣ୍ଟିଆ ଜୁଆର ଗ୍ରାଫ୍" else "Chandipur 48-Hour Tidal Curve",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (isOdia) forecast.lunarPhaseOdia else forecast.lunarPhaseEn} • Coeff ${forecast.tidalCoefficient}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OceanBlue,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        scope.launch {
                            isRefreshing = true
                            forecast = Chandipur48HourTideEngine.fetchLive48HourForecast(context, forceNetwork = true)
                            isRefreshing = false
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chandipur_48h_tide_refresh_btn")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh 48h Tide Forecast",
                            tint = OceanBlue
                        )
                    }
                }
            }

            // Window Switcher (48H / 24H) + Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TideLegendDot(color = highPeakColor, label = if (isOdia) "ଉଚ୍ଚ ଜୁଆର ▲" else "High Peak")
                    TideLegendDot(color = lowPeakColor, label = if (isOdia) "ଭଟ୍ଟା ▼" else "Low Peak")
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf(false to "24H", true to "48H").forEach { (is48, label) ->
                            val active = showFull48Hours == is48
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) OceanBlue else Color.Transparent,
                                modifier = Modifier
                                    .clickable {
                                        showFull48Hours = is48
                                        if (!is48 && selectedPointIndex > 48) {
                                            selectedPointIndex = 0
                                        }
                                    }
                                    .testTag("chandipur_tide_range_$label")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recharts-style Interactive Floating Readout Tooltip for Scrubbed Point
            if (activePoint != null) {
                TidalScrubTooltipBar(
                    point = activePoint,
                    isOdia = isOdia,
                    highPeakColor = highPeakColor
                )
            }

            // Interactive Native Canvas Spline Area Chart (D3 / Recharts Aesthetic)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .graphicsLayer {
                        alpha = plotEntranceAlpha
                        scaleX = plotEntranceScale
                        scaleY = plotEntranceScale
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(top = 12.dp, bottom = 6.dp, start = 8.dp, end = 12.dp)
                    .testTag("chandipur_48h_tide_canvas_container")
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Y-Axis Height Labels (5.0m down to 0.0m)
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .height(172.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("5.0m", "3.8m", "2.5m", "1.3m", "0.0m").forEach { yLabel ->
                            Text(
                                text = yLabel,
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Plot Area with Touch-Tap + Drag Scrubbing
                    Column(modifier = Modifier.weight(1f)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(172.dp)
                                .pointerInput(visiblePoints) {
                                    detectTapGestures { offset ->
                                        if (visiblePoints.size > 1 && size.width > 0) {
                                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedPointIndex = (ratio * visiblePoints.lastIndex).roundToInt()
                                        }
                                    }
                                }
                                .pointerInput(visiblePoints) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        if (visiblePoints.size > 1 && size.width > 0) {
                                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedPointIndex = (ratio * visiblePoints.lastIndex).roundToInt()
                                        }
                                    }
                                }
                                .testTag("chandipur_48h_tide_canvas")
                        ) {
                            if (visiblePoints.size < 2) return@Canvas
                            val plotW = size.width
                            val plotH = size.height
                            val maxY = 5.0
                            val padTop = 10f
                            val padBottom = 10f
                            val usableH = (plotH - padTop - padBottom).coerceAtLeast(1f)

                            fun xFor(idx: Int): Float =
                                (idx.toFloat() / visiblePoints.lastIndex.toFloat()) * plotW

                            fun yFor(heightM: Double): Float {
                                val norm = (heightM / maxY).coerceIn(0.0, 1.0)
                                return padTop + usableH * (1f - norm.toFloat())
                            }

                            // 1. Safe Seabed Walk Zone shaded band (0m .. 1.35m)
                            val safeY = yFor(Chandipur48HourTideEngine.SAFE_WALK_THRESHOLD_METERS)
                            drawRect(
                                color = safeBandColor,
                                topLeft = Offset(0f, safeY),
                                size = Size(plotW, plotH - safeY)
                            )

                            // 2. Horizontal dashed reference gridlines
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            listOf(0.0, 1.25, 2.5, 3.75, 5.0).forEach { level ->
                                val y = yFor(level)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(plotW, y),
                                    strokeWidth = 1f,
                                    pathEffect = dashEffect
                                )
                            }

                            // Safe walk dashed threshold line
                            drawLine(
                                color = EmeraldGreen.copy(alpha = 0.65f),
                                start = Offset(0f, safeY),
                                end = Offset(plotW, safeY),
                                strokeWidth = 1.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                            )

                            // 3. Build Smooth Cubic Bezier Spline Path
                            val renderedCount = ((visiblePoints.size - 1) * drawProgress).roundToInt()
                                .coerceIn(1, visiblePoints.lastIndex)

                            val strokePath = Path()
                            val fillPath = Path()

                            val firstX = xFor(0)
                            val firstY = yFor(visiblePoints[0].tideHeightMeters)
                            strokePath.moveTo(firstX, firstY)
                            fillPath.moveTo(firstX, plotH)
                            fillPath.lineTo(firstX, firstY)

                            for (i in 0 until renderedCount) {
                                val x0 = xFor(i)
                                val y0 = yFor(visiblePoints[i].tideHeightMeters)
                                val x1 = xFor(i + 1)
                                val y1 = yFor(visiblePoints[i + 1].tideHeightMeters)
                                val midX = (x0 + x1) / 2f
                                strokePath.cubicTo(midX, y0, midX, y1, x1, y1)
                                fillPath.cubicTo(midX, y0, midX, y1, x1, y1)
                            }

                            val endX = xFor(renderedCount)
                            fillPath.lineTo(endX, plotH)
                            fillPath.close()

                            // Area Gradient Fill
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        OceanBlue.copy(alpha = 0.42f),
                                        OceanBlue.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    startY = padTop,
                                    endY = plotH
                                )
                            )

                            // Crisp Spline Curve
                            drawPath(
                                path = strokePath,
                                color = OceanBlue,
                                style = Stroke(
                                    width = 3.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            // 4. Vertical "NOW" indicator at t = 0h
                            drawLine(
                                color = AmberGold.copy(alpha = 0.85f),
                                start = Offset(firstX + 1.5f, padTop),
                                end = Offset(firstX + 1.5f, plotH),
                                strokeWidth = 2f
                            )

                            // 5. Explicit High Tide (▲) and Low Tide (▼) Peak Markers
                            visiblePeaks.forEach { peak ->
                                if (peak.pointIndex <= renderedCount) {
                                    val px = xFor(peak.pointIndex)
                                    val py = yFor(peak.tideHeightMeters)
                                    val isHigh = peak.peakType == TidePeakType.HIGH_TIDE
                                    val markerColor = if (isHigh) highPeakColor else lowPeakColor

                                    drawCircle(
                                        color = markerColor.copy(alpha = 0.22f),
                                        radius = 10.dp.toPx(),
                                        center = Offset(px, py)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 5.5.dp.toPx(),
                                        center = Offset(px, py)
                                    )
                                    drawCircle(
                                        color = markerColor,
                                        radius = 4.dp.toPx(),
                                        center = Offset(px, py)
                                    )
                                }
                            }

                            // 6. Active Scrubbed Crosshair & Highlight Ring
                            if (safeSelectedIndex <= renderedCount) {
                                val sx = xFor(safeSelectedIndex)
                                val sy = yFor(visiblePoints[safeSelectedIndex].tideHeightMeters)
                                drawLine(
                                    color = OceanBlueDark.copy(alpha = 0.7f),
                                    start = Offset(sx, padTop),
                                    end = Offset(sx, plotH),
                                    strokeWidth = 1.6f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                )
                                drawCircle(
                                    color = OceanBlue.copy(alpha = 0.28f),
                                    radius = 12.dp.toPx(),
                                    center = Offset(sx, sy)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 6.dp.toPx(),
                                    center = Offset(sx, sy)
                                )
                                drawCircle(
                                    color = OceanBlueDark,
                                    radius = 4.dp.toPx(),
                                    center = Offset(sx, sy)
                                )
                            }
                        }

                        // X-Axis Time Ticks
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val ticks = if (showFull48Hours) {
                                listOf("Now", "+12h", "+24h", "+36h", "+48h")
                            } else {
                                listOf("Now", "+6h", "+12h", "+18h", "+24h")
                            }
                            ticks.forEach { t ->
                                Text(
                                    text = t,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (t == "Now") FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (t == "Now") OceanBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming High & Low Tide Peaks Quick-Jump Rail
            Text(
                text = if (isOdia) "ଆଗାମୀ ୪୮ ଘଣ୍ଟାର ଉଚ୍ଚ ଓ ନିମ୍ନ ଜୁଆର ଶିଖର (ଟ୍ୟାପ୍ କରନ୍ତୁ)"
                else "Upcoming High & Low Tide Peaks (Tap to inspect)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("chandipur_48h_peaks_rail")
            ) {
                itemsIndexed(visiblePeaks, key = { _, peak -> "${peak.peakType}_${peak.pointIndex}" }) { idx, peak ->
                    TidePeakQuickChip(
                        peak = peak,
                        isSelected = peak.pointIndex == safeSelectedIndex,
                        isOdia = isOdia,
                        highPeakColor = highPeakColor,
                        staggerIndex = idx,
                        onClick = { selectedPointIndex = peak.pointIndex }
                    )
                }
            }

            // Footer telemetry attribution
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isOdia) "ସବୁଜ ଅଞ୍ଚଳ (<1.35m) = ସୁରକ୍ଷିତ ସମୁଦ୍ର ଶଯ୍ୟା ଭ୍ରମଣ"
                    else "Shaded green band (<1.35m) = Safe seabed walk zone",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGreen,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = forecast.sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TideLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TidalScrubTooltipBar(
    point: ChandipurTidePoint,
    isOdia: Boolean,
    highPeakColor: Color
) {
    val statusColor = when {
        point.peakType == TidePeakType.HIGH_TIDE -> highPeakColor
        point.isSafeWalkWindow -> EmeraldGreen
        else -> OceanBlue
    }
    val statusText = when {
        point.peakType == TidePeakType.HIGH_TIDE -> if (isOdia) "ଉଚ୍ଚ ଜୁଆର ଶିଖର" else "HIGH TIDE PEAK"
        point.peakType == TidePeakType.LOW_TIDE -> if (isOdia) "ସର୍ବାଧିକ ଭଟ୍ଟା • ସୁରକ୍ଷିତ" else "LOW TIDE PEAK • WALKABLE"
        point.isSafeWalkWindow -> if (isOdia) "ସୁରକ୍ଷିତ ଭ୍ରମଣ" else "SAFE WALK ZONE"
        else -> if (isOdia) "ମଧ୍ୟମ ଜୁଆର" else "TRANSITIONING TIDE"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chandipur_48h_scrub_tooltip")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${point.dayShortLabel} • ${point.timeLabelIst} IST",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(shape = RoundedCornerShape(999.dp), color = statusColor.copy(alpha = 0.16f)) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tide: ${point.tideHeightMeters} m",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = OceanBlue
                )
                Text(
                    text = "Receded: ${point.seaRecessionKm} km",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldGreen
                )
                Text(
                    text = "Wave: ${point.waveHeightMeters} m",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TidePeakQuickChip(
    peak: ChandipurTidePeak,
    isSelected: Boolean,
    isOdia: Boolean,
    highPeakColor: Color,
    staggerIndex: Int = 0,
    onClick: () -> Unit
) {
    val isHigh = peak.peakType == TidePeakType.HIGH_TIDE
    val accent = if (isHigh) highPeakColor else EmeraldGreen
    var hasEntered by remember(peak.peakType, peak.pointIndex) { mutableStateOf(false) }

    LaunchedEffect(peak.peakType, peak.pointIndex) {
        val delayMs = staggerIndex.coerceIn(0, 8) * 55L
        if (delayMs > 0L) delay(delayMs)
        hasEntered = true
    }

    val entryAlpha by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "chandipur_extrema_card_entry_alpha"
    )
    val entryScale by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0.86f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_extrema_card_entry_scale"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accent else accent.copy(alpha = 0.30f)
        ),
        modifier = Modifier
            .graphicsLayer {
                alpha = entryAlpha
                scaleX = entryScale
                scaleY = entryScale
            }
            .clickable(onClick = onClick)
            .testTag("chandipur_peak_chip_${peak.pointIndex}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = if (isHigh) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = if (isHigh) "High Tide" else "Low Tide",
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isHigh) {
                        if (isOdia) "ଉଚ୍ଚ ${peak.tideHeightMeters}m" else "High ${peak.tideHeightMeters}m"
                    } else {
                        if (isOdia) "ଭଟ୍ଟା ${peak.tideHeightMeters}m" else "Low ${peak.tideHeightMeters}m"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
            }
            Text(
                text = "${peak.dayShortLabel} • ${peak.timeLabelIst}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isHigh) "Return to shore" else "Recedes ~${peak.seaRecessionKm} km",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
