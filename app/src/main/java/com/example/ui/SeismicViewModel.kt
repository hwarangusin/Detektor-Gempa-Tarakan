package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SeismicRepository
import com.example.data.TarakanWeatherRepository
import com.example.data.WeatherUiState
import com.example.data.WindyWeatherLayer
import com.example.data.local.PreferencesRepository
import com.example.data.local.QuakeEventEntity
import com.example.data.local.SeismicDatabase
import com.example.data.local.SensitivityProfile
import com.example.data.local.SensorSettings
import com.example.data.local.TremorLogEntity
import com.example.data.remote.AiAssistantRepository
import com.example.data.remote.AiStreamEvent
import com.example.data.remote.NetworkConnectivityObserver
import com.example.data.remote.NetworkStatusState
import com.example.domain.GeoPoint
import com.example.domain.MagnitudeAlarmClassifier
import com.example.domain.MagnitudeScaleTier
import com.example.domain.TarakanFaultGeo
import com.example.sensor.EmergencyAlertController
import com.example.sensor.LocationHelper
import com.example.sensor.MonitorStatus
import com.example.sensor.SeismicSensorEngine
import com.example.sensor.SeismographTelemetry
import com.example.sensor.SensorEngineEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class QuakeFeedFilter(val label: String) {
    ALL("Semua"),
    TARAKAN_ZONE("Zona Tarakan"),
    BMKG("BMKG"),
    USGS("USGS")
}

data class FeedSyncUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastSyncedMillis: Long? = null
)

data class AlertOverlayState(
    val isTestAlarm: Boolean,
    val isTsunamiAlert: Boolean = false,
    val tsunamiZoneLabel: String = "Pesisir Tarakan & Pulau Bunyu",
    val triggerSourceLabel: String = "Seismograf STA/LTA",
    val regionLabel: String = "Zona Sesar Tarakan",
    val detectedMagnitude: Double? = null,
    val scaleTier: MagnitudeScaleTier? = null,
    val eventId: String? = null,
    val startedAtMillis: Long,
    val peakPgaMps2: Float,
    val peakStaLta: Float,
    val estimatedMmiRoman: String,
    val activeLogId: Long? = null
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class AiUiState(
    val messages: List<AiChatMessage> = listOf(
        AiChatMessage(
            id = "welcome_tarakanbot",
            isUser = false,
            text = "Halo! Saya TarakanBot AI khusus keselamatan gempa bumi dan evakuasi di Tarakan. Ajukan pertanyaan seputar kondisi gempa, rute evakuasi aman, atau langkah penyelamatan diri—jawaban akan langsung dibacakan otomatis dengan suara Bahasa Indonesia."
        )
    ),
    val isLoading: Boolean = false,
    val streamingText: String? = null,
    val errorMessage: String? = null
)

class SeismicViewModel(application: Application) : AndroidViewModel(application) {
    private val database = SeismicDatabase.getInstance(application)
    private val repository = SeismicRepository(database.seismicDao())
    private val weatherRepository = TarakanWeatherRepository()
    private val aiRepository = AiAssistantRepository(application)
    private val connectivityObserver = NetworkConnectivityObserver(application)
    private val prefsRepo = PreferencesRepository(application)
    private val sensorEngine = SeismicSensorEngine(application)
    private val alertController = EmergencyAlertController(application)

    val telemetry: StateFlow<SeismographTelemetry> = sensorEngine.telemetry
    val networkStatus: StateFlow<NetworkStatusState> = connectivityObserver.networkStatus

    val settings: StateFlow<SensorSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SensorSettings()
    )

    val tremorLogs: StateFlow<List<TremorLogEntity>> = repository.tremorLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val allQuakeEvents: StateFlow<List<QuakeEventEntity>> = repository.quakeEvents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedFilter = MutableStateFlow(QuakeFeedFilter.ALL)
    val selectedFilter: StateFlow<QuakeFeedFilter> = _selectedFilter.asStateFlow()

    val filteredQuakeEvents: StateFlow<List<QuakeEventEntity>> = combine(
        allQuakeEvents,
        _selectedFilter
    ) { events, filter ->
        when (filter) {
            QuakeFeedFilter.ALL -> events
            QuakeFeedFilter.TARAKAN_ZONE -> events.filter { it.isTarakanZone }
            QuakeFeedFilter.BMKG -> events.filter { it.source == "BMKG" }
            QuakeFeedFilter.USGS -> events.filter { it.source == "USGS" }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tarakanZoneQuakes: StateFlow<List<QuakeEventEntity>> = combine(
        allQuakeEvents,
        settings
    ) { events, currentSettings ->
        events.filter {
            TarakanFaultGeo.isInTarakanFaultZone(
                it.latitude,
                it.longitude,
                currentSettings.tarakanRadiusKm
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _feedSyncState = MutableStateFlow(FeedSyncUiState())
    val feedSyncState: StateFlow<FeedSyncUiState> = _feedSyncState.asStateFlow()

    private val _weatherUiState = MutableStateFlow(WeatherUiState())
    val weatherUiState: StateFlow<WeatherUiState> = _weatherUiState.asStateFlow()

    private val _userLocation = MutableStateFlow(TarakanFaultGeo.TARAKAN_CENTER)
    val userLocation: StateFlow<GeoPoint> = _userLocation.asStateFlow()

    private val _usingLiveLocation = MutableStateFlow(false)
    val usingLiveLocation: StateFlow<Boolean> = _usingLiveLocation.asStateFlow()

    private val _alertOverlay = MutableStateFlow<AlertOverlayState?>(null)
    val alertOverlay: StateFlow<AlertOverlayState?> = _alertOverlay.asStateFlow()

    private val _sosTorchActive = MutableStateFlow(false)
    val sosTorchActive: StateFlow<Boolean> = _sosTorchActive.asStateFlow()

    private val _selectedQuake = MutableStateFlow<QuakeEventEntity?>(null)
    val selectedQuake: StateFlow<QuakeEventEntity?> = _selectedQuake.asStateFlow()

    private val _isAiSheetOpen = MutableStateFlow(false)
    val isAiSheetOpen: StateFlow<Boolean> = _isAiSheetOpen.asStateFlow()

    private val _aiUiState = MutableStateFlow(AiUiState())
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    val hasFlashlight: Boolean = alertController.hasFlashlight()
    val isDndBypassGranted: Boolean get() = alertController.isDndBypassGranted()
    val isDeviceInSilentOrDnd: Boolean get() = alertController.isDeviceInSilentOrDnd()

    private var bmkgBaselineSeeded = false
    private val seenQuakeIds = mutableSetOf<String>()

    init {
        refreshUserLocation()

        viewModelScope.launch {
            settings.collect { s ->
                sensorEngine.updateProfile(s.sensitivityProfile, s.baselineNoiseMps2)
            }
        }

        viewModelScope.launch {
            sensorEngine.events.collect { event ->
                when (event) {
                    is SensorEngineEvent.CalibrationFinished -> {
                        prefsRepo.setBaselineNoise(event.baselineMps2)
                        alertController.pulseShortHaptic()
                    }
                    SensorEngineEvent.TremorAlertTriggered -> {
                        val t = telemetry.value
                        val s = settings.value
                        if (!s.alarmMasterEnabled) return@collect

                        val estMag = MagnitudeAlarmClassifier.estimateEquivalentMagnitudeFromPga(t.currentPgaMps2)
                        val tier = MagnitudeAlarmClassifier.classifyMagnitude(estMag)
                        val tsunamiLinked = s.bmkgAutoAlarmEnabled && estMag >= 6.5

                        _alertOverlay.value = AlertOverlayState(
                            isTestAlarm = false,
                            isTsunamiAlert = tsunamiLinked,
                            triggerSourceLabel = if (tsunamiLinked) {
                                "Seismograf STA/LTA + Detektor Tsunami"
                            } else {
                                "Seismograf STA/LTA Tarakan"
                            },
                            regionLabel = "Getaran Lokal Sesar Tarakan",
                            detectedMagnitude = estMag,
                            scaleTier = tier,
                            startedAtMillis = System.currentTimeMillis(),
                            peakPgaMps2 = t.currentPgaMps2,
                            peakStaLta = t.staLtaRatio,
                            estimatedMmiRoman = t.estimatedMmi.roman
                        )
                        alertController.startEmergencyAlarm(
                            enableSiren = s.sirenEnabled,
                            enableTorchStrobe = s.torchStrobeEnabled,
                            enableVibration = s.vibrationEnabled,
                            isTsunamiMode = tsunamiLinked,
                            alertTitle = if (tsunamiLinked) {
                                "DARURAT GEMPA & TSUNAMI TARAKAN!"
                            } else {
                                "GUNCANGAN TERDETEKSI • Skala ${tier.rangeLabel}"
                            },
                            alertBody = "Est. M ${String.format(Locale.US, "%.1f", estMag)} (${tier.severityLabel}): ${tier.description}"
                        )
                    }
                    is SensorEngineEvent.TremorCompleted -> {
                        val det = event.detection
                        val insertedId = repository.insertTremorLog(
                            TremorLogEntity(
                                timestampMillis = det.startedAtMillis,
                                peakPgaMps2 = det.peakPgaMps2,
                                peakStaLta = det.peakStaLta,
                                estimatedMmiRoman = det.estimatedMmiRoman,
                                durationMillis = det.durationMillis,
                                sensitivityProfile = settings.value.sensitivityProfile.label,
                                isFalsePositive = false
                            )
                        )
                        val updatedPga = maxOf(_alertOverlay.value?.peakPgaMps2 ?: 0f, det.peakPgaMps2)
                        val updatedMag = MagnitudeAlarmClassifier.estimateEquivalentMagnitudeFromPga(updatedPga)
                        val updatedTier = MagnitudeAlarmClassifier.classifyMagnitude(updatedMag)
                        _alertOverlay.value = _alertOverlay.value?.copy(
                            activeLogId = insertedId,
                            peakPgaMps2 = updatedPga,
                            peakStaLta = maxOf(_alertOverlay.value?.peakStaLta ?: 0f, det.peakStaLta),
                            estimatedMmiRoman = det.estimatedMmiRoman,
                            detectedMagnitude = _alertOverlay.value?.detectedMagnitude ?: updatedMag,
                            scaleTier = _alertOverlay.value?.scaleTier ?: updatedTier
                        )
                    }
                }
            }
        }

        // Update live overlay metrics while tremor is ongoing
        viewModelScope.launch {
            telemetry.collect { t ->
                val status = t.status
                val currentOverlay = _alertOverlay.value
                if (status is MonitorStatus.AlertTriggered &&
                    currentOverlay != null &&
                    !currentOverlay.isTestAlarm &&
                    currentOverlay.eventId == null
                ) {
                    val maxPga = maxOf(currentOverlay.peakPgaMps2, status.peakPgaMps2)
                    val estMag = MagnitudeAlarmClassifier.estimateEquivalentMagnitudeFromPga(maxPga)
                    _alertOverlay.value = currentOverlay.copy(
                        peakPgaMps2 = maxPga,
                        peakStaLta = maxOf(currentOverlay.peakStaLta, status.peakStaLta),
                        estimatedMmiRoman = TarakanFaultGeo.estimateMmiFromPga(maxPga).roman,
                        detectedMagnitude = estMag,
                        scaleTier = MagnitudeAlarmClassifier.classifyMagnitude(estMag)
                    )
                }
            }
        }

        // Pemantauan otomatis BMKG TEWS & USGS Tarakan terhubung langsung ke alarm (tiap 30 detik)
        viewModelScope.launch {
            refreshQuakeFeeds()
            while (isActive) {
                delay(30_000L)
                refreshQuakeFeeds()
            }
        }

        // Pemantauan cuaca & gelombang khusus Kota Tarakan terhubung ke Windy.com (tiap 5 menit)
        viewModelScope.launch {
            refreshTarakanWeather()
            while (isActive) {
                delay(5 * 60_000L)
                refreshTarakanWeather()
            }
        }

        // Otomatis sinkronkan ulang saat Jaringan Seluler / WiFi terhubung atau berpindah jaringan
        viewModelScope.launch {
            var prev = networkStatus.value
            networkStatus.collect { current ->
                if (current.isConnected && (!prev.isConnected || prev.transport != current.transport)) {
                    refreshQuakeFeeds()
                    refreshTarakanWeather()
                }
                prev = current
            }
        }
    }

    fun toggleMonitoring() {
        when (telemetry.value.status) {
            MonitorStatus.Idle -> sensorEngine.startMonitoring()
            else -> {
                dismissAlarm()
                sensorEngine.stopMonitoring()
            }
        }
    }

    fun startCalibration() {
        sensorEngine.startCalibration()
    }

    fun triggerTestAlarm() {
        triggerTestBmkgScaleAlarm(magnitude = 5.8)
    }

    fun triggerTestBmkgScaleAlarm(magnitude: Double) {
        val s = settings.value
        val tier = MagnitudeAlarmClassifier.classifyMagnitude(magnitude)
        val tsunamiTriggered = magnitude >= 6.5
        _alertOverlay.value = AlertOverlayState(
            isTestAlarm = true,
            isTsunamiAlert = tsunamiTriggered,
            triggerSourceLabel = if (tsunamiTriggered) {
                "SIMULASI BMKG + TSUNAMI (${tier.rangeLabel})"
            } else {
                "SIMULASI DETEKTOR BMKG (${tier.rangeLabel})"
            },
            regionLabel = "Zona Sesar Tarakan • Kalimantan Utara",
            detectedMagnitude = magnitude,
            scaleTier = tier,
            tsunamiZoneLabel = if (tsunamiTriggered) {
                "Pantai Amal, Lingkas Ujung, Selumit, Juata Laut & Pulau Bunyu"
            } else {
                ""
            },
            startedAtMillis = System.currentTimeMillis(),
            peakPgaMps2 = when (tier) {
                MagnitudeScaleTier.MICRO_UNFELT -> 0.04f
                MagnitudeScaleTier.MINOR_FELT -> 0.22f
                MagnitudeScaleTier.MODERATE_DAMAGE -> 0.55f
                MagnitudeScaleTier.STRONG_POPULATED -> 1.15f
                MagnitudeScaleTier.MAJOR_SERIOUS -> 2.25f
                MagnitudeScaleTier.GREAT_DESTRUCTIVE -> 3.80f
            },
            peakStaLta = 6.8f,
            estimatedMmiRoman = when (tier) {
                MagnitudeScaleTier.MICRO_UNFELT -> "I–II"
                MagnitudeScaleTier.MINOR_FELT -> "IV"
                MagnitudeScaleTier.MODERATE_DAMAGE -> "V"
                MagnitudeScaleTier.STRONG_POPULATED -> "VI–VII"
                MagnitudeScaleTier.MAJOR_SERIOUS -> "VIII"
                MagnitudeScaleTier.GREAT_DESTRUCTIVE -> "IX+"
            }
        )
        alertController.startEmergencyAlarm(
            enableSiren = s.sirenEnabled,
            enableTorchStrobe = s.torchStrobeEnabled,
            enableVibration = s.vibrationEnabled,
            isTsunamiMode = tsunamiTriggered,
            alertTitle = "UJI ALARM SKALA ${tier.rangeLabel} (M ${String.format(Locale.US, "%.1f", magnitude)})",
            alertBody = tier.description
        )
    }

    fun triggerTsunamiAlarm(
        zoneLabel: String = "Pantai Amal, Lingkas Ujung, Selumit & Pulau Bunyu",
        isTest: Boolean = true
    ) {
        val s = settings.value
        val tier = MagnitudeAlarmClassifier.classifyMagnitude(7.2)
        _alertOverlay.value = AlertOverlayState(
            isTestAlarm = isTest,
            isTsunamiAlert = true,
            triggerSourceLabel = "DETEKTOR GEMPA + TSUNAMI PESISIR TARAKAN",
            regionLabel = zoneLabel,
            detectedMagnitude = 7.2,
            scaleTier = tier,
            tsunamiZoneLabel = zoneLabel,
            startedAtMillis = System.currentTimeMillis(),
            peakPgaMps2 = 1.95f,
            peakStaLta = 8.4f,
            estimatedMmiRoman = "VII"
        )
        alertController.startEmergencyAlarm(
            enableSiren = s.sirenEnabled,
            enableTorchStrobe = s.torchStrobeEnabled,
            enableVibration = s.vibrationEnabled,
            isTsunamiMode = true,
            alertTitle = "PERINGATAN TSUNAMI TARAKAN!",
            alertBody = "Terhubung detektor gempa: segera evakuasi menjauhi $zoneLabel."
        )
    }

    fun openAiAssistant() {
        _isAiSheetOpen.value = true
    }

    fun closeAiAssistant() {
        _isAiSheetOpen.value = false
    }

    fun sendAiMessage(prompt: String) {
        if (prompt.isBlank() || _aiUiState.value.isLoading) return
        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = prompt
        )
        _aiUiState.value = _aiUiState.value.copy(
            messages = _aiUiState.value.messages + userMsg,
            isLoading = true,
            streamingText = null,
            errorMessage = null
        )

        viewModelScope.launch {
            aiRepository.askStream(
                userPrompt = prompt,
                userLocation = _userLocation.value,
                recentQuakes = allQuakeEvents.value
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Streaming -> {
                        _aiUiState.value = _aiUiState.value.copy(
                            isLoading = true,
                            streamingText = event.accumulatedText
                        )
                    }
                    is AiStreamEvent.Completed -> {
                        val aiMsg = AiChatMessage(
                            id = "a_${System.currentTimeMillis()}",
                            isUser = false,
                            text = event.finalText
                        )
                        _aiUiState.value = _aiUiState.value.copy(
                            messages = _aiUiState.value.messages + aiMsg,
                            isLoading = false,
                            streamingText = null,
                            errorMessage = null
                        )
                    }
                    is AiStreamEvent.Error -> {
                        _aiUiState.value = _aiUiState.value.copy(
                            isLoading = false,
                            streamingText = null,
                            errorMessage = event.message
                        )
                    }
                }
            }
        }
    }

    fun dismissAlarm(markFalsePositive: Boolean = false) {
        val current = _alertOverlay.value
        alertController.stopEmergencyAlarm()
        _alertOverlay.value = null
        if (current?.eventId != null) {
            seenQuakeIds += current.eventId
            viewModelScope.launch {
                prefsRepo.setLastAcknowledgedQuakeId(current.eventId)
            }
        }
        if (markFalsePositive && current?.activeLogId != null) {
            viewModelScope.launch {
                repository.markTremorFalsePositive(current.activeLogId, true)
            }
        }
    }

    fun openDndPolicySettings(context: Context) {
        alertController.openDndPolicySettings(context)
    }

    fun markLogFalsePositive(id: Long, isFalsePositive: Boolean) {
        viewModelScope.launch {
            repository.markTremorFalsePositive(id, isFalsePositive)
        }
    }

    fun clearTremorLogs() {
        viewModelScope.launch {
            repository.clearTremorLogs()
        }
    }

    fun toggleSosTorch() {
        if (!hasFlashlight) return
        val next = !_sosTorchActive.value
        _sosTorchActive.value = next
        if (next) {
            alertController.startSosTorch()
        } else {
            alertController.stopSosTorch()
        }
    }

    fun refreshUserLocation() {
        val (point, isLive) = LocationHelper.getBestKnownOrTarakanCenter(getApplication())
        _userLocation.value = point
        _usingLiveLocation.value = isLive
    }

    fun refreshQuakeFeeds() {
        connectivityObserver.refreshNow()
        viewModelScope.launch {
            _feedSyncState.value = _feedSyncState.value.copy(isLoading = true, errorMessage = null)
            val result = repository.refreshQuakeFeeds(
                referencePoint = _userLocation.value,
                tarakanRadiusKm = settings.value.tarakanRadiusKm
            )
            evaluateQuakeFeedForAlarm(result.freshEvents)
            _feedSyncState.value = FeedSyncUiState(
                isLoading = false,
                errorMessage = result.errorMessage,
                lastSyncedMillis = System.currentTimeMillis()
            )
        }
    }

    fun refreshTarakanWeather() {
        connectivityObserver.refreshNow()
        viewModelScope.launch {
            _weatherUiState.value = _weatherUiState.value.copy(
                isLoading = true,
                errorMessage = null
            )
            val result = weatherRepository.fetchTarakanWeather()
            result.onSuccess { snapshot ->
                _weatherUiState.value = _weatherUiState.value.copy(
                    isLoading = false,
                    snapshot = snapshot,
                    errorMessage = null,
                    lastSyncedMillis = System.currentTimeMillis()
                )
            }.onFailure { err ->
                _weatherUiState.value = _weatherUiState.value.copy(
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Gagal memuat data cuaca Tarakan. Periksa koneksi internet."
                )
            }
        }
    }

    fun selectWindyLayer(layer: WindyWeatherLayer) {
        _weatherUiState.value = _weatherUiState.value.copy(selectedLayer = layer)
    }

    private fun evaluateQuakeFeedForAlarm(freshEvents: List<QuakeEventEntity>) {
        if (freshEvents.isEmpty()) return
        val s = settings.value
        val now = System.currentTimeMillis()
        val ackId = s.lastAcknowledgedQuakeId

        val candidate = if (!bmkgBaselineSeeded) {
            bmkgBaselineSeeded = true
            // Saat pertama dibuka: picu jika ada gempa baru yang masih sangat segar (<= 15 menit terakhir)
            freshEvents.firstOrNull { event ->
                MagnitudeAlarmClassifier.shouldTriggerAlarmForEvent(
                    event = event,
                    alarmMasterEnabled = s.alarmMasterEnabled,
                    bmkgAutoAlarmEnabled = s.bmkgAutoAlarmEnabled
                ) &&
                    event.id != ackId &&
                    (now - event.occurredAtMillis) <= 15 * 60_000L
            }
        } else {
            // Pada pemantauan berkala: picu untuk setiap gempa baru yang belum pernah dilihat/dimatikan
            freshEvents.firstOrNull { event ->
                MagnitudeAlarmClassifier.shouldTriggerAlarmForEvent(
                    event = event,
                    alarmMasterEnabled = s.alarmMasterEnabled,
                    bmkgAutoAlarmEnabled = s.bmkgAutoAlarmEnabled
                ) &&
                    event.id !in seenQuakeIds &&
                    event.id != ackId &&
                    (now - event.occurredAtMillis) <= 2 * 60 * 60_000L
            }
        }

        seenQuakeIds.addAll(freshEvents.map { it.id })

        if (candidate != null) {
            triggerQuakeFeedAlarm(candidate)
        }
    }

    private fun triggerQuakeFeedAlarm(event: QuakeEventEntity) {
        val s = settings.value
        if (!s.alarmMasterEnabled || !s.bmkgAutoAlarmEnabled) return

        val tier = MagnitudeAlarmClassifier.classifyMagnitude(event.magnitude)
        val isTsunami = MagnitudeAlarmClassifier.isTsunamiTrigger(event)

        _alertOverlay.value = AlertOverlayState(
            isTestAlarm = false,
            isTsunamiAlert = isTsunami,
            triggerSourceLabel = if (isTsunami) {
                "${event.source} DETEKTOR + PERINGATAN TSUNAMI"
            } else {
                "${event.source} DETEKTOR OTOMATIS"
            },
            regionLabel = event.region,
            detectedMagnitude = event.magnitude,
            scaleTier = tier,
            eventId = event.id,
            tsunamiZoneLabel = if (isTsunami) {
                "Pantai Amal, Lingkas Ujung, Selumit, Juata Laut & Pulau Bunyu"
            } else {
                ""
            },
            startedAtMillis = System.currentTimeMillis(),
            peakPgaMps2 = when (tier) {
                MagnitudeScaleTier.MICRO_UNFELT -> 0.04f
                MagnitudeScaleTier.MINOR_FELT -> 0.25f
                MagnitudeScaleTier.MODERATE_DAMAGE -> 0.55f
                MagnitudeScaleTier.STRONG_POPULATED -> 1.20f
                MagnitudeScaleTier.MAJOR_SERIOUS -> 2.30f
                MagnitudeScaleTier.GREAT_DESTRUCTIVE -> 3.90f
            },
            peakStaLta = 6.0f,
            estimatedMmiRoman = TarakanFaultGeo.estimateMmiFromPga(
                if (event.magnitude >= 6.0) 0.9f else 0.25f
            ).roman
        )

        alertController.startEmergencyAlarm(
            enableSiren = s.sirenEnabled,
            enableTorchStrobe = s.torchStrobeEnabled,
            enableVibration = s.vibrationEnabled,
            isTsunamiMode = isTsunami,
            alertTitle = if (isTsunami) {
                "PERINGATAN TSUNAMI (${event.source}) M ${String.format(Locale.US, "%.1f", event.magnitude)}"
            } else {
                "GEMPA ${event.source} M ${String.format(Locale.US, "%.1f", event.magnitude)} • Skala ${tier.rangeLabel}"
            },
            alertBody = "${event.region} • ${tier.description}"
        )
    }

    fun setFeedFilter(filter: QuakeFeedFilter) {
        _selectedFilter.value = filter
    }

    fun selectQuakeForDetail(quake: QuakeEventEntity?) {
        _selectedQuake.value = quake
    }

    fun setSensitivityProfile(profile: SensitivityProfile) {
        viewModelScope.launch { prefsRepo.setSensitivityProfile(profile) }
    }

    fun setSirenEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSirenEnabled(enabled) }
    }

    fun setTorchStrobeEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setTorchStrobeEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setVibrationEnabled(enabled) }
    }

    fun setTarakanRadiusKm(radiusKm: Double) {
        viewModelScope.launch {
            prefsRepo.setTarakanRadiusKm(radiusKm)
            refreshQuakeFeeds()
        }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkThemeEnabled(enabled) }
    }

    fun setAlarmMasterEnabled(enabled: Boolean) {
        if (!enabled) {
            dismissAlarm(markFalsePositive = false)
        }
        viewModelScope.launch { prefsRepo.setAlarmMasterEnabled(enabled) }
    }

    fun setBmkgAutoAlarmEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBmkgAutoAlarmEnabled(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        connectivityObserver.unregister()
        sensorEngine.stopMonitoring()
        alertController.stopEmergencyAlarm()
        alertController.stopSosTorch()
    }
}
