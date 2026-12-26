package com.example

import com.example.data.model.BalasoreForecastDay
import com.example.data.model.WeatherInfo
import com.example.data.remote.OpenWeatherDailyForecast
import com.example.ui.components.DashboardSevenDayForecastHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardSevenDayWeatherWidgetTest {

    private val sampleWeather = WeatherInfo(
        tempCelsius = 31,
        condition = "Partly Cloudy",
        humidity = "72%",
        windSpeedKmh = "16 km/h",
        tideStatus = "Low Tide • Safe Walk",
        precipitationMm = 0.0
    )

    @Test
    fun buildSevenDayRows_withFullOwmData_mapsAllSevenDays() {
        val owm = (1..7).map { idx ->
            OpenWeatherDailyForecast(
                dayIndex = idx,
                dateLabel = "${10 + idx} May",
                dayName = if (idx == 1) "Today" else "Day $idx",
                odiaDayName = "ଦିନ $idx",
                tempMax = 30.0 + idx,
                tempMin = 23.0 + (idx % 3),
                avgHumidity = 65 + idx,
                windSpeedKmh = 14.0 + idx,
                conditionMain = if (idx == 4) "Rain" else "Clear",
                conditionDesc = if (idx == 4) "coastal rain" else "clear sky",
                iconCode = if (idx == 4) "10d" else "01d",
                popPercent = if (idx == 4) 75 else 15,
                uvIndexEstimate = if (idx == 4) 3 else 8
            )
        }

        val rows = DashboardSevenDayForecastHelper.buildSevenDayRows(
            openWeatherForecast = owm,
            fallbackForecastDays = emptyList(),
            currentWeather = sampleWeather
        )

        assertEquals(7, rows.size)
        assertEquals("Today", rows.first().dayName)
        assertEquals("ଆଜି", rows.first().odiaDayName)
        assertEquals(75, rows[3].rainChancePercent)
        assertEquals(3, rows[3].uvIndex)
        assertTrue(rows[3].coastalTipEn.contains("rain", ignoreCase = true))
    }

    @Test
    fun buildSevenDayRows_withShortFallback_extendsToExactlySevenDays() {
        val fallback = listOf(
            BalasoreForecastDay(
                id = "d1",
                dayLabel = "Today",
                dateFormatted = "10 May",
                odiaDayLabel = "ଆଜି",
                condition = "Sunny",
                odiaCondition = "ଖରାଟିଆ",
                weatherIcon = "☀️",
                highTempC = 33,
                lowTempC = 25,
                rainProbability = 10,
                windSummary = "14 km/h",
                humidity = "66%",
                uvIndex = "7",
                marineNotice = "Calm sea"
            ),
            BalasoreForecastDay(
                id = "d2",
                dayLabel = "Tomorrow",
                dateFormatted = "11 May",
                odiaDayLabel = "କାଲି",
                condition = "Breeze",
                odiaCondition = "ପବନ",
                weatherIcon = "🌤",
                highTempC = 32,
                lowTempC = 25,
                rainProbability = 25,
                windSummary = "18 km/h",
                humidity = "70%",
                uvIndex = "6",
                marineNotice = "Mild breeze"
            )
        )

        val rows = DashboardSevenDayForecastHelper.buildSevenDayRows(
            openWeatherForecast = emptyList(),
            fallbackForecastDays = fallback,
            currentWeather = sampleWeather
        )

        assertEquals(7, rows.size)
        assertEquals("Today", rows[0].dayName)
        assertEquals(33, rows[0].highTempC)
        assertTrue(rows.all { it.highTempC >= it.lowTempC })
        assertTrue(rows.all { it.rainChancePercent in 0..100 })
    }

    @Test
    fun computeTempBarBounds_andRange_stayNormalized() {
        val rows = DashboardSevenDayForecastHelper.buildSevenDayRows(
            openWeatherForecast = emptyList(),
            fallbackForecastDays = emptyList(),
            currentWeather = sampleWeather
        )
        val (minC, maxC) = DashboardSevenDayForecastHelper.computeWeekTemperatureRange(rows)
        assertTrue(maxC > minC)

        val (start, width) = DashboardSevenDayForecastHelper.computeTempBarBounds(
            lowTempC = minC,
            highTempC = maxC,
            weekMinC = minC,
            weekMaxC = maxC
        )
        assertEquals(0f, start, 0.001f)
        assertEquals(1f, width, 0.001f)

        val (midStart, midWidth) = DashboardSevenDayForecastHelper.computeTempBarBounds(
            lowTempC = (minC + maxC) / 2,
            highTempC = (minC + maxC) / 2,
            weekMinC = minC,
            weekMaxC = maxC
        )
        assertTrue(midStart in 0f..0.92f)
        assertTrue(midWidth >= 0.08f)
        assertTrue(midStart + midWidth <= 1.001f)
    }

    @Test
    fun formatTemp_convertsCelsiusAndFahrenheit() {
        assertEquals("30°", DashboardSevenDayForecastHelper.formatTemp(30, isFahrenheit = false))
        assertEquals("86°", DashboardSevenDayForecastHelper.formatTemp(30, isFahrenheit = true))
    }
}
