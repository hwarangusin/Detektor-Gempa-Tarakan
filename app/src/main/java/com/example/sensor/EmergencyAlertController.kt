package com.example.sensor

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class EmergencyAlertController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val backFlashCameraId: String? = findBackFlashCameraId()

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var sirenJob: Job? = null
    private var torchJob: Job? = null
    private var sosJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private fun findBackFlashCameraId(): String? {
        return try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (_: Exception) {
            null
        }
    }

    fun hasFlashlight(): Boolean = backFlashCameraId != null

    fun startEmergencyAlarm(
        enableSiren: Boolean,
        enableTorchStrobe: Boolean,
        enableVibration: Boolean,
        isTsunamiMode: Boolean = false
    ) {
        stopEmergencyAlarm()

        if (enableSiren) {
            sirenJob = scope.launch { playSweepingSiren(isTsunamiMode) }
        }
        if (enableTorchStrobe && backFlashCameraId != null) {
            torchJob = scope.launch { strobeTorchLoop() }
        }
        if (enableVibration) {
            startAlarmVibration()
        }
    }

    fun stopEmergencyAlarm() {
        sirenJob?.cancel()
        sirenJob = null
        torchJob?.cancel()
        torchJob = null
        stopAudioTrack()
        setTorch(false)
        vibrator?.cancel()
    }

    fun startSosTorch() {
        stopSosTorch()
        if (backFlashCameraId == null) return
        sosJob = scope.launch {
            // Pola Morse SOS: ... --- ...
            val patternMs = listOf(
                180L, 180L, 180L, // S
                450L, 450L, 450L, // O
                180L, 180L, 180L  // S
            )
            while (isActive) {
                for (onDuration in patternMs) {
                    if (!isActive) break
                    setTorch(true)
                    delay(onDuration)
                    setTorch(false)
                    delay(180L)
                }
                delay(900L)
            }
        }
    }

    fun stopSosTorch() {
        sosJob?.cancel()
        sosJob = null
        setTorch(false)
    }

    fun pulseShortHaptic() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(70L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(70L)
            }
        } catch (_: Exception) {
        }
    }

    private fun startAlarmVibration() {
        try {
            val timings = longArrayOf(0, 450, 180, 450, 180)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(timings, 0)
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun strobeTorchLoop() {
        while (scope.isActive) {
            setTorch(true)
            delay(180L)
            setTorch(false)
            delay(180L)
        }
    }

    private fun setTorch(enabled: Boolean) {
        val camId = backFlashCameraId ?: return
        try {
            cameraManager?.setTorchMode(camId, enabled)
        } catch (_: Exception) {
        }
    }

    private fun playSweepingSiren(isTsunamiMode: Boolean) {
        val sampleRate = 22050
        val bufferSamples = 2048
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufferSamples * 2)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return
        }

        audioTrack = track
        val pcm = ShortArray(bufferSamples)
        var phase = 0.0
        var t = 0L

        try {
            track.play()
            while (sirenJob?.isActive == true) {
                for (i in pcm.indices) {
                    val freq = if (isTsunamiMode) {
                        // Sirene peringatan tsunami: sapuan panjang berat 360 Hz - 920 Hz (siklus 2 detik)
                        val cycleSec = (t % (sampleRate * 2)).toDouble() / (sampleRate * 2).toDouble()
                        val sweep = if (cycleSec < 0.6) cycleSec / 0.6 else (1.0 - cycleSec) / 0.4
                        360.0 + sweep * 560.0
                    } else {
                        // Sirene gempa cepat 680 Hz - 1420 Hz (siklus 1 detik)
                        val cycleSec = (t % sampleRate).toDouble() / sampleRate.toDouble()
                        val sweep = if (cycleSec < 0.5) cycleSec * 2.0 else (1.0 - cycleSec) * 2.0
                        680.0 + sweep * 740.0
                    }
                    phase += 2.0 * PI * freq / sampleRate
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    pcm[i] = (sin(phase) * Short.MAX_VALUE * 0.74).toInt().toShort()
                    t++
                }
                track.write(pcm, 0, pcm.size)
            }
        } catch (_: Exception) {
        } finally {
            stopAudioTrack()
        }
    }

    private fun stopAudioTrack() {
        try {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }
}
