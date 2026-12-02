package com.example.data

import com.example.data.remote.NetworkModule
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.util.Locale

enum class WindyWeatherLayer(
    val label: String,
    val windyOverlay: String,
    val subtitle: String
) {
    WIND("Kecepatan Angin", "wind", "Angin permukaan & hembusan Tarakan"),
    WAVES("Tinggi Gelombang", "waves", "Gelombang laut Pantai Amal & Laut Sulawesi"),
    RAIN("Hujan", "rain", "Akumulasi hujan & awan presipitasi Tarakan"),
    STORM("Badai & Petir", "thunder", "Energi badai konvektif & aktivitas petir"),
    TEMP("Suhu Panas", "temp", "Suhu udara & indeks panas Kota Tarakan")
}

data class TarakanWeatherSnapshot(
    val windSpeedKmh: Double? = null,
    val windGustsKmh: Double? = null,
    val windDirectionDeg: Double? = null,
    val waveHeightMeters: Double? = null,
    val wavePeriodSec: Double? = null,
    val rainMm: Double? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int? = null,
    val capeJoulesPerKg: Double? = null,
    val temperatureC: Double? = null,
    val apparentTempC: Double? = null,
    val updatedTimeLabel: String? = null
) {
    val windCardinal: String
        get() {
            val deg = windDirectionDeg ?: return "-"
            val dirs = listOf("Utara", "Timur Laut", "Timur", "Tenggara", "Selatan", "Barat Daya", "Barat", "Barat Laut")
            val idx = (((deg % 360.0) + 360.0) % 360.0 / 45.0).let { kotlin.math.round(it).toInt() % 8 }
            return dirs[idx]
        }

    val stormStatusLabel: String
        get() {
            val code = weatherCode ?: -1
            val cape = capeJoulesPerKg ?: 0.0
            val gusts = windGustsKmh ?: 0.0
            return when {
                code in listOf(95, 96, 99) -> "WASPADA BADAI PETIR"
                cape >= 1500.0 || gusts >= 45.0 -> "POTENSI BADAI / ANGIN KENCANG"
                cape >= 600.0 || code in 61..82 -> "KONVEKTIF / AWAN HUJAN"
                else -> "KONDISI STABIL"
            }
        }

    val weatherConditionText: String
        get() = when (weatherCode) {
            0 -> "Cerah"
            1, 2 -> "Cerah Berawan"
            3 -> "Berawan Tebal"
            45, 48 -> "Berkabut"
            51, 53, 55 -> "Gerimis"
            61, 63, 65 -> "Hujan"
            80, 81, 82 -> "Hujan Lebat Lokal"
            95, 96, 99 -> "Badai Petir"
            else -> "Pantauan Langsung"
        }
}

data class WeatherUiState(
    val isLoading: Boolean = false,
    val snapshot: TarakanWeatherSnapshot = TarakanWeatherSnapshot(),
    val selectedLayer: WindyWeatherLayer = WindyWeatherLayer.WIND,
    val errorMessage: String? = null,
    val lastSyncedMillis: Long? = null
)

object WindyTarakanLinks {
    const val TARAKAN_LAT = 3.3133
    const val TARAKAN_LON = 117.5915

    fun buildEmbedUrl(layer: WindyWeatherLayer): String {
        return "https://embed.windy.com/embed2.html" +
            "?lat=$TARAKAN_LAT" +
            "&lon=$TARAKAN_LON" +
            "&detailLat=$TARAKAN_LAT" +
            "&detailLon=$TARAKAN_LON" +
            "&width=650&height=420&zoom=11&level=surface" +
            "&overlay=${layer.windyOverlay}" +
            "&menu=&message=true&marker=true&calendar=now&pressure=true" +
            "&type=map&location=coordinates&detail=true" +
            "&metricWind=km%2Fh&metricTemp=%C2%B0C&radarRange=-1"
    }

    fun buildDirectWindyUrl(layer: WindyWeatherLayer): String {
        return String.format(
            Locale.US,
            "https://www.windy.com/%.3f/%.3f?%s,%.3f,%.3f,11",
            TARAKAN_LAT,
            TARAKAN_LON,
            layer.windyOverlay,
            TARAKAN_LAT,
            TARAKAN_LON
        )
    }
}

class TarakanWeatherRepository {
    suspend fun fetchTarakanWeather(): Result<TarakanWeatherSnapshot> = coroutineScope {
        val weatherDeferred = async { runCatching { NetworkModule.weatherApi.getTarakanWeather() } }
        val marineDeferred = async { runCatching { NetworkModule.marineApi.getTarakanMarine() } }

        val weatherRes = weatherDeferred.await()
        val marineRes = marineDeferred.await()

        val w = weatherRes.getOrNull()?.current
        val cape = weatherRes.getOrNull()?.hourly?.cape?.firstOrNull { it != null }
        val m = marineRes.getOrNull()?.current

        if (w == null && m == null) {
            return@coroutineScope Result.failure(
                weatherRes.exceptionOrNull()
                    ?: marineRes.exceptionOrNull()
                    ?: IllegalStateException("Gagal memuat data cuaca Tarakan.")
            )
        }

        Result.success(
            TarakanWeatherSnapshot(
                windSpeedKmh = w?.windSpeed10m,
                windGustsKmh = w?.windGusts10m,
                windDirectionDeg = w?.windDirection10m,
                waveHeightMeters = m?.waveHeight,
                wavePeriodSec = m?.wavePeriod,
                rainMm = w?.rain,
                precipitationMm = w?.precipitation,
                weatherCode = w?.weatherCode,
                capeJoulesPerKg = cape,
                temperatureC = w?.temperature2m,
                apparentTempC = w?.apparentTemperature,
                updatedTimeLabel = w?.time ?: m?.time
            )
        )
    }
}
