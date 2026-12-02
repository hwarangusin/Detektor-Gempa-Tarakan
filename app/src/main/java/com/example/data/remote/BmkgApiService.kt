package com.example.data.remote

import com.squareup.moshi.Json
import retrofit2.http.GET

data class BmkgSingleResponse(
    @Json(name = "Infogempa") val infogempa: BmkgSingleWrapper?
)

data class BmkgSingleWrapper(
    @Json(name = "gempa") val gempa: BmkgQuakeDto?
)

data class BmkgListResponse(
    @Json(name = "Infogempa") val infogempa: BmkgListWrapper?
)

data class BmkgListWrapper(
    @Json(name = "gempa") val gempa: List<BmkgQuakeDto>?
)

data class BmkgQuakeDto(
    @Json(name = "Tanggal") val tanggal: String? = null,
    @Json(name = "Jam") val jam: String? = null,
    @Json(name = "DateTime") val dateTime: String? = null,
    @Json(name = "Coordinates") val coordinates: String? = null,
    @Json(name = "Lintang") val lintang: String? = null,
    @Json(name = "Bujur") val bujur: String? = null,
    @Json(name = "Magnitude") val magnitude: String? = null,
    @Json(name = "Kedalaman") val kedalaman: String? = null,
    @Json(name = "Wilayah") val wilayah: String? = null,
    @Json(name = "Potensi") val potensi: String? = null,
    @Json(name = "Dirasakan") val dirasakan: String? = null,
    @Json(name = "Shakemap") val shakemap: String? = null
)

interface BmkgApiService {
    @GET("DataMKG/TEWS/autogempa.json")
    suspend fun getAutoGempa(): BmkgSingleResponse

    @GET("DataMKG/TEWS/gempadirasakan.json")
    suspend fun getGempaDirasakan(): BmkgListResponse

    @GET("DataMKG/TEWS/gempaterkini.json")
    suspend fun getGempaTerkini(): BmkgListResponse
}
