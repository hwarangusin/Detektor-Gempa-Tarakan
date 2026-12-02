package com.example.data.remote

import android.util.Log
import com.example.data.local.QuakeEventEntity
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.util.Locale

private const val TAG = "AiAssistantRepo"

sealed interface AiStreamEvent {
    data class Streaming(val accumulatedText: String) : AiStreamEvent
    data class Completed(val finalText: String) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

class AiAssistantRepository {
    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    Kamu adalah TarakanBot, asisten AI cerdas dan ramah dalam aplikasi TarakanQuake (Detektor Gempa & Sesar Tarakan).
                    Keahlian utamamu meliputi dua bidang utama:
                    1. Pemrograman AI Asisten Pribadi ("Jarvis") dengan Python (gaya tutorial Medium):
                       - Menjelaskan langkah demi langkah membuat Jarvis menggunakan Python, pustaka pyttsx3 (offline text-to-speech: pyttsx3.init(), getProperty('voices'), setProperty('rate'), say(), runAndWait()), SpeechRecognition, dan struktur loop perintah suara.
                       - Menjelaskan cara meningkatkan suara Jarvis dari pyttsx3 ke API tingkat lanjut (seperti edge-tts, ElevenLabs, OpenAI TTS, atau Gemini API) agar terdengar lebih alami seperti suara manusia, lengkap dengan contoh kode Python yang bersih dan mudah dipraktikkan.
                    2. Informasi Seismologi Sesar Tarakan, Berita Gempa Terkini (BMKG/USGS), Peringatan Tsunami Tarakan, serta Rute Wilayah Evakuasi Terdekat di Kota Tarakan & Pulau Bunyu.
                    Selalu jawab dalam Bahasa Indonesia yang jelas, terstruktur, dan ringkas agar mudah dibaca atau dibacakan lewat TTS. Jika diberikan konteks data gempa real-time atau titik evakuasi terdekat, gunakan data tersebut secara akurat.
                    """.trimIndent()
                )
            }
        )
    }

    fun askStream(
        userPrompt: String,
        userLocation: GeoPoint,
        recentQuakes: List<QuakeEventEntity>
    ): Flow<AiStreamEvent> = flow {
        val contextPrompt = buildContextualPrompt(userPrompt, userLocation, recentQuakes)
        val accumulated = StringBuilder()

        try {
            withTimeout(60_000L) {
                model.generateContentStream(contextPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(AiStreamEvent.Streaming(accumulated.toString()))
                    }
                }
            }
            val result = accumulated.toString().trim()
            if (result.isNotBlank()) {
                emit(AiStreamEvent.Completed(result))
            } else {
                emit(AiStreamEvent.Error("Model AI tidak mengembalikan teks jawaban."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out", e)
            emit(AiStreamEvent.Error("Permintaan AI melebihi batas waktu 60 detik. Periksa koneksi internet Anda dan coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Gagal menghubungi asisten AI Gemini."))
        }
    }

    private fun buildContextualPrompt(
        userPrompt: String,
        userLocation: GeoPoint,
        recentQuakes: List<QuakeEventEntity>
    ): String {
        val quakeSummary = if (recentQuakes.isEmpty()) {
            "Belum ada data gempa terbaru dari cache BMKG/USGS."
        } else {
            recentQuakes.take(5).joinToString("\n") { q ->
                "- [${q.source}] M ${String.format(Locale.US, "%.1f", q.magnitude)} | ${q.region} | Kedalaman ${String.format(Locale.US, "%.0f", q.depthKm)} km | Jarak ${String.format(Locale.US, "%.1f", q.distanceToTarakanKm)} km dari posisi | Tsunami: ${q.tsunamiPotential}"
            }
        }

        val nearestEvac = TarakanFaultGeo.EVACUATION_ZONES_TARAKAN
            .sortedBy { TarakanFaultGeo.haversineKm(userLocation.latitude, userLocation.longitude, it.latitude, it.longitude) }
            .take(3)
            .joinToString("\n") { ev ->
                val d = TarakanFaultGeo.haversineKm(userLocation.latitude, userLocation.longitude, ev.latitude, ev.longitude)
                "- ${ev.name} (${ev.district}, elevasi ${ev.elevationMeters} mdpl, jarak ${String.format(Locale.US, "%.1f", d)} km): ${ev.notes}"
            }

        return """
            [KONTEKS DATA APLIKASI TARAKANQUAKE SAAT INI]
            Posisi Pengguna/Referensi: ${String.format(Locale.US, "%.4f° LU, %.4f° BT", userLocation.latitude, userLocation.longitude)}
            Data Gempa Terkini (BMKG/USGS):
            $quakeSummary

            Titik Evakuasi Terdekat di Tarakan:
            $nearestEvac

            [PERTANYAAN PENGGUNA]
            $userPrompt
        """.trimIndent()
    }
}
