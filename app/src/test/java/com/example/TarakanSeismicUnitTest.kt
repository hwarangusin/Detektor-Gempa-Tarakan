package com.example

import com.example.data.local.SensitivityProfile
import com.example.data.remote.QuakeFeedMapper
import com.example.domain.TarakanFaultGeo
import com.example.sensor.MonitorStatus
import com.example.sensor.StaLtaDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TarakanSeismicUnitTest {

    @Test
    fun tarakanFaultGeo_detectsTarakanFaultZoneAccurately() {
        // Gempa Tarakan 5 Nov 2025: 3.33 LU, 117.82 BT
        assertTrue(TarakanFaultGeo.isInTarakanFaultZone(3.33, 117.82, 150.0))
        val faultDist = TarakanFaultGeo.distanceToTarakanFaultKm(3.33, 117.82)
        assertTrue("Fault distance should be under 20 km, was $faultDist", faultDist < 20.0)

        // Gempa jauh di Pulau Jawa tidak masuk zona Tarakan
        assertFalse(TarakanFaultGeo.isInTarakanFaultZone(-8.12, 110.34, 150.0))
    }

    @Test
    fun bmkgCoordinateParser_parsesBothNumericAndDirectionalStrings() {
        val numeric = QuakeFeedMapper.parseBmkgCoordinates("3.33,117.82", null, null)
        assertNotNull(numeric)
        assertEquals(3.33, numeric!!.first, 0.001)
        assertEquals(117.82, numeric.second, 0.001)

        val directional = QuakeFeedMapper.parseBmkgCoordinates(null, "8.12 LS", "110.34 BT")
        assertNotNull(directional)
        assertEquals(-8.12, directional!!.first, 0.001)
        assertEquals(110.34, directional.second, 0.001)
    }

    @Test
    fun staLtaDetector_triggersOnSustainedTremorAndIgnoresSingleBump() {
        val detector = StaLtaDetector()
        detector.setBaselineNoiseFloor(0.01f)
        var t = 1000L

        // Isi LTA window dengan ambient noise rendah (0.008 m/s^2)
        repeat(40) {
            detector.processSample(
                rawX = 0.005f,
                rawY = 0.004f,
                rawZ = 0.004f,
                isLinearAccel = true,
                nowMs = t,
                profile = SensitivityProfile.ULTRA_TARAKAN,
                isMonitoring = true
            )
            t += 20L
        }

        // Satu ketukan singkat (< 280 ms) tidak boleh memicu alarm
        val bump = detector.processSample(
            rawX = 0.25f,
            rawY = 0.1f,
            rawZ = 0.1f,
            isLinearAccel = true,
            nowMs = t,
            profile = SensitivityProfile.ULTRA_TARAKAN,
            isMonitoring = true
        )
        assertFalse(bump.triggerJustFired)
        t += 20L

        // Kembali tenang
        repeat(20) {
            detector.processSample(0.004f, 0.004f, 0.004f, true, t, SensitivityProfile.ULTRA_TARAKAN, true)
            t += 20L
        }

        // Guncangan berkelanjutan khas Sesar Tarakan (> 300 ms)
        var triggered = false
        var lastStatus: MonitorStatus = MonitorStatus.Monitoring
        repeat(25) {
            val out = detector.processSample(
                rawX = 0.18f,
                rawY = 0.12f,
                rawZ = 0.14f,
                isLinearAccel = true,
                nowMs = t,
                profile = SensitivityProfile.ULTRA_TARAKAN,
                isMonitoring = true
            )
            if (out.triggerJustFired) triggered = true
            lastStatus = out.telemetry.status
            t += 20L
        }

        assertTrue("Sustained tremor should trigger STA/LTA alert", triggered)
        assertTrue(lastStatus is MonitorStatus.AlertTriggered)
    }

    @Test
    fun tarakanTsunamiAndEvacuationZones_arePopulatedAndSortedFromTarakanCenter() {
        assertTrue(TarakanFaultGeo.TSUNAMI_ZONES_TARAKAN.any { it.coastalArea.contains("Pantai Amal") })
        assertTrue(TarakanFaultGeo.EVACUATION_ZONES_TARAKAN.size >= 5)

        val center = TarakanFaultGeo.TARAKAN_CENTER
        val sorted = TarakanFaultGeo.EVACUATION_ZONES_TARAKAN.sortedBy {
            TarakanFaultGeo.haversineKm(center.latitude, center.longitude, it.latitude, it.longitude)
        }
        val nearest = sorted.first()
        val dist = TarakanFaultGeo.haversineKm(center.latitude, center.longitude, nearest.latitude, nearest.longitude)
        assertTrue("Nearest Tarakan evacuation zone should be within 5 km of city center, was $dist", dist < 5.0)
    }
}
