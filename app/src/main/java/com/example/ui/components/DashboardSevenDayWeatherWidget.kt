package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreForecastDay
import com.example.data.model.WeatherInfo
import com.example.data.remote.OpenWeatherDailyForecast
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import com.example.util.BalasoreHapticHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * UI model for a single row in the standalone dashboard 7-day weather forecast widget.
 */
data class DashboardSevenDayRowUi(
    val id: String,
    val dayIndex: Int,
    val dayName: String,
    val odiaDayName: String,
    val dateLabel: String,
    val condition: String,
    val odiaCondition: String,
    val highTempC: Int,
    val lowTempC: Int,
    val rainChancePercent: Int,
    val windSummary: String,
    val humiditySummary: String,
    val uvIndex: Int,
    val iconKind: CompactWeatherIconKind,
    val coastalTipEn: String,
    val coastalTipOd: String
)

/**
 * Pure, unit-testable mapping and layout math helpers for [DashboardSevenDayWeatherWidget].
 */
object DashboardSevenDayForecastHelper {
    private val ODIA_WEEKDAYS = mapOf(
        Calendar.SUNDAY to "ରବିବାର",
        Calendar.MONDAY to "ସୋମବାର",
        Calendar.TUESDAY to "ମଙ୍ଗଳବାର",
        Calendar.WEDNESDAY to "ବୁଧବାର",
        Calendar.THURSDAY to "ଗୁରୁବାର",
        Calendar.FRIDAY to "ଶୁକ୍ରବାର",
        Calendar.SATURDAY to "ଶନିବାର"
    )

    fun buildSevenDayRows(
        openWeatherForecast: List<OpenWeatherDailyForecast>,
        fallbackForecastDays: List<BalasoreForecastDay>,
        currentWeather: WeatherInfo
    ): List<DashboardSevenDayRowUi> {
        val baseRows = mutableListOf<DashboardSevenDayRowUi>()
        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val dateFmt = SimpleDateFormat("d MMM", Locale.ENGLISH)

        if (openWeatherForecast.isNotEmpty()) {
            openWeatherForecast.take(7).forEachIndexed { idx, item ->
                val cond = item.conditionDesc.ifBlank { item.conditionMain }.ifBlank { currentWeather.condition }
                val rain = item.popPercent.coerceIn(0, 100)
                val wind = item.windSpeedKmh.roundToInt().coerceAtLeast(0)
                baseRows.add(
                    DashboardSevenDayRowUi(
                        id = "owm7_${item.dayIndex}_$idx",
                        dayIndex = idx,
                        dayName = normalizeDayName(item.dayName, idx),
                        odiaDayName = when (idx) {
                            0 -> "ଆଜି"
                            1 -> "କାଲି"
                            else -> item.odiaDayName.ifBlank { weekdayOdiaOffset(idx) }
                        },
                        dateLabel = item.dateLabel.ifBlank { dateOffsetLabel(idx, dateFmt) },
                        condition = cond.replaceFirstChar { it.uppercase() },
                        odiaCondition = translateConditionOdia(cond),
                        highTempC = item.tempMax.roundToInt(),
                        lowTempC = item.tempMin.roundToInt(),
                        rainChancePercent = rain,
                        windSummary = "$wind km/h",
                        humiditySummary = "${item.avgHumidity.coerceIn(0, 100)}%",
                        uvIndex = item.uvIndexEstimate.coerceIn(1, 12),
                        iconKind = CompactWeatherForecastMapper.classifyCondition(cond, item.iconCode, rain),
                        coastalTipEn = coastalTipEnglish(rain, wind),
                        coastalTipOd = coastalTipOdia(rain, wind)
                    )
                )
            }
        } else if (fallbackForecastDays.isNotEmpty()) {
            fallbackForecastDays.take(7).forEachIndexed { idx, day ->
                val rain = day.rainProbability.coerceIn(0, 100)
                val windNum = extractFirstInt(day.windSummary, 16)
                baseRows.add(
                    DashboardSevenDayRowUi(
                        id = "fb7_${day.id}_$idx",
                        dayIndex = idx,
                        dayName = normalizeDayName(day.dayLabel, idx),
                        odiaDayName = when (idx) {
                            0 -> "ଆଜି"
                            1 -> "କାଲି"
                            else -> day.odiaDayLabel.ifBlank { weekdayOdiaOffset(idx) }
                        },
                        dateLabel = dateOffsetLabel(idx, dateFmt),
                        condition = day.condition.ifBlank { currentWeather.condition },
                        odiaCondition = day.odiaCondition.ifBlank { translateConditionOdia(day.condition) },
                        highTempC = day.highTempC,
                        lowTempC = day.lowTempC,
                        rainChancePercent = rain,
                        windSummary = day.windSummary.ifBlank { currentWeather.windSpeedKmh },
                        humiditySummary = day.humidity.ifBlank { currentWeather.humidity },
                        uvIndex = if (rain >= 50) 4 else 7,
                        iconKind = CompactWeatherForecastMapper.classifyCondition(day.condition, "", rain),
                        coastalTipEn = coastalTipEnglish(rain, windNum),
                        coastalTipOd = coastalTipOdia(rain, windNum)
                    )
                )
            }
        }

        // Guarantee exactly 7 days by extending gently from live current weather / last known day
        val anchorHigh = baseRows.firstOrNull()?.highTempC ?: (currentWeather.tempCelsius + 2).coerceAtMost(45)
        val anchorLow = baseRows.firstOrNull()?.lowTempC ?: (currentWeather.tempCelsius - 4).coerceAtLeast(14)
        val baseWind = extractFirstInt(currentWeather.windSpeedKmh, 16)
        val baseHumidity = extractFirstInt(currentWeather.humidity, 72)

        val patternDeltas = listOf(0, 0, -1, -2, -1, 0, 1)
        val patternRain = listOf(
            if (currentWeather.precipitationMm > 0.5) 60 else 20,
            25, 40, 55, 25, 15, 20
        )
        val patternConditions = listOf(
            currentWeather.condition.ifBlank { "Partly Cloudy" },
            "Coastal Breeze",
            "Scattered Clouds",
            "Light Showers",
            "Mostly Clear",
            "Bright Sunshine",
            "Warm Sea Breeze"
        )

        while (baseRows.size < 7) {
            val idx = baseRows.size
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, idx) }
            val dayLabel = when (idx) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> dayFmt.format(cal.time)
            }
            val odiaLabel = when (idx) {
                0 -> "ଆଜି"
                1 -> "କାଲି"
                else -> ODIA_WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK)] ?: "ଦିନ ${idx + 1}"
            }
            val rain = patternRain[idx % patternRain.size]
            val wind = (baseWind + ((idx % 3) - 1) * 3).coerceIn(8, 38)
            val cond = patternConditions[idx % patternConditions.size]
            val high = (anchorHigh + patternDeltas[idx % patternDeltas.size]).coerceIn(18, 46)
            val low = (anchorLow + (patternDeltas[idx % patternDeltas.size] / 2)).coerceIn(12, high - 2)
            baseRows.add(
                DashboardSevenDayRowUi(
                    id = "proj7_$idx",
                    dayIndex = idx,
                    dayName = dayLabel,
                    odiaDayName = odiaLabel,
                    dateLabel = dateFmt.format(cal.time),
                    condition = cond,
                    odiaCondition = translateConditionOdia(cond),
                    highTempC = high,
                    lowTempC = low,
                    rainChancePercent = rain,
                    windSummary = "$wind km/h",
                    humiditySummary = "${(baseHumidity + (if (rain >= 40) 8 else -4)).coerceIn(35, 95)}%",
                    uvIndex = if (rain >= 45) 4 else 7,
                    iconKind = CompactWeatherForecastMapper.classifyCondition(cond, "", rain),
                    coastalTipEn = coastalTipEnglish(rain, wind),
                    coastalTipOd = coastalTipOdia(rain, wind)
                )
            )
        }

        return baseRows.take(7)
    }

    fun computeWeekTemperatureRange(rows: List<DashboardSevenDayRowUi>): Pair<Int, Int> {
        if (rows.isEmpty()) return 20 to 34
        val minT = rows.minOf { it.lowTempC }
        val maxT = rows.maxOf { it.highTempC }
        return if (maxT <= minT) minT to (minT + 1) else minT to maxT
    }

    /**
     * Returns normalized (startFraction, widthFraction) inside 0f..1f for a day's min/max span bar.
     */
    fun computeTempBarBounds(
        lowTempC: Int,
        highTempC: Int,
        weekMinC: Int,
        weekMaxC: Int
    ): Pair<Float, Float> {
        val span = (weekMaxC - weekMinC).coerceAtLeast(1).toFloat()
        val start = ((lowTempC - weekMinC).toFloat() / span).coerceIn(0f, 0.92f)
        val rawEnd = ((highTempC - weekMinC).toFloat() / span).coerceIn(start + 0.08f, 1f)
        val width = (rawEnd - start).coerceIn(0.08f, 1f - start)
        return start to width
    }

    fun formatTemp(tempC: Int, isFahrenheit: Boolean): String =
        CompactWeatherForecastMapper.formatTemp(tempC, isFahrenheit = isFahrenheit, includeUnit = false)

    private fun normalizeDayName(raw: String, index: Int): String {
        if (index == 0) return "Today"
        if (index == 1 && raw.contains("tmr", ignoreCase = true)) return "Tomorrow"
        return raw.trim().ifBlank {
            if (index == 1) "Tomorrow" else {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, index) }
                SimpleDateFormat("EEE", Locale.ENGLISH).format(cal.time)
            }
        }
    }

    private fun weekdayOdiaOffset(offsetDays: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
        return ODIA_WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK)] ?: "ଦିନ ${offsetDays + 1}"
    }

    private fun dateOffsetLabel(offsetDays: Int, fmt: SimpleDateFormat): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
        return fmt.format(cal.time)
    }

    private fun extractFirstInt(raw: String, fallback: Int): Int {
        return Regex("\\d+").find(raw)?.value?.toIntOrNull() ?: fallback
    }

    private fun coastalTipEnglish(rainPercent: Int, windKmh: Int): String = when {
        rainPercent >= 65 || windKmh >= 28 -> "Keep rain gear handy; rough sea conditions possible at Chandipur."
        rainPercent >= 40 -> "Passing coastal showers likely—plan beach walks around midday breaks."
        windKmh >= 20 -> "Breezy shoreline conditions—great for late afternoon sightseeing."
        else -> "Clear & calm—ideal for Chandipur low-tide walk & heritage visits."
    }

    private fun coastalTipOdia(rainPercent: Int, windKmh: Int): String = when {
        rainPercent >= 65 || windKmh >= 28 -> "ବର୍ଷା ଓ ଦ୍ରୁତ ପବନ ସମ୍ଭାବନା—ଚାନ୍ଦିପୁର ବେଳାଭୂମିରେ ସତର୍କ ରୁହନ୍ତୁ।"
        rainPercent >= 40 -> "ହାଲୁକା ଉପକୂଳ ବର୍ଷା ସମ୍ଭାବନା—ଭ୍ରମଣ ସମୟରେ ଛତା ସାଙ୍ଗରେ ରଖନ୍ତୁ।"
        windKmh >= 20 -> "ସାମୁଦ୍ରିକ ପବନ—ଅପରାହ୍ନ ଭ୍ରମଣ ପାଇଁ ମନୋରମ ପାଣିପାଗ।"
        else -> "ସଫା ଆକାଶ—ଚାନ୍ଦିପୁର ଜୁଆର ଦର୍ଶନ ଓ ଐତିହ୍ୟ ଭ୍ରମଣ ପାଇଁ ଉତ୍ତମ ଦିନ।"
    }

    private fun translateConditionOdia(condition: String): String {
        val lower = condition.lowercase()
        return when {
            lower.contains("thunder") || lower.contains("storm") || lower.contains("squall") -> "ବଜ୍ରପାତ ଓ ବର୍ଷା"
            lower.contains("rain") || lower.contains("shower") || lower.contains("drizzle") -> "ବର୍ଷା ସମ୍ଭାବନା"
            lower.contains("cloud") || lower.contains("overcast") -> "ଆଂଶିକ ମେଘୁଆ"
            lower.contains("breeze") || lower.contains("wind") -> "ଉପକୂଳ ପବନ"
            else -> "ସଫା ଆକାଶ"
        }
    }
}

private fun CompactWeatherIconKind.toForecastIcon(): ImageVector = when (this) {
    CompactWeatherIconKind.SUNNY -> Icons.Default.WbSunny
    CompactWeatherIconKind.BREEZE -> Icons.Default.Air
    CompactWeatherIconKind.CLOUDY -> Icons.Default.Cloud
    CompactWeatherIconKind.RAIN -> Icons.Default.Umbrella
    CompactWeatherIconKind.THUNDER -> Icons.Default.Thunderstorm
}

private fun CompactWeatherIconKind.tintColor(): Color = when (this) {
    CompactWeatherIconKind.SUNNY -> AmberGold
    CompactWeatherIconKind.BREEZE -> OceanBlue
    CompactWeatherIconKind.CLOUDY -> Color(0xFF64748B)
    CompactWeatherIconKind.RAIN -> Color(0xFF0284C7)
    CompactWeatherIconKind.THUNDER -> CoralOrange
}

/**
 * Standalone 7-day weather forecast dashboard widget featuring an atmospheric header,
 * proportional temperature range bars, rain chance capsules, live unit conversion flip,
 * spring press feedback on every control, and expandable per-day coastal advisories.
 */
@Composable
fun DashboardSevenDayWeatherWidget(
    currentWeather: WeatherInfo,
    openWeatherForecast: List<OpenWeatherDailyForecast>,
    fallbackForecastDays: List<BalasoreForecastDay>,
    language: AppLanguage,
    isFahrenheit: Boolean,
    isLoading: Boolean,
    onToggleTempUnit: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFullWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia

    val rows = remember(openWeatherForecast, fallbackForecastDays, currentWeather) {
        DashboardSevenDayForecastHelper.buildSevenDayRows(
            openWeatherForecast = openWeatherForecast,
            fallbackForecastDays = fallbackForecastDays,
            currentWeather = currentWeather
        )
    }
    val (weekMinC, weekMaxC) = remember(rows) {
        DashboardSevenDayForecastHelper.computeWeekTemperatureRange(rows)
    }
    val peakRainDay = remember(rows) { rows.maxByOrNull { it.rainChancePercent } }
    val isLiveSource = openWeatherForecast.isNotEmpty()

    var expandedDayIndex by remember { mutableIntStateOf(0) }

    val refreshTransition = rememberInfiniteTransition(label = "seven_day_refresh_spin")
    val spinDegrees by refreshTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isLoading) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seven_day_refresh_degrees"
    )

    val unitToggleInteraction = remember { MutableInteractionSource() }
    val refreshInteraction = remember { MutableInteractionSource() }
    val fullForecastInteraction = remember { MutableInteractionSource() }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DashboardSpringSpecs.cardExpandSizeSpring())
            .testTag("dashboard_seven_day_weather_widget"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Atmospheric Maritime Gradient Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                OceanBlueDark,
                                OceanBlue,
                                Color(0xFF0E7490)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = "7-Day Weather Outlook",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (isOdia) "୭-ଦିନିଆ ପାଣିପାଗ ପୂର୍ବାନୁମାନ" else "7-Day Forecast",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isLiveSource) {
                                        if (isOdia) "ବାଲେଶ୍ୱର • ଲାଇଭ୍ ଉପକୂଳ ତଥ୍ୟ" else "Balasore • Live coastal feed"
                                    } else {
                                        if (isOdia) "ବାଲେଶ୍ୱର • ଆନୁମାନିକ ୭-ଦିନିଆ ଧାରା" else "Balasore • Projected 7-day trend"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = {
                                    BalasoreHapticHelper.vibrateToggle(context)
                                    onToggleTempUnit()
                                },
                                interactionSource = unitToggleInteraction,
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .dashboardPressFeedback(unitToggleInteraction, pressedScale = 0.90f)
                                    .testTag("seven_day_widget_unit_toggle")
                            ) {
                                AnimatedContent(
                                    targetState = if (isFahrenheit) "°F" else "°C",
                                    transitionSpec = {
                                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.82f))
                                            .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.82f))
                                    },
                                    label = "seven_day_unit_label"
                                ) { label ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = MonoFontFamily
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    BalasoreHapticHelper.vibrateButtonClick(context)
                                    onRefresh()
                                },
                                interactionSource = refreshInteraction,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .dashboardPressFeedback(refreshInteraction, pressedScale = 0.88f)
                                    .testTag("seven_day_widget_refresh_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh 7-Day Forecast",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .rotate(if (isLoading) spinDegrees else 0f)
                                )
                            }
                        }
                    }

                    // Compact weekly summary telemetry strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isOdia) {
                                    "ତାପମାନ: ${DashboardSevenDayForecastHelper.formatTemp(weekMinC, isFahrenheit)}–${DashboardSevenDayForecastHelper.formatTemp(weekMaxC, isFahrenheit)}"
                                } else {
                                    "Range ${DashboardSevenDayForecastHelper.formatTemp(weekMinC, isFahrenheit)}–${DashboardSevenDayForecastHelper.formatTemp(weekMaxC, isFahrenheit)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = MonoFontFamily
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                maxLines = 1
                            )
                        }
                        if (peakRainDay != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (peakRainDay.rainChancePercent >= 45) {
                                    AmberGold.copy(alpha = 0.28f)
                                } else {
                                    EmeraldGreen.copy(alpha = 0.28f)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WaterDrop,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isOdia) {
                                            "ସର୍ବାଧିକ ବର୍ଷା: ${peakRainDay.rainChancePercent}%"
                                        } else {
                                            "Peak rain ${peakRainDay.rainChancePercent}% (${peakRainDay.dayName.take(3)})"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7 Interactive Forecast Rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEachIndexed { index, row ->
                    val isSelected = expandedDayIndex == index
                    SevenDayInteractiveRow(
                        row = row,
                        weekMinC = weekMinC,
                        weekMaxC = weekMaxC,
                        isFahrenheit = isFahrenheit,
                        isOdia = isOdia,
                        isToday = index == 0,
                        isExpanded = isSelected,
                        onToggleExpand = {
                            BalasoreHapticHelper.vibrateToggle(context)
                            expandedDayIndex = if (isSelected) -1 else index
                        }
                    )
                    if (index < rows.lastIndex && !isSelected) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            // Footer CTA to Full Weather & Tide Dashboard
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Waves,
                        contentDescription = null,
                        tint = OceanBlue,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isOdia) "ବିସ୍ତୃତ ବିବରଣୀ ପାଇଁ ଯେକୌଣସି ଦିନ ଟ୍ୟାପ୍ କରନ୍ତୁ" else "Tap any day for wind, humidity & tide tip",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        BalasoreHapticHelper.vibrateButtonClick(context)
                        onOpenFullWeather()
                    },
                    interactionSource = fullForecastInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .dashboardPressFeedback(fullForecastInteraction, pressedScale = 0.94f)
                        .testTag("seven_day_widget_open_full_btn")
                ) {
                    Text(
                        text = if (isOdia) "ସମ୍ପୂର୍ଣ୍ଣ ପାଣିପାଗ" else "Full Weather",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Full Weather Screen",
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SevenDayInteractiveRow(
    row: DashboardSevenDayRowUi,
    weekMinC: Int,
    weekMaxC: Int,
    isFahrenheit: Boolean,
    isOdia: Boolean,
    isToday: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = when {
            isExpanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 200),
        label = "seven_day_row_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 200),
        label = "seven_day_row_border"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "seven_day_chevron_rotation"
    )

    val (targetStartFrac, targetWidthFrac) = remember(row.lowTempC, row.highTempC, weekMinC, weekMaxC) {
        DashboardSevenDayForecastHelper.computeTempBarBounds(row.lowTempC, row.highTempC, weekMinC, weekMaxC)
    }
    val animStartFrac by animateFloatAsState(
        targetValue = targetStartFrac,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "seven_day_bar_start"
    )
    val animWidthFrac by animateFloatAsState(
        targetValue = targetWidthFrac,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "seven_day_bar_width"
    )

    val todayPulseTransition = rememberInfiniteTransition(label = "today_dot_pulse")
    val todayDotScale by todayPulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isToday) 1.28f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "today_dot_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dashboardPressFeedback(interactionSource, pressedScale = 0.98f, pressedAlpha = 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(14.dp))
            .clickable(interactionSource = interactionSource, indication = androidx.compose.foundation.LocalIndication.current) {
                onToggleExpand()
            }
            .testTag("seven_day_row_${row.dayIndex}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Day Name & Date
            Column(modifier = Modifier.width(66.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .graphicsLayer {
                                    scaleX = todayDotScale
                                    scaleY = todayDotScale
                                }
                                .clip(CircleShape)
                                .background(OceanBlue)
                        )
                    }
                    Text(
                        text = if (isOdia) row.odiaDayName else row.dayName.take(8),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isToday || isExpanded) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = row.dateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // Condition Icon Badge
            val iconTint = row.iconKind.tintColor()
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = iconTint.copy(alpha = 0.14f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = row.iconKind.toForecastIcon(),
                        contentDescription = if (isOdia) row.odiaCondition else row.condition,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Rain Chance Pill
            Row(
                modifier = Modifier.width(42.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WaterDrop,
                    contentDescription = "Rain Probability",
                    tint = if (row.rainChancePercent >= 40) OceanBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "${row.rainChancePercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = if (row.rainChancePercent >= 40) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.5.sp
                    ),
                    color = if (row.rainChancePercent >= 40) OceanBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // Low Temp
            AnimatedContent(
                targetState = DashboardSevenDayForecastHelper.formatTemp(row.lowTempC, isFahrenheit),
                transitionSpec = {
                    (fadeIn(tween(160)) + slideInVertically { it / 3 })
                        .togetherWith(fadeOut(tween(110)) + slideOutVertically { -it / 3 })
                        .using(SizeTransform(clip = false))
                },
                label = "seven_day_low_temp_${row.dayIndex}"
            ) { lowText ->
                Text(
                    text = lowText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(28.dp),
                    maxLines = 1
                )
            }

            // Proportional Thermal Range Bar
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                val trackWidth = maxWidth
                val barOffset = trackWidth * animStartFrac
                val barWidth = (trackWidth * animWidthFrac).coerceAtLeast(8.dp)
                Box(
                    modifier = Modifier
                        .offset(x = barOffset)
                        .width(barWidth)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF38BDF8),
                                    AmberGold,
                                    CoralOrange
                                )
                            )
                        )
                )
            }

            // High Temp
            AnimatedContent(
                targetState = DashboardSevenDayForecastHelper.formatTemp(row.highTempC, isFahrenheit),
                transitionSpec = {
                    (fadeIn(tween(160)) + slideInVertically { -it / 3 })
                        .togetherWith(fadeOut(tween(110)) + slideOutVertically { it / 3 })
                        .using(SizeTransform(clip = false))
                },
                label = "seven_day_high_temp_${row.dayIndex}"
            ) { highText ->
                Text(
                    text = highText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = MonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(28.dp),
                    maxLines = 1
                )
            }

            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Collapse forecast details" else "Expand forecast details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(tween(180)) + expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(130)) + shrinkVertically(tween(150))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                Text(
                    text = if (isOdia) row.odiaCondition else row.condition,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ForecastDetailPill(
                        label = if (isOdia) "ପବନ" else "Wind",
                        value = row.windSummary,
                        modifier = Modifier.weight(1f)
                    )
                    ForecastDetailPill(
                        label = if (isOdia) "ଆର୍ଦ୍ରତା" else "Humidity",
                        value = row.humiditySummary,
                        modifier = Modifier.weight(1f)
                    )
                    ForecastDetailPill(
                        label = "UV",
                        value = "${row.uvIndex}",
                        modifier = Modifier.weight(0.75f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isOdia) row.coastalTipOd else row.coastalTipEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastDetailPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
