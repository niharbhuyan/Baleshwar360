package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.ThemeMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

val BalasoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

internal val LightColorScheme = lightColorScheme(
    primary = OceanBlue,
    onPrimary = Color.White,
    primaryContainer = SeafoamMist,
    onPrimaryContainer = OceanBlueDark,
    secondary = CoralOrange,
    onSecondary = Color.White,
    secondaryContainer = SandstoneBlush,
    onSecondaryContainer = Color(0xFF8A3217),
    tertiary = EmeraldGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9F3EB),
    onTertiaryContainer = Color(0xFF065240),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF8B1A1A),
    background = CoastalAlabaster,
    onBackground = BentoSlate900,
    surface = Color.White,
    onSurface = BentoSlate900,
    surfaceVariant = BentoSlate100,
    onSurfaceVariant = BentoSlate600,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFB),
    surfaceContainer = Color(0xFFF0F4F7),
    surfaceContainerHigh = Color(0xFFE7EEF2),
    surfaceContainerHighest = Color(0xFFDDE7EC),
    outline = BentoSlate300,
    outlineVariant = BentoSlate200
)

/**
 * Refined Coastal Night Dark Color Scheme calibrated for eye-comfortable night-time reading,
 * clear card-vs-canvas luminance hierarchy, crisp card borders, and WCAG AAA primary contrast.
 */
internal val DarkColorScheme = darkColorScheme(
    primary = LuminousAqua,
    onPrimary = Color(0xFF031D26),
    primaryContainer = Color(0xFF0F465E),
    onPrimaryContainer = Color(0xFFD8F7FC),
    secondary = SunsetCoralDark,
    onSecondary = Color(0xFF2A0D04),
    secondaryContainer = Color(0xFF5E2816),
    onSecondaryContainer = Color(0xFFFFE7DF),
    tertiary = MangroveEmeraldDark,
    onTertiary = Color(0xFF032116),
    tertiaryContainer = Color(0xFF0E4D3B),
    onTertiaryContainer = Color(0xFFD6FCEE),
    error = AlertCoralDark,
    onError = Color(0xFF3B0606),
    errorContainer = Color(0xFF6E1717),
    onErrorContainer = Color(0xFFFFE4E4),
    background = DeepBayNight,
    onBackground = NightInkPrimary,
    surface = CoastalMidnightSurface,
    onSurface = NightInkPrimary,
    surfaceVariant = CoastalMidnightCard,
    onSurfaceVariant = NightInkSecondary,
    surfaceContainerLowest = CoastalMidnightLowest,
    surfaceContainerLow = CoastalMidnightLow,
    surfaceContainer = CoastalMidnightSurface,
    surfaceContainerHigh = CoastalMidnightCard,
    surfaceContainerHighest = CoastalMidnightHighest,
    outline = CoastalMidnightOutline,
    outlineVariant = CoastalMidnightBorder
)

/**
 * High-Contrast OLED Dark Color Scheme for pitch-black power efficiency, maximum night-time
 * card delineation, and emergency alert legibility.
 */
internal val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFF6CE8F7),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF0B5275),
    onPrimaryContainer = Color(0xFFEAF9FF),
    secondary = Color(0xFFFCD34D),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF703409),
    onSecondaryContainer = Color(0xFFFFF8DB),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF0B4F3E),
    onTertiaryContainer = Color(0xFFDCFFF3),
    error = Color(0xFFFF8A8A),
    onError = Color.Black,
    errorContainer = Color(0xFF8C1D1D),
    onErrorContainer = Color(0xFFFFECEC),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0F1C2A),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF172A3D),
    onSurfaceVariant = Color(0xFFE2EEF8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B1520),
    surfaceContainer = Color(0xFF0F1C2A),
    surfaceContainerHigh = Color(0xFF172A3D),
    surfaceContainerHighest = Color(0xFF213A52),
    outline = Color(0xFF7EA3C2),
    outlineVariant = Color(0xFF375B7A)
)

/**
 * WCAG 2.1 contrast ratio utilities for verifying dark-mode card and ink legibility.
 */
object ThemeContrastUtils {
    fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble().coerceIn(0.0, 1.0)
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}

data class BentoPalette(
    val isDark: Boolean = false,
    val isHighContrast: Boolean = false,
    val gold: Color = if (isDark) Color(0xFFFBBF24) else BentoGold,
    val tideIncoming: Color = if (isDark) LuminousAqua else TideIncoming,
    val tideReceding: Color = if (isDark) MangroveEmeraldDark else TideReceding,
    val cardBackground: Color = if (isDark) {
        if (isHighContrast) Color(0xFF0F1C2A) else CoastalMidnightSurface
    } else Color.White,
    val cardElevatedBackground: Color = if (isDark) {
        if (isHighContrast) Color(0xFF172A3D) else CoastalMidnightCard
    } else BentoSlate50,
    val cardBorder: Color = if (isDark) {
        if (isHighContrast) Color(0xFF3F6B8F) else CoastalMidnightBorder
    } else BentoBorder,
    val textPrimary: Color = if (isDark) {
        if (isHighContrast) Color.White else NightInkPrimary
    } else BentoSlate900,
    val textSecondary: Color = if (isDark) {
        if (isHighContrast) Color(0xFFE2EEF8) else NightInkSecondary
    } else BentoSlate600,
    val textMuted: Color = if (isDark) {
        if (isHighContrast) Color(0xFFBBD3E6) else NightInkMuted
    } else BentoSlate500,
    val nightHighlightBg: Color = if (isHighContrast) Color(0xFF132D42) else if (isDark) CoastalMidnightCard else SeafoamMist,
    // Semantic night-safe pill & inner-tile tokens (WCAG AA+ in both Light & Dark modes)
    val infoBg: Color = if (isDark) Color(0xFF103247) else Color(0xFFF0F9FF),
    val infoBorder: Color = if (isDark) Color(0xFF2B678A) else Color(0xFFBAE6FD),
    val infoText: Color = if (isDark) Color(0xFF7CE3FA) else Color(0xFF0369A1),
    val successBg: Color = if (isDark) Color(0xFF0E342A) else Color(0xFFECFDF5),
    val successBorder: Color = if (isDark) Color(0xFF1F6E58) else Color(0xFFA7F3D0),
    val successText: Color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
    val warningBg: Color = if (isDark) Color(0xFF3A280C) else Color(0xFFFEF3C7),
    val warningBorder: Color = if (isDark) Color(0xFF7A5318) else Color(0xFFFDE68A),
    val warningText: Color = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
    val coralBg: Color = if (isDark) Color(0xFF3D2114) else Color(0xFFFFF7ED),
    val coralBorder: Color = if (isDark) Color(0xFF7D4428) else Color(0xFFFED7AA),
    val coralText: Color = if (isDark) Color(0xFFFDBA74) else Color(0xFFC2410C),
    val dangerBg: Color = if (isDark) Color(0xFF3F1620) else Color(0xFFFFF1F2),
    val dangerBorder: Color = if (isDark) Color(0xFF882B3E) else Color(0xFFFECDD3),
    val dangerText: Color = if (isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
    val purpleBg: Color = if (isDark) Color(0xFF281C47) else Color(0xFFFAF5FF),
    val purpleBorder: Color = if (isDark) Color(0xFF5B3F9E) else Color(0xFFE9D5FF),
    val purpleText: Color = if (isDark) Color(0xFFD8B4FE) else Color(0xFF6D28D9)
)

val LocalBentoPalette = androidx.compose.runtime.staticCompositionLocalOf { BentoPalette() }

data class AppThemeState(
    val themeMode: ThemeMode,
    val isDark: Boolean,
    val isHighContrast: Boolean,
    val colorScheme: ColorScheme,
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onToggleDarkMode: () -> Unit = {}
)

val LocalAppTheme = androidx.compose.runtime.staticCompositionLocalOf {
    AppThemeState(
        themeMode = ThemeMode.SYSTEM,
        isDark = false,
        isHighContrast = false,
        colorScheme = LightColorScheme,
        onThemeModeChange = {},
        onToggleDarkMode = {}
    )
}

@Composable
fun AppThemeProvider(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = ThemePreferenceManager.resolveIsDark(themeMode, systemDark)
    val isHighContrast = themeMode == ThemeMode.HIGH_CONTRAST_DARK
    val targetScheme = when {
        isHighContrast -> HighContrastDarkColorScheme
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val themeAnimSpec = androidx.compose.animation.core.tween<Color>(
        durationMillis = 260,
        easing = androidx.compose.animation.core.FastOutSlowInEasing
    )

    val animatedPrimary by androidx.compose.animation.animateColorAsState(targetScheme.primary, themeAnimSpec, label = "theme_primary")
    val animatedOnPrimary by androidx.compose.animation.animateColorAsState(targetScheme.onPrimary, themeAnimSpec, label = "theme_onPrimary")
    val animatedPrimaryContainer by androidx.compose.animation.animateColorAsState(targetScheme.primaryContainer, themeAnimSpec, label = "theme_primaryContainer")
    val animatedOnPrimaryContainer by androidx.compose.animation.animateColorAsState(targetScheme.onPrimaryContainer, themeAnimSpec, label = "theme_onPrimaryContainer")
    val animatedSecondary by androidx.compose.animation.animateColorAsState(targetScheme.secondary, themeAnimSpec, label = "theme_secondary")
    val animatedOnSecondary by androidx.compose.animation.animateColorAsState(targetScheme.onSecondary, themeAnimSpec, label = "theme_onSecondary")
    val animatedSecondaryContainer by androidx.compose.animation.animateColorAsState(targetScheme.secondaryContainer, themeAnimSpec, label = "theme_secondaryContainer")
    val animatedOnSecondaryContainer by androidx.compose.animation.animateColorAsState(targetScheme.onSecondaryContainer, themeAnimSpec, label = "theme_onSecondaryContainer")
    val animatedTertiary by androidx.compose.animation.animateColorAsState(targetScheme.tertiary, themeAnimSpec, label = "theme_tertiary")
    val animatedOnTertiary by androidx.compose.animation.animateColorAsState(targetScheme.onTertiary, themeAnimSpec, label = "theme_onTertiary")
    val animatedTertiaryContainer by androidx.compose.animation.animateColorAsState(targetScheme.tertiaryContainer, themeAnimSpec, label = "theme_tertiaryContainer")
    val animatedOnTertiaryContainer by androidx.compose.animation.animateColorAsState(targetScheme.onTertiaryContainer, themeAnimSpec, label = "theme_onTertiaryContainer")
    val animatedError by androidx.compose.animation.animateColorAsState(targetScheme.error, themeAnimSpec, label = "theme_error")
    val animatedOnError by androidx.compose.animation.animateColorAsState(targetScheme.onError, themeAnimSpec, label = "theme_onError")
    val animatedErrorContainer by androidx.compose.animation.animateColorAsState(targetScheme.errorContainer, themeAnimSpec, label = "theme_errorContainer")
    val animatedOnErrorContainer by androidx.compose.animation.animateColorAsState(targetScheme.onErrorContainer, themeAnimSpec, label = "theme_onErrorContainer")
    val animatedBackground by androidx.compose.animation.animateColorAsState(targetScheme.background, themeAnimSpec, label = "theme_background")
    val animatedOnBackground by androidx.compose.animation.animateColorAsState(targetScheme.onBackground, themeAnimSpec, label = "theme_onBackground")
    val animatedSurface by androidx.compose.animation.animateColorAsState(targetScheme.surface, themeAnimSpec, label = "theme_surface")
    val animatedOnSurface by androidx.compose.animation.animateColorAsState(targetScheme.onSurface, themeAnimSpec, label = "theme_onSurface")
    val animatedSurfaceVariant by androidx.compose.animation.animateColorAsState(targetScheme.surfaceVariant, themeAnimSpec, label = "theme_surfaceVariant")
    val animatedOnSurfaceVariant by androidx.compose.animation.animateColorAsState(targetScheme.onSurfaceVariant, themeAnimSpec, label = "theme_onSurfaceVariant")
    val animatedSurfaceContainerLowest by androidx.compose.animation.animateColorAsState(targetScheme.surfaceContainerLowest, themeAnimSpec, label = "theme_surfaceContainerLowest")
    val animatedSurfaceContainerLow by androidx.compose.animation.animateColorAsState(targetScheme.surfaceContainerLow, themeAnimSpec, label = "theme_surfaceContainerLow")
    val animatedSurfaceContainer by androidx.compose.animation.animateColorAsState(targetScheme.surfaceContainer, themeAnimSpec, label = "theme_surfaceContainer")
    val animatedSurfaceContainerHigh by androidx.compose.animation.animateColorAsState(targetScheme.surfaceContainerHigh, themeAnimSpec, label = "theme_surfaceContainerHigh")
    val animatedSurfaceContainerHighest by androidx.compose.animation.animateColorAsState(targetScheme.surfaceContainerHighest, themeAnimSpec, label = "theme_surfaceContainerHighest")
    val animatedOutline by androidx.compose.animation.animateColorAsState(targetScheme.outline, themeAnimSpec, label = "theme_outline")
    val animatedOutlineVariant by androidx.compose.animation.animateColorAsState(targetScheme.outlineVariant, themeAnimSpec, label = "theme_outlineVariant")

    val colorScheme = targetScheme.copy(
        primary = animatedPrimary,
        onPrimary = animatedOnPrimary,
        primaryContainer = animatedPrimaryContainer,
        onPrimaryContainer = animatedOnPrimaryContainer,
        secondary = animatedSecondary,
        onSecondary = animatedOnSecondary,
        secondaryContainer = animatedSecondaryContainer,
        onSecondaryContainer = animatedOnSecondaryContainer,
        tertiary = animatedTertiary,
        onTertiary = animatedOnTertiary,
        tertiaryContainer = animatedTertiaryContainer,
        onTertiaryContainer = animatedOnTertiaryContainer,
        error = animatedError,
        onError = animatedOnError,
        errorContainer = animatedErrorContainer,
        onErrorContainer = animatedOnErrorContainer,
        background = animatedBackground,
        onBackground = animatedOnBackground,
        surface = animatedSurface,
        onSurface = animatedOnSurface,
        surfaceVariant = animatedSurfaceVariant,
        onSurfaceVariant = animatedOnSurfaceVariant,
        surfaceContainerLowest = animatedSurfaceContainerLowest,
        surfaceContainerLow = animatedSurfaceContainerLow,
        surfaceContainer = animatedSurfaceContainer,
        surfaceContainerHigh = animatedSurfaceContainerHigh,
        surfaceContainerHighest = animatedSurfaceContainerHighest,
        outline = animatedOutline,
        outlineVariant = animatedOutlineVariant
    )

    val targetBento = BentoPalette(
        isDark = isDark,
        isHighContrast = isHighContrast
    )
    val animatedCardBg by androidx.compose.animation.animateColorAsState(targetBento.cardBackground, themeAnimSpec, label = "bento_card_bg")
    val animatedCardElevatedBg by androidx.compose.animation.animateColorAsState(targetBento.cardElevatedBackground, themeAnimSpec, label = "bento_card_elevated_bg")
    val animatedCardBorder by androidx.compose.animation.animateColorAsState(targetBento.cardBorder, themeAnimSpec, label = "bento_card_border")
    val animatedTextPrimary by androidx.compose.animation.animateColorAsState(targetBento.textPrimary, themeAnimSpec, label = "bento_text_primary")
    val animatedTextSecondary by androidx.compose.animation.animateColorAsState(targetBento.textSecondary, themeAnimSpec, label = "bento_text_secondary")
    val animatedTextMuted by androidx.compose.animation.animateColorAsState(targetBento.textMuted, themeAnimSpec, label = "bento_text_muted")
    val animatedNightHighlight by androidx.compose.animation.animateColorAsState(targetBento.nightHighlightBg, themeAnimSpec, label = "bento_night_highlight")

    val bentoPalette = targetBento.copy(
        cardBackground = animatedCardBg,
        cardElevatedBackground = animatedCardElevatedBg,
        cardBorder = animatedCardBorder,
        textPrimary = animatedTextPrimary,
        textSecondary = animatedTextSecondary,
        textMuted = animatedTextMuted,
        nightHighlightBg = animatedNightHighlight
    )

    val toggleDarkAction = androidx.compose.runtime.remember(isDark, onThemeModeChange) {
        {
            val targetMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
            onThemeModeChange(targetMode)
        }
    }
    val appThemeState = androidx.compose.runtime.remember(themeMode, isDark, isHighContrast, colorScheme, toggleDarkAction) {
        AppThemeState(
            themeMode = themeMode,
            isDark = isDark,
            isHighContrast = isHighContrast,
            colorScheme = colorScheme,
            onThemeModeChange = onThemeModeChange,
            onToggleDarkMode = toggleDarkAction
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppTheme provides appThemeState,
        LocalBentoPalette provides bentoPalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = BalasoreShapes,
            content = content
        )
    }
}

@Composable
fun Balasore360Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHighContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val themeMode = when {
        isHighContrast -> ThemeMode.HIGH_CONTRAST_DARK
        darkTheme -> ThemeMode.DARK
        else -> ThemeMode.LIGHT
    }
    AppThemeProvider(
        themeMode = themeMode,
        onThemeModeChange = {},
        content = content
    )
}
