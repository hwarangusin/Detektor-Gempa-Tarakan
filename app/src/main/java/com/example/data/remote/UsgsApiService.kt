package com.example.data.remote

import com.squareup.moshi.Json
import retrofit2.http.GET
import retrofit2.http.Query

data class UsgsGeoJsonResponse(
    @Json(name = "features") val features: List<UsgsFeature> = emptyList()
)

data class UsgsFeature(
    @Json(name = "id") val id: String,
    @Json(name = "properties") val properties: UsgsProperties?,
    @Json(name = "geometry") val geometry: UsgsGeometry?
)

data class UsgsProperties(
    @Json(name = "mag") val mag: Double? = null,
    @Json(name = "place") val place: String? = null,
    @Json(name = "time") val time: Long? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "tsunami") val tsunami: Int? = null,
    @Json(name = "mmi") val mmi: Double? = null
)

data class UsgsGeometry(
    @Json(name = "coordinates") val coordinates: List<Double> = emptyList() // [lon, lat, depthKm]
)

interface UsgsApiService {
    @GET("fdsnws/event/1/query")
    suspend fun getQuakesNearTarakan(
        @Query("format") format: String = "geojson",
        @Query("latitude") latitude: Double = 3.3133,
        @Query("longitude") longitude: Double = 117.5915,
        @Query("maxradiuskm") maxRadiusKm: Int = 350,
        @Query("orderby") orderBy: String = "time",
        @Query("limit") limit: Int = 40
    ): UsgsGeoJsonResponse
}
