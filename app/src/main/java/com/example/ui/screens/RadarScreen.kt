package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.QuakeEventEntity
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import com.example.ui.components.Hypocenter3DSection
import com.example.ui.components.TarakanFaultRadarCanvas
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import java.util.Locale

@Composable
fun RadarScreen(
    userLocation: GeoPoint,
    usingLiveLocation: Boolean,
    tarakanQuakes: List<QuakeEventEntity>,
    allQuakes: List<QuakeEventEntity>,
    radiusKm: Double,
    onRefreshLocation: () -> Unit,
    onQuakeClick: (QuakeEventEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showHistorical by remember { mutableStateOf(true) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onRefreshLocation()
        }
    }

    val nearestQuake = tarakanQuakes.minByOrNull { it.distanceToTarakanKm }
        ?: allQuakes.minByOrNull { it.distanceToTarakanKm }
    val faultDistanceKm = TarakanFaultGeo.distanceToTarakanFaultKm(
        userLocation.latitude,
        userLocation.longitude
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Radar Canvas Card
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
                                imageVector = Icons.Filled.Radar,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "RADAR ZONA SESAR TARAKAN",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        FilterChip(
                            selected = showHistorical,
                            onClick = { showHistorical = !showHistorical },
                            label = { Text("Histori Sesar") },
                            modifier = Modifier.testTag("toggle_historical_fault_chip")
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        TarakanFaultRadarCanvas(
                            userPoint = userLocation,
                            liveQuakes = allQuakes,
                            showHistorical = showHistorical,
                            radiusKm = radiusKm,
                            onQuakeTap = onQuakeClick
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LegendDot("Jalur Sesar Tarakan", AmberAlert)
                        LegendDot("Episenter Live", CrimsonSiren)
                        LegendDot("Posisi Anda", SignalCyan)
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (usingLiveLocation) "Lokasi Perangkat Aktif" else "Referensi: Pusat Kota Tarakan",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (usingLiveLocation) SafeEmerald else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Jarak ke garis sesar terdekat: ${String.format(Locale.US, "%.1f", faultDistanceKm)} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            modifier = Modifier.testTag("grant_location_button")
                        ) {
                            Icon(
                                imageVector = if (usingLiveLocation) Icons.Filled.MyLocation else Icons.Filled.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (usingLiveLocation) "Perbarui" else "Lokasi Saya")
                        }
                    }
                }
            }
        }

        // Nearest Quake & S-P Estimation
        if (nearestQuake != null) {
            item {
                val spGap = TarakanFaultGeo.estimateSPWaveGapSeconds(nearestQuake.distanceToTarakanKm)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .clickable { onQuakeClick(nearestQuake) }
                        .testTag("nearest_quake_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "EPISENTER TERDEKAT DARI POSISI ANDA",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan
                        )
                        Text(
                            text = "M ${String.format(Locale.US, "%.1f", nearestQuake.magnitude)} • ${nearestQuake.region}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Jarak ${String.format(Locale.US, "%.1f", nearestQuake.distanceToTarakanKm)} km • Kedalaman ${String.format(Locale.US, "%.0f", nearestQuake.depthKm)} km • Estimasi jeda S–P ${String.format(Locale.US, "%.1f", spGap)} dtk",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Interactive 3D Hypocenter & Epicenter Seismology Slot
        item {
            Hypocenter3DSection(
                selectedOrLatestQuake = nearestQuake,
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Tarakan Fault Geological Profile Card with Generated Art
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_tarakan_fault_art_1796199820447),
                        contentDescription = "Ilustrasi kontur tektonik zona Sesar Tarakan",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Profil Tektonik Sesar Tarakan",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Sesar Tarakan adalah sesar geser aktif (strike-slip) sepanjang >100 km yang melintasi Pulau Tarakan, Pulau Bunyu, hingga Laut Sulawesi dengan hiposenter dangkal (~10 km) dan potensi maksimum M 7,0.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Historical Benchmark Earthquakes on Tarakan Fault
        item {
            Text(
                text = "Referensi Gempa Historis Sesar Tarakan",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            )
        }

        items(TarakanFaultGeo.HISTORICAL_QUAKES, key = { it.id }) { hist ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AmberAlert.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "M ${String.format(Locale.US, "%.1f", hist.magnitude)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = AmberAlert,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${hist.dateLabel} • Kedalaman ${hist.depthKm} km",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = hist.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = color,
            modifier = Modifier.size(9.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
