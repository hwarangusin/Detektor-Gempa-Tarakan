package com.example.ui.components

import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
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
    val appContext = remember(context) { context.applicationContext ?: context }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Suara AI Indonesia, 1 = Info BMKG/USGS, 2 = Evakuasi Terdekat
    var inputText by remember { mutableStateOf("") }
    var voiceEnabled by remember { mutableStateOf(true) }
    var isTtsReady by remember { mutableStateOf(false) }
    var voiceStatusLabel by remember { mutableStateOf("Menyiapkan Suara Otomatis...") }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var lastAutoSpokenId by remember { mutableStateOf(aiState.messages.lastOrNull()?.id) }

    // On-device natural Indonesian human-voice TextToSpeech using applicationContext (prevents leaks & races)
    val tts = remember(appContext) {
        val ref = arrayOfNulls<TextToSpeech>(1)
        val engine = TextToSpeech(appContext) { status ->
            val currentTts = ref[0] ?: return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                runCatching {
                    currentTts.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    val primaryId = Locale.forLanguageTag("id-ID")
                    var idResult = currentTts.setLanguage(primaryId)
                    if (idResult == TextToSpeech.LANG_MISSING_DATA || idResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        idResult = currentTts.setLanguage(
                            Locale.Builder().setLanguage("in").setRegion("ID").build()
                        )
                    }

                    val idVoices = runCatching {
                        currentTts.voices.orEmpty().filter { voice ->
                            val lang = voice.locale?.language?.lowercase(Locale.ROOT)
                            lang == "id" || lang == "in"
                        }
                    }.getOrDefault(emptyList())

                    val bestHumanVoice = idVoices
                        .filterNot { it.name.contains("robot", ignoreCase = true) }
                        .sortedWith(
                            compareByDescending<Voice> { it.quality }
                                .thenByDescending { it.locale?.country.equals("ID", ignoreCase = true) }
                                .thenByDescending {
                                    val lower = it.name.lowercase(Locale.ROOT)
                                    lower.contains("network") ||
                                        lower.contains("wavenet") ||
                                        lower.contains("neural") ||
                                        lower.contains("natural")
                                }
                                .thenBy { it.latency }
                        )
                        .firstOrNull()

                    if (bestHumanVoice != null) {
                        currentTts.voice = bestHumanVoice
                    }
                    currentTts.setSpeechRate(0.98f)
                    currentTts.setPitch(1.02f)

                    currentTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            val baseId = utteranceId?.substringBefore("__seg_")
                            mainHandler.post { speakingMessageId = baseId }
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == null) return
                            val baseId = utteranceId.substringBefore("__seg_")
                            val isLast = utteranceId.endsWith("__last") || !utteranceId.contains("__seg_")
                            if (isLast) {
                                mainHandler.post {
                                    if (speakingMessageId == baseId) speakingMessageId = null
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            val baseId = utteranceId?.substringBefore("__seg_")
                            mainHandler.post {
                                if (speakingMessageId == baseId) speakingMessageId = null
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            Log.w("TarakanTts", "TTS utterance error code=$errorCode")
                            val baseId = utteranceId?.substringBefore("__seg_")
                            mainHandler.post {
                                if (speakingMessageId == baseId) speakingMessageId = null
                            }
                        }
                    })

                    mainHandler.post {
                        isTtsReady = true
                        voiceStatusLabel = when {
                            idResult == TextToSpeech.LANG_MISSING_DATA ||
                                idResult == TextToSpeech.LANG_NOT_SUPPORTED -> {
                                "Suara Otomatis (Default Perangkat)"
                            }
                            bestHumanVoice != null && bestHumanVoice.quality >= Voice.QUALITY_HIGH -> {
                                "Suara Otomatis Indonesia (HD)"
                            }
                            else -> "Suara Otomatis Indonesia"
                        }
                    }
                }.onFailure { err ->
                    Log.e("TarakanTts", "Failed configuring Indonesian TTS", err)
                    mainHandler.post {
                        isTtsReady = false
                        voiceStatusLabel = "Suara TTS Gagal Diinisialisasi"
                    }
                }
            } else {
                Log.w("TarakanTts", "TextToSpeech init failed with status=$status")
                mainHandler.post {
                    isTtsReady = false
                    voiceStatusLabel = "Mesin Suara TTS Tidak Tersedia"
                }
            }
        }
        ref[0] = engine
        engine
    }

    val speakIndonesian: (String, String) -> Unit = remember(tts) {
        { messageId, rawText ->
            val cleanText = sanitizeForIndonesianHumanSpeech(rawText)
            if (cleanText.isNotBlank() && isTtsReady) {
                val segments = splitForSmoothSpeech(cleanText)
                val speakParams = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                }
                segments.forEachIndexed { index, chunk ->
                    val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    val suffix = if (index == segments.lastIndex) "__last" else ""
                    val utteranceId = "${messageId}__seg_${index}${suffix}"
                    tts.speak(chunk, queueMode, speakParams, utteranceId)
                }
            }
        }
    }

    // Automatically speak immediately once a Q&A dialog completes without requiring any button tap
    val latestMessage = aiState.messages.lastOrNull()
    LaunchedEffect(latestMessage?.id, isTtsReady, voiceEnabled) {
        if (
            voiceEnabled &&
            isTtsReady &&
            latestMessage != null &&
            !latestMessage.isUser &&
            latestMessage.id != "welcome_tarakanbot" &&
            latestMessage.id != lastAutoSpokenId
        ) {
            lastAutoSpokenId = latestMessage.id
            speakIndonesian(latestMessage.id, latestMessage.text)
        }
    }

    DisposableEffect(tts) {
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
            // Header Asisten Suara AI Indonesia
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
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = "Ikon Suara AI Manusia Indonesia",
                                tint = SignalCyan
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "TarakanBot AI",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = if (voiceEnabled) SafeEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (voiceEnabled) {
                                    "$voiceStatusLabel • Khusus Gempa & Evakuasi"
                                } else {
                                    "Suara dimatikan • Khusus Gempa & Evakuasi"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (voiceEnabled) SafeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = {
                        voiceEnabled = !voiceEnabled
                        if (!voiceEnabled) {
                            tts.stop()
                            speakingMessageId = null
                        }
                    },
                    modifier = Modifier.testTag("ai_tts_toggle")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = if (voiceEnabled) {
                            "Matikan suara manusia Indonesia"
                        } else {
                            "Aktifkan suara manusia Indonesia"
                        },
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

            // 3 Mode Chips: Suara AI Indonesia | Info BMKG/USGS | Evakuasi Terdekat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    leadingIcon = { Icon(Icons.Filled.RecordVoiceOver, null, Modifier.size(16.dp)) },
                    label = { Text("Suara AI Indonesia") },
                    modifier = Modifier.testTag("ai_tab_chat")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Filled.Newspaper, null, Modifier.size(16.dp)) },
                    label = { Text("Info BMKG/USGS (${recentQuakes.size})") },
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
                                onSendMessage("Berikan saran akurat langkah penyelamatan diri yang benar saat gempa bumi terjadi agar selamat di dalam rumah maupun di luar ruangan.")
                            },
                            label = { Text("Cara Selamat Saat Gempa") },
                            modifier = Modifier.testTag("prompt_safety_steps")
                        )
                        AssistChip(
                            onClick = {
                                onSendMessage("Sebutkan rute dan titik evakuasi dataran tinggi yang paling aman dan terdekat dari posisi saya di Tarakan saat ini.")
                            },
                            label = { Text("Rute Evakuasi Aman") },
                            modifier = Modifier.testTag("prompt_evac_route")
                        )
                        AssistChip(
                            onClick = {
                                onSendMessage("Jelaskan laporan gempa bumi terkini BMKG dan USGS di sekitar Sesar Tarakan serta potensi tsunami bagi warga pesisir.")
                            },
                            label = { Text("Kondisi Gempa & Tsunami") },
                            modifier = Modifier.testTag("prompt_bmkg_usgs_info")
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
                            val isSpeakingThis = speakingMessageId == msg.id
                            ChatBubble(
                                message = msg,
                                isSpeaking = isSpeakingThis,
                                onToggleSpeak = {
                                    if (isSpeakingThis) {
                                        tts.stop()
                                        speakingMessageId = null
                                    } else {
                                        speakIndonesian(msg.id, msg.text)
                                    }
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
                                                text = "TarakanBot AI sedang menyiapkan jawaban...",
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
                            placeholder = { Text("Tanya gempa bumi, rute evakuasi aman, atau cara selamat...") },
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
                    // Laporan Terkini BMKG & USGS Tab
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
                                    onSendMessage("Buatkan ringkasan laporan terbaru hari ini dari BMKG dan USGS, serta analisis risikonya bagi masyarakat Tarakan dan Kalimantan Utara.")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_analyze_news_button")
                            ) {
                                Icon(Icons.Filled.RecordVoiceOver, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Minta AI Bacakan Analisis Laporan Terkini")
                            }
                        }

                        if (recentQuakes.isEmpty()) {
                            item {
                                Text(
                                    text = "Belum ada laporan termuat. Segarkan tab Info Gempa untuk menarik feed terbaru BMKG & USGS.",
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
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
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
                        text = if (message.isUser) "Anda" else "TarakanBot AI • Suara Indonesia",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isUser) SignalCyan else SafeEmerald
                    )
                    if (!message.isUser) {
                        IconButton(
                            onClick = onToggleSpeak,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) {
                                    "Hentikan suara AI"
                                } else {
                                    "Bacakan jawaban dengan suara manusia Indonesia"
                                },
                                tint = if (isSpeaking) AmberAlert else SignalCyan,
                                modifier = Modifier.size(18.dp)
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

private fun sanitizeForIndonesianHumanSpeech(raw: String): String {
    return raw
        .replace(Regex("[*`_~#>]+"), " ")
        .replace("•", ", ")
        .replace(Regex("\\bBMKG\\b"), "B M K G")
        .replace(Regex("\\bUSGS\\b"), "U S G S")
        .replace(Regex("\\bWITA\\b"), "WITA")
        .replace(Regex("\\bmdpl\\b", RegexOption.IGNORE_CASE), "meter di atas permukaan laut")
        .replace(Regex("\\bkm\\b", RegexOption.IGNORE_CASE), "kilometer")
        .replace(Regex("\\n+"), ". ")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

private fun splitForSmoothSpeech(text: String, maxChunkChars: Int = 550): List<String> {
    val clipped = text.take(3200)
    if (clipped.length <= maxChunkChars) return listOf(clipped)
    val sentences = clipped.split(Regex("(?<=[.!?])\\s+"))
    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    for (sentence in sentences) {
        if (sentence.isBlank()) continue
        if (current.isNotEmpty() && current.length + sentence.length + 1 > maxChunkChars) {
            chunks += current.toString().trim()
            current.clear()
        }
        if (sentence.length > maxChunkChars) {
            sentence.chunked(maxChunkChars).forEach { part ->
                if (current.isNotEmpty()) {
                    chunks += current.toString().trim()
                    current.clear()
                }
                chunks += part.trim()
            }
        } else {
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }
    }
    if (current.isNotEmpty()) chunks += current.toString().trim()
    return chunks.ifEmpty { listOf(clipped.take(maxChunkChars)) }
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
                    Icon(Icons.Filled.RecordVoiceOver, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Panduan Suara AI")
                }
            }
        }
    }
}
