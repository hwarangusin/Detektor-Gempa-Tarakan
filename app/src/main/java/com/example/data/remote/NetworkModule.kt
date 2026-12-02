package com.example.data.remote

import com.example.data.local.QuakeEventEntity
import com.example.domain.TarakanFaultGeo
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.net.Inet6Address
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object NetworkModule {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Prefer IPv4 first on dual-stack mobile/WiFi networks while keeping IPv6 fallback
    private val ipv4PreferredDns = object : Dns {
        override fun lookup(hostname: String) =
            Dns.SYSTEM.lookup(hostname).sortedBy { it is Inet6Address }
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4PreferredDns)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(ConnectionPool(6, 3, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "TarakanQuake/1.0 (Android; Tarakan)")
                .header("Cache-Control", "no-cache")
                .build()
            chain.proceed(req)
        }
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    val httpClient: OkHttpClient
        get() = okHttpClient

    val bmkgApi: BmkgApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://data.bmkg.go.id/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BmkgApiService::class.java)
    }

    val usgsApi: UsgsApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://earthquake.usgs.gov/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(UsgsApiService::class.java)
    }

    val weatherApi: OpenMeteoWeatherApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoWeatherApiService::class.java)
    }

    val marineApi: OpenMeteoMarineApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://marine-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoMarineApiService::class.java)
    }
}

object QuakeFeedMapper {
    fun fromBmkg(
        dto: BmkgQuakeDto,
        userLat: Double,
        userLon: Double,
        tarakanRadiusKm: Double
    ): QuakeEventEntity? {
        val (lat, lon) = parseBmkgCoordinates(dto.coordinates, dto.lintang, dto.bujur) ?: return null
        val mag = dto.magnitude?.replace(",", ".")?.toDoubleOrNull() ?: return null
        val depth = dto.kedalaman
            ?.lowercase(Locale.ROOT)
            ?.replace("km", "")
            ?.replace(",", ".")
            ?.trim()
            ?.toDoubleOrNull() ?: 10.0
        val occurredAt = parseIsoTimestamp(dto.dateTime)
        val distUser = TarakanFaultGeo.haversineKm(userLat, userLon, lat, lon)
        val distFault = TarakanFaultGeo.distanceToTarakanFaultKm(lat, lon)
        val region = dto.wilayah?.trim().orEmpty().ifBlank { "Wilayah Indonesia" }
        val shakemapUrl = dto.shakemap?.takeIf { it.isNotBlank() }?.let {
            "https://static.bmkg.go.id/$it"
        }

        return QuakeEventEntity(
            id = "bmkg_${occurredAt}_${String.format(Locale.US, "%.2f_%.2f", lat, lon)}",
            source = "BMKG",
            title = "M ${String.format(Locale.US, "%.1f", mag)} • $region",
            region = region,
            magnitude = mag,
            depthKm = depth,
            latitude = lat,
            longitude = lon,
            occurredAtMillis = occurredAt,
            distanceToTarakanKm = distUser,
            distanceToFaultKm = distFault,
            feltReport = dto.dirasakan?.trim().orEmpty(),
            tsunamiPotential = dto.potensi?.trim().orEmpty().ifBlank { "Tidak berpotensi tsunami" },
            shakemapUrl = shakemapUrl,
            isTarakanZone = TarakanFaultGeo.isInTarakanFaultZone(lat, lon, tarakanRadiusKm)
        )
    }

    fun fromUsgs(
        feature: UsgsFeature,
        userLat: Double,
        userLon: Double,
        tarakanRadiusKm: Double
    ): QuakeEventEntity? {
        val props = feature.properties ?: return null
        val coords = feature.geometry?.coordinates ?: return null
        if (coords.size < 2) return null

        val lon = coords[0]
        val lat = coords[1]
        val depth = coords.getOrElse(2) { 10.0 }.coerceAtLeast(0.0)
        val mag = props.mag ?: return null
        val occurredAt = props.time ?: System.currentTimeMillis()
        val region = props.place?.trim().orEmpty().ifBlank { "Sekitar Kalimantan Utara" }
        val distUser = TarakanFaultGeo.haversineKm(userLat, userLon, lat, lon)
        val distFault = TarakanFaultGeo.distanceToTarakanFaultKm(lat, lon)

        val feltStr = props.mmi?.let { mmi ->
            "Estimasi ShakeMap USGS: MMI ${String.format(Locale.US, "%.1f", mmi)}"
        }.orEmpty()

        val tsunamiStr = if (props.tsunami == 1) {
            "Waspada potensi tsunami (USGS)"
        } else {
            "Tidak ada peringatan tsunami"
        }

        return QuakeEventEntity(
            id = "usgs_${feature.id}",
            source = "USGS",
            title = props.title ?: "M ${String.format(Locale.US, "%.1f", mag)} - $region",
            region = region,
            magnitude = mag,
            depthKm = depth,
            latitude = lat,
            longitude = lon,
            occurredAtMillis = occurredAt,
            distanceToTarakanKm = distUser,
            distanceToFaultKm = distFault,
            feltReport = feltStr,
            tsunamiPotential = tsunamiStr,
            shakemapUrl = null,
            isTarakanZone = TarakanFaultGeo.isInTarakanFaultZone(lat, lon, tarakanRadiusKm)
        )
    }

    fun parseBmkgCoordinates(
        coordinates: String?,
        lintang: String?,
        bujur: String?
    ): Pair<Double, Double>? {
        if (!coordinates.isNullOrBlank()) {
            val parts = coordinates.split(",")
            if (parts.size == 2) {
                val lat = parts[0].trim().toDoubleOrNull()
                val lon = parts[1].trim().toDoubleOrNull()
                if (lat != null && lon != null) return lat to lon
            }
        }
        if (!lintang.isNullOrBlank() && !bujur.isNullOrBlank()) {
            val latVal = lintang.replace("LS", "", ignoreCase = true)
                .replace("LU", "", ignoreCase = true)
                .trim().toDoubleOrNull()
            val lonVal = bujur.replace("BT", "", ignoreCase = true)
                .replace("BB", "", ignoreCase = true)
                .trim().toDoubleOrNull()
            if (latVal != null && lonVal != null) {
                val signedLat = if (lintang.contains("LS", ignoreCase = true)) -latVal else latVal
                val signedLon = if (bujur.contains("BB", ignoreCase = true)) -lonVal else lonVal
                return signedLat to signedLon
            }
        }
        return null
    }

    private fun parseIsoTimestamp(iso: String?): Long {
        if (iso.isNullOrBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(iso)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }
}
