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

val BalasoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private val LightColorScheme = lightColorScheme(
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

private val DarkColorScheme = darkColorScheme(
    primary = LuminousAqua,
    onPrimary = DeepBayNight,
    primaryContainer = Color(0xFF0A4256),
    onPrimaryContainer = Color(0xFFD2F5FA),
    secondary = SunsetCoralDark,
    onSecondary = DeepBayNight,
    secondaryContainer = Color(0xFF692B18),
    onSecondaryContainer = Color(0xFFFFE5DB),
    tertiary = Color(0xFF34D399),
    onTertiary = DeepBayNight,
    tertiaryContainer = Color(0xFF0A4A3A),
    onTertiaryContainer = Color(0xFFD1FAE5),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DeepBayNight,
    onBackground = Color(0xFFF1F6F9),
    surface = CoastalMidnightSurface,
    onSurface = Color(0xFFF1F6F9),
    surfaceVariant = CoastalMidnightCard,
    onSurfaceVariant = Color(0xFFBBD0DE),
    surfaceContainerLowest = Color(0xFF040B10),
    surfaceContainerLow = Color(0xFF0A1822),
    surfaceContainer = CoastalMidnightSurface,
    surfaceContainerHigh = CoastalMidnightCard,
    surfaceContainerHighest = Color(0xFF1F384A),
    outline = Color(0xFF4B687D),
    outlineVariant = Color(0xFF203849)
)

/**
 * High-Contrast OLED Dark Color Scheme for night-time reading and emergency alert visibility.
 */
private val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4DD0E1),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF075985),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF78350F),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFF34D399),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    error = Color(0xFFEF4444),
    onError = Color.Black,
    errorContainer = Color(0xFF991B1B),
    onErrorContainer = Color(0xFFFEF2F2),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF081018),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF152534),
    onSurfaceVariant = Color(0xFFF1F5F9),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF050B11),
    surfaceContainer = Color(0xFF0C1722),
    surfaceContainerHigh = Color(0xFF162635),
    surfaceContainerHighest = Color(0xFF23384A),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF294154)
)

data class BentoPalette(
    val isDark: Boolean = false,
    val isHighContrast: Boolean = false,
    val gold: Color = BentoGold,
    val tideIncoming: Color = TideIncoming,
    val tideReceding: Color = TideReceding,
    val cardBackground: Color = if (isDark) {
        if (isHighContrast) Color(0xFF0A141E) else CoastalMidnightSurface
    } else Color.White,
    val cardBorder: Color = if (isDark) {
        if (isHighContrast) LuminousAqua.copy(alpha = 0.45f) else Color(0xFF1F3647)
    } else BentoBorder,
    val textPrimary: Color = if (isDark) Color(0xFFF3F8FB) else BentoSlate900,
    val textSecondary: Color = if (isDark) Color(0xFFC2D4E1) else BentoSlate600,
    val textMuted: Color = if (isDark) Color(0xFF8AA2B4) else BentoSlate500,
    val nightHighlightBg: Color = if (isHighContrast) Color(0xFF0E2638) else if (isDark) CoastalMidnightCard else SeafoamMist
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
    val animatedCardBorder by androidx.compose.animation.animateColorAsState(targetBento.cardBorder, themeAnimSpec, label = "bento_card_border")
    val animatedTextPrimary by androidx.compose.animation.animateColorAsState(targetBento.textPrimary, themeAnimSpec, label = "bento_text_primary")
    val animatedTextSecondary by androidx.compose.animation.animateColorAsState(targetBento.textSecondary, themeAnimSpec, label = "bento_text_secondary")
    val animatedTextMuted by androidx.compose.animation.animateColorAsState(targetBento.textMuted, themeAnimSpec, label = "bento_text_muted")
    val animatedNightHighlight by androidx.compose.animation.animateColorAsState(targetBento.nightHighlightBg, themeAnimSpec, label = "bento_night_highlight")

    val bentoPalette = targetBento.copy(
        cardBackground = animatedCardBg,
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
