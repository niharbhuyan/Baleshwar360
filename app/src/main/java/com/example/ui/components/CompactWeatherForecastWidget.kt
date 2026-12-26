package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.R
import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreForecastDay
import com.example.data.model.BalasoreForecastHour
import com.example.data.model.WeatherInfo
import com.example.data.remote.OpenWeatherDailyForecast
import com.example.widget.BalasoreQuickRainTempWidgetProvider
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class CompactWeatherIconKind {
    SUNNY,
    BREEZE,
    CLOUDY,
    RAIN,
    THUNDER
}

data class CompactForecastDayUi(
    val id: String,
    val shortLabel: String,
    val odiaShortLabel: String,
    val condition: String,
    val odiaCondition: String,
    val highTempC: Int,
    val lowTempC: Int,
    val rainChancePercent: Int,
    val windSummary: String,
    val humiditySummary: String,
    val iconKind: CompactWeatherIconKind
)

object CompactWeatherForecastMapper {
    fun celsiusToFahrenheit(tempC: Int): Int {
        return ((tempC * 9.0 / 5.0) + 32.0).roundToInt()
    }

    fun formatTemp(tempC: Int, isFahrenheit: Boolean, includeUnit: Boolean = false): String {
        val value = if (isFahrenheit) celsiusToFahrenheit(tempC) else tempC
        return if (includeUnit) "$value°${if (isFahrenheit) "F" else "C"}" else "$value°"
    }

    fun classifyCondition(
        condition: String,
        iconCode: String = "",
        rainChancePercent: Int = 0
    ): CompactWeatherIconKind {
        val text = condition.lowercase()
        val code = iconCode.lowercase()
        return when {
            text.contains("thunder") || text.contains("storm") || text.contains("squall") || code.startsWith("11") ->
                CompactWeatherIconKind.THUNDER
            text.contains("rain") || text.contains("drizzle") || text.contains("shower") || code.startsWith("09") || code.startsWith("10") || rainChancePercent >= 55 ->
                CompactWeatherIconKind.RAIN
            text.contains("wind") || text.contains("breeze") || text.contains("gale") ->
                CompactWeatherIconKind.BREEZE
            text.contains("cloud") || text.contains("overcast") || text.contains("mist") || text.contains("haze") || code.startsWith("03") || code.startsWith("04") ->
                CompactWeatherIconKind.CLOUDY
            else -> CompactWeatherIconKind.SUNNY
        }
    }

    fun shortDayLabel(rawLabel: String, index: Int): String {
        if (index == 0) return "Today"
        val trimmed = rawLabel.trim()
        if (trimmed.equals("Today", ignoreCase = true)) return "Today"
        if (trimmed.equals("Tomorrow", ignoreCase = true)) return "Tmrw"
        return trimmed.take(3).replaceFirstChar { it.uppercase() }.ifBlank { "D+${index + 1}" }
    }

    fun buildForecastDays(
        openWeatherForecast: List<OpenWeatherDailyForecast>,
        fallbackForecastDays: List<BalasoreForecastDay>,
        currentWeather: WeatherInfo,
        maxDays: Int = 5
    ): List<CompactForecastDayUi> {
        val limit = maxDays.coerceIn(1, 7)
        if (openWeatherForecast.isNotEmpty()) {
            return openWeatherForecast.take(limit).mapIndexed { index, item ->
                val cond = item.conditionDesc.ifBlank { item.conditionMain }.ifBlank { currentWeather.condition }
                CompactForecastDayUi(
                    id = "owm_${item.dayIndex}_$index",
                    shortLabel = shortDayLabel(item.dayName, index),
                    odiaShortLabel = if (index == 0) "ଆଜି" else item.odiaDayName.ifBlank { shortDayLabel(item.dayName, index) }.take(6),
                    condition = cond.replaceFirstChar { it.uppercase() },
                    odiaCondition = translateConditionOdia(cond),
                    highTempC = item.tempMax.roundToInt(),
                    lowTempC = item.tempMin.roundToInt(),
                    rainChancePercent = item.popPercent.coerceIn(0, 100),
                    windSummary = "${item.windSpeedKmh.roundToInt()} km/h",
                    humiditySummary = "${item.avgHumidity}%",
                    iconKind = classifyCondition(cond, item.iconCode, item.popPercent)
                )
            }
        }

        if (fallbackForecastDays.isNotEmpty()) {
            return fallbackForecastDays.take(limit).mapIndexed { index, day ->
                CompactForecastDayUi(
                    id = day.id.ifBlank { "day_$index" },
                    shortLabel = shortDayLabel(day.dayLabel, index),
                    odiaShortLabel = if (index == 0) "ଆଜି" else day.odiaDayLabel.ifBlank { shortDayLabel(day.dayLabel, index) }.take(6),
                    condition = day.condition.ifBlank { currentWeather.condition },
                    odiaCondition = day.odiaCondition.ifBlank { translateConditionOdia(day.condition) },
                    highTempC = day.highTempC,
                    lowTempC = day.lowTempC,
                    rainChancePercent = day.rainProbability.coerceIn(0, 100),
                    windSummary = day.windSummary.ifBlank { currentWeather.windSpeedKmh },
                    humiditySummary = day.humidity.ifBlank { currentWeather.humidity },
                    iconKind = classifyCondition(day.condition, "", day.rainProbability)
                )
            }
        }

        val baseHigh = (currentWeather.tempCelsius + 2).coerceAtMost(46)
        val baseLow = (currentWeather.tempCelsius - 4).coerceAtLeast(14)
        return listOf(
            CompactForecastDayUi(
                id = "synth_0",
                shortLabel = "Today",
                odiaShortLabel = "ଆଜି",
                condition = currentWeather.condition,
                odiaCondition = translateConditionOdia(currentWeather.condition),
                highTempC = baseHigh,
                lowTempC = baseLow,
                rainChancePercent = if (currentWeather.precipitationMm > 0.5) 60 else 20,
                windSummary = currentWeather.windSpeedKmh,
                humiditySummary = currentWeather.humidity,
                iconKind = classifyCondition(currentWeather.condition)
            ),
            CompactForecastDayUi(
                id = "synth_1",
                shortLabel = "Tmrw",
                odiaShortLabel = "କାଲି",
                condition = "Coastal Breeze",
                odiaCondition = "ଉପକୂଳ ପବନ",
                highTempC = baseHigh,
                lowTempC = baseLow,
                rainChancePercent = 25,
                windSummary = currentWeather.windSpeedKmh,
                humiditySummary = currentWeather.humidity,
                iconKind = CompactWeatherIconKind.BREEZE
            ),
            CompactForecastDayUi(
                id = "synth_2",
                shortLabel = "D+2",
                odiaShortLabel = "ପରଦିନ",
                condition = "Partly Cloudy",
                odiaCondition = "ଆଂଶିକ ମେଘୁଆ",
                highTempC = baseHigh - 1,
                lowTempC = baseLow,
                rainChancePercent = 30,
                windSummary = currentWeather.windSpeedKmh,
                humiditySummary = currentWeather.humidity,
                iconKind = CompactWeatherIconKind.CLOUDY
            )
        ).take(limit)
    }

    private fun translateConditionOdia(condition: String): String {
        val lower = condition.lowercase()
        return when {
            lower.contains("thunder") || lower.contains("storm") -> "ବଜ୍ରପାତ ଓ ବର୍ଷା"
            lower.contains("rain") || lower.contains("shower") -> "ବର୍ଷା ସମ୍ଭାବନା"
            lower.contains("cloud") -> "ଆଂଶିକ ମେଘୁଆ"
            lower.contains("breeze") || lower.contains("wind") -> "ଉପକୂଳ ପବନ"
            else -> "ସଫା ଆକାଶ"
        }
    }
}

private fun CompactWeatherIconKind.toVectorIcon(): ImageVector {
    return when (this) {
        CompactWeatherIconKind.SUNNY -> Icons.Default.WbSunny
        CompactWeatherIconKind.BREEZE -> Icons.Default.Air
        CompactWeatherIconKind.CLOUDY -> Icons.Default.Cloud
        CompactWeatherIconKind.RAIN -> Icons.Default.Umbrella
        CompactWeatherIconKind.THUNDER -> Icons.Default.Thunderstorm
    }
}

/**
 * Compact, glanceable Weather Forecast Widget tailored for the main Baleshwar 360 dashboard.
 * Uses Material 3 tokens, 48.dp touch targets, and interactive day selection without vertical bloat.
 */
@Composable
fun CompactWeatherForecastWidget(
    currentWeather: WeatherInfo,
    openWeatherForecast: List<OpenWeatherDailyForecast> = emptyList(),
    fallbackForecastDays: List<BalasoreForecastDay> = emptyList(),
    hourlyForecast: List<BalasoreForecastHour> = emptyList(),
    language: AppLanguage = LocalAppLanguage.current.currentLanguage,
    isFahrenheit: Boolean = false,
    isLoading: Boolean = false,
    selectedDayIndex: Int = 0,
    onSelectDay: ((Int) -> Unit)? = null,
    onToggleTempUnit: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onOpenFullWeather: () -> Unit = {},
    onOpenWidgetStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia
    val days = remember(openWeatherForecast, fallbackForecastDays, currentWeather) {
        CompactWeatherForecastMapper.buildForecastDays(
            openWeatherForecast = openWeatherForecast,
            fallbackForecastDays = fallbackForecastDays,
            currentWeather = currentWeather,
            maxDays = 5
        )
    }
    val hourlySlots = remember(hourlyForecast, currentWeather) {
        if (hourlyForecast.isNotEmpty()) {
            hourlyForecast.filterIndexed { index, _ -> index % 2 == 0 }.take(5)
        } else {
            val base = currentWeather.tempCelsius
            listOf(
                BalasoreForecastHour("Now", base, "⛅", 15, 14),
                BalasoreForecastHour("+3h", base + 1, "⛅", 25, 16),
                BalasoreForecastHour("+6h", (base - 2).coerceAtLeast(18), "🌧️", 55, 18),
                BalasoreForecastHour("+9h", (base - 4).coerceAtLeast(17), "🌙", 30, 12),
                BalasoreForecastHour("+12h", (base - 5).coerceAtLeast(16), "🌙", 20, 10)
            )
        }
    }
    var showHourlyRainMode by remember { mutableStateOf(false) }
    var selectedHourIndex by remember(hourlySlots.size) { mutableIntStateOf(0) }
    val safeHourIdx = selectedHourIndex.coerceIn(0, (hourlySlots.size - 1).coerceAtLeast(0))
    val selectedHour = hourlySlots.getOrNull(safeHourIdx)

    var internalSelectedIdx by remember(days.size) { mutableIntStateOf(0) }
    val activeIdx = (if (onSelectDay != null) selectedDayIndex else internalSelectedIdx)
        .coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val selectedDay = days.getOrNull(activeIdx)

    val titleText = if (isOdia) {
        stringResource(R.string.compact_forecast_odia_title)
    } else {
        stringResource(R.string.compact_forecast_title)
    }
    val fullCtaLabel = if (isOdia) "ସମ୍ପୂର୍ଣ୍ଣ ଦେଖନ୍ତୁ" else stringResource(R.string.compact_forecast_full_cta)
    val refreshCd = stringResource(R.string.compact_forecast_refresh_cd)
    val unitToggleCd = stringResource(R.string.compact_forecast_unit_toggle_cd)
    val fullCd = stringResource(R.string.compact_forecast_full_cd)

    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    // Slide-in entrance animation for the live weather forecast card
    var hasWidgetEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hasWidgetEntered = true
    }
    val widgetAlpha by animateFloatAsState(
        targetValue = if (hasWidgetEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "compact_widget_alpha"
    )
    val widgetSlidePx by animateFloatAsState(
        targetValue = if (hasWidgetEntered) 0f else with(density) { 18.dp.toPx() },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "compact_widget_slide_y"
    )

    // Subtle live pulse for the live telemetry dot & hero condition badge
    val livePulseTransition = rememberInfiniteTransition(label = "compact_forecast_live_pulse")
    val liveHaloScale by livePulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "compact_live_halo_scale"
    )
    val liveHaloAlpha by livePulseTransition.animateFloat(
        initialValue = 0.52f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "compact_live_halo_alpha"
    )
    val heroIconPulseScale by livePulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "compact_hero_icon_pulse"
    )
    val heroIconFloatPx = with(LocalDensity.current) { 2.8.dp.toPx() }
    val heroIconFloatY by livePulseTransition.animateFloat(
        initialValue = -heroIconFloatPx,
        targetValue = heroIconFloatPx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "compact_hero_icon_float_y"
    )

    val cardGradient = Brush.linearGradient(
        colors = listOf(
            colorScheme.primaryContainer.copy(alpha = 0.42f),
            colorScheme.surfaceContainer
        )
    )

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = widgetAlpha
                translationY = widgetSlidePx
            }
            .animateContentSize()
            .testTag("compact_weather_forecast_widget"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surfaceContainer),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = androidx.compose.ui.graphics.Color.Transparent,
            border = BorderStroke(1.dp, colorScheme.outlineVariant)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Compact Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val liveColor = if (currentWeather.isLiveApi) colorScheme.tertiary else colorScheme.secondary
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .testTag("compact_weather_live_pulse_dot"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .graphicsLayer {
                                    scaleX = liveHaloScale
                                    scaleY = liveHaloScale
                                    alpha = liveHaloAlpha
                                }
                                .clip(CircleShape)
                                .background(liveColor)
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(liveColor)
                        )
                    }
                    Column {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentWeather.lastUpdatedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val unitInteraction = remember { MutableInteractionSource() }
                    val refreshInteraction = remember { MutableInteractionSource() }
                    val fullInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onToggleTempUnit,
                        interactionSource = unitInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surface,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .dashboardPressFeedback(unitInteraction, pressedScale = 0.90f)
                            .semantics { contentDescription = unitToggleCd }
                            .testTag("compact_weather_unit_toggle")
                    ) {
                        Text(
                            text = if (isFahrenheit) "°F" else "°C",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = onRefresh,
                        interactionSource = refreshInteraction,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .dashboardPressFeedback(refreshInteraction, pressedScale = 0.88f)
                            .testTag("compact_weather_refresh_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = refreshCd,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    TextButton(
                        onClick = onOpenFullWeather,
                        interactionSource = fullInteraction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .dashboardPressFeedback(fullInteraction, pressedScale = 0.94f)
                            .semantics { contentDescription = fullCd }
                            .testTag("compact_weather_full_button")
                    ) {
                        Text(
                            text = fullCtaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // 2. Current Snapshot + Micro-Metrics Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorScheme.surface.copy(alpha = 0.85f))
                    .bouncyDashboardClickable(pressedScale = 0.98f, onClick = onOpenFullWeather)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("compact_weather_current_summary"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val heroIconKind = CompactWeatherForecastMapper.classifyCondition(
                        currentWeather.condition
                    )
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = heroIconPulseScale
                                scaleY = heroIconPulseScale
                                translationY = heroIconFloatY
                            }
                            .testTag("compact_weather_hero_badge")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = heroIconKind.toVectorIcon(),
                                contentDescription = currentWeather.condition,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = CompactWeatherForecastMapper.formatTemp(
                                    currentWeather.tempCelsius,
                                    isFahrenheit = isFahrenheit,
                                    includeUnit = true
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = currentWeather.condition,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        val alertText = currentWeather.cycloneAlert
                        if (!alertText.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = stringResource(R.string.compact_forecast_alert_badge),
                                    tint = colorScheme.error,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = alertText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactMicroMetricPill(
                        icon = Icons.Default.WaterDrop,
                        label = currentWeather.humidity,
                        contentDesc = stringResource(R.string.compact_forecast_humidity),
                        cycleDurationMs = 2200
                    )
                    CompactMicroMetricPill(
                        icon = Icons.Default.Air,
                        label = currentWeather.windSpeedKmh,
                        contentDesc = stringResource(R.string.compact_forecast_wind),
                        cycleDurationMs = 1900
                    )
                }
            }

            // 2b. Interactive Forecast Mode Switcher (5-Day vs Hourly Rain) + Pin Home Widget CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dailyModeInteraction = remember { MutableInteractionSource() }
                    val hourlyModeInteraction = remember { MutableInteractionSource() }
                    val dailyModeBg by animateColorAsState(
                        targetValue = if (!showHourlyRainMode) colorScheme.primary else colorScheme.surfaceContainerHigh,
                        animationSpec = tween(200),
                        label = "compact_daily_mode_bg"
                    )
                    val hourlyModeBg by animateColorAsState(
                        targetValue = if (showHourlyRainMode) colorScheme.primary else colorScheme.surfaceContainerHigh,
                        animationSpec = tween(200),
                        label = "compact_hourly_mode_bg"
                    )
                    Surface(
                        onClick = { showHourlyRainMode = false },
                        interactionSource = dailyModeInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = dailyModeBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .dashboardPressFeedback(dailyModeInteraction, pressedScale = 0.92f)
                            .testTag("compact_weather_mode_daily_btn")
                    ) {
                        Text(
                            text = if (isOdia) "୫ ଦିନ" else stringResource(R.string.compact_forecast_mode_daily),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (!showHourlyRainMode) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        onClick = { showHourlyRainMode = true },
                        interactionSource = hourlyModeInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = hourlyModeBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .dashboardPressFeedback(hourlyModeInteraction, pressedScale = 0.92f)
                            .testTag("compact_weather_mode_hourly_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Umbrella,
                                contentDescription = null,
                                tint = if (showHourlyRainMode) colorScheme.onPrimary else colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isOdia) "ଘଣ୍ଟାୱାରୀ ବର୍ଷା" else stringResource(R.string.compact_forecast_mode_hourly),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (showHourlyRainMode) colorScheme.onPrimary else colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val pinWidgetInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        if (onOpenWidgetStudio != null) {
                            onOpenWidgetStudio()
                        } else {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, BalasoreQuickRainTempWidgetProvider::class.java)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
                                appWidgetManager.requestPinAppWidget(provider, null, null)
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ହୋମ୍ ସ୍କ୍ରିନ୍ ରେ ୱିଜେଟ୍ ଯୋଡ଼ିବାକୁ ନିଶ୍ଚିତ କରନ୍ତୁ" else "Confirm adding Baleshwar Temp & Rain widget to Home Screen",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    if (isOdia) "ହୋମ୍ ସ୍କ୍ରିନ୍ ଦବାଇ ରଖନ୍ତୁ -> Widgets -> Baleshwar Quick Temp & Rain"
                                    else "Long-press Home Screen -> Widgets -> Baleshwar Quick Temp & Rain",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    interactionSource = pinWidgetInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .dashboardPressFeedback(pinWidgetInteraction, pressedScale = 0.92f)
                        .testTag("compact_weather_pin_home_widget_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                            contentDescription = stringResource(R.string.compact_forecast_pin_widget),
                            tint = colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isOdia) "ହୋମ୍ ୱିଜେଟ୍" else "Home Widget",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSecondaryContainer,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3. Interactive Strip: Hourly Rain & Temp Forecast OR 5-Day Forecast
            if (showHourlyRainMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compact_weather_hourly_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    hourlySlots.forEachIndexed { index, slot ->
                        val isSelected = index == safeHourIdx
                        val containerColor = if (isSelected) {
                            colorScheme.primaryContainer
                        } else {
                            colorScheme.surface.copy(alpha = 0.72f)
                        }
                        val borderColor = if (isSelected) {
                            colorScheme.primary
                        } else {
                            colorScheme.outlineVariant.copy(alpha = 0.65f)
                        }
                        Surface(
                            onClick = { selectedHourIndex = index },
                            shape = RoundedCornerShape(12.dp),
                            color = containerColor,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("compact_weather_hour_chip_$index")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = slot.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = slot.conditionEmoji,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = CompactWeatherForecastMapper.formatTemp(slot.tempC, isFahrenheit),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "💧${slot.popPercentage}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = if (slot.popPercentage >= 45) FontWeight.Bold else FontWeight.Medium,
                                    color = if (slot.popPercentage >= 45) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
            // 3. Compact 5-Day Interactive Strip with Staggered Slide-In
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compact_weather_days_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEachIndexed { index, day ->
                    val isSelected = index == activeIdx
                    var hasDayEntered by remember(day.id) { mutableStateOf(false) }
                    LaunchedEffect(day.id) {
                        if (index > 0) {
                            delay(index * 42L)
                        }
                        hasDayEntered = true
                    }
                    val dayAlpha by animateFloatAsState(
                        targetValue = if (hasDayEntered) 1f else 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        label = "compact_day_alpha_$index"
                    )
                    val daySlideY by animateFloatAsState(
                        targetValue = if (hasDayEntered) 0f else with(density) { 12.dp.toPx() },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "compact_day_slide_y_$index"
                    )
                    val daySlideX by animateFloatAsState(
                        targetValue = if (hasDayEntered) 0f else with(density) { 8.dp.toPx() },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "compact_day_slide_x_$index"
                    )
                    val selectionScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.03f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "compact_day_select_scale_$index"
                    )

                    val containerColor = if (isSelected) {
                        colorScheme.primaryContainer
                    } else {
                        colorScheme.surface.copy(alpha = 0.72f)
                    }
                    val borderColor = if (isSelected) {
                        colorScheme.primary
                    } else {
                        colorScheme.outlineVariant.copy(alpha = 0.65f)
                    }

                    Surface(
                        onClick = {
                            if (onSelectDay != null) {
                                onSelectDay(index)
                            } else {
                                internalSelectedIdx = index
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = containerColor,
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                alpha = dayAlpha
                                translationY = daySlideY
                                translationX = daySlideX
                                scaleX = selectionScale
                                scaleY = selectionScale
                            }
                            .minimumInteractiveComponentSize()
                            .testTag("compact_weather_day_chip_$index")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isOdia) day.odiaShortLabel else day.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            PulsingConditionVectorIcon(
                                imageVector = day.iconKind.toVectorIcon(),
                                contentDescription = day.condition,
                                tint = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                iconSize = 18.dp,
                                enableFloat = true,
                                floatAmplitudeDp = if (index == 0 || isSelected) 2.4f else 1.4f,
                                pulseScaleMax = if (index == 0 || isSelected) 1.13f else 1.06f,
                                cycleDurationMs = 1950 + (index * 160)
                            )

                            Text(
                                text = "${CompactWeatherForecastMapper.formatTemp(day.highTempC, isFahrenheit)}/${CompactWeatherForecastMapper.formatTemp(day.lowTempC, isFahrenheit)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                maxLines = 1
                            )

                            Text(
                                text = "${day.rainChancePercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = if (day.rainChancePercent >= 50) colorScheme.primary else colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            }

            // 4. Selected Day or Selected Hour Quick Summary Strip with Smooth Slide-In
            AnimatedVisibility(
                visible = if (showHourlyRainMode) selectedHour != null else selectedDay != null,
                enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 } + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                if (showHourlyRainMode && selectedHour != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compact_weather_selected_hour_summary"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val rainAdvice = when {
                                selectedHour.popPercentage >= 60 -> if (isOdia) "ବର୍ଷା ସମ୍ଭାବନା ଅଧିକ • ଛତା ରଖନ୍ତୁ" else "Rain likely • Carry umbrella"
                                selectedHour.popPercentage >= 35 -> if (isOdia) "ହାଲୁକା ବର୍ଷା ସମ୍ଭାବନା" else "Isolated coastal showers possible"
                                else -> if (isOdia) "ଶୁଖିଲା ଓ ସୁହାବଣା ପାଗ" else "Mostly dry & pleasant"
                            }
                            Text(
                                text = "${selectedHour.timeLabel}: $rainAdvice",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CompactMicroMetricPill(
                                    icon = Icons.Default.Umbrella,
                                    label = "${selectedHour.popPercentage}%",
                                    contentDesc = stringResource(R.string.compact_forecast_rain)
                                )
                                CompactMicroMetricPill(
                                    icon = Icons.Default.Air,
                                    label = "${selectedHour.windKmh} km/h",
                                    contentDesc = stringResource(R.string.compact_forecast_wind)
                                )
                            }
                        }
                    }
                } else {
                selectedDay?.let { currentDay ->
                    AnimatedContent(
                        targetState = currentDay,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 }) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "compact_selected_day_content"
                    ) { day ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("compact_weather_selected_summary"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${if (isOdia) day.odiaShortLabel else day.shortLabel}: ${if (isOdia) day.odiaCondition else day.condition}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompactMicroMetricPill(
                                        icon = Icons.Default.Umbrella,
                                        label = "${day.rainChancePercent}%",
                                        contentDesc = stringResource(R.string.compact_forecast_rain),
                                        cycleDurationMs = 2300
                                    )
                                    CompactMicroMetricPill(
                                        icon = Icons.Default.Air,
                                        label = day.windSummary,
                                        contentDesc = stringResource(R.string.compact_forecast_wind),
                                        cycleDurationMs = 1950
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
        }
    }
}

@Composable
private fun CompactMicroMetricPill(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    cycleDurationMs: Int = 2100
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.75f))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        PulsingConditionVectorIcon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = colorScheme.primary,
            iconSize = 13.dp,
            enableFloat = true,
            floatAmplitudeDp = 1.6f,
            pulseScaleMax = 1.10f,
            cycleDurationMs = cycleDurationMs
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            maxLines = 1
        )
    }
}
