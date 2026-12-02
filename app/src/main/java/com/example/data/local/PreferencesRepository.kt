package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.seismicDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tarakan_seismic_prefs"
)

enum class SensitivityProfile(
    val label: String,
    val description: String,
    val staLtaThreshold: Float,
    val minPgaMps2: Float,
    val requiredHoldMillis: Long
) {
    ULTRA_TARAKAN(
        label = "Ultra Sensitif (Sesar Tarakan)",
        description = "Peka terhadap gelombang-P dan getaran dangkal halus di permukaan datar.",
        staLtaThreshold = 3.2f,
        minPgaMps2 = 0.032f,
        requiredHoldMillis = 280L
    ),
    BALANCED(
        label = "Seimbang",
        description = "Ideal untuk penggunaan meja kerja dengan sedikit lalu-lalang.",
        staLtaThreshold = 4.2f,
        minPgaMps2 = 0.065f,
        requiredHoldMillis = 360L
    ),
    LOW_NOISE(
        label = "Tahan Gangguan",
        description = "Hanya memicu alarm pada guncangan sedang-kuat (MMI III–IV+).",
        staLtaThreshold = 5.5f,
        minPgaMps2 = 0.14f,
        requiredHoldMillis = 450L
    )
}

data class SensorSettings(
    val sensitivityProfile: SensitivityProfile = SensitivityProfile.ULTRA_TARAKAN,
    val baselineNoiseMps2: Float = 0.012f,
    val sirenEnabled: Boolean = true,
    val torchStrobeEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val tarakanRadiusKm: Double = 150.0,
    val darkThemeEnabled: Boolean = true,
    val alarmMasterEnabled: Boolean = true,
    val bmkgAutoAlarmEnabled: Boolean = true,
    val lastAcknowledgedQuakeId: String = ""
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SENSITIVITY = stringPreferencesKey("sensitivity_profile")
        val BASELINE_NOISE = floatPreferencesKey("baseline_noise_mps2")
        val SIREN_ENABLED = booleanPreferencesKey("siren_enabled")
        val TORCH_ENABLED = booleanPreferencesKey("torch_strobe_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val TARAKAN_RADIUS_KM = doublePreferencesKey("tarakan_radius_km")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val ALARM_MASTER_ENABLED = booleanPreferencesKey("alarm_master_enabled")
        val BMKG_AUTO_ALARM_ENABLED = booleanPreferencesKey("bmkg_auto_alarm_enabled")
        val LAST_ACK_QUAKE_ID = stringPreferencesKey("last_acknowledged_quake_id")
    }

    val settingsFlow: Flow<SensorSettings> = context.seismicDataStore.data.map { prefs ->
        val profileName = prefs[Keys.SENSITIVITY] ?: SensitivityProfile.ULTRA_TARAKAN.name
        val profile = runCatching { SensitivityProfile.valueOf(profileName) }
            .getOrDefault(SensitivityProfile.ULTRA_TARAKAN)

        SensorSettings(
            sensitivityProfile = profile,
            baselineNoiseMps2 = prefs[Keys.BASELINE_NOISE] ?: 0.012f,
            sirenEnabled = prefs[Keys.SIREN_ENABLED] ?: true,
            torchStrobeEnabled = prefs[Keys.TORCH_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            tarakanRadiusKm = prefs[Keys.TARAKAN_RADIUS_KM] ?: 150.0,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            alarmMasterEnabled = prefs[Keys.ALARM_MASTER_ENABLED] ?: true,
            bmkgAutoAlarmEnabled = prefs[Keys.BMKG_AUTO_ALARM_ENABLED] ?: true,
            lastAcknowledgedQuakeId = prefs[Keys.LAST_ACK_QUAKE_ID] ?: ""
        )
    }

    suspend fun setSensitivityProfile(profile: SensitivityProfile) {
        context.seismicDataStore.edit { it[Keys.SENSITIVITY] = profile.name }
    }

    suspend fun setBaselineNoise(noiseMps2: Float) {
        context.seismicDataStore.edit { it[Keys.BASELINE_NOISE] = noiseMps2 }
    }

    suspend fun setSirenEnabled(enabled: Boolean) {
        context.seismicDataStore.edit { it[Keys.SIREN_ENABLED] = enabled }
    }

    suspend fun setTorchStrobeEnabled(enabled: Boolean) {
        context.seismicDataStore.edit { it[Keys.TORCH_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.seismicDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setTarakanRadiusKm(radiusKm: Double) {
        context.seismicDataStore.edit { it[Keys.TARAKAN_RADIUS_KM] = radiusKm }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.seismicDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAlarmMasterEnabled(enabled: Boolean) {
        context.seismicDataStore.edit { it[Keys.ALARM_MASTER_ENABLED] = enabled }
    }

    suspend fun setBmkgAutoAlarmEnabled(enabled: Boolean) {
        context.seismicDataStore.edit { it[Keys.BMKG_AUTO_ALARM_ENABLED] = enabled }
    }

    suspend fun setLastAcknowledgedQuakeId(eventId: String) {
        context.seismicDataStore.edit { it[Keys.LAST_ACK_QUAKE_ID] = eventId }
    }
}
