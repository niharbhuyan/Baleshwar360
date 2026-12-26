package com.example


import com.example.core.R
import android.content.Context
import android.content.SharedPreferences
import com.example.ui.theme.BentoPalette
import com.example.ui.theme.DarkColorScheme
import com.example.ui.theme.HighContrastDarkColorScheme
import com.example.ui.theme.ThemeContrastUtils
import com.example.ui.theme.ThemePreferenceManager
import com.example.ui.viewmodel.ThemeMode
import com.example.widget.BalasoreQuickRainTempWidgetProvider
import com.example.widget.BalasoreWeatherWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class DarkThemeAndQuickWeatherWidgetTest {

    @Test
    fun themePreferenceManager_resolvesDarkModeAndTogglesCleanly() {
        assertFalse(ThemePreferenceManager.resolveIsDark(ThemeMode.LIGHT, isSystemDark = true))
        assertTrue(ThemePreferenceManager.resolveIsDark(ThemeMode.DARK, isSystemDark = false))
        assertTrue(ThemePreferenceManager.resolveIsDark(ThemeMode.HIGH_CONTRAST_DARK, isSystemDark = false))
        assertTrue(ThemePreferenceManager.resolveIsDark(ThemeMode.SYSTEM, isSystemDark = true))
        assertFalse(ThemePreferenceManager.resolveIsDark(ThemeMode.SYSTEM, isSystemDark = false))

        assertEquals(ThemeMode.DARK, ThemePreferenceManager.nextToggleMode(ThemeMode.LIGHT, isSystemDark = false))
        assertEquals(ThemeMode.LIGHT, ThemePreferenceManager.nextToggleMode(ThemeMode.DARK, isSystemDark = false))
        assertEquals(ThemeMode.LIGHT, ThemePreferenceManager.nextToggleMode(ThemeMode.HIGH_CONTRAST_DARK, isSystemDark = false))
        assertEquals(ThemeMode.LIGHT, ThemePreferenceManager.nextToggleMode(ThemeMode.SYSTEM, isSystemDark = true))
        assertEquals(ThemeMode.DARK, ThemePreferenceManager.nextToggleMode(ThemeMode.SYSTEM, isSystemDark = false))

        assertEquals(ThemeMode.LIGHT, ThemePreferenceManager.nextCycleMode(ThemeMode.SYSTEM))
        assertEquals(ThemeMode.DARK, ThemePreferenceManager.nextCycleMode(ThemeMode.LIGHT))
        assertEquals(ThemeMode.HIGH_CONTRAST_DARK, ThemePreferenceManager.nextCycleMode(ThemeMode.DARK))
        assertEquals(ThemeMode.SYSTEM, ThemePreferenceManager.nextCycleMode(ThemeMode.HIGH_CONTRAST_DARK))
    }

    @Test
    fun themePreferenceManager_persistsAndRestoresFromLocalStorage() {
        val mockContext = mock<Context>()
        val mockPrefs = mock<SharedPreferences>()
        val mockEditor = mock<SharedPreferences.Editor>()

        whenever(mockContext.applicationContext).thenReturn(mockContext)
        whenever(mockContext.getSharedPreferences(ThemePreferenceManager.PREFS_NAME, Context.MODE_PRIVATE))
            .thenReturn(mockPrefs)
        whenever(mockPrefs.edit()).thenReturn(mockEditor)
        whenever(mockEditor.putString(any(), any())).thenReturn(mockEditor)

        val saved = ThemePreferenceManager.saveThemeMode(mockContext, ThemeMode.DARK)
        assertTrue(saved)
        assertEquals(ThemeMode.DARK, ThemePreferenceManager.themeModeFlow.value)
        verify(mockEditor).putString(ThemePreferenceManager.KEY_THEME_MODE, ThemeMode.DARK.name)
        verify(mockEditor).apply()

        whenever(mockPrefs.getString(eq(ThemePreferenceManager.KEY_THEME_MODE), eq(null)))
            .thenReturn(ThemeMode.HIGH_CONTRAST_DARK.name)
        val restored = ThemePreferenceManager.readSavedThemeMode(mockContext)
        assertEquals(ThemeMode.HIGH_CONTRAST_DARK, restored)
        assertEquals(ThemeMode.HIGH_CONTRAST_DARK, ThemePreferenceManager.themeModeFlow.value)

        // Unknown / corrupted string gracefully falls back to SYSTEM
        assertEquals(ThemeMode.SYSTEM, ThemePreferenceManager.parseThemeMode("INVALID_VALUE"))
        assertEquals(ThemeMode.SYSTEM, ThemePreferenceManager.parseThemeMode(null))
    }

    @Test
    fun quickRainTempWidget_formatsTempRainOutlookAndSlotsAccurately() {
        assertEquals("30°C", BalasoreQuickRainTempWidgetProvider.formatTemp(30, isFahrenheit = false, includeUnit = true))
        assertEquals("86°F", BalasoreQuickRainTempWidgetProvider.formatTemp(30, isFahrenheit = true, includeUnit = true))
        assertEquals("86°", BalasoreQuickRainTempWidgetProvider.formatTemp(30, isFahrenheit = true, includeUnit = false))

        assertTrue(BalasoreQuickRainTempWidgetProvider.rainOutlookSummary(80, 88).contains("Rain Likely"))
        assertTrue(BalasoreQuickRainTempWidgetProvider.rainOutlookSummary(50, 76).contains("Showers Possible"))
        assertTrue(BalasoreQuickRainTempWidgetProvider.rainOutlookSummary(15, 65).contains("Dry & Pleasant"))

        assertEquals("⛈️", BalasoreQuickRainTempWidgetProvider.conditionToEmoji("Thunderstorm", 80))
        assertEquals("🌧️", BalasoreQuickRainTempWidgetProvider.conditionToEmoji("Clouds", 65))
        assertEquals("⛅", BalasoreQuickRainTempWidgetProvider.conditionToEmoji("Partly Cloudy", 15))
        assertEquals("☀️", BalasoreQuickRainTempWidgetProvider.conditionToEmoji("Clear Sky", 5))

        val serialized = "Now|31|15|⛅;+3h|32|40|⛅;+6h|28|75|🌧️;+9h|25|20|🌙"
        val parsed = BalasoreQuickRainTempWidgetProvider.parseSlots(serialized, fallbackTempC = 30)
        assertEquals(4, parsed.size)
        assertEquals("Now", parsed[0].timeLabel)
        assertEquals(31, parsed[0].tempC)
        assertEquals(75, parsed[2].rainPct)
        assertEquals("🌧️", parsed[2].emoji)

        assertTrue(BalasoreQuickRainTempWidgetProvider.STATIONS.size >= 4)
        assertEquals("Balasore Town", BalasoreQuickRainTempWidgetProvider.STATIONS.first().label)
    }

    @Test
    fun weatherWidgetProvider_exposesInteractiveToggleActionsAndRainDefaults() {
        assertEquals(
            "com.example.widget.ACTION_WEATHER_TOGGLE_UNIT",
            BalasoreWeatherWidgetProvider.ACTION_TOGGLE_UNIT
        )
        assertEquals(
            "com.example.widget.ACTION_WEATHER_TOGGLE_FORECAST_MODE",
            BalasoreWeatherWidgetProvider.ACTION_TOGGLE_FORECAST_MODE
        )
        val data = BalasoreWeatherWidgetProvider.Companion.WidgetData(
            tempC = 30,
            conditionDesc = "Coastal Showers",
            windInfo = "Wind 14 km/h",
            alertText = "All clear",
            hasAlert = false,
            rainChancePct = 60
        )
        assertEquals(60, data.rainChancePct)
        assertEquals(3, data.hourlyStrip.size)
        assertEquals(3, data.dailyStrip.size)
        assertFalse(data.isFahrenheit)
        assertFalse(data.showDailyMode)
    }

    @Test
    fun quickRainTempWidget_supportsInteractiveSlotsDailyModeAndReactiveBackgrounds() {
        assertEquals(
            R.drawable.bg_widget_weather_storm,
            BalasoreQuickRainTempWidgetProvider.resolveBackgroundDrawable("Thunderstorm", 85)
        )
        assertEquals(
            R.drawable.bg_widget_weather_rain,
            BalasoreQuickRainTempWidgetProvider.resolveBackgroundDrawable("Light Rain", 55)
        )
        assertEquals(
            R.drawable.bg_widget_weather_clear,
            BalasoreQuickRainTempWidgetProvider.resolveBackgroundDrawable("Partly Cloudy", 15)
        )

        val rainSlot = BalasoreQuickRainTempWidgetProvider.Companion.QuickForecastSlot(
            timeLabel = "+6h",
            tempC = 28,
            rainPct = 78,
            emoji = "🌧️"
        )
        val advisoryC = BalasoreQuickRainTempWidgetProvider.slotAdvisorySummary(
            slot = rainSlot,
            isFahrenheit = false,
            humidityPct = 84
        )
        assertTrue(advisoryC.contains("+6h"))
        assertTrue(advisoryC.contains("28°C"))
        assertTrue(advisoryC.contains("78%"))
        assertTrue(advisoryC.contains("Carry Umbrella"))

        val dailyRaw = "Today|32|20|⛅;Tmrw|30|60|🌧️;Day 3|29|75|🌧️;Day 4|33|10|☀️"
        val dailyParsed = BalasoreQuickRainTempWidgetProvider.parseDailySlots(dailyRaw, fallbackTempC = 31)
        assertEquals(4, dailyParsed.size)
        assertEquals("Tmrw", dailyParsed[1].timeLabel)
        assertEquals(60, dailyParsed[1].rainPct)

        val stateHourly = BalasoreQuickRainTempWidgetProvider.Companion.QuickWidgetState(
            showDailyMode = false,
            dailySlots = dailyParsed
        )
        val stateDaily = stateHourly.copy(showDailyMode = true)
        assertEquals("Now", stateHourly.activeSlots().first().timeLabel)
        assertEquals("Today", stateDaily.activeSlots().first().timeLabel)
    }

    @Test
    fun miniTempRainWidget_formatsCompactBadgeAndNextSlotsAccurately() {
        assertTrue(com.example.widget.BalasoreMiniTempRainWidgetProvider.compactRainBadge(80).contains("Umbrella"))
        assertTrue(com.example.widget.BalasoreMiniTempRainWidgetProvider.compactRainBadge(48).contains("Showers"))
        assertTrue(com.example.widget.BalasoreMiniTempRainWidgetProvider.compactRainBadge(15).contains("Dry"))

        val slots = BalasoreQuickRainTempWidgetProvider.defaultSlots(30)
        val summaryC = com.example.widget.BalasoreMiniTempRainWidgetProvider.compactNextSlotsSummary(slots, isFahrenheit = false)
        assertTrue(summaryC.contains("+3h 31° (25%)"))
        assertTrue(summaryC.contains("+6h 28° (55%)"))

        val summaryF = com.example.widget.BalasoreMiniTempRainWidgetProvider.compactNextSlotsSummary(slots, isFahrenheit = true)
        assertTrue(summaryF.contains("+3h 88° (25%)"))
    }

    @Test
    fun darkAndHighContrastSchemes_meetWcagAaaPrimaryAndClearCardElevationHierarchy() {
        listOf(DarkColorScheme, HighContrastDarkColorScheme).forEach { scheme ->
            // Primary ink must meet WCAG AAA (>= 7.0:1) on canvas and all card surfaces
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onBackground, scheme.background) >= 7.0)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSurface, scheme.surface) >= 7.0)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSurface, scheme.surfaceContainer) >= 7.0)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSurface, scheme.surfaceContainerHigh) >= 7.0)

            // Secondary ink must remain comfortably above WCAG AA (target >= 6.5:1) on card surfaces
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 6.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSurfaceVariant, scheme.surfaceContainer) >= 6.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSurfaceVariant, scheme.surfaceContainerHigh) >= 6.5)

            // Interactive primary/secondary/tertiary/error pairs must meet WCAG AA (>= 4.5:1)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSecondary, scheme.secondary) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onTertiary, scheme.tertiary) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onTertiaryContainer, scheme.tertiaryContainer) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onError, scheme.error) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(scheme.onErrorContainer, scheme.errorContainer) >= 4.5)

            // Surface luminance must step strictly upward from background -> low -> card -> high -> highest
            val lBg = ThemeContrastUtils.relativeLuminance(scheme.background)
            val lLow = ThemeContrastUtils.relativeLuminance(scheme.surfaceContainerLow)
            val lCard = ThemeContrastUtils.relativeLuminance(scheme.surface)
            val lHigh = ThemeContrastUtils.relativeLuminance(scheme.surfaceContainerHigh)
            val lHighest = ThemeContrastUtils.relativeLuminance(scheme.surfaceContainerHighest)
            assertTrue("Expected surfaceContainerLow > background", lLow > lBg)
            assertTrue("Expected surface > surfaceContainerLow", lCard > lLow)
            assertTrue("Expected surfaceContainerHigh > surface", lHigh > lCard)
            assertTrue("Expected surfaceContainerHighest > surfaceContainerHigh", lHighest > lHigh)

            // Card border must be visibly brighter than card surface
            assertTrue(
                ThemeContrastUtils.relativeLuminance(scheme.outlineVariant) >
                    ThemeContrastUtils.relativeLuminance(scheme.surface)
            )
        }
    }

    @Test
    fun darkBentoPalette_semanticPillsAndTextMeetWcagAaReadability() {
        listOf(
            BentoPalette(isDark = true, isHighContrast = false),
            BentoPalette(isDark = true, isHighContrast = true)
        ).forEach { palette ->
            assertTrue(ThemeContrastUtils.contrastRatio(palette.textPrimary, palette.cardBackground) >= 7.0)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.textSecondary, palette.cardBackground) >= 6.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.textMuted, palette.cardBackground) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.textPrimary, palette.cardElevatedBackground) >= 7.0)

            // All semantic badge/tile foreground-background pairs must pass WCAG AA (>= 4.5:1)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.infoText, palette.infoBg) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.successText, palette.successBg) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.warningText, palette.warningBg) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.coralText, palette.coralBg) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.dangerText, palette.dangerBg) >= 4.5)
            assertTrue(ThemeContrastUtils.contrastRatio(palette.purpleText, palette.purpleBg) >= 4.5)
        }
    }
}
