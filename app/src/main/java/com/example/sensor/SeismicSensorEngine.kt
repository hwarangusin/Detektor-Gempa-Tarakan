package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.local.SensitivityProfile
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SensorEngineEvent {
    data class CalibrationFinished(val baselineMps2: Float) : SensorEngineEvent
    data object TremorAlertTriggered : SensorEngineEvent
    data class TremorCompleted(val detection: CompletedTremorDetection) : SensorEngineEvent
}

class SeismicSensorEngine(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val linearAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val activeSensor: Sensor? = linearAccelSensor ?: rawAccelSensor
    private val usingLinearAccel: Boolean = linearAccelSensor != null

    private val detector = StaLtaDetector()
    private var currentProfile: SensitivityProfile = SensitivityProfile.ULTRA_TARAKAN
    private var isMonitoring: Boolean = false
    private var isRegistered: Boolean = false

    private val _telemetry = MutableStateFlow(
        SeismographTelemetry(
            hasSensor = activeSensor != null,
            usingLinearAccel = usingLinearAccel
        )
    )
    val telemetry: StateFlow<SeismographTelemetry> = _telemetry.asStateFlow()

    private val _events = MutableSharedFlow<SensorEngineEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SensorEngineEvent> = _events.asSharedFlow()

    fun updateProfile(profile: SensitivityProfile, baselineNoise: Float) {
        currentProfile = profile
        detector.setBaselineNoiseFloor(baselineNoise)
    }

    fun startMonitoring() {
        if (activeSensor == null) {
            _telemetry.value = _telemetry.value.copy(hasSensor = false, status = MonitorStatus.Idle)
            return
        }
        isMonitoring = true
        if (!isRegistered) {
            sensorManager.registerListener(this, activeSensor, SensorManager.SENSOR_DELAY_GAME)
            isRegistered = true
        }
        _telemetry.value = _telemetry.value.copy(status = MonitorStatus.Monitoring)
    }

    fun stopMonitoring() {
        isMonitoring = false
        if (isRegistered) {
            sensorManager.unregisterListener(this)
            isRegistered = false
        }
        detector.resetSession()
        _telemetry.value = SeismographTelemetry(
            status = MonitorStatus.Idle,
            hasSensor = activeSensor != null,
            usingLinearAccel = usingLinearAccel,
            baselineNoiseMps2 = _telemetry.value.baselineNoiseMps2
        )
    }

    fun startCalibration() {
        if (activeSensor == null) return
        if (!isMonitoring) {
            startMonitoring()
        }
        detector.startCalibration(System.currentTimeMillis())
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isMonitoring) return
        val now = System.currentTimeMillis()
        val output = detector.processSample(
            rawX = event.values.getOrElse(0) { 0f },
            rawY = event.values.getOrElse(1) { 0f },
            rawZ = event.values.getOrElse(2) { 0f },
            isLinearAccel = usingLinearAccel,
            nowMs = now,
            profile = currentProfile,
            isMonitoring = isMonitoring
        )
        _telemetry.value = output.telemetry

        output.calibrationCompletedBaseline?.let { baseline ->
            _events.tryEmit(SensorEngineEvent.CalibrationFinished(baseline))
        }
        if (output.triggerJustFired) {
            _events.tryEmit(SensorEngineEvent.TremorAlertTriggered)
        }
        output.completedTremor?.let { completed ->
            _events.tryEmit(SensorEngineEvent.TremorCompleted(completed))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
