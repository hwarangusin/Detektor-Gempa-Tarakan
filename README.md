# TarakanQuake — Detektor Gempa & Monitor Sesar Tarakan

Repositori resmi: [`hwarangusin/Detektor-Gempa-Tarakan`](https://github.com/hwarangusin/Detektor-Gempa-Tarakan)

**Creator by @Cikgu Wawan Budiyatno.SP,d.Gr • Design 2027**  
*Aplikasi ini sepenuhnya gratis untuk masyarakat Tarakan – Kalimantan Utara sebagai sarana kewaspadaan dini gempa bumi, tsunami, dan edukasi Sesar Tarakan.*

---

## Fitur Utama

1. **Seismograf Tri-Aksial Sensitif (Algoritma STA/LTA)**
   - Menggunakan akselerometer linear & *high-pass filter* untuk mendeteksi getaran halus kerak dangkal khas **Sesar Tarakan**, lengkap dengan kalibrasi permukaan 3 detik, perhitungan PGA (`m/s²`), rasio `STA/LTA`, estimasi skala **MMI**, dan log kejadian offline (Room).
2. **Slot Alarm Khusus Tsunami Pesisir Tarakan**
   - Pemantauan wilayah terdampak pesisir (*Pantai Amal, Lingkas Ujung, Selumit Pantai, Juata Laut, dan Pulau Bunyu*), estimasi waktu tiba gelombang, dan sirene peringatan tsunami khusus disertai strobo senter & getar SOS.
3. **Radar Zona Sesar Tarakan & Model Seismologi 3D Hiposentrum–Episentrum**
   - Peta interaktif segmen **Sesar Tarakan** (Pulau Tarakan, Pulau Bunyu, Laut Sulawesi) serta visualisasi blok kerak bumi **3D** yang dapat diputar untuk memahami titik **Hiposentrum** (kedalaman fokus) dan **Episentrum** (proyeksi permukaan).
4. **Integrasi Data Resmi BMKG & USGS (Waktu WITA)**
   - Menampilkan gempa terbaru (`autogempa`, `gempadirasakan`, `gempaterkini`) beserta *ShakeMap* BMKG dan gempa mikro radius Tarakan dari USGS GeoJSON API.
5. **TarakanBot AI (Suara Manusia Indonesia)**
   - Asisten suara AI berbasis Gemini (Firebase AI Logic + App Check) dengan pelafalan **Suara Manusia Indonesia**, akses cepat ke **Info BMKG/USGS Terkini**, dan panduan **Wilayah Evakuasi Terdekat di Tarakan**.

## Build APK Otomatis (GitHub Actions)
Repositori ini dilengkapi workflow `.github/workflows/android-apk.yml` yang otomatis menjalankan unit test dan membangun `TarakanQuake-debug.apk` setiap kali ada *push* ke `main`/`master` atau *tag* rilis (`v*`). Unduh APK langsung dari tab **Actions → TarakanQuake-APK** atau menu **Releases**.

> **Catatan Firebase AI (TarakanBot AI):** Jika `app/google-services.json` tidak ikut terunggah ke GitHub, tambahkan **GitHub Repository Secret** bernama `GOOGLE_SERVICES_JSON_BASE64` (atau `GOOGLE_SERVICES_JSON`) di **Settings → Secrets and variables → Actions** agar workflow otomatis menyertakan konfigurasi Firebase saat membangun APK.

## Sumber Data Resmi
- **BMKG** (Badan Meteorologi, Klimatologi, dan Geofisika) — Data Terbuka TEWS
- **USGS** Earthquake Hazards Program (GeoJSON API)
