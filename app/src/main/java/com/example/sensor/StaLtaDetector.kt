package com.example.sensor

import com.example.data.local.SensitivityProfile
import com.example.domain.MmiEstimate
import com.example.domain.TarakanFaultGeo
import kotlin.math.max
import kotlin.math.sqrt

data class WaveformSample(
    val x: Float,
    val y: Float,
    val z: Float,
    val resultant: Float
)

sealed interface MonitorStatus {
    data object Idle : MonitorStatus
    data class Calibrating(val progress: Float) : MonitorStatus
    data object Monitoring : MonitorStatus
    data class AlertTriggered(
        val startedAtMillis: Long,
        val peakPgaMps2: Float,
        val peakStaLta: Float,
        val isTestAlarm: Boolean = false
    ) : MonitorStatus
}

data class SeismographTelemetry(
    val status: MonitorStatus = MonitorStatus.Idle,
    val hasSensor: Boolean = true,
    val usingLinearAccel: Boolean = true,
    val currentX: Float = 0f,
    val currentY: Float = 0f,
    val currentZ: Float = 0f,
    val currentPgaMps2: Float = 0f,
    val peakSessionPgaMps2: Float = 0f,
    val staValue: Float = 0f,
    val ltaValue: Float = 0.01f,
    val staLtaRatio: Float = 1.0f,
    val estimatedMmi: MmiEstimate = TarakanFaultGeo.estimateMmiFromPga(0f),
    val baselineNoiseMps2: Float = 0.012f,
    val waveform: List<WaveformSample> = emptyList()
)

data class CompletedTremorDetection(
    val startedAtMillis: Long,
    val durationMillis: Long,
    val peakPgaMps2: Float,
    val peakStaLta: Float,
    val estimatedMmiRoman: String
)

/**
 * Prosesor sinyal seismik real-time menggunakan algoritma STA/LTA (Short-Term Average / Long-Term Average)
 * dengan penapisan gravitasi high-pass untuk mendeteksi getaran halus Sesar Tarakan.
 */
class StaLtaDetector(
    private val staWindowSize: Int = 20,
    private val ltaWindowSize: Int = 360,
    private val maxWaveformPoints: Int = 110
) {
    private val staQueue = ArrayDeque<Float>(staWindowSize + 1)
    private val ltaQueue = ArrayDeque<Float>(ltaWindowSize + 1)
    private val waveformBuffer = ArrayDeque<WaveformSample>(maxWaveformPoints + 1)

    private var staSum = 0f
    private var ltaSum = 0f

    // Filter high-pass untuk fallback raw TYPE_ACCELEROMETER
    private val gravity = FloatArray(3)
    private var gravityInitialized = false

    // State kalibrasi
    private var calibrating = false
    private var calibrationStartMs = 0L
    private val calibrationDurationMs = 3000L
    private val calibrationSamples = mutableListOf<Float>()
    private var baselineNoiseFloor = 0.012f

    // State pemicu
    private var aboveThresholdSinceMs: Long? = null
    private var activeEventStartMs: Long? = null
    private var activeEventPeakPga = 0f
    private var activeEventPeakStaLta = 0f
    private var lastAboveQuietMs = 0L
    private var sessionPeakPga = 0f

    fun setBaselineNoiseFloor(noise: Float) {
        baselineNoiseFloor = noise.coerceIn(0.005f, 0.25f)
    }

    fun startCalibration(nowMs: Long) {
        calibrating = true
        calibrationStartMs = nowMs
        calibrationSamples.clear()
        aboveThresholdSinceMs = null
    }

    fun resetSession() {
        staQueue.clear()
        ltaQueue.clear()
        waveformBuffer.clear()
        staSum = 0f
        ltaSum = 0f
        gravityInitialized = false
        calibrating = false
        aboveThresholdSinceMs = null
        activeEventStartMs = null
        activeEventPeakPga = 0f
        activeEventPeakStaLta = 0f
        sessionPeakPga = 0f
    }

    data class ProcessOutput(
        val telemetry: SeismographTelemetry,
        val calibrationCompletedBaseline: Float? = null,
        val triggerJustFired: Boolean = false,
        val completedTremor: CompletedTremorDetection? = null
    )

    fun processSample(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        isLinearAccel: Boolean,
        nowMs: Long,
        profile: SensitivityProfile,
        isMonitoring: Boolean
    ): ProcessOutput {
        val lx: Float
        val ly: Float
        val lz: Float

        if (isLinearAccel) {
            lx = rawX
            ly = rawY
            lz = rawZ
        } else {
            val alpha = 0.85f
            if (!gravityInitialized) {
                gravity[0] = rawX
                gravity[1] = rawY
                gravity[2] = rawZ
                gravityInitialized = true
            } else {
                gravity[0] = alpha * gravity[0] + (1f - alpha) * rawX
                gravity[1] = alpha * gravity[1] + (1f - alpha) * rawY
                gravity[2] = alpha * gravity[2] + (1f - alpha) * rawZ
            }
            lx = rawX - gravity[0]
            ly = rawY - gravity[1]
            lz = rawZ - gravity[2]
        }

        val resultant = TarakanFaultGeo.computeResultant(lx, ly, lz)

        // Update waveform ring buffer
        if (waveformBuffer.size >= maxWaveformPoints) {
            waveformBuffer.removeFirst()
        }
        waveformBuffer.addLast(WaveformSample(lx, ly, lz, resultant))

        // Update STA sliding average
        if (staQueue.size >= staWindowSize) {
            staSum -= staQueue.removeFirst()
        }
        staQueue.addLast(resultant)
        staSum += resultant

        val sta = staSum / staQueue.size.coerceAtLeast(1)
        val currentLta = if (ltaQueue.isEmpty()) baselineNoiseFloor else ltaSum / ltaQueue.size
        val preRatio = sta / max(currentLta, baselineNoiseFloor)

        // Geophysical LTA freeze: hindari gelombang gempa menaikkan baseline LTA sebelum timer pemicu selesai
        if (preRatio < 2.2f || ltaQueue.size < 25) {
            if (ltaQueue.size >= ltaWindowSize) {
                ltaSum -= ltaQueue.removeFirst()
            }
            ltaQueue.addLast(resultant)
            ltaSum += resultant
        }

        val rawLta = if (ltaQueue.isEmpty()) baselineNoiseFloor else ltaSum / ltaQueue.size
        val effectiveLta = max(rawLta, baselineNoiseFloor)
        val staLtaRatio = (sta / effectiveLta).coerceIn(0f, 99f)

        var completedCalibration: Float? = null
        var triggerJustFired = false
        var completedTremor: CompletedTremorDetection? = null

        val status: MonitorStatus = if (calibrating) {
            calibrationSamples.add(resultant)
            val elapsed = nowMs - calibrationStartMs
            if (elapsed >= calibrationDurationMs && calibrationSamples.isNotEmpty()) {
                val mean = calibrationSamples.average().toFloat()
                val variance = calibrationSamples.map { (it - mean) * (it - mean) }.average().toFloat()
                val stdDev = sqrt(variance)
                baselineNoiseFloor = (mean + 2.2f * stdDev).coerceIn(0.006f, 0.20f)
                completedCalibration = baselineNoiseFloor
                calibrating = false
                MonitorStatus.Monitoring
            } else {
                MonitorStatus.Calibrating((elapsed.toFloat() / calibrationDurationMs).coerceIn(0f, 1f))
            }
        } else if (!isMonitoring) {
            MonitorStatus.Idle
        } else {
            if (resultant > sessionPeakPga) {
                sessionPeakPga = resultant
            }

            val dynamicMinPga = max(profile.minPgaMps2, baselineNoiseFloor * 2.4f)
            val isExceeding = staLtaRatio >= profile.staLtaThreshold && sta >= dynamicMinPga

            if (isExceeding) {
                lastAboveQuietMs = nowMs
                if (aboveThresholdSinceMs == null) {
                    aboveThresholdSinceMs = nowMs
                }
                val holdDuration = nowMs - (aboveThresholdSinceMs ?: nowMs)
                if (activeEventStartMs == null && holdDuration >= profile.requiredHoldMillis && ltaQueue.size >= 25) {
                    activeEventStartMs = aboveThresholdSinceMs
                    activeEventPeakPga = resultant
                    activeEventPeakStaLta = staLtaRatio
                    triggerJustFired = true
                }
            } else {
                aboveThresholdSinceMs = null
            }

            val currentEventStart = activeEventStartMs
            if (currentEventStart != null) {
                if (resultant > activeEventPeakPga) activeEventPeakPga = resultant
                if (staLtaRatio > activeEventPeakStaLta) activeEventPeakStaLta = staLtaRatio

                // Akhiri perekaman kejadian jika getaran mereda > 2.2 detik
                if (!isExceeding && (nowMs - lastAboveQuietMs) > 2200L) {
                    val duration = (lastAboveQuietMs - currentEventStart).coerceAtLeast(300L)
                    completedTremor = CompletedTremorDetection(
                        startedAtMillis = currentEventStart,
                        durationMillis = duration,
                        peakPgaMps2 = activeEventPeakPga,
                        peakStaLta = activeEventPeakStaLta,
                        estimatedMmiRoman = TarakanFaultGeo.estimateMmiFromPga(activeEventPeakPga).roman
                    )
                    activeEventStartMs = null
                    activeEventPeakPga = 0f
                    activeEventPeakStaLta = 0f
                    MonitorStatus.Monitoring
                } else {
                    MonitorStatus.AlertTriggered(
                        startedAtMillis = currentEventStart,
                        peakPgaMps2 = activeEventPeakPga,
                        peakStaLta = activeEventPeakStaLta,
                        isTestAlarm = false
                    )
                }
            } else {
                MonitorStatus.Monitoring
            }
        }

        val mmi = TarakanFaultGeo.estimateMmiFromPga(max(resultant, activeEventPeakPga))

        return ProcessOutput(
            telemetry = SeismographTelemetry(
                status = status,
                hasSensor = true,
                usingLinearAccel = isLinearAccel,
                currentX = lx,
                currentY = ly,
                currentZ = lz,
                currentPgaMps2 = resultant,
                peakSessionPgaMps2 = sessionPeakPga,
                staValue = sta,
                ltaValue = effectiveLta,
                staLtaRatio = staLtaRatio,
                estimatedMmi = mmi,
                baselineNoiseMps2 = baselineNoiseFloor,
                waveform = waveformBuffer.toList()
            ),
            calibrationCompletedBaseline = completedCalibration,
            triggerJustFired = triggerJustFired,
            completedTremor = completedTremor
        )
    }
}
