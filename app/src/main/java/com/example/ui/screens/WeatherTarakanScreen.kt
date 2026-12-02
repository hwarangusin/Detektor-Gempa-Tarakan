package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.WeatherUiState
import com.example.data.WindyTarakanLinks
import com.example.data.WindyWeatherLayer
import com.example.data.remote.ConnectionTransport
import com.example.data.remote.NetworkStatusState
import com.example.ui.components.CompactCreatorFooterBadge
import com.example.ui.components.formatWitaTime
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import java.util.Locale

@Composable
fun WeatherTarakanScreen(
    weatherState: WeatherUiState,
    networkStatus: NetworkStatusState = NetworkStatusState(true, ConnectionTransport.WIFI),
    onRefreshWeather: () -> Unit,
    onSelectWindyLayer: (WindyWeatherLayer) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snapshot = weatherState.snapshot
    val embedUrl = remember(weatherState.selectedLayer) {
        WindyTarakanLinks.buildEmbedUrl(weatherState.selectedLayer)
    }
    val directWindyUrl = remember(weatherState.selectedLayer) {
        WindyTarakanLinks.buildDirectWindyUrl(weatherState.selectedLayer)
    }

    val openExternalWindy: () -> Unit = {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(directWindyUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val windValue = snapshot.windSpeedKmh?.let {
        String.format(Locale.US, "%.1f km/jam", it)
    } ?: "--"
    val windSubtitle = buildString {
        append("Arah: ${snapshot.windCardinal}")
        snapshot.windGustsKmh?.let {
            append(" • Hembusan ${String.format(Locale.US, "%.0f", it)} km/j")
        }
    }

    val waveValue = snapshot.waveHeightMeters?.let {
        String.format(Locale.US, "%.2f m", it)
    } ?: "--"
    val waveSubtitle = snapshot.wavePeriodSec?.let {
        "Periode ${String.format(Locale.US, "%.1f", it)} dtk • Pantai Amal & Laut Sulawesi"
    } ?: "Perairan pesisir Tarakan & Laut Sulawesi"

    val rainValue = (snapshot.rainMm ?: snapshot.precipitationMm)?.let {
        String.format(Locale.US, "%.1f mm", it)
    } ?: "--"
    val rainSubtitle = buildString {
        append(snapshot.weatherConditionText)
        snapshot.precipitationMm?.let {
            append(" • Total ${String.format(Locale.US, "%.1f", it)} mm")
        }
    }

    val stormValue = snapshot.stormStatusLabel
    val stormSubtitle = buildString {
        val capeText = snapshot.capeJoulesPerKg?.let {
            "CAPE ${String.format(Locale.US, "%.0f", it)} J/kg"
        } ?: "Pantauan energi badai konvektif"
        append(capeText)
        snapshot.windGustsKmh?.let {
            append(" • Gust ${String.format(Locale.US, "%.0f", it)} km/j")
        }
    }

    val tempValue = snapshot.temperatureC?.let {
        String.format(Locale.US, "%.1f°C", it)
    } ?: "--"
    val tempSubtitle = snapshot.apparentTempC?.let {
        "Terasa seperti ${String.format(Locale.US, "%.1f°C", it)} • Udara Kota Tarakan"
    } ?: "Suhu udara permukaan Kota Tarakan"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Khusus Tarakan + Windy.com Sync
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cloud,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "CUACA & LAUT KHUSUS TARAKAN",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = SafeEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Terkunci: Kota Tarakan (3.31° LU, 117.59° BT) • Windy.com",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SafeEmerald
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onRefreshWeather,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("refresh_weather_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Perbarui data cuaca Tarakan",
                                tint = SignalCyan
                            )
                        }
                    }

                    if (weatherState.isLoading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = SignalCyan
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val netColor = if (networkStatus.isConnected) SafeEmerald else CrimsonSiren
                    val netIcon = when (networkStatus.transport) {
                        ConnectionTransport.CELLULAR -> Icons.Filled.SignalCellularAlt
                        ConnectionTransport.WIFI, ConnectionTransport.OTHER -> Icons.Filled.Wifi
                        ConnectionTransport.OFFLINE -> Icons.Filled.WifiOff
                    }
                    Surface(
                        color = netColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, netColor.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("weather_network_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = netIcon,
                                contentDescription = networkStatus.statusText,
                                tint = netColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${networkStatus.statusText} • Siap Data Seluler & WiFi",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = netColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (weatherState.lastSyncedMillis != null) {
                            "Pembaruan telemetri Tarakan: ${formatWitaTime(weatherState.lastSyncedMillis)} WITA • Ketuk salah satu slot untuk mengganti lapisan peta Windy.com"
                        } else {
                            "Menyinkronkan data angin, gelombang, hujan, badai & suhu khusus wilayah Tarakan..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    weatherState.errorMessage?.let { err ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = CrimsonSiren.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CrimsonSiren.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(onClick = onRefreshWeather) {
                                    Text("Coba Lagi")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5 Slot Cuaca Tarakan (2 + 2 + 1 layout supaya rapi dan mudah dibaca)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WeatherMetricSlotCard(
                        title = "Kecepatan Angin",
                        value = windValue,
                        detail = windSubtitle,
                        icon = Icons.Filled.Air,
                        accent = SignalCyan,
                        windyOverlayTag = "WINDY • WIND",
                        isSelected = weatherState.selectedLayer == WindyWeatherLayer.WIND,
                        onClick = { onSelectWindyLayer(WindyWeatherLayer.WIND) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_slot_wind")
                    )
                    WeatherMetricSlotCard(
                        title = "Tinggi Gelombang",
                        value = waveValue,
                        detail = waveSubtitle,
                        icon = Icons.Filled.Waves,
                        accent = Color(0xFF38BDF8),
                        windyOverlayTag = "WINDY • WAVES",
                        isSelected = weatherState.selectedLayer == WindyWeatherLayer.WAVES,
                        onClick = { onSelectWindyLayer(WindyWeatherLayer.WAVES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_slot_waves")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WeatherMetricSlotCard(
                        title = "Hujan",
                        value = rainValue,
                        detail = rainSubtitle,
                        icon = Icons.Filled.WaterDrop,
                        accent = SafeEmerald,
                        windyOverlayTag = "WINDY • RAIN",
                        isSelected = weatherState.selectedLayer == WindyWeatherLayer.RAIN,
                        onClick = { onSelectWindyLayer(WindyWeatherLayer.RAIN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_slot_rain")
                    )
                    WeatherMetricSlotCard(
                        title = "Badai & Petir",
                        value = stormValue,
                        detail = stormSubtitle,
                        icon = Icons.Filled.Thunderstorm,
                        accent = if (stormValue.contains("WASPADA") || stormValue.contains("POTENSI")) {
                            CrimsonSiren
                        } else {
                            AmberAlert
                        },
                        windyOverlayTag = "WINDY • THUNDER",
                        isSelected = weatherState.selectedLayer == WindyWeatherLayer.STORM,
                        onClick = { onSelectWindyLayer(WindyWeatherLayer.STORM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_slot_thunder")
                    )
                }

                WeatherMetricSlotCard(
                    title = "Suhu Panas Tarakan",
                    value = tempValue,
                    detail = tempSubtitle,
                    icon = Icons.Filled.Thermostat,
                    accent = if ((snapshot.temperatureC ?: 0.0) >= 33.0) CrimsonSiren else AmberAlert,
                    windyOverlayTag = "WINDY • TEMP",
                    isSelected = weatherState.selectedLayer == WindyWeatherLayer.TEMP,
                    onClick = { onSelectWindyLayer(WindyWeatherLayer.TEMP) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_slot_temp")
                )
            }
        }

        // Peta Live Windy.com Terintegrasi Khusus Tarakan
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "PETA LIVE WINDY.COM • WILAYAH TARAKAN",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SignalCyan
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Layer aktif: ${weatherState.selectedLayer.label} — ${weatherState.selectedLayer.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WindyWeatherLayer.entries.forEach { layer ->
                            val selected = weatherState.selectedLayer == layer
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectWindyLayer(layer) },
                                label = { Text(layer.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SignalCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = SignalCyan
                                ),
                                modifier = Modifier.testTag("windy_layer_${layer.windyOverlay}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f)),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        WindyTarakanWebView(
                            url = embedUrl,
                            isOnline = networkStatus.isConnected,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = openExternalWindy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = Color(0xFF06131D)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_windy_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buka Peta Penuh di Windy.com (Tarakan)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Atribusi sumber data cuaca Tarakan + Pembuat
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Telemetri Cuaca & Laut: Open-Meteo Tarakan • Radar Visual: Windy.com (3.3133° LU, 117.5915° BT)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CompactCreatorFooterBadge()
            }
        }
    }
}

@Composable
private fun WeatherMetricSlotCard(
    title: String,
    value: String,
    detail: String,
    icon: ImageVector,
    accent: Color,
    windyOverlayTag: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                accent.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    color = if (isSelected) accent else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isSelected) "AKTIF WINDY" else windyOverlayTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color(0xFF06131D) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun WindyTarakanWebView(
    url: String,
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier.testTag("windy_embedded_webview"),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val target = request?.url ?: return false
                        val host = target.host.orEmpty()
                        return if (host.contains("windy.com")) {
                            false
                        } else {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, target).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                ctx.startActivity(intent)
                            }
                            true
                        }
                    }
                }
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }
                tag = url to isOnline
                loadUrl(url)
            }
        },
        update = { webView ->
            val currentTag = webView.tag as? Pair<*, *>
            val prevUrl = currentTag?.first as? String
            val prevOnline = currentTag?.second as? Boolean
            if (prevUrl != url) {
                webView.tag = url to isOnline
                webView.loadUrl(url)
            } else if (prevOnline == false && isOnline) {
                webView.tag = url to true
                webView.loadUrl(url)
            } else if (prevOnline != isOnline) {
                webView.tag = url to isOnline
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        }
    )
}
