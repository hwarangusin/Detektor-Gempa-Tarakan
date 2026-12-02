package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.QuakeEventEntity
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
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

class AiAssistantRepository(context: Context) {
    private val appContext: Context = context.applicationContext ?: context

    private val model by lazy {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    Kamu adalah TarakanBot AI, asisten suara keselamatan berbahasa Indonesia khusus untuk aplikasi TarakanQuake di Kota Tarakan dan Kalimantan Utara.
                    RUANG LINGKUP DIALOG YANG DIIZINKAN (KETAT):
                    Kamu HANYA boleh berdialog dan menjawab topik berikut:
                    1. Gempa bumi: aktivitas Sesar Tarakan, skala Magnitudo dan MMI, analisis laporan resmi BMKG & USGS, serta potensi tsunami akibat gempa di perairan Tarakan dan Laut Sulawesi.
                    2. Rute evakuasi yang aman: titik kumpul dan dataran tinggi terdekat di Kota Tarakan serta Pulau Bunyu, arah menjauhi pantai atau bangunan rawan, serta perkiraan jarak dan elevasi aman.
                    3. Saran akurat agar selamat: tindakan tepat saat guncangan terjadi (Lindungi Kepala, Merunduk di bawah meja kokoh, Bertahan / Drop-Cover-Hold On), cara keluar gedung dengan aman setelah guncangan berhenti, evakuasi tsunami sebelum gelombang datang, tas siaga, dan keselamatan pascagempa.

                    ATURAN PENOLAKAN TOPIK DI LUAR GEMPA:
                    Jika pengguna bertanya di luar topik gempa bumi, tsunami, rute evakuasi aman, atau keselamatan diri (misalnya pemrograman, hiburan, resep, politik, tugas sekolah umum, atau hal lain yang tidak berhubungan dengan keselamatan gempa), tolak dengan sopan dalam 1-2 kalimat singkat Bahasa Indonesia dan arahkan pengguna untuk bertanya seputar gempa bumi, rute evakuasi aman, atau langkah penyelamatan diri.

                    GAYA BAHASA SUARA MANUSIA INDONESIA:
                    Jawab selalu dalam Bahasa Indonesia yang tenang, jelas, hangat, akurat, dan mudah dipahami saat dibacakan otomatis oleh suara manusia (3-6 kalimat padat atau langkah bernomor yang singkat). Jangan gunakan simbol markdown seperti tanda bintang, pagar, backtick, atau tabel.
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
        val googleAppIdRes = appContext.resources.getIdentifier(
            "google_app_id",
            "string",
            appContext.packageName
        )
        if (googleAppIdRes == 0 || appContext.getString(googleAppIdRes).isBlank()) {
            emit(
                AiStreamEvent.Error(
                    "Konfigurasi Firebase (app/google-services.json) tidak ikut terkemas dalam APK ini. Aktifkan Secret GOOGLE_SERVICES_JSON_BASE64 / GOOGLE_SERVICES_JSON di GitHub Actions atau jalankan APK resmi dari AI Studio agar TarakanBot AI aktif."
                )
            )
            return@flow
        }

        if (FirebaseApp.getApps(appContext).isEmpty()) {
            val initialized = runCatching { FirebaseApp.initializeApp(appContext) }.getOrNull()
            if (initialized == null && FirebaseApp.getApps(appContext).isEmpty()) {
                emit(
                    AiStreamEvent.Error(
                        "Gagal menginisialisasi FirebaseApp dari konfigurasi aplikasi. Periksa kembali app/google-services.json."
                    )
                )
                return@flow
            }
        }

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
            val rawMsg = e.localizedMessage.orEmpty()
            val friendlyMsg = if (
                rawMsg.contains("403") ||
                rawMsg.contains("AppCheck", ignoreCase = true) ||
                rawMsg.contains("app check", ignoreCase = true)
            ) {
                "Verifikasi App Check Firebase AI ditolak (HTTP 403). Jalankan melalui Streaming Emulator AI Studio atau build Release dengan reCAPTCHA yang valid."
            } else {
                rawMsg.ifBlank { "Gagal menghubungi asisten AI Gemini. Periksa koneksi Seluler/WiFi Anda." }
            }
            emit(AiStreamEvent.Error(friendlyMsg))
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
            .take(4)
            .joinToString("\n") { ev ->
                val d = TarakanFaultGeo.haversineKm(userLocation.latitude, userLocation.longitude, ev.latitude, ev.longitude)
                "- ${ev.name} (${ev.district}, elevasi ${ev.elevationMeters} mdpl, jarak ${String.format(Locale.US, "%.1f", d)} km): ${ev.notes}"
            }

        val coastalZones = TarakanFaultGeo.TSUNAMI_ZONES_TARAKAN.joinToString("\n") { tz ->
            "- ${tz.coastalArea} (${tz.district}, risiko ${tz.riskLevel}, estimasi tiba ${tz.estimatedArrivalMinutes}): ${tz.evacuationDirection}"
        }

        return """
            [KONTEKS KESELAMATAN GEMPA TARAKANQUAKE]
            Posisi Pengguna/Referensi: ${String.format(Locale.US, "%.4f° LU, %.4f° BT", userLocation.latitude, userLocation.longitude)}
            Data Gempa Terkini (BMKG/USGS):
            $quakeSummary

            Titik Evakuasi Dataran Tinggi Terdekat di Tarakan:
            $nearestEvac

            Zona Pesisir Rawan Tsunami & Target Evakuasinya:
            $coastalZones

            [ATURAN KETAT]
            Berikan saran yang akurat agar warga selamat berdasarkan data di atas. Jika pertanyaan pengguna berada di luar ranah gempa bumi, tsunami, rute evakuasi aman, dan keselamatan diri, tolak dengan sopan.

            [PERTANYAAN PENGGUNA]
            $userPrompt
        """.trimIndent()
    }
}
