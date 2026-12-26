package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Masks
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.OpenWeatherAirPollutionResponse
import com.example.data.remote.OutdoorSafeHealthWindow
import com.example.data.repository.OpenWeatherRepository
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure helper converting real PM2.5 / PM10 concentrations (µg/m³) into an estimated
 * India CPCB AQI score (0–500) using linear breakpoint interpolation.
 */
object BalasoreLiveAqiEstimator {

    fun computePm25SubIndex(pm25: Double): Int {
        val c = pm25.coerceAtLeast(0.0)
        return when {
            c <= 30.0 -> lerp(c, 0.0, 30.0, 0.0, 50.0)
            c <= 60.0 -> lerp(c, 30.0, 60.0, 51.0, 100.0)
            c <= 90.0 -> lerp(c, 60.0, 90.0, 101.0, 200.0)
            c <= 120.0 -> lerp(c, 90.0, 120.0, 201.0, 300.0)
            c <= 250.0 -> lerp(c, 120.0, 250.0, 301.0, 400.0)
            else -> (400 + ((c - 250.0) / 130.0) * 100.0).roundToInt().coerceIn(401, 500)
        }
    }

    fun computePm10SubIndex(pm10: Double): Int {
        val c = pm10.coerceAtLeast(0.0)
        return when {
            c <= 50.0 -> lerp(c, 0.0, 50.0, 0.0, 50.0)
            c <= 100.0 -> lerp(c, 50.0, 100.0, 51.0, 100.0)
            c <= 250.0 -> lerp(c, 100.0, 250.0, 101.0, 200.0)
            c <= 350.0 -> lerp(c, 250.0, 350.0, 201.0, 300.0)
            c <= 430.0 -> lerp(c, 350.0, 430.0, 301.0, 400.0)
            else -> (400 + ((c - 430.0) / 100.0) * 100.0).roundToInt().coerceIn(401, 500)
        }
    }

    fun computeIndiaCpcbAqi(pm25: Double, pm10: Double): Int {
        return max(computePm25SubIndex(pm25), computePm10SubIndex(pm10)).coerceIn(0, 500)
    }

    fun gaugeSweepFraction(aqiScore: Int): Float =
        (aqiScore.toFloat() / 350f).coerceIn(0.06f, 1f)

    fun cpcbStatusLabel(aqiScore: Int, isOdia: Boolean): String = when {
        aqiScore <= 50 -> if (isOdia) "ଉତ୍ତମ" else "Good"
        aqiScore <= 100 -> if (isOdia) "ସନ୍ତୋଷଜନକ" else "Satisfactory"
        aqiScore <= 200 -> if (isOdia) "ମଧ୍ୟମ" else "Moderate"
        aqiScore <= 300 -> if (isOdia) "ଖରାପ" else "Poor"
        aqiScore <= 400 -> if (isOdia) "ଅତି ଖରାପ" else "Very Poor"
        else -> if (isOdia) "ଗୁରୁତର" else "Severe"
    }

    private fun lerp(v: Double, cLow: Double, cHigh: Double, iLow: Double, iHigh: Double): Int {
        val ratio = ((v - cLow) / (cHigh - cLow)).coerceIn(0.0, 1.0)
        return (iLow + ratio * (iHigh - iLow)).roundToInt()
    }
}

private fun aqiTierColor(tier: AqiTier): Color = when (tier) {
    AqiTier.GOOD -> EmeraldGreen
    AqiTier.FAIR -> Color(0xFF0D9488)
    AqiTier.MODERATE -> AmberGold
    AqiTier.POOR -> CoralOrange
    AqiTier.VERY_POOR -> Color(0xFFDC2626)
}

/**
 * Self-contained real-time Air Quality Index (AQI) monitoring widget for the
 * Balasore Live Weather dashboard section. Fetches live PM2.5, PM10, O₃, NO₂, SO₂,
 * and CO readings from OpenWeatherMap / Open-Meteo Air Quality via [OpenWeatherRepository].
 */
@Composable
fun BalasoreLiveAqiDashboardWidget(
    language: AppLanguage,
    refreshKey: Int = 0,
    onOpenFullWeather: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { OpenWeatherRepository(context) }
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia

    var airPollution by remember { mutableStateOf<OpenWeatherAirPollutionResponse>(repository.createBaselineAirPollution()) }
    var isFetching by remember { mutableStateOf(false) }
    var isLiveReading by remember { mutableStateOf(false) }
    var lastUpdatedLabel by remember { mutableStateOf(if (isOdia) "ଅପଡେଟ୍ ହେଉଛି…" else "Syncing…") }
    var showAdviceDrawer by remember { mutableStateOf(false) }

    val loadAqi: () -> Unit = remember(repository, isOdia) {
        {
            scope.launch {
                isFetching = true
                val result = repository.fetchAirPollution()
                val fetched = result.getOrNull()
                if (fetched != null && fetched.list.isNotEmpty()) {
                    airPollution = fetched
                    isLiveReading = true
                    lastUpdatedLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                } else {
                    isLiveReading = false
                    lastUpdatedLabel = if (isOdia) "ଅଫଲାଇନ୍ କ୍ୟାସ୍" else "Cached baseline"
                }
                isFetching = false
            }
        }
    }

    LaunchedEffect(refreshKey) {
        loadAqi()
    }

    val snapshot = remember(airPollution) {
        BalasoreAqiTelemetryHelper.buildTelemetrySnapshot(airPollution)
    }
    val cpcbScore = remember(snapshot) {
        BalasoreLiveAqiEstimator.computeIndiaCpcbAqi(
            pm25 = snapshot.pm25.valueUgM3,
            pm10 = snapshot.pm10.valueUgM3
        )
    }
    val safeWindows: List<OutdoorSafeHealthWindow> = remember(snapshot.aqiLevel) {
        repository.getOutdoorSafeHealthWindows(snapshot.aqiLevel)
    }
    val statusAccent by animateColorAsState(
        targetValue = aqiTierColor(snapshot.tier),
        animationSpec = tween(320),
        label = "live_aqi_accent"
    )
    val gaugeSweep by animateFloatAsState(
        targetValue = BalasoreLiveAqiEstimator.gaugeSweepFraction(cpcbScore) * 260f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "live_aqi_gauge_sweep"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (showAdviceDrawer) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "live_aqi_chevron"
    )

    val spinTransition = rememberInfiniteTransition(label = "live_aqi_refresh_spin")
    val refreshSpin by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isFetching) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "live_aqi_spin_deg"
    )

    val liveDotTransition = rememberInfiniteTransition(label = "live_aqi_dot")
    val dotScale by liveDotTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_aqi_dot_scale"
    )

    val refreshInteraction = remember { MutableInteractionSource() }
    val drawerInteraction = remember { MutableInteractionSource() }
    val fullCtaInteraction = remember { MutableInteractionSource() }
    val colorScheme = MaterialTheme.colorScheme

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DashboardSpringSpecs.cardExpandSizeSpring())
            .testTag("balasore_live_aqi_dashboard_widget"),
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
            // 1. Header with Floating Pulsing Air Icon + Live Status + Refresh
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
                        color = statusAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.30f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.Air,
                                contentDescription = "Live Air Quality Icon",
                                tint = statusAccent,
                                iconSize = 22.dp,
                                floatAmplitudeDp = 2.5f
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ଲାଇଭ୍ AQI" else "Balasore Live AQI",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer {
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(CircleShape)
                                    .background(if (isLiveReading) EmeraldGreen else AmberGold)
                            )
                        }
                        Text(
                            text = if (isOdia) {
                                "Open-Meteo / OWM • $lastUpdatedLabel"
                            } else {
                                "Air Quality Index • $lastUpdatedLabel"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { if (!isFetching) loadAqi() },
                    interactionSource = refreshInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .dashboardPressFeedback(refreshInteraction, pressedScale = 0.88f)
                        .testTag("live_aqi_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Live Air Quality Index",
                        tint = statusAccent,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(if (isFetching) refreshSpin else 0f)
                    )
                }
            }

            // 2. Hero AQI Arc Gauge + Category & Advisory Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .testTag("live_aqi_gauge_box"),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = colorScheme.surfaceContainerHighest
                    Canvas(modifier = Modifier.size(98.dp)) {
                        val strokePx = 10.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = trackColor,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = statusAccent,
                            startAngle = 140f,
                            sweepAngle = gaugeSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedContent(
                            targetState = cpcbScore.toString(),
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                            label = "live_aqi_score_anim"
                        ) { scoreText ->
                            Text(
                                text = scoreText,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.testTag("live_aqi_score_value")
                            )
                        }
                        Text(
                            text = "CPCB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${BalasoreLiveAqiEstimator.cpcbStatusLabel(cpcbScore, isOdia)} • ${snapshot.tier.cpcbRangeLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = statusAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = if (isOdia) snapshot.advisory.headlineOr else snapshot.advisory.headlineEn,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colorScheme.onSurface,
                        lineHeight = 17.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = if (isOdia) {
                            "PM2.5: ${String.format(Locale.US, "%.1f", snapshot.pm25.valueUgM3)} µg/m³ • WHO ସୀମା 15"
                        } else {
                            "PM2.5: ${String.format(Locale.US, "%.1f", snapshot.pm25.valueUgM3)} µg/m³ (WHO limit 15)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. Real-Time Pollutants Metrics Grid (PM2.5, PM10, O3, NO2, SO2, CO)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AqiPollutantTile(
                        label = "PM2.5",
                        valueText = String.format(Locale.US, "%.1f", snapshot.pm25.valueUgM3),
                        unit = "µg/m³",
                        progress = snapshot.pm25.progressRatio,
                        accent = if (snapshot.pm25.isElevated) CoralOrange else EmeraldGreen,
                        modifier = Modifier.weight(1f)
                    )
                    AqiPollutantTile(
                        label = "PM10",
                        valueText = String.format(Locale.US, "%.1f", snapshot.pm10.valueUgM3),
                        unit = "µg/m³",
                        progress = snapshot.pm10.progressRatio,
                        accent = if (snapshot.pm10.isElevated) AmberGold else EmeraldGreen,
                        modifier = Modifier.weight(1f)
                    )
                    AqiPollutantTile(
                        label = "O₃",
                        valueText = String.format(Locale.US, "%.0f", snapshot.ozoneUgM3),
                        unit = "µg/m³",
                        progress = (snapshot.ozoneUgM3 / 160.0).toFloat().coerceIn(0.05f, 1f),
                        accent = OceanBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AqiPollutantTile(
                        label = "NO₂",
                        valueText = String.format(Locale.US, "%.1f", snapshot.no2UgM3),
                        unit = "µg/m³",
                        progress = (snapshot.no2UgM3 / 80.0).toFloat().coerceIn(0.05f, 1f),
                        accent = if (snapshot.no2UgM3 > 40.0) AmberGold else Color(0xFF0D9488),
                        modifier = Modifier.weight(1f)
                    )
                    AqiPollutantTile(
                        label = "SO₂",
                        valueText = String.format(Locale.US, "%.1f", snapshot.so2UgM3),
                        unit = "µg/m³",
                        progress = (snapshot.so2UgM3 / 60.0).toFloat().coerceIn(0.05f, 1f),
                        accent = OceanBlue,
                        modifier = Modifier.weight(1f)
                    )
                    AqiPollutantTile(
                        label = "CO",
                        valueText = String.format(Locale.US, "%.0f", snapshot.coUgM3),
                        unit = "µg/m³",
                        progress = (snapshot.coUgM3 / 1500.0).toFloat().coerceIn(0.05f, 1f),
                        accent = Color(0xFF64748B),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3b. Automated Poor-AQI Notification Threshold Controls
            BalasoreAqiThresholdAlertControl(
                currentAqi = cpcbScore,
                pm25 = snapshot.pm25.valueUgM3,
                pm10 = snapshot.pm10.valueUgM3,
                isLiveReading = isLiveReading,
                language = language
            )

            // 4. Expandable Health Advisory & Outdoor Windows Drawer
            Surface(
                onClick = { showAdviceDrawer = !showAdviceDrawer },
                interactionSource = drawerInteraction,
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .dashboardPressFeedback(drawerInteraction, pressedScale = 0.97f)
                    .testTag("live_aqi_health_drawer_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = "Health Advisory",
                            tint = statusAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isOdia) "ସ୍ୱାସ୍ଥ୍ୟ ପରାମର୍ଶ ଓ ସୁରକ୍ଷିତ ସମୟ" else "Health guidance & outdoor windows",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                    }
                    Icon(
                        imageVector = if (showAdviceDrawer) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showAdviceDrawer) "Collapse advice" else "Expand advice",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = showAdviceDrawer,
                enter = fadeIn(tween(180)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut(tween(130)) + shrinkVertically(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Masks,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = if (isOdia) snapshot.advisory.outdoorMaskTipOr else snapshot.advisory.outdoorMaskTipEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurface,
                            lineHeight = 16.sp
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = OceanBlue,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = if (isOdia) snapshot.advisory.sensitiveGroupsOr else snapshot.advisory.sensitiveGroupsEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                    if (safeWindows.isNotEmpty()) {
                        safeWindows.take(2).forEach { win ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isOdia) win.timeSlotOr else win.timeSlotEn,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (win.safetyStatus == "OPTIMAL_SAFE") {
                                                if (isOdia) "ସୁରକ୍ଷିତ" else "Safe"
                                            } else {
                                                if (isOdia) "ସତର୍କ" else "Caution"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (win.safetyStatus == "OPTIMAL_SAFE") EmeraldGreen else AmberGold,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = if (isOdia) win.recommendationOr else win.recommendationEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Footer action to full Weather & AQI screen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isLiveReading) {
                        if (isOdia) "● ଲାଇଭ୍ ବାୟୁ ଗୁଣବତ୍ତା" else "● Live telemetry"
                    } else {
                        if (isOdia) "● ସଂରକ୍ଷିତ ତଥ୍ୟ" else "● Offline fallback"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLiveReading) EmeraldGreen else colorScheme.onSurfaceVariant
                )

                TextButton(
                    onClick = onOpenFullWeather,
                    interactionSource = fullCtaInteraction,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colorScheme.primary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .dashboardPressFeedback(fullCtaInteraction, pressedScale = 0.94f)
                        .testTag("live_aqi_open_full_weather_btn")
                ) {
                    Text(
                        text = if (isOdia) "ବିସ୍ତୃତ AQI ଓ ପାଣିପାଗ" else "Full AQI & Radar",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Full AQI and Weather",
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AqiPollutantTile(
    label: String,
    valueText: String,
    unit: String,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.04f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "aqi_pollutant_progress_$label"
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}
