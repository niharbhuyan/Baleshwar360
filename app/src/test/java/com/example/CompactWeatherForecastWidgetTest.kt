package com.example

import com.example.data.model.BalasoreForecastDay
import com.example.data.model.WeatherInfo
import com.example.data.remote.OpenWeatherDailyForecast
import com.example.ui.components.CompactWeatherForecastMapper
import com.example.ui.components.CompactWeatherIconKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompactWeatherForecastWidgetTest {

    @Test
    fun temperatureConversion_handlesCelsiusAndFahrenheit() {
        assertEquals(86, CompactWeatherForecastMapper.celsiusToFahrenheit(30))
        assertEquals("30°C", CompactWeatherForecastMapper.formatTemp(30, isFahrenheit = false, includeUnit = true))
        assertEquals("86°F", CompactWeatherForecastMapper.formatTemp(30, isFahrenheit = true, includeUnit = true))
        assertEquals("77°", CompactWeatherForecastMapper.formatTemp(25, isFahrenheit = true, includeUnit = false))
    }

    @Test
    fun buildForecastDays_prioritizesOpenWeatherAndCapsAtMaxDays() {
        val owmDays = (1..7).map { idx ->
            OpenWeatherDailyForecast(
                dayIndex = idx,
                dateLabel = "Day $idx",
                dayName = if (idx == 1) "Today" else "DayName$idx",
                odiaDayName = "ଦିନ$idx",
                tempMax = 30.0 + idx,
                tempMin = 23.0 + idx,
                avgHumidity = 75,
                windSpeedKmh = 18.4,
                conditionMain = if (idx == 3) "Rain" else "Clouds",
                conditionDesc = if (idx == 3) "moderate rain" else "scattered clouds",
                iconCode = if (idx == 3) "10d" else "03d",
                popPercent = if (idx == 3) 80 else 20
            )
        }

        val result = CompactWeatherForecastMapper.buildForecastDays(
            openWeatherForecast = owmDays,
            fallbackForecastDays = emptyList(),
            currentWeather = WeatherInfo(tempCelsius = 31),
            maxDays = 5
        )

        assertEquals(5, result.size)
        assertEquals("Today", result[0].shortLabel)
        assertEquals("ଆଜି", result[0].odiaShortLabel)
        assertEquals(33, result[2].highTempC)
        assertEquals(80, result[2].rainChancePercent)
        assertEquals(CompactWeatherIconKind.RAIN, result[2].iconKind)
    }

    @Test
    fun buildForecastDays_fallsBackToLocalForecastAndSynthesizesWhenEmpty() {
        val localDays = listOf(
            BalasoreForecastDay(
                id = "f1",
                dayLabel = "Tomorrow",
                dateFormatted = "13 Dec",
                odiaDayLabel = "ଆଜି",
                highTempC = 32,
                lowTempC = 24,
                condition = "Thunderstorm Watch",
                odiaCondition = "ବଜ୍ରପାତ",
                weatherIcon = "⛈",
                rainProbability = 75,
                windSummary = "28 km/h",
                humidity = "82%",
                uvIndex = "5",
                marineNotice = "Stay onshore"
            )
        )

        val fromLocal = CompactWeatherForecastMapper.buildForecastDays(
            openWeatherForecast = emptyList(),
            fallbackForecastDays = localDays,
            currentWeather = WeatherInfo(tempCelsius = 29),
            maxDays = 5
        )
        assertEquals(1, fromLocal.size)
        assertEquals("Today", fromLocal[0].shortLabel)
        assertEquals(CompactWeatherIconKind.THUNDER, fromLocal[0].iconKind)

        val synthetic = CompactWeatherForecastMapper.buildForecastDays(
            openWeatherForecast = emptyList(),
            fallbackForecastDays = emptyList(),
            currentWeather = WeatherInfo(tempCelsius = 30, condition = "Clear Sky"),
            maxDays = 5
        )
        assertEquals(3, synthetic.size)
        assertTrue(synthetic.all { it.highTempC >= it.lowTempC })
        assertEquals(CompactWeatherIconKind.SUNNY, synthetic[0].iconKind)
    }
}
