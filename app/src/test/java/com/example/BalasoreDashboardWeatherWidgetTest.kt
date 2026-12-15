package com.example

import com.example.data.model.AlertSeverity
import com.example.data.model.WeatherInfo
import com.example.data.repository.BalasoreRepository
import com.example.data.repository.DefaultData
import com.example.data.service.BalasorePublicNewsWeatherService
import com.example.data.service.Chandipur48HourTideEngine
import com.example.data.service.DailyNewsWeatherFeed
import com.example.ui.components.BalasoreRealtimeWeatherTelemetryHelper
import com.example.ui.components.HumidityComfortTone
import com.example.ui.viewmodel.BalasoreViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreDashboardWeatherWidgetTest {

    @Test
    fun test3DayForecastDataIntegrity() {
        val forecast = BalasoreRepository.forecast3Days
        assertEquals(3, forecast.size)

        // Day 1: Today
        val day1 = forecast[0]
        assertEquals("Today", day1.dayLabel)
        assertEquals(31, day1.highTempC)
        assertEquals(24, day1.lowTempC)
        assertTrue(day1.rainProbability > 0)
        assertTrue(day1.condition.isNotBlank())

        // Day 2: Tomorrow
        val day2 = forecast[1]
        assertEquals("Tomorrow", day2.dayLabel)
        assertEquals(32, day2.highTempC)
        assertEquals(25, day2.lowTempC)
        assertEquals("⛅", day2.weatherIcon)
        assertTrue(day2.rainProbability >= 15)

        // Day 3: Wednesday
        val day3 = forecast[2]
        assertEquals("Wednesday", day3.dayLabel)
        assertEquals(30, day3.highTempC)
        assertEquals(24, day3.lowTempC)
        assertEquals("🌦️", day3.weatherIcon)
    }

    @Test
    fun testSevereWeatherAlertsPresent() {
        val alerts = DefaultData.getInitialWeatherAlerts()
        assertTrue(alerts.isNotEmpty())
        val activeAlert = alerts.firstOrNull {
            it.severity == AlertSeverity.WARNING ||
                it.severity == AlertSeverity.CYCLONE_ALERT ||
                it.severity == AlertSeverity.HIGH_TIDE
        }
        assertNotNull(activeAlert)
        assertTrue(activeAlert!!.actionableInstructions.isNotEmpty())
    }

    @Test
    fun testViewModelTemperatureUnitToggle() {
        val viewModel = BalasoreViewModel()
        assertFalse(viewModel.uiState.value.isFahrenheit)

        viewModel.toggleTemperatureUnit()
        assertTrue(viewModel.uiState.value.isFahrenheit)

        viewModel.toggleTemperatureUnit()
        assertFalse(viewModel.uiState.value.isFahrenheit)
    }

    @Test
    fun testViewModelSelectForecastDay() {
        val viewModel = BalasoreViewModel()
        assertEquals(0, viewModel.uiState.value.selectedForecastDayIndex)

        viewModel.selectForecastDay(1)
        assertEquals(1, viewModel.uiState.value.selectedForecastDayIndex)

        viewModel.selectForecastDay(2)
        assertEquals(2, viewModel.uiState.value.selectedForecastDayIndex)
    }

    @Test
    fun testViewModelAcknowledgeSevereAlert() {
        val viewModel = BalasoreViewModel()
        val firstAlertId = viewModel.uiState.value.weatherAlerts.first().id
        val initialStatus = viewModel.uiState.value.weatherAlerts.first().isAcknowledged
        assertFalse(initialStatus)

        viewModel.acknowledgeAlert(firstAlertId)
        val afterAcknowledge = viewModel.uiState.value.weatherAlerts.first { it.id == firstAlertId }.isAcknowledged
        assertTrue(afterAcknowledge)
    }

    @Test
    fun testRealtimeWeatherTelemetryMergesLiveFeedAndFallback() {
        val baselineWeather = WeatherInfo(
            tempCelsius = 29,
            condition = "Partly Cloudy",
            highLow = "32° / 24°",
            humidity = "74%",
            windSpeedKmh = "16 km/h",
            tideStatus = "Safe Walk Window",
            isLiveApi = false
        )

        val fallbackResolved = BalasoreRealtimeWeatherTelemetryHelper.resolveTelemetry(
            weather = baselineWeather,
            dailyFeed = null
        )
        assertEquals(29.0, fallbackResolved.temperatureC, 0.01)
        assertEquals(74, fallbackResolved.humidityPct)
        assertEquals(16, fallbackResolved.windKmh)
        assertEquals(32, fallbackResolved.highTempC)
        assertEquals(24, fallbackResolved.lowTempC)
        assertFalse(fallbackResolved.isLive)

        val liveFeed = DailyNewsWeatherFeed(
            dateKey = BalasorePublicNewsWeatherService.todayDateKey(),
            regionName = "Balasore, Odisha",
            temperatureC = 31.4,
            feelsLikeC = 34.0,
            maxTempC = 33.2,
            minTempC = 25.1,
            humidityPct = 79,
            windSpeedKmh = 19.5,
            precipitationMm = 1.2,
            weatherCode = 2,
            weatherSummary = "Coastal Breeze",
            weatherAlertLevel = "NORMAL",
            weatherAlertMessage = "No warnings",
            weatherSource = "Open-Meteo Live",
            newsSource = "Google News RSS",
            newsItems = emptyList(),
            fetchedAtMs = 1_734_000_000_000L,
            isFromOfflineCache = false
        )

        val liveResolved = BalasoreRealtimeWeatherTelemetryHelper.resolveTelemetry(
            weather = baselineWeather,
            dailyFeed = liveFeed
        )
        assertEquals(31.4, liveResolved.temperatureC, 0.01)
        assertEquals(79, liveResolved.humidityPct)
        assertEquals(20, liveResolved.windKmh)
        assertEquals("Coastal Breeze", liveResolved.condition)
        assertTrue(liveResolved.isLive)
    }

    @Test
    fun testRealtimeWeatherFormattingAndHumidityComfortClassification() {
        assertEquals("31°C", BalasoreRealtimeWeatherTelemetryHelper.formatTemperature(31.0, false))
        assertEquals("31.4°C", BalasoreRealtimeWeatherTelemetryHelper.formatTemperature(31.4, false))
        assertEquals("86°F", BalasoreRealtimeWeatherTelemetryHelper.formatTemperature(30.0, true))

        assertEquals(78, BalasoreRealtimeWeatherTelemetryHelper.parseHumidityPercent("78%"))
        assertEquals(100, BalasoreRealtimeWeatherTelemetryHelper.parseHumidityPercent("125%"))
        assertEquals(72, BalasoreRealtimeWeatherTelemetryHelper.parseHumidityPercent("N/A"))

        val dry = BalasoreRealtimeWeatherTelemetryHelper.classifyHumidityComfort(32, isOdia = false)
        val comfortable = BalasoreRealtimeWeatherTelemetryHelper.classifyHumidityComfort(58, isOdia = false)
        val humid = BalasoreRealtimeWeatherTelemetryHelper.classifyHumidityComfort(76, isOdia = false)
        val muggyOdia = BalasoreRealtimeWeatherTelemetryHelper.classifyHumidityComfort(88, isOdia = true)

        assertEquals(HumidityComfortTone.DRY, dry.tone)
        assertEquals(HumidityComfortTone.COMFORTABLE, comfortable.tone)
        assertEquals(HumidityComfortTone.HUMID, humid.tone)
        assertEquals(HumidityComfortTone.MUGGY, muggyOdia.tone)
        assertTrue(muggyOdia.label.isNotBlank())
    }

    @Test
    fun testChandipur48HourTidalTimelinePointsAndPeaksForChart() {
        val forecast = Chandipur48HourTideEngine.compute48HourForecast(startEpochMs = 1_734_000_000_000L)
        assertEquals(97, forecast.points.size)
        assertTrue(forecast.peaks.isNotEmpty())
        assertTrue(forecast.points.all { it.tideHeightMeters in 0.0..5.0 })
        assertTrue(forecast.peaks.all { it.pointIndex in forecast.points.indices })
    }
}
