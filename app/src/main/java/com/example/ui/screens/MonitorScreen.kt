package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tsunami
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.QuakeEventEntity
import com.example.data.local.SensitivityProfile
import com.example.data.local.SensorSettings
import com.example.data.local.TremorLogEntity
import com.example.data.remote.ConnectionTransport
import com.example.data.remote.NetworkStatusState
import com.example.domain.GeoPoint
import com.example.domain.MagnitudeScaleTier
import com.example.domain.TarakanFaultGeo
import com.example.sensor.MonitorStatus
import com.example.sensor.SeismographTelemetry
import com.example.ui.components.CompactCreatorFooterBadge
import com.example.ui.components.Hypocenter3DSection
import com.example.ui.components.OscilloscopeCanvas
import com.example.ui.components.formatWitaTime
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import java.util.Locale

@Composable
fun MonitorScreen(
    telemetry: SeismographTelemetry,
    settings: SensorSettings,
    tremorLogs: List<TremorLogEntity>,
    latestTarakanQuake: QuakeEventEntity?,
    userLocation: GeoPoint,
    networkStatus: NetworkStatusState = NetworkStatusState(true, ConnectionTransport.WIFI),
    onToggleMonitoring: () -> Unit,
    onStartCalibration: () -> Unit,
    onTestAlarm: () -> Unit,
    onToggleAlarmMaster: () -> Unit,
    onTestMagnitudeScale: (Double) -> Unit,
    onTriggerTsunamiAlarm: (String) -> Unit,
    onSelectSensitivity: (SensitivityProfile) -> Unit,
    onMarkLogFalsePositive: (Long, Boolean) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var show3DSlot by remember { mutableStateOf(false) }
    var selectedTsunamiZone by remember { mutableStateOf(TarakanFaultGeo.TSUNAMI_ZONES_TARAKAN.first()) }
    val faultDistanceKm = TarakanFaultGeo.distanceToTarakanFaultKm(
        userLocation.latitude,
        userLocation.longitude
    )
    val isMonitoringActive = telemetry.status !is MonitorStatus.Idle

    val (statusTitle, statusAccent) = when (val st = telemetry.status) {
        MonitorStatus.Idle -> "DETEKTOR STANDBY" to MaterialTheme.colorScheme.onSurfaceVariant
        is MonitorStatus.Calibrating -> "KALIBRASI PERMUKAAN (${(st.progress * 100).toInt()}%)" to AmberAlert
        MonitorStatus.Monitoring -> "SIAGA AKTIF • ZONA SESAR TARAKAN" to SafeEmerald
        is MonitorStatus.AlertTriggered -> "GUNCANGAN TERDETEKSI!" to CrimsonSiren
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Zone & Status Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = statusAccent,
                                modifier = Modifier.size(10.dp)
                            ) {}
                            Text(
                                text = statusTitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = statusAccent
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Sesar: ${String.format(Locale.US, "%.1f", faultDistanceKm)} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Seismograf Tarakan–Kaltara",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "${networkStatus.statusText} • BMKG/USGS Terhubung",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (networkStatus.isConnected) SafeEmerald else CrimsonSiren
                    )

                    Text(
                        text = if (!telemetry.hasSensor) {
                            "Sensor akselerometer tidak tersedia pada perangkat ini. Pantauan feed BMKG & USGS tetap aktif."
                        } else {
                            "Letakkan ponsel di permukaan datar agar algoritma STA/LTA mendeteksi gelombang-P & getaran dangkal Sesar Tarakan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(visible = telemetry.status is MonitorStatus.Calibrating) {
                        val prog = (telemetry.status as? MonitorStatus.Calibrating)?.progress ?: 0f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { prog },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                                color = AmberAlert
                            )
                            Text(
                                text = "Jangan menyentuh ponsel selama kalibrasi lantai/meja berlangsung...",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAlert
                            )
                        }
                    }
                }
            }
        }

        // Live Oscilloscope Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "OSILOSKOP TRI-AKSIAL REAL-TIME",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (telemetry.usingLinearAccel) "LINEAR ACCEL" else "HPF ACCEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    ) {
                        OscilloscopeCanvas(
                            waveform = telemetry.waveform,
                            status = telemetry.status,
                            baselineNoiseMps2 = telemetry.baselineNoiseMps2
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Telemetry Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryTile(
                            label = "PGA SAAT INI",
                            value = String.format(Locale.US, "%.3f", telemetry.currentPgaMps2),
                            unit = "m/s²",
                            accent = SignalCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            label = "RASIO STA/LTA",
                            value = String.format(Locale.US, "%.2fx", telemetry.staLtaRatio),
                            unit = "Ambang ${settings.sensitivityProfile.staLtaThreshold}x",
                            accent = if (telemetry.staLtaRatio >= settings.sensitivityProfile.staLtaThreshold * 0.75f) AmberAlert else SafeEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            label = "EST. MMI",
                            value = telemetry.estimatedMmi.roman,
                            unit = telemetry.estimatedMmi.description,
                            accent = if (telemetry.estimatedMmi.level >= 4) AmberAlert else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "X: ${String.format(Locale.US, "%+.3f", telemetry.currentX)}  Y: ${String.format(Locale.US, "%+.3f", telemetry.currentY)}  Z: ${String.format(Locale.US, "%+.3f", telemetry.currentZ)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Noise: ${String.format(Locale.US, "%.3f", telemetry.baselineNoiseMps2)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SafeEmerald
                        )
                    }
                }
            }
        }

        // Primary Controls
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleMonitoring,
                    enabled = telemetry.hasSensor,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMonitoringActive) CrimsonSiren else MaterialTheme.colorScheme.primary,
                        contentColor = if (isMonitoringActive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("toggle_monitor_button")
                ) {
                    Icon(
                        imageVector = if (isMonitoringActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isMonitoringActive) "HENTIKAN DETEKTOR" else "AKTIFKAN DETEKTOR GETARAN",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onStartCalibration,
                        enabled = telemetry.hasSensor && telemetry.status !is MonitorStatus.Calibrating,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calibrate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Kalibrasi 3 dtk", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = onTestAlarm,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberAlert),
                        border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_alarm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Uji Alarm", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Unified BMKG + Sensor + Tsunami 6-Tier Magnitude Alarm Matrix
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("magnitude_alarm_matrix_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (settings.alarmMasterEnabled) SafeEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alarm Gempa Terhubung BMKG & Tsunami",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Aktif menembus mode senyap/DND • Matikan manual via tombol",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCyan
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.alarmMasterEnabled) SafeEmerald.copy(alpha = 0.18f) else CrimsonSiren.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (settings.alarmMasterEnabled) "ON" else "OFF",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (settings.alarmMasterEnabled) SafeEmerald else CrimsonSiren,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onToggleAlarmMaster,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.alarmMasterEnabled) CrimsonSiren else SafeEmerald,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("master_alarm_toggle_button")
                    ) {
                        Text(
                            text = if (settings.alarmMasterEnabled) {
                                "MATIKAN MODE ALARM MANUAL (SET OFF)"
                            } else {
                                "AKTIFKAN MODE ALARM SEMUA SKALA (SET ON)"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Text(
                        text = if (settings.bmkgAutoAlarmEnabled) {
                            "Status Koneksi: Detektor BMKG TEWS • Seismograf STA/LTA • Alarm Tsunami Aktif"
                        } else {
                            "Status Koneksi: Seismograf STA/LTA Aktif (Sinkronisasi Alarm BMKG Dimatikan)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MagnitudeScaleTier.entries.forEach { tier ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${tier.rangeLabel} (${tier.severityLabel})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SignalCyan
                                        )
                                        Text(
                                            text = tier.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (settings.alarmMasterEnabled) SafeEmerald.copy(alpha = 0.2f) else CrimsonSiren.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = if (settings.alarmMasterEnabled) "ON" else "OFF",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (settings.alarmMasterEnabled) SafeEmerald else CrimsonSiren,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    TextButton(
                                        onClick = { onTestMagnitudeScale(tier.sampleTestMagnitude) },
                                        modifier = Modifier.testTag("test_scale_${tier.name.lowercase()}")
                                    ) {
                                        Text("Uji")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sensitivity Selector
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sensors,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Profil Sensitivitas Sesar Tarakan",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SensitivityProfile.entries.forEach { profile ->
                            val selected = settings.sensitivityProfile == profile
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSensitivity(profile) },
                                label = { Text(profile.label) },
                                modifier = Modifier.testTag("sensitivity_chip_${profile.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = settings.sensitivityProfile.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Dedicated Slot: Alarm Khusus Tsunami Wilayah Terdampak Tarakan
        item {
            val tsunamiActiveInFeed = latestTarakanQuake?.tsunamiPotential?.contains("berpotensi", ignoreCase = true) == true &&
                !latestTarakanQuake.tsunamiPotential.contains("tidak", ignoreCase = true)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("tsunami_slot_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (tsunamiActiveInFeed) CrimsonSiren else SignalCyan.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tsunami,
                                contentDescription = null,
                                tint = if (tsunamiActiveInFeed) CrimsonSiren else SignalCyan
                            )
                            Text(
                                text = "Slot Alarm Tsunami Pesisir Tarakan",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (tsunamiActiveInFeed) CrimsonSiren.copy(alpha = 0.2f) else SafeEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (tsunamiActiveInFeed) "WASPADA" else "AMAN",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tsunamiActiveInFeed) CrimsonSiren else SafeEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TarakanFaultGeo.TSUNAMI_ZONES_TARAKAN.forEach { zone ->
                            FilterChip(
                                selected = selectedTsunamiZone.id == zone.id,
                                onClick = { selectedTsunamiZone = zone },
                                label = { Text(zone.coastalArea) },
                                modifier = Modifier.testTag("tsunami_zone_${zone.id}")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${selectedTsunamiZone.coastalArea} (${selectedTsunamiZone.district}) • Risiko ${selectedTsunamiZone.riskLevel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedTsunamiZone.riskLevel.contains("TINGGI")) AmberAlert else SignalCyan
                            )
                            Text(
                                text = "Estimasi tiba gelombang: ${selectedTsunamiZone.estimatedArrivalMinutes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Arah Evakuasi: ${selectedTsunamiZone.evacuationDirection}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { onTriggerTsunamiAlarm("${selectedTsunamiZone.coastalArea} (${selectedTsunamiZone.district})") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonSiren,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("trigger_tsunami_alarm_button")
                    ) {
                        Icon(Icons.Filled.Tsunami, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("UJI ALARM TSUNAMI WILAYAH INI")
                    }
                }
            }
        }

        // Dedicated Slot: 3D Hiposentrum & Episentrum Seismologi
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ViewInAr, null, tint = SignalCyan)
                            Column {
                                Text(
                                    text = "Slot Seismologi 3D Hiposentrum & Episentrum",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Visualisasi 3D kedalaman titik pusat gempa & proyeksi permukaan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = { show3DSlot = !show3DSlot },
                            modifier = Modifier.testTag("toggle_3d_slot_button")
                        ) {
                            Text(if (show3DSlot) "Tutup 3D" else "Buka 3D")
                        }
                    }

                    AnimatedVisibility(visible = show3DSlot) {
                        Hypocenter3DSection(selectedOrLatestQuake = latestTarakanQuake)
                    }
                }
            }
        }

        // Local Tremor Logs Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Log Rekaman Getaran Lokal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (tremorLogs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_tremor_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Hapus log getaran",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Bersihkan")
                    }
                }
            }
        }

        if (tremorLogs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = SafeEmerald
                        )
                        Text(
                            text = "Belum ada getaran melebihi ambang STA/LTA yang terekam pada sesi ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(tremorLogs, key = { it.id }) { log ->
                TremorLogCard(
                    log = log,
                    onToggleFalsePositive = {
                        onMarkLogFalsePositive(log.id, !log.isFalsePositive)
                    },
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }

        // Compact Creator Logo & App Info Footer
        item {
            CompactCreatorFooterBadge(
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    unit: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TremorLogCard(
    log: TremorLogEntity,
    onToggleFalsePositive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (log.isFalsePositive) MaterialTheme.colorScheme.outlineVariant else AmberAlert.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (log.isFalsePositive) {
                        "Ditandai Bukan Gempa • MMI ${log.estimatedMmiRoman}"
                    } else {
                        "Getaran Terdeteksi • Est. MMI ${log.estimatedMmiRoman}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (log.isFalsePositive) MaterialTheme.colorScheme.onSurfaceVariant else AmberAlert
                )
                Text(
                    text = "PGA ${String.format(Locale.US, "%.3f", log.peakPgaMps2)} m/s² • STA/LTA ${String.format(Locale.US, "%.1f", log.peakStaLta)}x • ${log.durationMillis / 1000.0} dtk",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatWitaTime(log.timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleFalsePositive,
                modifier = Modifier.testTag("toggle_false_positive_${log.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Ubah status false positive",
                    tint = if (log.isFalsePositive) SafeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
