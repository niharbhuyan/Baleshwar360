package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Animated visual state for Balasore live weather metric cards driven exclusively by
 * Jetpack Compose [animateFloatAsState] for staggered entrance and pointer/touch hover interactions.
 */
@Stable
data class WeatherMetricCardMotionState(
    val entranceAlpha: Float,
    val entranceScale: Float,
    val entranceOffsetYDp: Float,
    val hoverScale: Float,
    val hoverLiftYDp: Float,
    val hoverAccentFraction: Float,
    val isHoveredOrFocused: Boolean,
    val isPressed: Boolean
) {
    val combinedScale: Float get() = entranceScale * hoverScale
    val combinedOffsetYDp: Float get() = entranceOffsetYDp + hoverLiftYDp
    val iconScale: Float get() = 1f + (0.14f * hoverAccentFraction)
    val shadowElevationDp: Dp get() = (hoverAccentFraction * 6f).dp
}

/**
 * Computes staggered entrance (alpha fade-in, Y-axis slide-up, spring scale-in) and interactive
 * hover/focus/press animations using [animateFloatAsState] for Balasore live weather metric cards.
 */
@Composable
fun rememberWeatherMetricCardMotion(
    staggerIndex: Int,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    staggerDelayMs: Long = 65L
): WeatherMetricCardMotionState {
    var hasEntered by remember(staggerIndex) { mutableStateOf(false) }

    LaunchedEffect(staggerIndex) {
        if (staggerIndex > 0) {
            delay(staggerIndex.coerceAtLeast(0) * staggerDelayMs)
        }
        hasEntered = true
    }

    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHoveredOrFocused = isHovered || isFocused

    // 1. Entrance animations via animateFloatAsState
    val entranceAlpha by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "weather_metric_entrance_alpha"
    )

    val entranceScale by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "weather_metric_entrance_scale"
    )

    val entranceOffsetYDp by animateFloatAsState(
        targetValue = if (hasEntered) 0f else 22f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "weather_metric_entrance_offset_y"
    )

    // 2. Interactive hover / focus / press animations via animateFloatAsState
    val hoverScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.965f
            isHoveredOrFocused -> 1.045f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "weather_metric_hover_scale"
    )

    val hoverLiftYDp by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.5f
            isHoveredOrFocused -> -4.5f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "weather_metric_hover_lift_y"
    )

    val hoverAccentFraction by animateFloatAsState(
        targetValue = when {
            isHoveredOrFocused -> 1f
            isPressed -> 0.7f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "weather_metric_hover_accent"
    )

    return WeatherMetricCardMotionState(
        entranceAlpha = entranceAlpha,
        entranceScale = entranceScale,
        entranceOffsetYDp = entranceOffsetYDp,
        hoverScale = hoverScale,
        hoverLiftYDp = hoverLiftYDp,
        hoverAccentFraction = hoverAccentFraction,
        isHoveredOrFocused = isHoveredOrFocused,
        isPressed = isPressed
    )
}

/**
 * Applies GPU-accelerated entrance and hover transforms (`graphicsLayer`), pointer hover detection
 * (`hoverable`), and keyboard focus tracking (`focusable`) to a Balasore weather metric card.
 */
@Composable
fun Modifier.weatherMetricCardMotion(
    motion: WeatherMetricCardMotionState,
    interactionSource: MutableInteractionSource,
    shape: Shape
): Modifier {
    val density = LocalDensity.current
    val translationYPx = with(density) { motion.combinedOffsetYDp.dp.toPx() }
    val shadowPx = with(density) { motion.shadowElevationDp.toPx() }

    return this
        .graphicsLayer {
            alpha = motion.entranceAlpha
            scaleX = motion.combinedScale
            scaleY = motion.combinedScale
            translationY = translationYPx
            shadowElevation = shadowPx
            this.shape = shape
            clip = false
        }
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
}

/**
 * Smoothly interpolates border or surface highlight color on hover using [hoverAccentFraction].
 */
fun interpolateMetricAccentColor(
    baseColor: Color,
    accentColor: Color,
    hoverAccentFraction: Float
): Color = lerp(baseColor, accentColor, hoverAccentFraction.coerceIn(0f, 1f))
