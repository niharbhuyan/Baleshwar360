package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure directional & key helpers for weather condition and live temperature animations.
 */
object BalasoreWeatherMotionHelper {
    /**
     * Returns +1 when temperature rises, -1 when it falls, or 0 when unchanged / initial.
     */
    fun computeTemperatureTransitionDirection(previousTemp: Double?, currentTemp: Double?): Int {
        if (previousTemp == null || currentTemp == null) return 0
        val diff = currentTemp - previousTemp
        return when {
            diff > 0.05 -> 1
            diff < -0.05 -> -1
            else -> 0
        }
    }

    /**
     * Normalizes condition keys so subtle casing changes do not re-trigger entrance transitions.
     */
    fun normalizeConditionKey(condition: String?): String =
        condition?.trim()?.lowercase()?.ifEmpty { "default" } ?: "default"
}

/**
 * Smooth entrance + infinite breathing pulse container for weather condition icons.
 * Emulates CSS keyframe entrance (`scale + opacity`) and radial halo pulse cleanly in Compose.
 */
@Composable
fun WeatherAnimatedConditionIcon(
    conditionKey: Any,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 76.dp,
    shape: Shape = CircleShape,
    containerColor: Color = Color.White.copy(alpha = 0.14f),
    borderColor: Color = Color.White.copy(alpha = 0.3f),
    pulseTint: Color = borderColor,
    enablePulse: Boolean = true,
    enableFloat: Boolean = true,
    floatAmplitudeDp: Float = 3.0f,
    content: @Composable BoxScope.() -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
    }

    val entranceScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "weather_icon_entrance_scale"
    )
    val entranceAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "weather_icon_entrance_alpha"
    )

    val floatAmplitudePx = with(LocalDensity.current) { floatAmplitudeDp.dp.toPx() }
    val infiniteTransition = rememberInfiniteTransition(label = "weather_icon_pulse_loop")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (enablePulse) 1.08f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weather_icon_breathe_scale"
    )
    val floatOffsetY by infiniteTransition.animateFloat(
        initialValue = if (enableFloat) -floatAmplitudePx else 0f,
        targetValue = if (enableFloat) floatAmplitudePx else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weather_icon_float_y"
    )
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (enablePulse) 1.15f else 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weather_icon_halo_scale"
    )
    val haloAlpha by infiniteTransition.animateFloat(
        initialValue = if (enablePulse) 0.42f else 0f,
        targetValue = if (enablePulse) 0.10f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weather_icon_halo_alpha"
    )

    Box(
        modifier = modifier
            .size(badgeSize)
            .graphicsLayer {
                scaleX = entranceScale
                scaleY = entranceScale
                alpha = entranceAlpha
            },
        contentAlignment = Alignment.Center
    ) {
        if (enablePulse) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = haloAlpha
                    }
                    .border(BorderStroke(1.5.dp, pulseTint), shape)
            )
        }

        Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(shape)
                .background(containerColor)
                .border(BorderStroke(1.dp, borderColor), shape),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = conditionKey,
                transitionSpec = {
                    (fadeIn(tween(280)) + scaleIn(initialScale = 0.8f, animationSpec = tween(280)))
                        .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.85f, animationSpec = tween(180)))
                },
                label = "weather_icon_crossfade"
            ) { _ ->
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        translationY = floatOffsetY
                    },
                    contentAlignment = Alignment.Center,
                    content = content
                )
            }
        }
    }
}

/**
 * Compact pulsing and softly floating vector icon for inline metric headers (cards & rows).
 */
@Composable
fun PulsingConditionVectorIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    enableFloat: Boolean = true,
    floatAmplitudeDp: Float = 2.2f,
    pulseScaleMax: Float = 1.12f,
    cycleDurationMs: Int = 2000
) {
    val floatAmplitudePx = with(LocalDensity.current) { floatAmplitudeDp.dp.toPx() }
    val infiniteTransition = rememberInfiniteTransition(label = "compact_condition_pulse_float")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = pulseScaleMax,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "compact_icon_scale"
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = if (enableFloat) -floatAmplitudePx else 0f,
        targetValue = if (enableFloat) floatAmplitudePx else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDurationMs + 450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "compact_icon_float_y"
    )
    AnimatedContent(
        targetState = imageVector,
        transitionSpec = {
            (fadeIn(tween(240)) + scaleIn(initialScale = 0.78f))
                .togetherWith(fadeOut(tween(160)) + scaleOut(targetScale = 0.82f))
        },
        label = "compact_vector_icon_swap"
    ) { targetIcon ->
        Icon(
            imageVector = targetIcon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    translationY = floatY
                }
        )
    }
}

/**
 * Animated live temperature text with directional numeric slide + scale + fade
 * when telemetry readings change or the user switches between °C and °F.
 */
@Composable
fun AnimatedLiveTemperatureText(
    formattedTemperature: String,
    numericTemperature: Double?,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1
) {
    var previousNumeric by remember { mutableStateOf(numericTemperature) }
    val direction = remember(numericTemperature) {
        BalasoreWeatherMotionHelper.computeTemperatureTransitionDirection(previousNumeric, numericTemperature)
    }
    SideEffect {
        if (numericTemperature != null) {
            previousNumeric = numericTemperature
        }
    }

    AnimatedContent(
        targetState = formattedTemperature,
        transitionSpec = {
            val isRising = direction >= 0
            val enter = slideInVertically(
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            ) { fullHeight ->
                if (isRising) (fullHeight * 0.45f).toInt() else -(fullHeight * 0.45f).toInt()
            } + fadeIn(tween(280)) + scaleIn(initialScale = 0.92f, animationSpec = tween(280))
            val exit = slideOutVertically(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ) { fullHeight ->
                if (isRising) -(fullHeight * 0.35f).toInt() else (fullHeight * 0.35f).toInt()
            } + fadeOut(tween(180))
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        modifier = modifier,
        label = "live_temperature_animated_content"
    ) { label ->
        Text(
            text = label,
            style = style,
            color = color,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Smooth card entrance wrapper used for weather dashboard hero/telemetry cards.
 */
@Composable
fun WeatherCardEntrance(
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) {
            kotlinx.coroutines.delay(delayMillis.toLong())
        }
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 340, easing = FastOutSlowInEasing)) +
            expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + scaleIn(initialScale = 0.96f, animationSpec = tween(320)),
        exit = fadeOut(tween(180)) + shrinkVertically(),
        modifier = modifier
    ) {
        content()
    }
}
