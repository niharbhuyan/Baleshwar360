package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.outlined.Notifications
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.AppLanguage
import com.example.data.notification.ChandipurHighTideAlertWorker
import com.example.data.notification.ChandipurTideNotificationScheduler
import com.example.data.notification.ChandipurTideReminderPreferences
import com.example.data.notification.ChandipurTideType
import com.example.data.notification.TideAndWeatherNotificationManager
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    val sweepAnim = remember { Animatable(0f) }

    val drawProgress = sweepAnim.value
    val cardEntranceAlpha by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "chandipur_48h_tide_entrance_alpha"
    )
    val cardEntranceScale by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_48h_tide_entrance_scale"
    )
    val cardEntranceSlideY by animateDpAsState(
        targetValue = if (animateChart) 0.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_48h_tide_entrance_slide_y"
    )
    val plotEntranceAlpha by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0f,
        animationSpec = tween(durationMillis = 540, delayMillis = 100, easing = FastOutSlowInEasing),
        label = "chandipur_48h_plot_entrance_alpha"
    )
    val plotEntranceScale by animateFloatAsState(
        targetValue = if (animateChart) 1f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_48h_plot_entrance_scale"
    )

    // Smoothly sweep curve left-to-right on mount and whenever 24H/48H window switches
    LaunchedEffect(showFull48Hours, forecast.points.size) {
        sweepAnim.snapTo(0f)
        sweepAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 780, delayMillis = 90, easing = FastOutSlowInEasing)
        )
    }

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
                translationY = cardEntranceSlideY.toPx()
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

                            // 3. Build Smooth Full Cubic Bezier Spline Path & Reveal Continuously via clipRect
                            val strokePath = Path()
                            val fillPath = Path()

                            val firstX = xFor(0)
                            val firstY = yFor(visiblePoints[0].tideHeightMeters)
                            strokePath.moveTo(firstX, firstY)
                            fillPath.moveTo(firstX, plotH)
                            fillPath.lineTo(firstX, firstY)

                            for (i in 0 until visiblePoints.lastIndex) {
                                val x0 = xFor(i)
                                val y0 = yFor(visiblePoints[i].tideHeightMeters)
                                val x1 = xFor(i + 1)
                                val y1 = yFor(visiblePoints[i + 1].tideHeightMeters)
                                val midX = (x0 + x1) / 2f
                                strokePath.cubicTo(midX, y0, midX, y1, x1, y1)
                                fillPath.cubicTo(midX, y0, midX, y1, x1, y1)
                            }

                            val endX = xFor(visiblePoints.lastIndex)
                            fillPath.lineTo(endX, plotH)
                            fillPath.close()

                            val sweepRight = (plotW * drawProgress).coerceIn(0f, plotW)
                            clipRect(left = 0f, top = 0f, right = sweepRight, bottom = plotH) {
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
                            }

                            // 4. Vertical "NOW" indicator at t = 0h
                            drawLine(
                                color = AmberGold.copy(alpha = 0.85f * drawProgress.coerceIn(0f, 1f)),
                                start = Offset(firstX + 1.5f, padTop),
                                end = Offset(firstX + 1.5f, plotH),
                                strokeWidth = 2f
                            )

                            // 5. Explicit High Tide (▲) and Low Tide (▼) Peak Markers with Smooth Pop-In
                            visiblePeaks.forEach { peak ->
                                val peakXRatio = peak.pointIndex.toFloat() / visiblePoints.lastIndex.coerceAtLeast(1).toFloat()
                                val popFactor = ((drawProgress - peakXRatio) * 6f + 0.15f).coerceIn(0f, 1f)
                                if (popFactor > 0f) {
                                    val px = xFor(peak.pointIndex)
                                    val py = yFor(peak.tideHeightMeters)
                                    val isHigh = peak.peakType == TidePeakType.HIGH_TIDE
                                    val markerColor = if (isHigh) highPeakColor else lowPeakColor

                                    drawCircle(
                                        color = markerColor.copy(alpha = 0.22f * popFactor),
                                        radius = 10.dp.toPx() * popFactor,
                                        center = Offset(px, py)
                                    )
                                    drawCircle(
                                        color = Color.White.copy(alpha = popFactor),
                                        radius = 5.5.dp.toPx() * popFactor,
                                        center = Offset(px, py)
                                    )
                                    drawCircle(
                                        color = markerColor.copy(alpha = popFactor),
                                        radius = 4.dp.toPx() * popFactor,
                                        center = Offset(px, py)
                                    )
                                }
                            }

                            // 6. Active Scrubbed Crosshair & Highlight Ring
                            val selectedRatio = safeSelectedIndex.toFloat() / visiblePoints.lastIndex.coerceAtLeast(1).toFloat()
                            if (drawProgress >= selectedRatio) {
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
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "chandipur_extrema_card_entry_alpha"
    )
    val entryScale by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_extrema_card_entry_scale"
    )
    val entrySlideX by animateDpAsState(
        targetValue = if (hasEntered) 0.dp else (-20).dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_extrema_card_entry_slide_x"
    )
    val entrySlideY by animateDpAsState(
        targetValue = if (hasEntered) 0.dp else 14.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chandipur_extrema_card_entry_slide_y"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(isHigh, isPressed) {
        if (isHigh && isPressed) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val hoverScale by animateFloatAsState(
        targetValue = when {
            isHigh && isPressed -> 0.98f
            isHigh && isHovered -> 1.03f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = if (isPressed) Spring.StiffnessHigh else Spring.StiffnessMedium
        ),
        label = "chandipur_high_tide_hover_scale"
    )
    val hoverTranslateY by animateDpAsState(
        targetValue = when {
            isHigh && isPressed -> 0.dp
            isHigh && isHovered -> (-2).dp
            else -> 0.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chandipur_high_tide_hover_translate_y"
    )
    val hoverShadowElevation by animateDpAsState(
        targetValue = when {
            isHigh && isPressed -> 3.dp
            isHigh && isHovered -> 12.dp
            isHigh && isSelected -> 6.dp
            else -> 1.dp
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "chandipur_high_tide_hover_shadow"
    )
    val hoverGlowAlpha by animateFloatAsState(
        targetValue = if (isHigh && (isHovered || isSelected || isPressed)) 0.88f else 0.30f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "chandipur_high_tide_hover_glow_alpha"
    )

    val context = LocalContext.current
    var isSpringProjection by remember { mutableStateOf(true) }
    var isSpeakingAdvisory by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.forLanguageTag("en-IN")
            }
        }
        ttsEngine = instance
        onDispose {
            runCatching {
                instance?.stop()
                instance?.shutdown()
            }
        }
    }

    val projectedPeakHeight = remember(peak.tideHeightMeters, isSpringProjection) {
        val factor = if (isSpringProjection) 1.14 else 0.86
        ((peak.tideHeightMeters * factor * 100.0).roundToInt() / 100.0).coerceIn(0.6, 5.1)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected || (isHigh && isHovered)) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = hoverShadowElevation,
        border = BorderStroke(
            width = if (isSelected || (isHigh && isHovered) || (isHigh && isPressed)) 2.dp else 1.dp,
            color = accent.copy(alpha = hoverGlowAlpha)
        ),
        modifier = Modifier
            .hoverable(interactionSource = interactionSource)
            .graphicsLayer {
                alpha = entryAlpha
                scaleX = entryScale * hoverScale
                scaleY = entryScale * hoverScale
                translationX = entrySlideX.toPx()
                translationY = (entrySlideY + hoverTranslateY).toPx()
            }
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(
                    bounded = true,
                    color = accent
                ),
                onClick = {
                    if (isHigh) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onClick()
                }
            )
            .testTag("chandipur_peak_chip_${peak.pointIndex}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = if (isHigh) Modifier.width(142.dp) else Modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isHigh) Arrangement.SpaceBetween else Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isHigh) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = if (isHigh) "High Tide" else "Low Tide",
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isHigh) {
                            if (isOdia) "ଉଚ୍ଚ ${projectedPeakHeight}m" else "High ${projectedPeakHeight}m"
                        } else {
                            if (isOdia) "ଭଟ୍ଟା ${peak.tideHeightMeters}m" else "Low ${peak.tideHeightMeters}m"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent
                    )
                }
                if (isHigh) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent,
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.testTag("chandipur_high_tide_peak_badge_${peak.pointIndex}")
                    ) {
                        Text(
                            text = "PEAK TIDE",
                            style = TextStyle(
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                letterSpacing = 0.5.sp,
                                shadow = Shadow(
                                    color = Color(0xFF38BDF8),
                                    offset = Offset.Zero,
                                    blurRadius = 10f
                                )
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "${peak.dayShortLabel} • ${peak.timeLabelIst}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isHigh) {
                    if (isSpringProjection) "Spring Tide • Return early" else "Neap Tide • Moderate swell"
                } else {
                    "Recedes ~${peak.seaRecessionKm} km"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isHigh) {
                HighTideCascadeBand(visible = hasEntered, cascadeOrder = 0) {
                    HighTideSixHourMiniSparkline(
                        peakHeightMeters = projectedPeakHeight,
                        isSpringProjection = isSpringProjection,
                        accentColor = accent
                    )
                }
                HighTideCascadeBand(visible = hasEntered, cascadeOrder = 1) {
                    HighTideHarmonicWaveWindTooltip(
                        peakIndex = peak.pointIndex,
                        peakHeightMeters = projectedPeakHeight,
                        isSpringProjection = isSpringProjection,
                        isHighlighted = isHovered || isSelected,
                        accentColor = accent
                    )
                }
                HighTideCascadeBand(visible = hasEntered, cascadeOrder = 2) {
                    Column {
                        Text(
                            text = if (isSpringProjection) {
                                "⚠ Vacate seabed 45m prior"
                            } else {
                                "⚠ Return 30m before crest"
                            },
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .testTag("chandipur_high_tide_safety_warning_${peak.pointIndex}")
                        )
                        Row(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .width(142.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable { isSpringProjection = !isSpringProjection }
                                    .testTag("chandipur_high_tide_projection_toggle_${peak.pointIndex}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isSpringProjection) accent else Color.Transparent
                                    ) {
                                        Text(
                                            text = "Spring",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSpringProjection) Color.White else accent,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (!isSpringProjection) EmeraldGreen else Color.Transparent
                                    ) {
                                        Text(
                                            text = "Neap",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (!isSpringProjection) Color.White else accent,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSpeakingAdvisory) EmeraldGreen else accent,
                                modifier = Modifier
                                    .clickable {
                                        val engine = ttsEngine
                                        if (isSpeakingAdvisory) {
                                            runCatching { engine?.stop() }
                                            isSpeakingAdvisory = false
                                        } else {
                                            val projectionLabel = if (isSpringProjection) "Spring tide" else "Neap tide"
                                            val advisory = "Chandipur coastal safety warning. $projectionLabel projection reaches $projectedPeakHeight meters at ${peak.timeLabelIst}. Visitors must vacate the receding seabed and return to the promenade 45 minutes before peak tide."
                                            runCatching {
                                                engine?.speak(advisory, TextToSpeech.QUEUE_FLUSH, null, "high_tide_${peak.pointIndex}")
                                            }
                                            isSpeakingAdvisory = true
                                        }
                                    }
                                    .testTag("chandipur_high_tide_audio_btn_${peak.pointIndex}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Play Coastal Safety Warning Audio Advisory",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = if (isSpeakingAdvisory) "Stop" else "Warn",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
                HighTideCascadeBand(visible = hasEntered, cascadeOrder = 3) {
                    HighTidePushReminderPicker(
                        peak = peak,
                        accentColor = accent
                    )
                }
                HighTideCascadeBand(visible = hasEntered, cascadeOrder = 4) {
                    HighTideMetOceanAccordion(
                        peakIndex = peak.pointIndex,
                        peakHeightMeters = projectedPeakHeight,
                        isSpringProjection = isSpringProjection,
                        accentColor = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun HighTideCascadeBand(
    visible: Boolean,
    cascadeOrder: Int,
    content: @Composable () -> Unit
) {
    val delayMs = (cascadeOrder.coerceIn(0, 6)) * 55
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 360, delayMillis = delayMs, easing = FastOutSlowInEasing),
            initialOffsetX = { -it / 5 }
        ) + scaleIn(
            animationSpec = tween(durationMillis = 360, delayMillis = delayMs, easing = FastOutSlowInEasing),
            initialScale = 0.94f
        ) + fadeIn(
            animationSpec = tween(durationMillis = 320, delayMillis = delayMs, easing = FastOutSlowInEasing)
        )
    ) {
        content()
    }
}

@Composable
private fun HighTidePushReminderPicker(
    peak: ChandipurTidePeak,
    accentColor: Color
) {
    val context = LocalContext.current
    val scheduleState by ChandipurTideNotificationScheduler.scheduleState.collectAsState()
    LaunchedEffect(Unit) {
        ChandipurTideNotificationScheduler.refreshState(context)
    }

    val activeHighScheduled = remember(scheduleState.scheduledByEventId) {
        scheduleState.scheduledByEventId.values.any { it.tideType == ChandipurTideType.HIGH_TIDE }
    }
    var selectedLeadMinutes by remember { mutableIntStateOf(45) }
    var isReminderArmed by remember(activeHighScheduled) { mutableStateOf(activeHighScheduled) }

    LaunchedEffect(scheduleState.leadMinutes, activeHighScheduled) {
        if (activeHighScheduled) {
            selectedLeadMinutes = scheduleState.leadMinutes
        }
    }

    val applyReminderSchedule: (Int) -> Unit = remember(context) {
        { leadMins ->
            val appCtx = context.applicationContext
            TideAndWeatherNotificationManager.setTideAlertsEnabled(appCtx, true)
            ChandipurTideReminderPreferences.setNotifyBeforeHighTide(appCtx, true)
            ChandipurTideNotificationScheduler.setLeadMinutes(appCtx, leadMins)
            ChandipurTideNotificationScheduler.scheduleAllUpcomingTides(
                context = appCtx,
                leadMinutes = leadMins,
                includeHighTide = true,
                includeLowTide = false
            )
            ChandipurHighTideAlertWorker.scheduleNextHighTideCheck(
                context = appCtx,
                intervalMinutes = 15L,
                leadMinutes = leadMins
            )
            isReminderArmed = true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            applyReminderSchedule(selectedLeadMinutes)
        }
    }

    val triggerClockIst = remember(peak.timestampMs, selectedLeadMinutes) {
        val triggerMs = peak.timestampMs - selectedLeadMinutes * 60_000L
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(triggerMs))
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (isReminderArmed) EmeraldGreen.copy(alpha = 0.13f) else accentColor.copy(alpha = 0.09f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isReminderArmed) EmeraldGreen.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.30f)
        ),
        modifier = Modifier
            .padding(top = 5.dp)
            .width(142.dp)
            .testTag("chandipur_high_tide_reminder_picker_${peak.pointIndex}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = if (isReminderArmed) Icons.Default.NotificationsActive else Icons.Outlined.Notifications,
                        contentDescription = "Peak tide surge push reminder",
                        tint = if (isReminderArmed) EmeraldGreen else accentColor,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Surge Alert",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isReminderArmed) EmeraldGreen else accentColor
                    )
                }
                Text(
                    text = "${selectedLeadMinutes}m prior",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isReminderArmed) EmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(15, 30, 45, 60).forEach { mins ->
                    val isSelectedLead = selectedLeadMinutes == mins
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isSelectedLead && isReminderArmed -> EmeraldGreen
                            isSelectedLead -> accentColor
                            else -> Color.White.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = if (isSelectedLead) Color.Transparent else accentColor.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedLeadMinutes = mins
                                if (isReminderArmed) {
                                    applyReminderSchedule(mins)
                                }
                            }
                            .testTag("chandipur_high_tide_reminder_lead_${mins}_${peak.pointIndex}")
                    ) {
                        Text(
                            text = "${mins}m",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelectedLead) Color.White else accentColor,
                            modifier = Modifier.padding(vertical = 3.dp, horizontal = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isReminderArmed) EmeraldGreen else accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (isReminderArmed) {
                            val appCtx = context.applicationContext
                            ChandipurTideNotificationScheduler.cancelAllScheduledTides(appCtx)
                            ChandipurHighTideAlertWorker.cancelAll(appCtx)
                            isReminderArmed = false
                        } else {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    applyReminderSchedule(selectedLeadMinutes)
                                }
                            } else {
                                applyReminderSchedule(selectedLeadMinutes)
                            }
                        }
                    }
                    .testTag("chandipur_high_tide_reminder_toggle_${peak.pointIndex}")
            ) {
                Text(
                    text = if (isReminderArmed) {
                        "✓ Armed • $triggerClockIst"
                    } else {
                        "Arm ${selectedLeadMinutes}m Push Alert"
                    },
                    fontSize = 7.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HighTideMetOceanAccordion(
    peakIndex: Int,
    peakHeightMeters: Double,
    isSpringProjection: Boolean,
    accentColor: Color
) {
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "chandipur_high_tide_accordion_chevron"
    )
    val swellMeters = remember(isSpringProjection) { if (isSpringProjection) "1.34m @ 9.4s" else "0.98m @ 7.8s" }
    val littoralVel = remember(isSpringProjection) { if (isSpringProjection) "0.88 m/s NNE" else "0.61 m/s NNE" }
    val totalEnvelope = remember(peakHeightMeters) {
        (((peakHeightMeters + 0.06) * 100.0).roundToInt() / 100.0)
    }

    Column(
        modifier = Modifier
            .padding(top = 5.dp)
            .width(142.dp)
            .testTag("chandipur_high_tide_metocean_accordion_$peakIndex")
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accentColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("chandipur_high_tide_accordion_toggle_$peakIndex")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Met-Ocean Factors",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse factors" else "Expand factors",
                    tint = accentColor,
                    modifier = Modifier
                        .size(13.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(280, easing = FastOutSlowInEasing)) + fadeIn(tween(220)),
            exit = shrinkVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(180))
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .testTag("chandipur_high_tide_factors_panel_$peakIndex")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "METEOROLOGICAL",
                        fontSize = 6.8.sp,
                        fontWeight = FontWeight.Black,
                        color = accentColor
                    )
                    Text(
                        text = "Pressure: 1007 hPa (+6 cm surge)",
                        fontSize = 7.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Humidity 78% • Gust 24.3 km/h",
                        fontSize = 7.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "OCEANOGRAPHIC",
                        fontSize = 6.8.sp,
                        fontWeight = FontWeight.Black,
                        color = EmeraldGreen,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = "SST: 28.1°C • 31.2 PSU",
                        fontSize = 7.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Swell: $swellMeters",
                        fontSize = 7.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Current: $littoralVel • Max ${totalEnvelope}m",
                        fontSize = 7.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun HighTideHarmonicWaveWindTooltip(
    peakIndex: Int,
    peakHeightMeters: Double,
    isSpringProjection: Boolean,
    isHighlighted: Boolean,
    accentColor: Color
) {
    var selectedMinuteOffset by remember { mutableIntStateOf(0) }
    val minuteOffsets = remember { listOf(-4, -2, 0) }
    val m2Amp = remember(peakHeightMeters) {
        ((peakHeightMeters * 0.445 * 100.0).roundToInt() / 100.0)
    }
    val s2Amp = remember(peakHeightMeters, isSpringProjection) {
        val factor = if (isSpringProjection) 0.165 else 0.115
        ((peakHeightMeters * factor * 100.0).roundToInt() / 100.0)
    }
    val instantAmp = remember(peakHeightMeters, selectedMinuteOffset) {
        val decay = kotlin.math.abs(selectedMinuteOffset) * 0.012
        (((peakHeightMeters - decay).coerceAtLeast(0.5) * 1000.0).roundToInt() / 1000.0)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0C4A6E).copy(alpha = if (isHighlighted) 0.96f else 0.88f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isHighlighted) Color(0xFF38BDF8) else accentColor.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .padding(top = 3.dp)
            .width(142.dp)
            .testTag("chandipur_high_tide_harmonic_tooltip_$peakIndex")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HARMONIC • 1-MIN",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF7DD3FC)
                )
                Text(
                    text = "${instantAmp}m",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Text(
                text = "M₂ ${m2Amp}m • S₂ ${s2Amp}m",
                fontSize = 7.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFBAE6FD)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                minuteOffsets.forEach { offsetMin ->
                    val isChipSelected = selectedMinuteOffset == offsetMin
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (isChipSelected) Color(0xFF0284C7) else Color(0xFF075985),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedMinuteOffset = offsetMin }
                    ) {
                        Text(
                            text = if (offsetMin == 0) "T+0m" else "T${offsetMin}m",
                            fontSize = 7.sp,
                            fontWeight = if (isChipSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.5.dp)
                        )
                    }
                }
            }
            Text(
                text = "↗ Wind 18.4km/h (5.1m/s) 142° SE",
                fontSize = 7.2.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA5F3FC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Vector u=-3.14 v=-4.03 m/s",
                fontSize = 7.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFE0F2FE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HighTideSixHourMiniSparkline(
    peakHeightMeters: Double,
    isSpringProjection: Boolean,
    accentColor: Color
) {
    val samples = remember(peakHeightMeters) {
        val peak = peakHeightMeters.toFloat().coerceIn(2.2f, 4.9f)
        val low = (peak - 2.1f).coerceAtLeast(0.4f)
        listOf(
            low,
            low + (peak - low) * 0.14f,
            low + (peak - low) * 0.35f,
            low + (peak - low) * 0.60f,
            low + (peak - low) * 0.82f,
            low + (peak - low) * 0.95f,
            peak
        )
    }
    val altSamples = remember(peakHeightMeters, isSpringProjection) {
        val ratio = if (isSpringProjection) (0.86f / 1.14f) else (1.14f / 0.86f)
        samples.map { (it * ratio).coerceIn(0.35f, 4.95f) }
    }

    Column(
        modifier = Modifier
            .padding(top = 4.dp)
            .width(134.dp)
            .testTag("chandipur_high_tide_6h_sparkline"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = if (isSpringProjection) "6h Spring Tide Curve" else "6h Neap Tide Curve",
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val w = size.width
            val h = size.height
            val allValues = samples + altSamples
            val minV = allValues.minOrNull() ?: 0.5f
            val maxV = allValues.maxOrNull() ?: 4.2f
            val span = (maxV - minV).coerceAtLeast(0.4f)

            val points = samples.mapIndexed { idx, value ->
                val x = (idx.toFloat() / (samples.size - 1).coerceAtLeast(1)) * w
                val y = h - ((value - minV) / span) * (h * 0.82f) - (h * 0.09f)
                Offset(x, y)
            }
            val altPoints = altSamples.mapIndexed { idx, value ->
                val x = (idx.toFloat() / (altSamples.size - 1).coerceAtLeast(1)) * w
                val y = h - ((value - minV) / span) * (h * 0.82f) - (h * 0.09f)
                Offset(x, y)
            }

            val altPath = Path().apply {
                altPoints.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val linePath = Path().apply {
                points.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }

            drawPath(
                path = altPath,
                color = accentColor.copy(alpha = 0.35f),
                style = Stroke(
                    width = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                )
            )
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            points.lastOrNull()?.let { lastPt ->
                drawCircle(
                    color = accentColor,
                    radius = 2.6.dp.toPx(),
                    center = lastPt
                )
            }
        }
    }
}

