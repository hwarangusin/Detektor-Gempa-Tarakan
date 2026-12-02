package com.example.sensor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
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
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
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

    private var previousAlarmVolume: Int? = null
    private var previousInterruptionFilter: Int? = null

    init {
        ensureAlarmNotificationChannel()
    }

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

    fun isDndBypassGranted(): Boolean {
        return notificationManager?.isNotificationPolicyAccessGranted == true
    }

    fun isDeviceInSilentOrDnd(): Boolean {
        val ringerMuted = audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL
        val dndActive = (notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL) != NotificationManager.INTERRUPTION_FILTER_ALL
        return ringerMuted || dndActive
    }

    fun openDndPolicySettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun startEmergencyAlarm(
        enableSiren: Boolean,
        enableTorchStrobe: Boolean,
        enableVibration: Boolean,
        isTsunamiMode: Boolean = false,
        alertTitle: String = if (isTsunamiMode) "PERINGATAN TSUNAMI TARAKAN" else "ALARM GEMPA TARAKANQUAKE",
        alertBody: String = "Segera lindungi diri atau evakuasi ke tempat aman."
    ) {
        stopEmergencyAlarm()
        engageSilentAndDndBypass()
        postBypassDndNotification(alertTitle, alertBody, isTsunamiMode)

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
        cancelAlarmNotification()
        restoreAudioAndDndState()
    }

    /**
     * Memastikan suara & notifikasi darurat tetap berbunyi walau Android berada dalam
     * mode senyap (Silent/Vibrate) atau mode Jangan Ganggu (DND).
     */
    private fun engageSilentAndDndBypass() {
        try {
            val nm = notificationManager
            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                val currentFilter = nm.currentInterruptionFilter
                if (currentFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                    currentFilter != NotificationManager.INTERRUPTION_FILTER_ALARMS
                ) {
                    previousInterruptionFilter = currentFilter
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                }
            }
        } catch (_: Exception) {
        }

        try {
            val am = audioManager ?: return
            val currentAlarmVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val maxAlarmVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
            val targetVol = (maxAlarmVol * 0.90f).toInt().coerceAtLeast(1)
            if (currentAlarmVol < targetVol) {
                previousAlarmVolume = currentAlarmVol
                am.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0)
            }
        } catch (_: SecurityException) {
            // DND Total Silence tanpa akses policy — STREAM_ALARM tetap diputar pada volume saat ini
        } catch (_: Exception) {
        }
    }

    private fun restoreAudioAndDndState() {
        try {
            previousAlarmVolume?.let { prev ->
                audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
            }
        } catch (_: Exception) {
        } finally {
            previousAlarmVolume = null
        }

        try {
            val nm = notificationManager
            val prevFilter = previousInterruptionFilter
            if (nm != null && prevFilter != null && nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(prevFilter)
            }
        } catch (_: Exception) {
        } finally {
            previousInterruptionFilter = null
        }
    }

    private fun ensureAlarmNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ALARM_CHANNEL_ID,
                "Alarm Gempa & Tsunami (Bypass DND)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Peringatan darurat gempa bumi dan tsunami yang menembus mode senyap/DND."
                setBypassDnd(true)
                enableVibration(true)
                setSound(null, null)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun postBypassDndNotification(
        title: String,
        body: String,
        isTsunamiMode: Boolean
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val intent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(appContext, ALARM_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(pendingIntent)
                .setColor(if (isTsunamiMode) 0xFF0284C7.toInt() else 0xFFDC2626.toInt())
                .build()

            notificationManager?.notify(ALARM_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }

    private fun cancelAlarmNotification() {
        try {
            notificationManager?.cancel(ALARM_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun startSosTorch() {
        stopSosTorch()
        if (backFlashCameraId == null) return
        sosJob = scope.launch {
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, 0), attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, 0), attrs)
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

        runCatching { track.setVolume(AudioTrack.getMaxVolume()) }
        audioTrack = track
        val pcm = ShortArray(bufferSamples)
        var phase = 0.0
        var t = 0L

        try {
            track.play()
            while (sirenJob?.isActive == true) {
                for (i in pcm.indices) {
                    val freq = if (isTsunamiMode) {
                        val cycleSec = (t % (sampleRate * 2)).toDouble() / (sampleRate * 2).toDouble()
                        val sweep = if (cycleSec < 0.6) cycleSec / 0.6 else (1.0 - cycleSec) / 0.4
                        360.0 + sweep * 560.0
                    } else {
                        val cycleSec = (t % sampleRate).toDouble() / sampleRate.toDouble()
                        val sweep = if (cycleSec < 0.5) cycleSec * 2.0 else (1.0 - cycleSec) * 2.0
                        680.0 + sweep * 740.0
                    }
                    phase += 2.0 * PI * freq / sampleRate
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    pcm[i] = (sin(phase) * Short.MAX_VALUE * 0.85).toInt().toShort()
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

    companion object {
        private const val ALARM_CHANNEL_ID = "tarakan_earthquake_alarm_channel"
        private const val ALARM_NOTIFICATION_ID = 7701
    }
}
