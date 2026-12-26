package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    @field:Json(name = "latitude") val latitude: Double? = null,
    @field:Json(name = "longitude") val longitude: Double? = null,
    @field:Json(name = "timezone") val timezone: String? = null,
    @field:Json(name = "current") val current: CurrentWeatherDto? = null,
    @field:Json(name = "hourly") val hourly: HourlyWeatherDto? = null,
    @field:Json(name = "daily") val daily: DailyWeatherDto? = null
)

@JsonClass(generateAdapter = true)
data class HourlyWeatherDto(
    @field:Json(name = "time") val time: List<String>? = null,
    @field:Json(name = "temperature_2m") val temperature: List<Double>? = null,
    @field:Json(name = "relative_humidity_2m") val relativeHumidity: List<Int>? = null,
    @field:Json(name = "precipitation_probability") val precipitationProbability: List<Int>? = null,
    @field:Json(name = "weather_code") val weatherCode: List<Int>? = null,
    @field:Json(name = "wind_speed_10m") val windSpeed: List<Double>? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    @field:Json(name = "time") val time: String? = null,
    @field:Json(name = "temperature_2m") val temperature: Double? = null,
    @field:Json(name = "relative_humidity_2m") val relativeHumidity: Int? = null,
    @field:Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @field:Json(name = "is_day") val isDay: Int? = null,
    @field:Json(name = "precipitation") val precipitation: Double? = null,
    @field:Json(name = "weather_code") val weatherCode: Int? = null,
    @field:Json(name = "wind_speed_10m") val windSpeed: Double? = null,
    @field:Json(name = "wind_gusts_10m") val windGusts: Double? = null,
    @field:Json(name = "wind_direction_10m") val windDirection: Int? = null
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
    @field:Json(name = "time") val time: List<String>? = null,
    @field:Json(name = "weather_code") val weatherCode: List<Int>? = null,
    @field:Json(name = "temperature_2m_max") val temperatureMax: List<Double>? = null,
    @field:Json(name = "temperature_2m_min") val temperatureMin: List<Double>? = null,
    @field:Json(name = "sunrise") val sunrise: List<String>? = null,
    @field:Json(name = "sunset") val sunset: List<String>? = null,
    @field:Json(name = "uv_index_max") val uvIndexMax: List<Double>? = null,
    @field:Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int>? = null,
    @field:Json(name = "wind_speed_10m_max") val windSpeedMax: List<Double>? = null,
    @field:Json(name = "wind_direction_10m_dominant") val windDirectionDominant: List<Int>? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoAirQualityResponse(
    @field:Json(name = "latitude") val latitude: Double? = null,
    @field:Json(name = "longitude") val longitude: Double? = null,
    @field:Json(name = "timezone") val timezone: String? = null,
    @field:Json(name = "current") val current: CurrentAirQualityDto? = null,
    @field:Json(name = "hourly") val hourly: HourlyAirQualityDto? = null
)

@JsonClass(generateAdapter = true)
data class CurrentAirQualityDto(
    @field:Json(name = "time") val time: String? = null,
    @field:Json(name = "pm10") val pm10: Double? = null,
    @field:Json(name = "pm2_5") val pm25: Double? = null,
    @field:Json(name = "carbon_monoxide") val carbonMonoxide: Double? = null,
    @field:Json(name = "nitrogen_dioxide") val nitrogenDioxide: Double? = null,
    @field:Json(name = "sulphur_dioxide") val sulphurDioxide: Double? = null,
    @field:Json(name = "ozone") val ozone: Double? = null,
    @field:Json(name = "european_aqi") val europeanAqi: Int? = null
)

@JsonClass(generateAdapter = true)
data class HourlyAirQualityDto(
    @field:Json(name = "time") val time: List<String>? = null,
    @field:Json(name = "pm10") val pm10: List<Double?>? = null,
    @field:Json(name = "pm2_5") val pm25: List<Double?>? = null,
    @field:Json(name = "european_aqi") val europeanAqi: List<Int?>? = null
)
