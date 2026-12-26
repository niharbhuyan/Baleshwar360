package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay

/**
 * Centralized spring and timing curves used across dashboard buttons,
 * interactive chips, expandable cards, and section switches.
 */
object DashboardSpringSpecs {
    fun pressScaleSpring() = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun pressAlphaSpring() = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun cardExpandSizeSpring() = spring<IntSize>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun toggleSpring() = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Adds crisp spring scale + subtle alpha press feedback to any button, chip, or card
 * sharing the provided [interactionSource]. Does not consume pointer events so ripples
 * and accessibility actions continue to work identically.
 */
fun Modifier.dashboardPressFeedback(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    pressedAlpha: Float = 0.92f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = DashboardSpringSpecs.pressScaleSpring(),
        label = "dashboard_press_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) pressedAlpha else 1f,
        animationSpec = DashboardSpringSpecs.pressAlphaSpring(),
        label = "dashboard_press_alpha"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

/**
 * Convenience clickable modifier pairing Material ripple indication with spring
 * press scale and subtle alpha feedback.
 */
fun Modifier.bouncyDashboardClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    pressedAlpha: Float = 0.92f,
    role: Role? = null,
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .dashboardPressFeedback(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            pressedAlpha = pressedAlpha
        )
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = onClick
        )
}

/**
 * Lightweight staggered entrance container for dashboard cards and section transitions.
 * Animates once on entry with fast fade + gentle vertical rise + soft spring scale so
 * scrolling stays fluid while mode switches feel distinctly alive.
 */
@Composable
fun DashboardAnimatedCardContainer(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(delayMillis == 0) }
    LaunchedEffect(delayMillis) {
        if (!visible) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            visible = true
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        ) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { (it * 0.08f).toInt().coerceAtLeast(18) }
        ) + scaleIn(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialScale = 0.97f
        ),
        exit = fadeOut(animationSpec = tween(durationMillis = 150))
    ) {
        content()
    }
}
