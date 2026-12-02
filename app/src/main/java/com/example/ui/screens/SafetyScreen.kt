package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.SensorSettings
import com.example.domain.TarakanFaultGeo
import com.example.ui.components.AppInformationCard
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald

@Composable
fun SafetyScreen(
    settings: SensorSettings,
    sosTorchActive: Boolean,
    hasFlashlight: Boolean,
    isDndBypassGranted: Boolean,
    onToggleSosTorch: () -> Unit,
    onTestAlarm: () -> Unit,
    onAlarmMasterToggle: (Boolean) -> Unit,
    onBmkgAutoAlarmToggle: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onSirenToggle: (Boolean) -> Unit,
    onTorchToggle: (Boolean) -> Unit,
    onVibrationToggle: (Boolean) -> Unit,
    onRadiusChange: (Double) -> Unit,
    onDarkThemeToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Quick Emergency Tools
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Alat Darurat Cepat",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleSosTorch,
                            enabled = hasFlashlight,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sosTorchActive) AmberAlert else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (sosTorchActive) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sos_torch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FlashlightOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (sosTorchActive) "Matikan SOS" else "Senter SOS")
                        }

                        OutlinedButton(
                            onClick = onTestAlarm,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("safety_test_alarm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Uji Sirene")
                        }
                    }
                }
            }
        }

        // Shallow Quake Protocol for Tarakan
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HealthAndSafety,
                            contentDescription = null,
                            tint = SafeEmerald
                        )
                        Text(
                            text = "Panduan Gempa Dangkal Sesar Tarakan",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    SafetyStep("1. Drop • Cover • Hold On", "Merunduk, lindungi kepala & leher di bawah meja kokoh, dan berpegangan hingga guncangan berhenti.")
                    SafetyStep("2. Waspada Pesisir Tarakan & Bunyu", "Karena Sesar Tarakan bermuara ke Laut Sulawesi, segera menjauh ke dataran tinggi bila guncangan kuat berlangsung > 20 detik atau air laut surut mendadak.")
                    SafetyStep("3. Hindari Lift & Bangunan Retak", "Gunakan tangga darurat saat evakuasi, matikan kompor/listrik bila aman, dan waspadai gempa susulan dangkal.")
                }
            }
        }

        // Settings Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pengaturan Alarm & Tampilan",
                        style = MaterialTheme.typography.titleMedium
                    )

                    SettingToggleRow(
                        title = "Mode Alarm Semua Skala (≤2,5 – ≥8,0)",
                        subtitle = "Aktifkan/matikan seluruh mode alarm gempa secara manual",
                        checked = settings.alarmMasterEnabled,
                        onCheckedChange = onAlarmMasterToggle,
                        tag = "switch_alarm_master"
                    )
                    SettingToggleRow(
                        title = "Hubungkan Alarm ke BMKG & Tsunami",
                        subtitle = "Bunyikan alarm gempa & tsunami otomatis saat BMKG mendeteksi kejadian baru",
                        checked = settings.bmkgAutoAlarmEnabled,
                        onCheckedChange = onBmkgAutoAlarmToggle,
                        tag = "switch_bmkg_auto_alarm"
                    )
                    SettingToggleRow(
                        title = "Sirene Audio Darurat (Bypass Senyap/DND)",
                        subtitle = "Putar sirene lewat kanal ALARM meski ponsel dalam mode senyap",
                        checked = settings.sirenEnabled,
                        onCheckedChange = onSirenToggle,
                        tag = "switch_siren"
                    )
                    SettingToggleRow(
                        title = "Kedip Lampu Senter",
                        subtitle = "Aktifkan strobo flash kamera saat darurat",
                        checked = settings.torchStrobeEnabled,
                        onCheckedChange = onTorchToggle,
                        tag = "switch_torch"
                    )
                    SettingToggleRow(
                        title = "Getaran Haptik SOS",
                        subtitle = "Pola getar darurat terus-menerus menembus mode senyap",
                        checked = settings.vibrationEnabled,
                        onCheckedChange = onVibrationToggle,
                        tag = "switch_vibration"
                    )
                    SettingToggleRow(
                        title = "Mode Gelap Instrumen",
                        subtitle = "Kontras tinggi nyaman untuk pemantauan malam",
                        checked = settings.darkThemeEnabled,
                        onCheckedChange = onDarkThemeToggle,
                        tag = "switch_dark_theme"
                    )

                    OutlinedButton(
                        onClick = onOpenDndSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dnd_policy_button")
                    ) {
                        Text(
                            text = if (isDndBypassGranted) {
                                "Izin Bypass Jangan Ganggu (DND): AKTIF"
                            } else {
                                "Izinkan Bypass Total Mode Jangan Ganggu (DND)"
                            }
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Radius Fokus Zona Tarakan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(100.0, 150.0, 300.0).forEach { km ->
                            FilterChip(
                                selected = settings.tarakanRadiusKm == km,
                                onClick = { onRadiusChange(km) },
                                label = { Text("${km.toInt()} km") },
                                modifier = Modifier.testTag("radius_chip_${km.toInt()}")
                            )
                        }
                    }
                }
            }
        }

        // Tarakan Emergency Contacts
        item {
            Text(
                text = "Kontak Darurat Tarakan & Kaltara",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            )
        }

        items(TarakanFaultGeo.TARAKAN_EMERGENCY_CONTACTS, key = { it.id }) { contact ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = contact.agency, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${contact.role} • ${contact.phone}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))
                            context.startActivity(dialIntent)
                        },
                        modifier = Modifier.testTag("call_${contact.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Hubungi ${contact.agency}",
                            tint = CrimsonSiren
                        )
                    }
                }
            }
        }

        // Informasi Aplikasi & Logo Kreator
        item {
            AppInformationCard(
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }
    }
}

@Composable
private fun SafetyStep(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
