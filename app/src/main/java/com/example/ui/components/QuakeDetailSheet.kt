package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.QuakeEventEntity
import com.example.domain.TarakanFaultGeo
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuakeDetailSheet(
    quake: QuakeEventEntity,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val magColor = when {
        quake.magnitude >= 5.0 -> CrimsonSiren
        quake.magnitude >= 3.8 -> AmberAlert
        else -> SignalCyan
    }
    val spGapSec = TarakanFaultGeo.estimateSPWaveGapSeconds(quake.distanceToTarakanKm)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = magColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "M ${String.format(Locale.US, "%.1f", quake.magnitude)}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = magColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = quake.source,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (quake.isTarakanZone) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmberAlert.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "ZONA TARAKAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberAlert,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = quake.region,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailRow("Waktu Kejadian (WITA)", formatWitaTime(quake.occurredAtMillis))
            DetailRow("Koordinat Episenter", String.format(Locale.US, "%.3f° LU, %.3f° BT", quake.latitude, quake.longitude))
            DetailRow("Kedalaman Hiposenter", "${String.format(Locale.US, "%.1f", quake.depthKm)} km")
            DetailRow("Jarak ke Tarakan", "${String.format(Locale.US, "%.1f", quake.distanceToTarakanKm)} km")
            DetailRow("Jarak ke Sesar Tarakan", "${String.format(Locale.US, "%.1f", quake.distanceToFaultKm)} km")
            DetailRow("Estimasi Jeda Gelombang S–P", "${String.format(Locale.US, "%.1f", spGapSec)} detik")
            DetailRow("Potensi Tsunami", quake.tsunamiPotential)

            if (quake.feltReport.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(
                            text = "Intensitas Dirasakan (MMI)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = quake.feltReport,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!quake.shakemapUrl.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Peta Guncangan Resmi BMKG (ShakeMap)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        AsyncImage(
                            model = quake.shakemapUrl,
                            contentDescription = "Peta guncangan ShakeMap BMKG",
                            modifier = Modifier.fillMaxWidth().height(210.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            Text(
                text = "Sumber Data: ${quake.source} (BMKG & USGS Open Data)",
                style = MaterialTheme.typography.labelSmall,
                color = SafeEmerald
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

fun formatWitaTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm:ss 'WITA'", Locale("id", "ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Makassar")
    }
    return sdf.format(Date(millis))
}
