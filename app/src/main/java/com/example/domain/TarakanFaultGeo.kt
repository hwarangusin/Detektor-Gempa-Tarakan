package com.example.domain

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val label: String = ""
)

data class FaultSegment(
    val id: String,
    val name: String,
    val mechanism: String,
    val maxPotentialMag: Double,
    val avgDepthKm: Int,
    val points: List<GeoPoint>
)

data class HistoricalTarakanQuake(
    val id: String,
    val dateLabel: String,
    val magnitude: Double,
    val depthKm: Int,
    val latitude: Double,
    val longitude: Double,
    val summary: String
)

data class EmergencyContact(
    val id: String,
    val agency: String,
    val role: String,
    val phone: String
)

data class TsunamiImpactZone(
    val id: String,
    val coastalArea: String,
    val district: String,
    val riskLevel: String,
    val estimatedArrivalMinutes: String,
    val evacuationDirection: String
)

data class EvacuationZone(
    val id: String,
    val name: String,
    val district: String,
    val elevationMeters: Int,
    val latitude: Double,
    val longitude: Double,
    val notes: String
)

object TarakanFaultGeo {
    // Pusat Kota Tarakan, Kalimantan Utara
    val TARAKAN_CENTER = GeoPoint(3.3133, 117.5915, "Kota Tarakan")
    val BUNYU_CENTER = GeoPoint(3.4650, 117.8350, "Pulau Bunyu")
    val TANJUNG_SELOR = GeoPoint(2.8375, 117.3653, "Tanjung Selor")
    val NUNUKAN_CENTER = GeoPoint(4.1350, 117.6640, "Nunukan")
    val MALINAU_CENTER = GeoPoint(3.5840, 116.6380, "Malinau")
    val DERAWAN_CENTER = GeoPoint(2.2830, 118.2450, "Kep. Derawan")

    // Batas peta radar Kalimantan Utara & Cekungan Tarakan
    const val MIN_LAT = 1.80
    const val MAX_LAT = 4.55
    const val MIN_LON = 116.20
    const val MAX_LON = 119.10

    // Segmen Zona Sesar Tarakan (Strike-slip NW-SE dari daratan Kaltara ke Pulau Tarakan, Bunyu & Laut Sulawesi)
    val TARAKAN_FAULT_SEGMENTS = listOf(
        FaultSegment(
            id = "sesar_tarakan_utara",
            name = "Segmen Sesar Tarakan Darat–Pulau Tarakan",
            mechanism = "Sesar Geser (Strike-Slip) Kerak Dangkal",
            maxPotentialMag = 7.0,
            avgDepthKm = 10,
            points = listOf(
                GeoPoint(3.82, 117.24),
                GeoPoint(3.65, 117.42),
                GeoPoint(3.45, 117.55),
                GeoPoint(3.32, 117.63),
                GeoPoint(3.22, 117.74)
            )
        ),
        FaultSegment(
            id = "sesar_tarakan_lepas_pantai",
            name = "Segmen Lepas Pantai Tarakan–Bunyu–Laut Sulawesi",
            mechanism = "Sesar Geser & Pertumbuhan Cekungan Tarakan",
            maxPotentialMag = 6.8,
            avgDepthKm = 10,
            points = listOf(
                GeoPoint(3.52, 117.68),
                GeoPoint(3.38, 117.78),
                GeoPoint(3.29, 117.88),
                GeoPoint(3.12, 118.08),
                GeoPoint(2.94, 118.28)
            )
        ),
        FaultSegment(
            id = "sesar_maratua_mangkalihat_utara",
            name = "Zona Sesar Sekatak–Tanjung Selor",
            mechanism = "Patahan Lokal Cekungan Tarakan Barat",
            maxPotentialMag = 6.2,
            avgDepthKm = 12,
            points = listOf(
                GeoPoint(3.40, 117.02),
                GeoPoint(3.15, 117.22),
                GeoPoint(2.88, 117.44)
            )
        )
    )

    // Referensi Gempa Historis Signifikan Sesar Tarakan (BMKG)
    val HISTORICAL_QUAKES = listOf(
        HistoricalTarakanQuake(
            id = "hist_2025_11_08",
            dateLabel = "8 Nov 2025",
            magnitude = 4.4,
            depthKm = 10,
            latitude = 3.29,
            longitude = 117.72,
            summary = "Gempa susulan dangkal 15 km tenggara Tarakan di jalur Sesar Tarakan."
        ),
        HistoricalTarakanQuake(
            id = "hist_2025_11_05",
            dateLabel = "5 Nov 2025",
            magnitude = 4.8,
            depthKm = 10,
            latitude = 3.33,
            longitude = 117.82,
            summary = "Gempa dangkal 24 km tenggara Tarakan dirasakan kuat (III-IV MMI) di Tarakan & Bunyu."
        ),
        HistoricalTarakanQuake(
            id = "hist_2015_12_21",
            dateLabel = "21 Des 2015",
            magnitude = 6.1,
            depthKm = 15,
            latitude = 3.65,
            longitude = 117.64,
            summary = "Gempa merusak 29 km timur laut Tarakan akibat aktivitas Sesar Tarakan."
        )
    )

    val TARAKAN_EMERGENCY_CONTACTS = listOf(
        EmergencyContact(
            id = "bpbd_tarakan",
            agency = "BPBD Kota Tarakan",
            role = "Pusdalops Penanggulangan Bencana",
            phone = "055121112"
        ),
        EmergencyContact(
            id = "basarnas_tarakan",
            agency = "Basarnas Kaltara (Tarakan)",
            role = "Pencarian & Pertolongan Darurat",
            phone = "115"
        ),
        EmergencyContact(
            id = "rsud_tarakan",
            agency = "RSUD dr. H. Jusuf SK",
            role = "IGD Rumah Sakit Rujukan Kaltara",
            phone = "055121166"
        ),
        EmergencyContact(
            id = "bmkg_tarakan",
            agency = "Stasiun Meteorologi Juwata Tarakan",
            role = "Informasi Gempa & Cuaca Ekstrem",
            phone = "055121414"
        ),
        EmergencyContact(
            id = "darurat_nasional",
            agency = "Layanan Darurat Terpadu",
            role = "Polisi / Ambulans / Damkar Tarakan",
            phone = "112"
        )
    )

    // Wilayah pesisir terdampak tsunami lokal / Laut Sulawesi di Tarakan & Bunyu
    val TSUNAMI_ZONES_TARAKAN = listOf(
        TsunamiImpactZone(
            id = "ts_pantai_amal",
            coastalArea = "Pantai Amal & Kampung Baru",
            district = "Tarakan Timur",
            riskLevel = "TINGGI",
            estimatedArrivalMinutes = "10–18 menit (Sesar Lepas Pantai / Laut Sulawesi)",
            evacuationDirection = "Menuju perbukitan Gunung Selatan & Kampung Enam (>35 mdpl)"
        ),
        TsunamiImpactZone(
            id = "ts_lingkas",
            coastalArea = "Lingkas Ujung & Pelabuhan Malundung",
            district = "Tarakan Timur",
            riskLevel = "TINGGI",
            estimatedArrivalMinutes = "12–20 menit",
            evacuationDirection = "Menuju Stadion Datu Adil atau RSUD dr. H. Jusuf SK"
        ),
        TsunamiImpactZone(
            id = "ts_bunyu",
            coastalArea = "Pesisir Timur & Selatan Pulau Bunyu",
            district = "Kab. Bulungan (Pulau Bunyu)",
            riskLevel = "TINGGI",
            estimatedArrivalMinutes = "8–15 menit",
            evacuationDirection = "Menuju dataran tinggi tengah Pulau Bunyu (>25 mdpl)"
        ),
        TsunamiImpactZone(
            id = "ts_selumit",
            coastalArea = "Selumit Pantai & Sebengkok",
            district = "Tarakan Tengah",
            riskLevel = "SEDANG-TINGGI",
            estimatedArrivalMinutes = "15–22 menit",
            evacuationDirection = "Menuju Taman Berlabuh / Kompleks Islamic Center Baitul Izzah"
        ),
        TsunamiImpactZone(
            id = "ts_juata",
            coastalArea = "Juata Laut & Karang Anyar Pantai",
            district = "Tarakan Utara / Barat",
            riskLevel = "SEDANG",
            estimatedArrivalMinutes = "18–28 menit",
            evacuationDirection = "Menuju dataran tinggi Juata Permai & Bukit Cinta Karang Harapan"
        )
    )

    // Titik evakuasi & dataran tinggi aman terdekat di Kota Tarakan & Bunyu
    val EVACUATION_ZONES_TARAKAN = listOf(
        EvacuationZone(
            id = "evac_gunung_selatan",
            name = "Dataran Tinggi Kampung Enam / Gunung Selatan",
            district = "Tarakan Timur",
            elevationMeters = 42,
            latitude = 3.3185,
            longitude = 117.6190,
            notes = "Zona perbukitan tinggi utama untuk evakuasi warga Pantai Amal & Mamburungan."
        ),
        EvacuationZone(
            id = "evac_stadion_datu_adil",
            name = "Stadion Datu Adil & Lapangan Terbuka",
            district = "Tarakan Tengah",
            elevationMeters = 24,
            latitude = 3.3095,
            longitude = 117.5960,
            notes = "Area lapang bebas runtuhan bangunan tinggi; akses cepat dari Lingkas & Kampung Empat."
        ),
        EvacuationZone(
            id = "evac_islamic_center",
            name = "Kompleks Islamic Center Baitul Izzah",
            district = "Tarakan Tengah",
            elevationMeters = 28,
            latitude = 3.3245,
            longitude = 117.5890,
            notes = "Titik kumpul luas di elevasi aman dari genangan pesisir Selumit & Sebengkok."
        ),
        EvacuationZone(
            id = "evac_bukit_cinta",
            name = "Bukit Cinta & Dataran Karang Harapan",
            district = "Tarakan Barat",
            elevationMeters = 48,
            latitude = 3.3410,
            longitude = 117.5620,
            notes = "Elevasi tertinggi sisi barat Pulau Tarakan untuk warga Karang Anyar & Juata."
        ),
        EvacuationZone(
            id = "evac_juata_juwata",
            name = "Area Terbuka Bandara Juwata / Juata Permai",
            district = "Tarakan Utara",
            elevationMeters = 22,
            latitude = 3.3267,
            longitude = 117.5664,
            notes = "Zona terbuka datar berakses jalan utama untuk evakuasi wilayah utara."
        ),
        EvacuationZone(
            id = "evac_bunyu_tengah",
            name = "Dataran Tinggi Bunyu Tengah",
            district = "Pulau Bunyu",
            elevationMeters = 36,
            latitude = 3.4710,
            longitude = 117.8260,
            notes = "Titik evakuasi dataran tinggi utama bagi masyarakat pesisir Pulau Bunyu."
        )
    )

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = (lat2 - lat1) * PI / 180.0
        val dLon = (lon2 - lon1) * PI / 180.0
        val rLat1 = lat1 * PI / 180.0
        val rLat2 = lat2 * PI / 180.0
        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun distanceToTarakanFaultKm(lat: Double, lon: Double): Double {
        var minDist = Double.MAX_VALUE
        for (segment in TARAKAN_FAULT_SEGMENTS) {
            for (i in 0 until segment.points.size - 1) {
                val p1 = segment.points[i]
                val p2 = segment.points[i + 1]
                val dist = pointToSegmentDistanceKm(lat, lon, p1.latitude, p1.longitude, p2.latitude, p2.longitude)
                if (dist < minDist) {
                    minDist = dist
                }
            }
        }
        return minDist
    }

    private fun pointToSegmentDistanceKm(
        px: Double,
        py: Double,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        if (dx == 0.0 && dy == 0.0) {
            return haversineKm(px, py, ax, ay)
        }
        val t = (((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        val projLat = ax + t * dx
        val projLon = ay + t * dy
        return haversineKm(px, py, projLat, projLon)
    }

    fun isInTarakanFaultZone(lat: Double, lon: Double, radiusKm: Double = 150.0): Boolean {
        val distCity = haversineKm(lat, lon, TARAKAN_CENTER.latitude, TARAKAN_CENTER.longitude)
        val distFault = distanceToTarakanFaultKm(lat, lon)
        return distCity <= radiusKm || distFault <= 75.0
    }

    /**
     * Estimasi jeda gelombang S - P (detik) dari jarak episenter ke posisi pengguna.
     * Kecepatan rata-rata gelombang P ~6.0 km/s, gelombang S ~3.5 km/s => faktor ~8.4 km/detik.
     */
    fun estimateSPWaveGapSeconds(distanceKm: Double): Double {
        return (distanceKm / 8.4).coerceAtLeast(0.0)
    }

    /**
     * Estimasi skala MMI dari percepatan tanah puncak (PGA dalam m/s^2) berdasarkan konversi empiris Wald et al.
     */
    fun estimateMmiFromPga(pgaMps2: Float): MmiEstimate {
        val percentG = (pgaMps2 / 9.80665f) * 100f
        return when {
            percentG < 0.17f -> MmiEstimate("I", "Tidak Dirasakan", 1)
            percentG < 1.4f -> MmiEstimate("II–III", "Getaran Halus / Lemah", 3)
            percentG < 3.9f -> MmiEstimate("IV", "Dirasakan Ringan", 4)
            percentG < 9.2f -> MmiEstimate("V", "Dirasakan Sedang", 5)
            percentG < 18.0f -> MmiEstimate("VI", "Guncangan Kuat", 6)
            percentG < 34.0f -> MmiEstimate("VII", "Sangat Kuat", 7)
            percentG < 65.0f -> MmiEstimate("VIII", "Berpotensi Merusak", 8)
            else -> MmiEstimate("IX+", "Ekstrem / Merusak Berat", 9)
        }
    }

    fun computeResultant(x: Float, y: Float, z: Float): Float {
        return hypot(hypot(x, y), z)
    }
}

data class MmiEstimate(
    val roman: String,
    val description: String,
    val level: Int
)
