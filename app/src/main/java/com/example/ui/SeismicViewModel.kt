package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SeismicRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.QuakeEventEntity
import com.example.data.local.SeismicDatabase
import com.example.data.local.SensitivityProfile
import com.example.data.local.SensorSettings
import com.example.data.local.TremorLogEntity
import com.example.data.remote.AiAssistantRepository
import com.example.data.remote.AiStreamEvent
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import com.example.sensor.EmergencyAlertController
import com.example.sensor.LocationHelper
import com.example.sensor.MonitorStatus
import com.example.sensor.SeismicSensorEngine
import com.example.sensor.SeismographTelemetry
import com.example.sensor.SensorEngineEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
            text = "Halo! Saya TarakanBot. Ketuk chip cepat di atas atau tanyakan panduan membuat asisten Jarvis dengan Python (pyttsx3 / tutorial Medium), berita gempa terkini BMKG & USGS, maupun lokasi evakuasi terdekat di Tarakan."
        )
    ),
    val isLoading: Boolean = false,
    val streamingText: String? = null,
    val errorMessage: String? = null
)

class SeismicViewModel(application: Application) : AndroidViewModel(application) {
    private val database = SeismicDatabase.getInstance(application)
    private val repository = SeismicRepository(database.seismicDao())
    private val aiRepository = AiAssistantRepository()
    private val prefsRepo = PreferencesRepository(application)
    private val sensorEngine = SeismicSensorEngine(application)
    private val alertController = EmergencyAlertController(application)

    val telemetry: StateFlow<SeismographTelemetry> = sensorEngine.telemetry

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
                        _alertOverlay.value = AlertOverlayState(
                            isTestAlarm = false,
                            startedAtMillis = System.currentTimeMillis(),
                            peakPgaMps2 = t.currentPgaMps2,
                            peakStaLta = t.staLtaRatio,
                            estimatedMmiRoman = t.estimatedMmi.roman
                        )
                        alertController.startEmergencyAlarm(
                            enableSiren = s.sirenEnabled,
                            enableTorchStrobe = s.torchStrobeEnabled,
                            enableVibration = s.vibrationEnabled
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
                        _alertOverlay.value = _alertOverlay.value?.copy(
                            activeLogId = insertedId,
                            peakPgaMps2 = maxOf(_alertOverlay.value?.peakPgaMps2 ?: 0f, det.peakPgaMps2),
                            peakStaLta = maxOf(_alertOverlay.value?.peakStaLta ?: 0f, det.peakStaLta),
                            estimatedMmiRoman = det.estimatedMmiRoman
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
                if (status is MonitorStatus.AlertTriggered && currentOverlay != null && !currentOverlay.isTestAlarm) {
                    _alertOverlay.value = currentOverlay.copy(
                        peakPgaMps2 = maxOf(currentOverlay.peakPgaMps2, status.peakPgaMps2),
                        peakStaLta = maxOf(currentOverlay.peakStaLta, status.peakStaLta),
                        estimatedMmiRoman = TarakanFaultGeo.estimateMmiFromPga(
                            maxOf(currentOverlay.peakPgaMps2, status.peakPgaMps2)
                        ).roman
                    )
                }
            }
        }

        refreshQuakeFeeds()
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
        val s = settings.value
        _alertOverlay.value = AlertOverlayState(
            isTestAlarm = true,
            isTsunamiAlert = false,
            startedAtMillis = System.currentTimeMillis(),
            peakPgaMps2 = 0.42f,
            peakStaLta = 6.8f,
            estimatedMmiRoman = "V"
        )
        alertController.startEmergencyAlarm(
            enableSiren = s.sirenEnabled,
            enableTorchStrobe = s.torchStrobeEnabled,
            enableVibration = s.vibrationEnabled,
            isTsunamiMode = false
        )
    }

    fun triggerTsunamiAlarm(
        zoneLabel: String = "Pantai Amal, Lingkas Ujung, Selumit & Pulau Bunyu",
        isTest: Boolean = true
    ) {
        val s = settings.value
        _alertOverlay.value = AlertOverlayState(
            isTestAlarm = isTest,
            isTsunamiAlert = true,
            tsunamiZoneLabel = zoneLabel,
            startedAtMillis = System.currentTimeMillis(),
            peakPgaMps2 = 0.85f,
            peakStaLta = 8.4f,
            estimatedMmiRoman = "VI+"
        )
        alertController.startEmergencyAlarm(
            enableSiren = s.sirenEnabled,
            enableTorchStrobe = s.torchStrobeEnabled,
            enableVibration = s.vibrationEnabled,
            isTsunamiMode = true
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
        if (markFalsePositive && current?.activeLogId != null) {
            viewModelScope.launch {
                repository.markTremorFalsePositive(current.activeLogId, true)
            }
        }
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
        viewModelScope.launch {
            _feedSyncState.value = _feedSyncState.value.copy(isLoading = true, errorMessage = null)
            val result = repository.refreshQuakeFeeds(
                referencePoint = _userLocation.value,
                tarakanRadiusKm = settings.value.tarakanRadiusKm
            )
            _feedSyncState.value = FeedSyncUiState(
                isLoading = false,
                errorMessage = result.errorMessage,
                lastSyncedMillis = System.currentTimeMillis()
            )
        }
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

    override fun onCleared() {
        super.onCleared()
        sensorEngine.stopMonitoring()
        alertController.stopEmergencyAlarm()
        alertController.stopSosTorch()
    }
}
