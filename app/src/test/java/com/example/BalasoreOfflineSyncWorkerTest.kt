package com.example

import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import com.example.data.parser.ParsedLocalNewsItem
import com.example.data.sync.BalasoreOfflineSyncWorker
import com.example.data.sync.BalasoreWeatherAlertEvaluator
import com.example.data.sync.BalasoreWeatherTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreOfflineSyncWorkerTest {

    @Test
    fun evaluateAlerts_generatesCriticalCycloneAlertForSevereCoastalGusts() {
        val telemetry = BalasoreWeatherTelemetry(
            provider = "OpenWeatherMap Live",
            temperatureC = 29.0,
            apparentTemperatureC = 32.0,
            humidityPct = 88,
            windSpeedKmh = 52.0,
            windGustsKmh = 68.0,
            rainfallMm = 10.0,
            weatherCode = 61,
            conditionSummary = "Squally Coastal Rain",
            maxTempC = 31.0,
            minTempC = 26.0,
            uvIndex = 3.5,
            sunriseLabel = "05:35 AM",
            sunsetLabel = "05:55 PM",
            observedAtMs = 1_750_000_000_000L
        )

        val alerts = BalasoreWeatherAlertEvaluator.evaluateAlerts(telemetry)
        assertTrue(alerts.any { it.severity == "CRITICAL" && it.affectedZones.contains("Chandipur") })

        val cache = BalasoreWeatherAlertEvaluator.toWeatherCacheEntity(telemetry, alerts)
        assertEquals("CYCLONE_ALERT", cache.alertLevel)
        assertEquals(29.0, cache.temperature, 0.01)
    }

    @Test
    fun evaluateAlerts_generatesThunderstormAndHeatwaveAlertsIndependently() {
        val stormTelemetry = BalasoreWeatherTelemetry(
            provider = "Open-Meteo Live",
            temperatureC = 41.2,
            apparentTemperatureC = 45.5,
            humidityPct = 62,
            windSpeedKmh = 20.0,
            windGustsKmh = 28.0,
            rainfallMm = 42.0,
            weatherCode = 95,
            conditionSummary = "Thunderstorm & Lightning",
            maxTempC = 42.0,
            minTempC = 28.5,
            uvIndex = 9.0,
            sunriseLabel = "05:30 AM",
            sunsetLabel = "06:00 PM",
            observedAtMs = 1_750_000_000_000L
        )

        val alerts = BalasoreWeatherAlertEvaluator.evaluateAlerts(stormTelemetry)
        assertEquals(2, alerts.size)
        assertTrue(alerts.any { it.title.contains("Thunderstorm") })
        assertTrue(alerts.any { it.title.contains("Heatwave") })
    }

    @Test
    fun evaluateAlerts_returnsEmptyForNormalCoastalWeather() {
        val calmTelemetry = BalasoreWeatherTelemetry(
            provider = "Open-Meteo Live",
            temperatureC = 28.5,
            apparentTemperatureC = 30.0,
            humidityPct = 64,
            windSpeedKmh = 12.0,
            windGustsKmh = 18.0,
            rainfallMm = 0.0,
            weatherCode = 1,
            conditionSummary = "Partly Cloudy",
            maxTempC = 31.0,
            minTempC = 24.5,
            uvIndex = 6.0,
            sunriseLabel = "05:38 AM",
            sunsetLabel = "05:56 PM",
            observedAtMs = 1_750_000_000_000L
        )

        val alerts = BalasoreWeatherAlertEvaluator.evaluateAlerts(calmTelemetry)
        assertTrue(alerts.isEmpty())

        val cache = BalasoreWeatherAlertEvaluator.toWeatherCacheEntity(calmTelemetry, alerts)
        assertEquals("NORMAL", cache.alertLevel)
    }

    @Test
    fun deduplicateFreshArticles_filtersExistingAndDuplicateTitlesCaseInsensitively() {
        val incoming = listOf(
            ParsedLocalNewsItem(
                id = "1",
                title = "Chandipur Coastal Safety Upgrade Approved",
                summary = "Summary 1",
                source = "Sambad",
                category = "Local",
                regionCode = "BALASORE_TOWN",
                publishedAtLabel = "Today",
                publishedAtMs = 1000L,
                linkUrl = "https://example.com/1"
            ),
            ParsedLocalNewsItem(
                id = "2",
                title = "  chandipur coastal safety upgrade approved ",
                summary = "Duplicate in batch",
                source = "Pragativadi",
                category = "Local",
                regionCode = "BALASORE_TOWN",
                publishedAtLabel = "Today",
                publishedAtMs = 2000L,
                linkUrl = "https://example.com/2"
            ),
            ParsedLocalNewsItem(
                id = "3",
                title = "Balasore Railway Overbridge Opens",
                summary = "Already in DB",
                source = "Google News",
                category = "Transit",
                regionCode = "BALASORE_TOWN",
                publishedAtLabel = "Today",
                publishedAtMs = 3000L,
                linkUrl = "https://example.com/3"
            )
        )

        val fresh = BalasoreWeatherAlertEvaluator.deduplicateFreshArticles(
            incoming = incoming,
            existingTitles = setOf("balasore railway overbridge opens")
        )

        assertEquals(1, fresh.size)
        assertEquals("Chandipur Coastal Safety Upgrade Approved", fresh.first().title)
    }

    @Test
    fun workRequests_configureNetworkBatteryConstraintsAndExponentialBackoff() {
        val periodic = BalasoreOfflineSyncWorker.buildPeriodicWorkRequest(
            repeatIntervalMinutes = 10L, // below 15m minimum, should clamp
            requireUnmeteredNetwork = false
        )
        assertEquals(NetworkType.CONNECTED, periodic.workSpec.constraints.requiredNetworkType)
        assertTrue(periodic.workSpec.constraints.requiresBatteryNotLow())
        assertEquals(BackoffPolicy.EXPONENTIAL, periodic.workSpec.backoffPolicy)
        assertTrue(periodic.tags.contains(BalasoreOfflineSyncWorker.TAG))
        assertTrue(periodic.workSpec.intervalDuration >= 15L * 60L * 1000L)

        val oneTime = BalasoreOfflineSyncWorker.buildOneTimeWorkRequest(forceCriticalAlerts = true)
        assertEquals(NetworkType.CONNECTED, oneTime.workSpec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, oneTime.workSpec.backoffPolicy)
        assertTrue(oneTime.workSpec.input.getBoolean(BalasoreOfflineSyncWorker.KEY_FORCE_CRITICAL_ALERTS, false))
    }
}
