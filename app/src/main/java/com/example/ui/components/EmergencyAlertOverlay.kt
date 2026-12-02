package com.example.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Tsunami
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.AlertOverlayState
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.CrimsonSirenContainer
import java.util.Locale

@Composable
fun EmergencyAlertOverlay(
    alert: AlertOverlayState,
    onStopAlarm: () -> Unit,
    onDisableAlarmMode: () -> Unit,
    onMarkFalsePositive: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "siren_bg")
    val initialColor = if (alert.isTsunamiAlert) Color(0xFF0A2A4A) else CrimsonSirenContainer
    val targetColor = if (alert.isTsunamiAlert) Color(0xFF7A121C) else Color(0xFF5E1017)

    val bgColor by transition.animateColor(
        initialValue = initialColor,
        targetValue = targetColor,
        animationSpec = infiniteRepeatable(
            animation = tween(420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bgColor"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.16f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${alert.triggerSourceLabel} • Bypass Senyap/DND",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            Icon(
                imageVector = if (alert.isTsunamiAlert) Icons.Filled.Tsunami else Icons.Filled.Warning,
                contentDescription = if (alert.isTsunamiAlert) "Peringatan tsunami Tarakan" else "Peringatan guncangan gempa",
                tint = Color.White,
                modifier = Modifier.size(68.dp)
            )

            Text(
                text = when {
                    alert.isTsunamiAlert && alert.isTestAlarm -> "SIMULASI ALARM TSUNAMI TARAKAN"
                    alert.isTsunamiAlert -> "PERINGATAN DINI TSUNAMI TARAKAN!"
                    alert.isTestAlarm -> "UJI ALARM GEMPA TERHUBUNG BMKG"
                    else -> "PERINGATAN GEMPA BUMI TERDETEKSI!"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            if (alert.detectedMagnitude != null && alert.scaleTier != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.34f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "M ${String.format(Locale.US, "%.1f", alert.detectedMagnitude)} • Skala ${alert.scaleTier.rangeLabel} (${alert.scaleTier.severityLabel})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFDE68A),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = alert.scaleTier.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = alert.regionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFBAE6FD),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Text(
                text = if (alert.isTsunamiAlert) {
                    "SEGERA MENJAUH DARI PESISIR (${alert.tsunamiZoneLabel}). Evakuasi cepat ke dataran tinggi Gunung Selatan, Kampung Enam, atau Bukit Cinta (>20 mdpl)!"
                } else {
                    "Segera berlindung (Drop • Cover • Hold On). Jauhi kaca, lemari tinggi, bangunan retak, dan tiang listrik."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFFECACA),
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.38f),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (alert.isTsunamiAlert) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "WILAYAH TERDAMPAK PRIORITAS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7DD3FC)
                        )
                        Text(
                            text = alert.tsunamiZoneLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Terhubung detektor gempa: estimasi gelombang tiba 8–20 menit dari sesar lepas pantai.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE0F2FE)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AlertMetric("PGA PUNCAK", "${String.format(Locale.US, "%.3f", alert.peakPgaMps2)} m/s²")
                        AlertMetric("STA / LTA", "${String.format(Locale.US, "%.1f", alert.peakStaLta)}x")
                        AlertMetric("EST. MMI", alert.estimatedMmiRoman)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onStopAlarm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = CrimsonSiren
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("stop_alarm_button")
            ) {
                Text(
                    text = if (alert.isTsunamiAlert) "MATIKAN ALARM TSUNAMI (OFF)" else "MATIKAN ALARM (OFF MANUAL)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            TextButton(
                onClick = onDisableAlarmMode,
                modifier = Modifier.testTag("disable_master_alarm_from_overlay")
            ) {
                Text(
                    text = "Matikan & Set Mode Alarm ke OFF",
                    color = Color.White
                )
            }

            if (!alert.isTestAlarm && !alert.isTsunamiAlert && alert.activeLogId != null) {
                OutlinedButton(
                    onClick = onMarkFalsePositive,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("false_positive_button")
                ) {
                    Text("Tandai Bukan Gempa (False Positive)")
                }
            }
        }
    }
}

@Composable
private fun AlertMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFFCA5A5)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White
        )
    }
}
