package com.example.domain

import com.example.data.local.QuakeEventEntity

enum class MagnitudeScaleTier(
    val rangeLabel: String,
    val severityLabel: String,
    val description: String,
    val sampleTestMagnitude: Double
) {
    MICRO_UNFELT(
        rangeLabel = "≤ 2,5",
        severityLabel = "Mikro / Seismograf",
        description = "Umumnya tidak terasa oleh manusia, hanya terekam alat seismograf.",
        sampleTestMagnitude = 2.2
    ),
    MINOR_FELT(
        rangeLabel = "2,5 – 5,4",
        severityLabel = "Kecil – Sedang",
        description = "Sering dirasakan warga; gempa kecil hingga sedang dengan potensi kerusakan ringan.",
        sampleTestMagnitude = 4.6
    ),
    MODERATE_DAMAGE(
        rangeLabel = "5,5 – 6,0",
        severityLabel = "Sedang",
        description = "Gempa sedang yang dapat menimbulkan kerusakan ringan pada bangunan.",
        sampleTestMagnitude = 5.8
    ),
    STRONG_POPULATED(
        rangeLabel = "6,1 – 6,9",
        severityLabel = "Kuat",
        description = "Gempa kuat; dapat memicu banyak kerusakan di wilayah padat penduduk.",
        sampleTestMagnitude = 6.5
    ),
    MAJOR_SERIOUS(
        rangeLabel = "7,0 – 7,9",
        severityLabel = "Besar",
        description = "Gempa besar dengan potensi kerusakan serius.",
        sampleTestMagnitude = 7.4
    ),
    GREAT_DESTRUCTIVE(
        rangeLabel = "≥ 8,0",
        severityLabel = "Hebat",
        description = "Gempa hebat yang dapat menghancurkan wilayah di sekitar pusat gempa.",
        sampleTestMagnitude = 8.2
    )
}

object MagnitudeAlarmClassifier {

    fun classifyMagnitude(magnitude: Double): MagnitudeScaleTier {
        return when {
            magnitude <= 2.5 -> MagnitudeScaleTier.MICRO_UNFELT
            magnitude <= 5.4 -> MagnitudeScaleTier.MINOR_FELT
            magnitude <= 6.0 -> MagnitudeScaleTier.MODERATE_DAMAGE
            magnitude <= 6.9 -> MagnitudeScaleTier.STRONG_POPULATED
            magnitude <= 7.9 -> MagnitudeScaleTier.MAJOR_SERIOUS
            else -> MagnitudeScaleTier.GREAT_DESTRUCTIVE
        }
    }

    /**
     * Estimasi magnitudo lokal ekuivalen dari percepatan tanah puncak (PGA m/s^2)
     * untuk memetakan pemicu sensor seismograf ke 6 skala gempa.
     */
    fun estimateEquivalentMagnitudeFromPga(pgaMps2: Float): Double {
        return when {
            pgaMps2 < 0.06f -> 2.3
            pgaMps2 < 0.35f -> 4.3
            pgaMps2 < 0.85f -> 5.7
            pgaMps2 < 1.80f -> 6.4
            pgaMps2 < 3.40f -> 7.3
            else -> 8.1
        }
    }

    /**
     * Semua skala (≤ 2,5 hingga ≥ 8,0) berstatus ON saat mode alarm utama aktif.
     * Terhubung ke detektor resmi BMKG dan event zona Sesar Tarakan.
     */
    fun shouldTriggerAlarmForEvent(
        event: QuakeEventEntity,
        alarmMasterEnabled: Boolean,
        bmkgAutoAlarmEnabled: Boolean
    ): Boolean {
        if (!alarmMasterEnabled || !bmkgAutoAlarmEnabled) return false
        val fromBmkg = event.source.equals("BMKG", ignoreCase = true)
        return fromBmkg || event.isTarakanZone
    }

    /**
     * Menentukan apakah gempa memicu alarm tsunami terhubung:
     * 1) Peringatan resmi potensi tsunami dari BMKG/USGS, ATAU
     * 2) Gempa dangkal kuat (M >= 6,5, kedalaman <= 35 km) di zona pesisir/lepas pantai Tarakan.
     */
    fun isTsunamiTrigger(event: QuakeEventEntity): Boolean {
        val text = event.tsunamiPotential.lowercase()
        val explicitWarning = (text.contains("berpotensi") || text.contains("waspada") || text.contains("peringatan")) &&
            !text.contains("tidak berpotensi") &&
            !text.contains("tidak ada peringatan")
        val shallowStrongTarakan = event.isTarakanZone && event.magnitude >= 6.5 && event.depthKm <= 35.0
        return explicitWarning || shallowStrongTarakan
    }
}
