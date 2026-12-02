package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.QuakeEventEntity
import com.example.domain.EvacuationZone
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import com.example.ui.AiChatMessage
import com.example.ui.AiUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(
    aiState: AiUiState,
    userLocation: GeoPoint,
    recentQuakes: List<QuakeEventEntity>,
    onSendMessage: (String) -> Unit,
    onQuakeSelect: (QuakeEventEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Chat AI, 1 = Berita Gempa, 2 = Evakuasi Terdekat
    var inputText by remember { mutableStateOf("") }
    var voiceEnabled by remember { mutableStateOf(false) }

    // On-device Android TextToSpeech for speaking AI responses aloud
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idResult = instance?.setLanguage(Locale("id", "ID"))
                if (idResult == TextToSpeech.LANG_MISSING_DATA || idResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale.US)
                }
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val sortedEvacuationZones = remember(userLocation) {
        TarakanFaultGeo.EVACUATION_ZONES_TARAKAN.map { zone ->
            val dist = TarakanFaultGeo.haversineKm(
                userLocation.latitude,
                userLocation.longitude,
                zone.latitude,
                zone.longitude
            )
            zone to dist
        }.sortedBy { it.second }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(aiState.messages.size, aiState.streamingText) {
        if (selectedTab == 0 && aiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(aiState.messages.size)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header Robot Assistant
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SignalCyan.copy(alpha = 0.16f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SmartToy,
                                contentDescription = "Ikon Robot Asisten AI",
                                tint = SignalCyan
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "TarakanBot AI • Jarvis & Gempa",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Panduan Python Jarvis (pyttsx3/Medium), Berita Gempa & Evakuasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        voiceEnabled = !voiceEnabled
                        if (!voiceEnabled) tts.stop()
                    },
                    modifier = Modifier.testTag("ai_tts_toggle")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = "Aktifkan suara jawaban AI",
                        tint = if (voiceEnabled) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_ai_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup asisten AI"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 3 Mode Chips: Chat AI | Berita Gempa | Evakuasi Terdekat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    leadingIcon = { Icon(Icons.Filled.SmartToy, null, Modifier.size(16.dp)) },
                    label = { Text("Tanya AI & Jarvis") },
                    modifier = Modifier.testTag("ai_tab_chat")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Filled.Newspaper, null, Modifier.size(16.dp)) },
                    label = { Text("Berita Gempa (${recentQuakes.size})") },
                    modifier = Modifier.testTag("ai_tab_news")
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    leadingIcon = { Icon(Icons.Filled.LocationOn, null, Modifier.size(16.dp)) },
                    label = { Text("Evakuasi Terdekat") },
                    modifier = Modifier.testTag("ai_tab_evacuation")
                )
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            when (selectedTab) {
                0 -> {
                    // Quick Prompt Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onSendMessage("Berikan panduan lengkap membuat Jarvis dengan Python di Medium menggunakan pyttsx3 untuk mengubah teks menjadi suara manusia serta peningkatan ke API tingkat lanjut.")
                            },
                            label = { Text("Panduan Jarvis Python (pyttsx3)") },
                            modifier = Modifier.testTag("prompt_jarvis_pyttsx3")
                        )
                        AssistChip(
                            onClick = {
                                onSendMessage("Ringkas berita gempa terkini dari BMKG/USGS dan jelaskan apakah berdampak pada Sesar Tarakan atau tsunami.")
                            },
                            label = { Text("Ringkas Berita Gempa") },
                            modifier = Modifier.testTag("prompt_quake_news")
                        )
                        AssistChip(
                            onClick = {
                                onSendMessage("Sebutkan wilayah evakuasi terdekat dan rute aman dari posisi saya di Tarakan saat ini.")
                            },
                            label = { Text("Rute Evakuasi Terdekat") },
                            modifier = Modifier.testTag("prompt_evac_route")
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    // Messages List
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(aiState.messages, key = { it.id }) { msg ->
                            ChatBubble(
                                message = msg,
                                onSpeak = {
                                    tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                                }
                            )
                        }

                        if (aiState.isLoading || !aiState.streamingText.isNullOrBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (aiState.streamingText.isNullOrBlank()) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = "TarakanBot sedang menyusun jawaban...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Text(
                                                text = aiState.streamingText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!aiState.errorMessage.isNullOrBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CrimsonSiren.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, CrimsonSiren.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Error AI: ${aiState.errorMessage}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CrimsonSiren,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Auto speak completed reply if voiceEnabled
                    LaunchedEffect(aiState.messages.size) {
                        if (voiceEnabled) {
                            val last = aiState.messages.lastOrNull()
                            if (last != null && !last.isUser) {
                                tts.speak(last.text.take(600), TextToSpeech.QUEUE_FLUSH, null, last.id)
                            }
                        }
                    }

                    // Input Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Tanya Jarvis Python, pyttsx3, atau gempa...") },
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_prompt_input")
                        )
                        IconButton(
                            onClick = {
                                val trimmed = inputText.trim()
                                if (trimmed.isNotEmpty() && !aiState.isLoading) {
                                    onSendMessage(trimmed)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !aiState.isLoading,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Kirim pertanyaan ke AI",
                                tint = SignalCyan
                            )
                        }
                    }
                }

                1 -> {
                    // Berita Gempa Terkini Tab
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    selectedTab = 0
                                    onSendMessage("Buatkan ringkasan berita gempa terbaru hari ini dari BMKG dan USGS, serta analisis risikonya bagi masyarakat Tarakan & Kalimantan Utara.")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_analyze_news_button")
                            ) {
                                Icon(Icons.Filled.SmartToy, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Minta AI Analisis Berita Gempa Terkini")
                            }
                        }

                        if (recentQuakes.isEmpty()) {
                            item {
                                Text(
                                    text = "Belum ada berita gempa termuat. Segarkan tab Info Gempa untuk menarik feed terbaru BMKG & USGS.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            items(recentQuakes.take(12), key = { it.id }) { q ->
                                Card(
                                    onClick = { onQuakeSelect(q) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${q.source} • M ${String.format(Locale.US, "%.1f", q.magnitude)}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (q.magnitude >= 5.0) CrimsonSiren else AmberAlert
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.0f", q.distanceToTarakanKm)} km dari Tarakan",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SignalCyan
                                            )
                                        }
                                        Text(
                                            text = q.region,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${formatWitaTime(q.occurredAtMillis)} • Kedalaman ${String.format(Locale.US, "%.0f", q.depthKm)} km",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Wilayah Evakuasi Terdekat Tab
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        item {
                            Text(
                                text = "Titik Evakuasi & Dataran Tinggi Terdekat di Tarakan (diurutkan dari posisi Anda):",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(sortedEvacuationZones, key = { it.first.id }) { (zone, distKm) ->
                            EvacuationZoneCard(
                                zone = zone,
                                distanceKm = distKm,
                                onOpenMap = {
                                    val uri = Uri.parse(
                                        "geo:${zone.latitude},${zone.longitude}?q=${zone.latitude},${zone.longitude}(${Uri.encode(zone.name)})"
                                    )
                                    val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                                    runCatching { context.startActivity(mapIntent) }
                                },
                                onAskAiRoute = {
                                    selectedTab = 0
                                    onSendMessage("Berikan panduan rute dan persiapan evakuasi menuju ${zone.name} (${zone.district}, jarak ${String.format(Locale.US, "%.1f", distKm)} km) saat gempa atau tsunami di Tarakan.")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: AiChatMessage,
    onSpeak: () -> Unit
) {
    val align = if (message.isUser) Alignment.End else Alignment.Start
    val bgColor = if (message.isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            modifier = Modifier.fillMaxWidth(0.94f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (message.isUser) "Anda" else "TarakanBot AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isUser) SignalCyan else SafeEmerald
                    )
                    if (!message.isUser) {
                        IconButton(
                            onClick = onSpeak,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VolumeUp,
                                contentDescription = "Bacakan jawaban AI",
                                tint = SignalCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun EvacuationZoneCard(
    zone: EvacuationZone,
    distanceKm: Double,
    onOpenMap: () -> Unit,
    onAskAiRoute: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = zone.district,
                    style = MaterialTheme.typography.labelSmall,
                    color = SafeEmerald
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SignalCyan.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", distanceKm)} km • ${zone.elevationMeters} mdpl",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = zone.name,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = zone.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenMap,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Directions, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buka Peta")
                }
                OutlinedButton(
                    onClick = onAskAiRoute,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.SmartToy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Panduan AI")
                }
            }
        }
    }
}
