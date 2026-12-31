# myITS Academics Companion (`mia`)

Aplikasi pendamping akademik Android native (**Kotlin + Jetpack Compose + Material 3 Expressive**) untuk mahasiswa Institut Teknologi Sepuluh Nopember (ITS) yang terhubung langsung ke `https://mia.its.ac.id/api` tanpa server backend perantara.

> **Disclaimer:** Proyek ini bersifat **tidak resmi** (independen) dan tidak berafiliasi dengan Institut Teknologi Sepuluh Nopember (ITS). Seluruh autentikasi dilakukan langsung melalui halaman resmi **myITS SSO**.

---

## Fitur Utama

- **Beranda Akademik**
  - Ringkasan **IPK Kumulatif**, **SKS Lulus / Tempuh**, status akademik, dan minggu perkuliahan aktif (`minggu_ke`).
  - Jadwal hari ini dan mingguan yang otomatis mendeteksi **masa libur / di luar masa perkuliahan** berdasarkan `minggu_ke` dan rentang tanggal semester aktif.
  - Tombol cepat mode terang/gelap langsung dari bilah atas.
  - Tetap dapat dibaca saat offline menggunakan cache lokal terenkripsi.
- **Nilai & Transkrip**
  - Ringkasan IPK resmi transkrip, progres kelulusan SKS, dan rincian tahap kuliah.
  - Grafik **Estimasi IPS** yang dihitung lokal dari nilai transkrip yang valid.
  - Pencarian mata kuliah/kode MK serta filter berdasarkan semester dan nilai huruf.
  - Pengecekan nilai otomatis di latar belakang (`WorkManager`, OkHttp-only tanpa WebView) dengan notifikasi privat yang langsung membuka tab **Nilai** saat diketuk.
- **Presensi & Riwayat Tatap Muka**
  - Daftar kelas aktif beserta jumlah pertemuan terisi dan indikator PJJ.
  - Ringkasan kehadiran dengan indikator progres animasi (`Hadir`, `Izin/Sakit`, `Alpa/Lain`).
  - Kartu pertemuan yang dapat diperluas (*expandable*) untuk melihat:
    - Status sesi, jenis kehadiran, tipe tatap muka, metode presensi, waktu tercatat, ruangan, dan dosen pengajar.
    - Pratinjau lokasi **OpenStreetMap** (saat koordinat tersedia) dengan tombol **Buka Peta** ke aplikasi peta eksternal.
    - Informasi pencatat presensi (`pencatat`, perangkat, IP, dan pihak yang menyetujui bila tersedia).
- **Profil, Biodata PDDIKTI, Riwayat Cuti & Pengaturan**
  - Informasi akademik lengkap (program studi, fakultas, dosen wali, jalur masuk, sisa masa studi).
  - Biodata PDDIKTI dengan **NIK disamarkan secara default** dan tombol intip sementara.
  - Riwayat cuti akademik terpaginasi.
  - Pengaturan:
    - Interval cek nilai otomatis: **15 mnt** (minimum WorkManager), **30 mnt** (default), **1 jam**, **3 jam**, **6 jam**, **12 jam**, atau **24 jam**.
    - Tema (**Sistem** / **Terang** / **Gelap**), tombol cepat mode gelap, dan opsi warna dinamis (Material You; default **ITS Navy + Slate Cyan**).
    - **Lindungi layar** (`FLAG_SECURE`) aktif secara default untuk mencegah screenshot dan pratinjau di layar *recents*.
    - Logout bersih.

---

## Arsitektur & Teknologi

| Lapisan | Teknologi |
|---|---|
| Bahasa & UI | Kotlin 2.x, Jetpack Compose, Material 3 Expressive, **Plus Jakarta Sans** (lokal di `res/font/`) |
| Arsitektur | Single-module (`:app`), *package-by-feature*, MVVM + UDF, Room sebagai *Single Source of Truth* |
| DI & Background | Hilt, Hilt-Work, WorkManager (`GradeCheckWorker`, OkHttp-only) |
| Jaringan & JSON | OkHttp 4, Retrofit 2, Kotlinx Serialization (lenient JSON), Coil 3 |
| Keamanan & Storage | **SQLCipher** (database terenkripsi), **Google Tink** + Android Keystore (cookie & passphrase DB), DataStore Preferences |
| Pengujian | JUnit 4, Coroutines Test, MockWebServer, Room Testing, Work Testing, Robolectric |

### Struktur Proyek

```text
app/src/main/java/id/its/mia/
├── core/
│   ├── database/        # MiaDatabase (SQLCipher), DatabaseKeyProvider, entities, DAOs, LocalDataCleaner
│   ├── designsystem/    # Color (ITS Navy & Slate Cyan), Type (Plus Jakarta Sans), Shape, Theme, Components
│   ├── network/         # MiaApiService, DTOs, EncryptedCookieStore, Interceptors, SessionCoordinator
│   └── preferences/     # UserPreferencesRepository (DataStore)
├── feature/
│   ├── auth/            # SsoLoginScreen, WebViewSecurity, ForegroundSilentRefreshHost, AuthRepository
│   ├── home/            # HomeScreen, HomeViewModel, HomeRepository, ScheduleMapper
│   ├── transcript/      # TranscriptScreen, TranscriptCalculator, GradeDiffEngine, GradeCheckWorker, Notifier
│   ├── attendance/      # AttendanceListScreen, ClassDetailScreen, AttendanceMapCard, AttendanceCalculator, Repository
│   └── profile/         # ProfileScreen, BiodataScreen, CutiHistoryScreen, SettingsScreen, ProfileRepository
├── navigation/          # MiaDestinations, MiaNavHost (4-tab NavigationBar)
├── MainActivity.kt
└── MiaApplication.kt
```

---

## Keamanan & Privasi

Ringkasan kontrol keamanan utama (detail lengkap di [docs/SECURITY.md](docs/SECURITY.md)):

- **Zero Backend & Tanpa Kredensial:** Permintaan dikirim langsung ke `https://mia.its.ac.id/api`. Login melalui WebView resmi **myITS SSO** dengan allowlist host eksak (`mia.its.ac.id` dan `my.its.ac.id`, HTTPS saja).
- **Penyimpanan Terenkripsi:** Cookie sesi dienkripsi dengan Tink AES-256-GCM (kunci di Android Keystore, TTL lokal maks. 30 hari) dan database Room dienkripsi dengan **SQLCipher**.
- **Transport Aman:** Cleartext dilarang dan pinning SPKI rantai CA diterapkan pada `*.its.ac.id`.
- **Privasi Layar & Notifikasi:** `FLAG_SECURE` aktif secara default; notifikasi nilai memakai `VISIBILITY_PRIVATE` agar detail tidak tampil di *lock screen*.
- **Backup Dinonaktifkan:** Seluruh domain data dikecualikan dari *cloud backup* dan *device transfer*.
- **Logout Bersih:** Menghapus cookie (OkHttp & WebView), `WebStorage`, seluruh tabel database, jadwal WorkManager, notifikasi aktif, dan cache aplikasi.

---

## Build, Run & Test

### Prasyarat
- Android Studio terbaru (disarankan untuk sinkronisasi Gradle & emulator)
- JDK 17+ (konfigurasi Gradle Daemon JVM sudah disertakan di `gradle/gradle-daemon-jvm.properties`)
- Android SDK (`minSdk = 26`, `targetSdk = 35`)
- Perangkat Android fisik atau emulator

### Perintah Umum

```bash
# Jalankan seluruh unit test (35 test)
./gradlew :app:testDebugUnitTest

# Build APK debug
./gradlew :app:assembleDebug

# Build APK release (R8 minify & shrink resources aktif)
./gradlew :app:assembleRelease

# Install & jalankan APK debug di perangkat/emulator
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n id.its.mia/.MainActivity
```

### Signing Release (Opsional)

Release build otomatis menandatangani APK apabila tersedia berkas `keystore.properties` di root proyek (tidak di-commit ke Git) atau variabel lingkungan berikut:

- `storeFile` / `MIA_STORE_FILE`
- `storePassword` / `MIA_STORE_PASSWORD`
- `keyAlias` / `MIA_KEY_ALIAS`
- `keyPassword` / `MIA_KEY_PASSWORD`

---

## Dokumentasi Terkait

- [docs/API_NOTES.md](docs/API_NOTES.md) — Referensi endpoint `GET` yang digunakan, catatan skema respons `mia.its.ac.id`, dan strategi *partial sync*.
- [docs/SECURITY.md](docs/SECURITY.md) — Model ancaman, kontrol keamanan yang diterapkan, batasan yang diketahui, dan cara melaporkan kerentanan.

---

## Rencana Pengembangan

- **Pengujian UI Otomatis:** Menambahkan instrumented Compose UI tests di `app/src/androidTest`.
- **Self-Presensi (Read/Write):** Integrasi endpoint `/api/presensi/tm/{id}/mahasiswa/self` setelah kontrak HTTP, payload, dan penanganan `X-CSRF-TOKEN` diverifikasi.

---

## Lisensi

Proyek ini dirilis di bawah lisensi **GNU General Public License v3.0 (GPL-3.0)**. Lihat berkas [LICENSE](LICENSE) untuk detail lengkap.
