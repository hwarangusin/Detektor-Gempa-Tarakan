package com.example.data.remote

import com.squareup.moshi.Json
import retrofit2.http.GET
import retrofit2.http.Query

data class OpenMeteoWeatherResponse(
    @Json(name = "current") val current: OpenMeteoCurrentWeather? = null,
    @Json(name = "hourly") val hourly: OpenMeteoHourlyWeather? = null
)

data class OpenMeteoCurrentWeather(
    @Json(name = "time") val time: String? = null,
    @Json(name = "temperature_2m") val temperature2m: Double? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "precipitation") val precipitation: Double? = null,
    @Json(name = "rain") val rain: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int? = null,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double? = null,
    @Json(name = "wind_gusts_10m") val windGusts10m: Double? = null,
    @Json(name = "wind_direction_10m") val windDirection10m: Double? = null
)

data class OpenMeteoHourlyWeather(
    @Json(name = "cape") val cape: List<Double?>? = null
)

data class OpenMeteoMarineResponse(
    @Json(name = "current") val current: OpenMeteoCurrentMarine? = null
)

data class OpenMeteoCurrentMarine(
    @Json(name = "time") val time: String? = null,
    @Json(name = "wave_height") val waveHeight: Double? = null,
    @Json(name = "wave_direction") val waveDirection: Double? = null,
    @Json(name = "wave_period") val wavePeriod: Double? = null
)

interface OpenMeteoWeatherApiService {
    @GET("v1/forecast")
    suspend fun getTarakanWeather(
        @Query("latitude") latitude: Double = 3.3133,
        @Query("longitude") longitude: Double = 117.5915,
        @Query("current") current: String = "temperature_2m,apparent_temperature,precipitation,rain,weather_code,wind_speed_10m,wind_gusts_10m,wind_direction_10m",
        @Query("hourly") hourly: String = "cape",
        @Query("forecast_hours") forecastHours: Int = 2,
        @Query("timezone") timezone: String = "Asia/Makassar"
    ): OpenMeteoWeatherResponse
}

interface OpenMeteoMarineApiService {
    @GET("v1/marine")
    suspend fun getTarakanMarine(
        @Query("latitude") latitude: Double = 3.3000,
        @Query("longitude") longitude: Double = 117.6800,
        @Query("current") current: String = "wave_height,wave_direction,wave_period",
        @Query("timezone") timezone: String = "Asia/Makassar"
    ): OpenMeteoMarineResponse
}
