package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertSeverity
import com.example.data.model.BalasoreWeatherAlert
import com.example.data.model.WeatherInfo
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive IMD / OpenWeatherMap severe weather advisory banner (`#weatherAlert` Compose equivalent)
 * featuring:
 * - Glowing red aura shadow & pulsing warning icon badge
 * - Severity level counter (`Severity L{1..4}/4 • {N} Active`)
 * - Dynamic geographical impact radius metric badge (`Impact Radius: {km} km`)
 * - Live range slider next to the close button to adjust pulsing animation frequency (`0.4s` – `2.4s`)
 * - Interactive close button with smooth fade-out dismissal animation
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BalasoreWeatherAlertBanner(
    weather: WeatherInfo,
    weatherAlerts: List<BalasoreWeatherAlert> = emptyList(),
    isOdia: Boolean = false,
    onOpenDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val primaryAlert = weatherAlerts.firstOrNull()
    val severityLevelNumber = remember(primaryAlert, weather) {
        when (primaryAlert?.severity) {
            AlertSeverity.CYCLONE_ALERT -> 4
            AlertSeverity.WARNING -> 3
            AlertSeverity.HIGH_TIDE, AlertSeverity.ADVISORY -> 2
            AlertSeverity.SAFE -> 1
            null -> {
                val cond = "${weather.condition} ${weather.tideStatus}".uppercase(Locale.US)
                when {
                    cond.contains("CYCLONE") || cond.contains("CRITICAL") -> 4
                    cond.contains("STORM") || cond.contains("SQUALL") || cond.contains("WARNING") -> 3
                    else -> 3 // Prominent severe IMD coastal advisory preview by default
                }
            }
        }
    }

    val activeCount = remember(weatherAlerts) {
        weatherAlerts.size.coerceAtLeast(1)
    }

    val impactRadiusKm = remember(severityLevelNumber, activeCount, weather) {
        val windVal = weather.windSpeedKmh.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 24.0
        when {
            severityLevelNumber >= 4 -> (65 + (windVal * 0.45)).roundToInt().coerceIn(65, 110)
            severityLevelNumber == 3 -> (38 + (windVal * 0.25) + activeCount * 3).roundToInt().coerceIn(35, 64)
            severityLevelNumber == 2 -> (22 + activeCount * 4).coerceIn(20, 34)
            else -> 15
        }
    }

    val headlineText = remember(primaryAlert, weather, isOdia) {
        when {
            primaryAlert != null -> if (isOdia) primaryAlert.odiaTitle else primaryAlert.title
            isOdia -> "IMD ଉପକୂଳ ପାଣିପାଗ ଓ କାଳବୈଶାଖୀ ସତର୍କତା"
            else -> "IMD Coastal Squall & High-Tide Advisory"
        }
    }

    val advisoryBody = remember(primaryAlert, weather, isOdia) {
        when {
            primaryAlert != null -> primaryAlert.summary
            isOdia -> "ବାଲେଶ୍ୱର ଓ ଚାନ୍ଦିପୁର ଉପକୂଳରେ ପବନ ବେଗ ${weather.windSpeedKmh} ଏବଂ ଆର୍ଦ୍ରତା ${weather.humidity}। ସମୁଦ୍ର କୂଳରେ ସତର୍କ ରୁହନ୍ତୁ।"
            else -> "Active IMD & OpenWeatherMap coastal watch across Balasore & Chandipur (${weather.windSpeedKmh} winds, ${weather.humidity} humidity). Follow shoreline safety markers."
        }
    }

    val alertFingerprint = "$headlineText|$severityLevelNumber|$impactRadiusKm"
    var dismissedKey by rememberSaveable { mutableStateOf("") }
    val isVisible = dismissedKey != alertFingerprint

    val defaultPulseSec = if (severityLevelNumber >= 4) 0.72f else 0.95f
    var pulseDurationSec by rememberSaveable { mutableFloatStateOf(defaultPulseSec) }
    val clampedDurationMs = (pulseDurationSec.coerceIn(0.4f, 2.4f) * 1000f).roundToInt().coerceAtLeast(400)

    val fadeAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "weather_alert_fade_alpha"
    )

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(240)),
        exit = fadeOut(tween(260)) + shrinkVertically(tween(260))
    ) {
        key(clampedDurationMs) {
            val infiniteTransition = rememberInfiniteTransition(label = "weather_alert_pulse_transition")
            val badgeScale by infiniteTransition.animateFloat(
                initialValue = 0.92f,
                targetValue = 1.24f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = clampedDurationMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "warning_badge_pulse_scale"
            )
            val auraGlowAlpha by infiniteTransition.animateFloat(
                initialValue = 0.24f,
                targetValue = 0.56f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = (clampedDurationMs * 1.35f).roundToInt(), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "severe_aura_glow_alpha"
            )

            val dangerRed = Color(0xFFDC2626)
            val deepCrimson = Color(0xFF991B1B)

            Surface(
                onClick = { onOpenDetails?.invoke() },
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                modifier = modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = fadeAlpha }
                    .drawBehind {
                        drawRoundRect(
                            color = dangerRed.copy(alpha = auraGlowAlpha * 0.42f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                            size = size.copy(
                                width = size.width + 6.dp.toPx(),
                                height = size.height + 6.dp.toPx()
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(-3.dp.toPx(), -3.dp.toPx())
                        )
                    }
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = dangerRed,
                        spotColor = dangerRed
                    )
                    .border(
                        BorderStroke(1.5.dp, dangerRed.copy(alpha = 0.45f + auraGlowAlpha * 0.4f)),
                        RoundedCornerShape(18.dp)
                    )
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFFDECEC),
                                Color(0xFFFFF7F7)
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .testTag("weatherAlert")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top Row: Pulsing Warning Badge + Meta Chips (Severity Counter & Impact Radius) + Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Pulsing Warning Icon Badge with Aura Ring
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("weather_alert_pulsing_badge")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .graphicsLayer {
                                            scaleX = badgeScale
                                            scaleY = badgeScale
                                            alpha = (1.35f - badgeScale).coerceIn(0.18f, 0.85f)
                                        }
                                        .border(2.dp, dangerRed, CircleShape)
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(dangerRed.copy(alpha = 0.16f))
                                        .border(1.dp, dangerRed.copy(alpha = 0.55f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Severe Weather Warning Badge",
                                        tint = dangerRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Severity Level Counter Pill
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = dangerRed,
                                        modifier = Modifier.testTag("weather_alert_severity_counter")
                                    ) {
                                        Text(
                                            text = "SEVERITY L$severityLevelNumber/4 • $activeCount ACTIVE",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }

                                    // Dynamic Impact Radius Metric Badge (km)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = dangerRed.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, dangerRed.copy(alpha = 0.35f)),
                                        modifier = Modifier.testTag("weather_alert_impact_radius_badge")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Radar,
                                                contentDescription = null,
                                                tint = deepCrimson,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = if (isOdia) "ପ୍ରଭାବ ପରିଧି: $impactRadiusKm କି.ମି." else "Impact Radius: $impactRadiusKm km",
                                                color = deepCrimson,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = headlineText,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1E293B)
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Interactive Close Button with smooth fade-out dismissal
                        IconButton(
                            onClick = { dismissedKey = alertFingerprint },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f))
                                .border(1.dp, Color(0xFF0F172A).copy(alpha = 0.15f), CircleShape)
                                .testTag("dismiss_weather_alert_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss active weather advisory banner",
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = advisoryBody,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFF334155),
                            lineHeight = 16.sp
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Pulse Frequency Slider Control bar
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, dangerRed.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isOdia) "ପଲ୍ସ ବେଗ:" else "Pulse:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF334155)
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.2fs (%.1fHz)",
                                    pulseDurationSec,
                                    1f / pulseDurationSec.coerceAtLeast(0.4f)
                                ),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = dangerRed
                            )
                            Slider(
                                value = pulseDurationSec,
                                onValueChange = { pulseDurationSec = it.coerceIn(0.4f, 2.4f) },
                                valueRange = 0.4f..2.4f,
                                colors = SliderDefaults.colors(
                                    thumbColor = dangerRed,
                                    activeTrackColor = dangerRed,
                                    inactiveTrackColor = dangerRed.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .testTag("weather_alert_pulse_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}
