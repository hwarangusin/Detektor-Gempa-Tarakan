package com.example.data

import com.example.data.local.QuakeEventEntity
import com.example.data.local.SeismicDao
import com.example.data.local.TremorLogEntity
import com.example.data.remote.NetworkModule
import com.example.data.remote.QuakeFeedMapper
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

data class FeedSyncResult(
    val bmkgLoaded: Boolean,
    val usgsLoaded: Boolean,
    val freshEvents: List<QuakeEventEntity> = emptyList(),
    val errorMessage: String? = null
)

class SeismicRepository(private val dao: SeismicDao) {
    val quakeEvents: Flow<List<QuakeEventEntity>> = dao.observeQuakeEvents()
    val tremorLogs: Flow<List<TremorLogEntity>> = dao.observeTremorLogs()

    suspend fun insertTremorLog(log: TremorLogEntity): Long {
        return dao.insertTremorLog(log)
    }

    suspend fun markTremorFalsePositive(id: Long, isFalsePositive: Boolean) {
        dao.markTremorFalsePositive(id, isFalsePositive)
    }

    suspend fun clearTremorLogs() {
        dao.clearTremorLogs()
    }

    suspend fun refreshQuakeFeeds(
        referencePoint: GeoPoint = TarakanFaultGeo.TARAKAN_CENTER,
        tarakanRadiusKm: Double = 150.0
    ): FeedSyncResult = coroutineScope {
        val bmkgDeferred = async {
            runCatching {
                val auto = NetworkModule.bmkgApi.getAutoGempa().infogempa?.gempa
                val felt = NetworkModule.bmkgApi.getGempaDirasakan().infogempa?.gempa.orEmpty()
                val recent = NetworkModule.bmkgApi.getGempaTerkini().infogempa?.gempa.orEmpty()
                val combined = buildList {
                    if (auto != null) add(auto)
                    addAll(felt)
                    addAll(recent)
                }
                combined.mapNotNull {
                    QuakeFeedMapper.fromBmkg(it, referencePoint.latitude, referencePoint.longitude, tarakanRadiusKm)
                }.distinctBy { it.id }
            }
        }

        val usgsDeferred = async {
            runCatching {
                val response = NetworkModule.usgsApi.getQuakesNearTarakan(
                    latitude = TarakanFaultGeo.TARAKAN_CENTER.latitude,
                    longitude = TarakanFaultGeo.TARAKAN_CENTER.longitude,
                    maxRadiusKm = 350
                )
                response.features.mapNotNull {
                    QuakeFeedMapper.fromUsgs(it, referencePoint.latitude, referencePoint.longitude, tarakanRadiusKm)
                }
            }
        }

        val bmkgResult = bmkgDeferred.await()
        val usgsResult = usgsDeferred.await()

        val bmkgEvents = bmkgResult.getOrNull()
        val usgsEvents = usgsResult.getOrNull()

        if (bmkgEvents != null) {
            dao.deleteQuakeEventsBySource("BMKG")
            dao.upsertQuakeEvents(bmkgEvents)
        }
        if (usgsEvents != null) {
            dao.deleteQuakeEventsBySource("USGS")
            dao.upsertQuakeEvents(usgsEvents)
        }

        val err = when {
            bmkgResult.isFailure && usgsResult.isFailure ->
                "Tidak dapat terhubung ke server BMKG maupun USGS. Menampilkan data cache lokal."
            bmkgResult.isFailure ->
                "Server BMKG sedang tidak terjangkau; menampilkan data USGS & cache lokal."
            usgsResult.isFailure ->
                "Server USGS sedang tidak terjangkau; menampilkan data BMKG & cache lokal."
            else -> null
        }

        val combinedFresh = buildList {
            if (bmkgEvents != null) addAll(bmkgEvents)
            if (usgsEvents != null) addAll(usgsEvents)
        }.sortedByDescending { it.occurredAtMillis }

        FeedSyncResult(
            bmkgLoaded = bmkgEvents != null,
            usgsLoaded = usgsEvents != null,
            freshEvents = combinedFresh,
            errorMessage = err
        )
    }
}
