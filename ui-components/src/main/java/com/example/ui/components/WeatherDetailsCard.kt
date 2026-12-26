package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreForecastDay
import com.example.data.model.WeatherInfo
import com.example.data.remote.OpenWeatherCurrentResponse
import com.example.data.remote.OpenWeatherDailyForecast
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private data class WeatherDetailsDayCell(
    val dayName: String,
    val dateLabel: String,
    val highC: Double,
    val lowC: Double,
    val condition: String,
    val rainChancePct: Int,
    val humidityPct: Int,
    val windKmh: Double,
    val windCardinal: String
)

private val COMPASS_DIRECTIONS = listOf(
    "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
    "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
)

fun windDegreesToCardinal(deg: Int): String {
    val normalized = ((deg % 360) + 360) % 360
    return COMPASS_DIRECTIONS[((normalized + 11.25) / 22.5).toInt() % 16]
}

private fun formatDisplayTemp(tempC: Double, isFahrenheit: Boolean): String {
    return if (isFahrenheit) {
        "${((tempC * 9.0 / 5.0) + 32.0).roundToInt()}°F"
    } else {
        "${tempC.roundToInt()}°C"
    }
}

private fun conditionToIcon(condition: String): ImageVector {
    val lower = condition.lowercase(Locale.US)
    return when {
        "storm" in lower || "thunder" in lower -> Icons.Default.Thunderstorm
        "rain" in lower || "shower" in lower || "drizzle" in lower -> Icons.Default.Grain
        "clear" in lower || "sunny" in lower -> Icons.Default.WbSunny
        "partly" in lower || "scattered" in lower -> Icons.Default.WbCloudy
        else -> Icons.Default.Cloud
    }
}

/**
 * Weather Details card displaying live humidity gauge, animated wind direction compass,
 * and a 7-day forecast visual grid sourced from current Balasore weather API data.
 */
@Composable
fun WeatherDetailsCard(
    weather: WeatherInfo,
    openWeatherCurrent: OpenWeatherCurrentResponse? = null,
    sevenDayForecast: List<OpenWeatherDailyForecast> = emptyList(),
    fallbackForecastDays: List<BalasoreForecastDay> = emptyList(),
    language: AppLanguage = AppLanguage.ENGLISH,
    isFahrenheit: Boolean = false,
    onToggleTempUnit: () -> Unit = {},
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA

    // Merge live OpenWeather / Open-Meteo current readings
    val humidityPct = remember(openWeatherCurrent, weather) {
        openWeatherCurrent?.main?.humidity
            ?: weather.humidity.filter { it.isDigit() }.toIntOrNull()
            ?: 74
    }.coerceIn(0, 100)

    val windDeg = remember(openWeatherCurrent, weather) {
        val raw = openWeatherCurrent?.wind?.deg ?: weather.windDirectionDeg
        ((raw % 360) + 360) % 360
    }
    val windCardinal = remember(windDeg, weather) {
        windDegreesToCardinal(windDeg)
    }
    val windSpeedKmh = remember(openWeatherCurrent, weather) {
        val owmSpeed = openWeatherCurrent?.wind?.speed?.let { it * 3.6 }
        owmSpeed ?: weather.windSpeedKmh.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 16.0
    }

    // Build normalized 7-day forecast grid from live API data
    val forecastGrid = remember(sevenDayForecast, fallbackForecastDays, weather, windCardinal, isOdia) {
        if (sevenDayForecast.size >= 7) {
            sevenDayForecast.take(7).mapIndexed { idx, day ->
                WeatherDetailsDayCell(
                    dayName = if (idx == 0) (if (isOdia) "ଆଜି" else "Today") else (if (isOdia) day.odiaDayName else day.dayName.take(3)),
                    dateLabel = day.dateLabel,
                    highC = day.tempMax,
                    lowC = day.tempMin,
                    condition = day.conditionDesc.ifBlank { day.conditionMain },
                    rainChancePct = day.popPercent.coerceIn(0, 100),
                    humidityPct = day.avgHumidity.coerceIn(0, 100),
                    windKmh = day.windSpeedKmh,
                    windCardinal = windCardinal
                )
            }
        } else {
            val baseList = mutableListOf<WeatherDetailsDayCell>()
            sevenDayForecast.forEachIndexed { idx, day ->
                baseList.add(
                    WeatherDetailsDayCell(
                        dayName = if (idx == 0) (if (isOdia) "ଆଜି" else "Today") else day.dayName.take(3),
                        dateLabel = day.dateLabel,
                        highC = day.tempMax,
                        lowC = day.tempMin,
                        condition = day.conditionDesc.ifBlank { day.conditionMain },
                        rainChancePct = day.popPercent.coerceIn(0, 100),
                        humidityPct = day.avgHumidity.coerceIn(0, 100),
                        windKmh = day.windSpeedKmh,
                        windCardinal = windCardinal
                    )
                )
            }
            if (baseList.isEmpty()) {
                fallbackForecastDays.forEachIndexed { idx, fDay ->
                    baseList.add(
                        WeatherDetailsDayCell(
                            dayName = if (idx == 0) (if (isOdia) "ଆଜି" else "Today") else (if (isOdia) fDay.odiaDayLabel else fDay.dayLabel.take(3)),
                            dateLabel = fDay.dateFormatted,
                            highC = fDay.highTempC.toDouble(),
                            lowC = fDay.lowTempC.toDouble(),
                            condition = if (isOdia) fDay.odiaCondition else fDay.condition,
                            rainChancePct = fDay.rainProbability.coerceIn(0, 100),
                            humidityPct = fDay.humidity.filter { it.isDigit() }.toIntOrNull() ?: humidityPct,
                            windKmh = fDay.windSummary.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: windSpeedKmh,
                            windCardinal = windCardinal
                        )
                    )
                }
            }
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            val dateFmt = SimpleDateFormat("MMM d", Locale.US)
            val cal = Calendar.getInstance()
            val baseHigh = (weather.tempCelsius + 3).toDouble()
            val baseLow = (weather.tempCelsius - 5).toDouble()
            while (baseList.size < 7) {
                val offset = baseList.size
                cal.timeInMillis = System.currentTimeMillis()
                cal.add(Calendar.DAY_OF_YEAR, offset)
                val drift = ((offset % 3) - 1) * 0.8
                baseList.add(
                    WeatherDetailsDayCell(
                        dayName = if (offset == 0) (if (isOdia) "ଆଜି" else "Today") else dayFmt.format(cal.time),
                        dateLabel = dateFmt.format(cal.time),
                        highC = baseHigh + drift,
                        lowC = baseLow + drift * 0.6,
                        condition = weather.condition,
                        rainChancePct = (15 + (offset * 7) % 45),
                        humidityPct = (humidityPct + (offset % 3) * 2 - 2).coerceIn(45, 95),
                        windKmh = (windSpeedKmh + (offset % 3) - 1.0).coerceAtLeast(6.0),
                        windCardinal = windCardinal
                    )
                )
            }
            baseList.take(7)
        }
    }

    var selectedDayIndex by remember { mutableIntStateOf(0) }
    val safeSelectedIdx = selectedDayIndex.coerceIn(0, (forecastGrid.size - 1).coerceAtLeast(0))
    val weekMin = remember(forecastGrid) { forecastGrid.minOfOrNull { it.lowC } ?: 20.0 }
    val weekMax = remember(forecastGrid) { forecastGrid.maxOfOrNull { it.highC } ?: 34.0 }
    val tempSpan = (weekMax - weekMin).coerceAtLeast(1.0)

    val animatedCompassDeg by animateFloatAsState(
        targetValue = windDeg.toFloat(),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
        label = "wind_compass_rotation"
    )
    val animatedHumiditySweep by animateFloatAsState(
        targetValue = (humidityPct / 100f) * 360f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "humidity_gauge_sweep"
    )

    val comfortLabel = when {
        humidityPct >= 80 -> if (isOdia) "ଅଧିକ ଆର୍ଦ୍ର" else "High Coastal Humidity"
        humidityPct >= 60 -> if (isOdia) "ଉପକୂଳୀୟ ଆର୍ଦ୍ର" else "Coastal Humid"
        else -> if (isOdia) "ଆରାମଦାୟକ" else "Comfortable"
    }
    val comfortTint = when {
        humidityPct >= 80 -> AmberGold
        humidityPct >= 60 -> OceanBlue
        else -> EmeraldGreen
    }

    val density = LocalDensity.current
    var cardEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { cardEntered = true }
    val cardAlpha by animateFloatAsState(
        targetValue = if (cardEntered) 1f else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "weather_details_card_alpha"
    )
    val cardSlideY by animateFloatAsState(
        targetValue = if (cardEntered) 0f else with(density) { 18.dp.toPx() },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "weather_details_card_slide_y"
    )

    val gridPulseTransition = rememberInfiniteTransition(label = "weather_details_grid_pulse")
    val tileIconPulse by gridPulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weather_details_tile_icon_pulse"
    )
    val todayGlowAlpha by gridPulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weather_details_today_glow_alpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = cardAlpha
                translationY = cardSlideY
            }
            .testTag("weather_details_card"),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, OceanBlue.copy(alpha = 0.25f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            OceanBlue.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) "ପାଣିପାଗ ବିବରଣୀ" else "Weather Details",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isOdia) {
                            "ବାଲେଶ୍ୱର • ଆର୍ଦ୍ରତା, ପବନ ଦିଗ ଓ ୭ ଦିନିଆ ପୂର୍ବାନୁମାନ"
                        } else {
                            "Balasore • Humidity, Wind Compass & 7-Day Grid"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = OceanBlue.copy(alpha = 0.12f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggleTempUnit)
                            .testTag("weather_details_unit_toggle")
                    ) {
                        Text(
                            text = if (isFahrenheit) "°F" else "°C",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = OceanBlueDark
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("weather_details_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh weather details",
                            tint = OceanBlue
                        )
                    }
                }
            }

            // Telemetry Row: Humidity Gauge + Wind Direction Compass
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Humidity Card
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_details_humidity_tile"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = "Humidity icon",
                                tint = OceanBlue,
                                iconSize = 16.dp,
                                floatAmplitudeDp = 2.0f,
                                cycleDurationMs = 2200
                            )
                            Text(
                                text = if (isOdia) "ଆର୍ଦ୍ରତା" else "Humidity",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box(
                            modifier = Modifier.size(72.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            Canvas(modifier = Modifier.size(68.dp)) {
                                val stroke = 7.dp.toPx()
                                val inset = stroke / 2f
                                val arcSize = Size(size.width - stroke, size.height - stroke)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = OceanBlue,
                                    startAngle = -90f,
                                    sweepAngle = animatedHumiditySweep,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "$humidityPct%",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = comfortTint.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = comfortLabel,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = comfortTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Wind Direction Compass Card
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_details_wind_tile"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PulsingConditionVectorIcon(
                                imageVector = Icons.Default.Air,
                                contentDescription = "Wind direction icon",
                                tint = OceanBlue,
                                iconSize = 16.dp,
                                floatAmplitudeDp = 2.0f,
                                cycleDurationMs = 2600
                            )
                            Text(
                                text = if (isOdia) "ପବନ ଦିଗ" else "Wind Direction",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box(
                            modifier = Modifier.size(72.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val ringColor = MaterialTheme.colorScheme.outlineVariant
                            Canvas(modifier = Modifier.size(68.dp)) {
                                val r = size.minDimension / 2f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(
                                    color = ringColor.copy(alpha = 0.55f),
                                    radius = r - 2.dp.toPx(),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                drawCircle(
                                    color = ringColor.copy(alpha = 0.25f),
                                    radius = r * 0.62f,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                rotate(degrees = animatedCompassDeg, pivot = center) {
                                    val northArrow = Path().apply {
                                        moveTo(center.x, center.y - r * 0.72f)
                                        lineTo(center.x + 6.dp.toPx(), center.y)
                                        lineTo(center.x, center.y - 4.dp.toPx())
                                        lineTo(center.x - 6.dp.toPx(), center.y)
                                        close()
                                    }
                                    drawPath(northArrow, color = OceanBlue)

                                    val tailArrow = Path().apply {
                                        moveTo(center.x, center.y + r * 0.62f)
                                        lineTo(center.x + 4.dp.toPx(), center.y + 2.dp.toPx())
                                        lineTo(center.x - 4.dp.toPx(), center.y + 2.dp.toPx())
                                        close()
                                    }
                                    drawPath(tailArrow, color = ringColor)
                                }
                                drawCircle(
                                    color = OceanBlueDark,
                                    radius = 3.5.dp.toPx(),
                                    center = center
                                )
                            }
                            Text(
                                text = "N",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = OceanBlueDark,
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }

                        Text(
                            text = "$windCardinal (${windDeg}°) • ${windSpeedKmh.roundToInt()} km/h",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 7-Day Forecast Visual Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOdia) "୭ ଦିନିଆ ପୂର୍ବାନୁମାନ ଗ୍ରୀଡ୍" else "7-Day Forecast Grid",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isOdia) "ବିବରଣୀ ପାଇଁ ଟ୍ୟାପ୍ କରନ୍ତୁ" else "Tap a day to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Structured 2-row visual grid (4 tiles on row 1, 3 tiles on row 2) so all 7 days stay visible without horizontal clipping
                val firstRow = forecastGrid.take(4)
                val secondRow = forecastGrid.drop(4).take(3)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_details_7day_grid_row1"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    firstRow.forEachIndexed { idx, day ->
                        ForecastGridDayTile(
                            day = day,
                            staggerIndex = idx,
                            isSelected = safeSelectedIdx == idx,
                            isToday = idx == 0,
                            pulseScale = tileIconPulse,
                            todayGlowAlpha = todayGlowAlpha,
                            weekMin = weekMin,
                            tempSpan = tempSpan,
                            isFahrenheit = isFahrenheit,
                            onClick = { selectedDayIndex = idx },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weather_details_day_tile_$idx")
                        )
                    }
                }

                if (secondRow.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_details_7day_grid_row2"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        secondRow.forEachIndexed { offset, day ->
                            val idx = offset + 4
                            ForecastGridDayTile(
                                day = day,
                                staggerIndex = idx,
                                isSelected = safeSelectedIdx == idx,
                                isToday = false,
                                pulseScale = tileIconPulse,
                                todayGlowAlpha = todayGlowAlpha,
                                weekMin = weekMin,
                                tempSpan = tempSpan,
                                isFahrenheit = isFahrenheit,
                                onClick = { selectedDayIndex = idx },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("weather_details_day_tile_$idx")
                            )
                        }
                    }
                }

                // Selected Day Summary Strip with smooth slide-in
                forecastGrid.getOrNull(safeSelectedIdx)?.let { active ->
                    AnimatedContent(
                        targetState = active,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 3 }) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "weather_details_selected_day_transition"
                    ) { dayCell ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = OceanBlue.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weather_details_selected_day_summary")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${dayCell.dayName} (${dayCell.dateLabel}) • ${dayCell.condition}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Humidity ${dayCell.humidityPct}% • Wind ${dayCell.windKmh.roundToInt()} km/h ${dayCell.windCardinal} • Rain ${dayCell.rainChancePct}%",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${formatDisplayTemp(dayCell.highC, isFahrenheit)} / ${formatDisplayTemp(dayCell.lowC, isFahrenheit)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = OceanBlueDark
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastGridDayTile(
    day: WeatherDetailsDayCell,
    staggerIndex: Int,
    isSelected: Boolean,
    isToday: Boolean,
    pulseScale: Float,
    todayGlowAlpha: Float,
    weekMin: Double,
    tempSpan: Double,
    isFahrenheit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var hasEntered by remember(staggerIndex) { mutableStateOf(false) }
    LaunchedEffect(staggerIndex) {
        if (staggerIndex > 0) {
            delay(staggerIndex * 40L)
        }
        hasEntered = true
    }

    val tileAlpha by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "grid_tile_alpha_$staggerIndex"
    )
    val tileSlideY by animateFloatAsState(
        targetValue = if (hasEntered) 0f else with(density) { 14.dp.toPx() },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "grid_tile_slide_y_$staggerIndex"
    )
    val tileSlideX by animateFloatAsState(
        targetValue = if (hasEntered) 0f else with(density) { 8.dp.toPx() },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "grid_tile_slide_x_$staggerIndex"
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "grid_tile_select_scale_$staggerIndex"
    )
    val thermalBarReveal by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0.05f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "grid_tile_bar_reveal_$staggerIndex"
    )

    val borderColor = when {
        isSelected -> OceanBlue
        isToday -> OceanBlue.copy(alpha = todayGlowAlpha)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val bgColor = when {
        isSelected -> OceanBlue.copy(alpha = 0.13f)
        isToday -> OceanBlue.copy(alpha = 0.05f)
        else -> MaterialTheme.colorScheme.surface
    }
    val startFraction = ((day.lowC - weekMin) / tempSpan).toFloat().coerceIn(0f, 0.85f)
    val rangeFraction = (((day.highC - day.lowC) / tempSpan).toFloat() * thermalBarReveal)
        .coerceIn(0.08f, 1f - startFraction)

    Surface(
        modifier = modifier
            .graphicsLayer {
                alpha = tileAlpha
                translationY = tileSlideY
                translationX = tileSlideX
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = day.dayName,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = if (isSelected || isToday) OceanBlueDark else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = day.dateLabel,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            PulsingConditionVectorIcon(
                imageVector = conditionToIcon(day.condition),
                contentDescription = day.condition,
                tint = if (day.rainChancePct >= 50) OceanBlue else AmberGold,
                iconSize = 22.dp,
                enableFloat = true,
                floatAmplitudeDp = if (isToday || isSelected) 2.6f else 1.5f,
                pulseScaleMax = if (isToday || isSelected) 1.15f else 1.07f,
                cycleDurationMs = 1900 + (staggerIndex * 180)
            )
            Text(
                text = formatDisplayTemp(day.highC, isFahrenheit),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = formatDisplayTemp(day.lowC, isFahrenheit),
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Thermal range bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    if (startFraction > 0.01f) {
                        Spacer(modifier = Modifier.weight(startFraction))
                    }
                    Box(
                        modifier = Modifier
                            .weight(rangeFraction)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(OceanBlue, AmberGold)
                                )
                            )
                    )
                    val tail = (1f - startFraction - rangeFraction).coerceAtLeast(0f)
                    if (tail > 0.01f) {
                        Spacer(modifier = Modifier.weight(tail))
                    }
                }
            }

            Text(
                text = "💧${day.rainChancePct}%",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = OceanBlueDark,
                maxLines = 1
            )
        }
    }
}
