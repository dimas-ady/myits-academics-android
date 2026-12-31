# myITS Academics Companion (`mia`)

Aplikasi pendamping akademik Android native (**Kotlin + Jetpack Compose + Material 3 Expressive**) untuk mahasiswa Institut Teknologi Sepuluh Nopember (ITS) yang terhubung langsung ke `https://mia.its.ac.id/api` tanpa server backend perantara.

> **Status:** v1 (Read-Only, Role Mahasiswa `mhs`) — Seluruh layar utama telah dibangun, diuji unit test (**31/31 lulus**), dan diverifikasi langsung dengan akun mahasiswa nyata di emulator Android.

---

## Fitur Utama

- **Beranda Akademik (`HomeScreen`)**
  - Hero card **IPK Kumulatif**, **SKS Lulus / Tempuh**, status akademik, dan minggu perkuliahan aktif (`minggu_ke`).
  - Jadwal hari ini dan mingguan (`AnimatedContent`) yang otomatis mendeteksi **masa libur / di luar masa perkuliahan** berdasarkan `minggu_ke` dan rentang `tanggal_mulai`–`tanggal_selesai` semester aktif.
  - Tetap dapat dibaca saat offline menggunakan cache lokal Room.
- **Nilai & Transkrip (`TranscriptScreen`)**
  - Ringkasan IPK resmi transkrip, progress bar kelulusan SKS, dan rincian `tahap_kuliah`.
  - Grafik **Estimasi IPS (berdasarkan transkrip)** yang dihitung lokal dari `sum(sxn) / sum(sks)` untuk mata kuliah bernilai valid.
  - Pencarian mata kuliah/kode MK serta filter per semester dan per nilai huruf.
  - Pengecekan nilai otomatis di latar belakang (`WorkManager` + `GradeCheckWorker`, OkHttp-only tanpa WebView) dengan notifikasi lokal yang langsung membuka tab **Nilai** saat diketuk.
- **Presensi & Riwayat Tatap Muka (`AttendanceListScreen`, `ClassDetailScreen`)**
  - Daftar kelas aktif beserta jumlah pertemuan terisi dan indikator PJJ.
  - Ringkasan kehadiran dengan **animated circular progress ring** (`Hadir`, `Izin/Sakit`, `Alpa/Lain`).
  - Kartu pertemuan yang dapat diperluas (*expandable*) untuk melihat detail lengkap: status sesi, kehadiran, tipe TM, metode presensi, waktu tercatat, jam jadwal & pelaksanaan, ruangan, dosen, koordinat, dan detail izin.
- **Profil, Biodata PDDIKTI, Riwayat Cuti & Pengaturan**
  - Profil akademik lengkap (program studi, fakultas, dosen wali, jalur masuk, sisa masa studi, beasiswa).
  - Biodata PDDIKTI dengan **NIK disamarkan secara default** dan tombol intip sementara.
  - Riwayat cuti akademik terpaginasi (`links.next`).
  - Pengaturan notifikasi nilai (interval: **15 mnt** [minimum WorkManager], **30 mnt** [default], **1 jam**, **3 jam**, **6 jam**, **12 jam**, **24 jam**), tema (Sistem / Terang / Gelap), warna dinamis (Material You opsional; default **ITS Navy + Gold**), dan Logout bersih.

---

## Arsitektur & Teknologi

| Lapisan | Teknologi |
|---|---|
| Bahasa & UI | Kotlin 2.x, Jetpack Compose, **Material 3 Expressive**, **Plus Jakarta Sans** (bundel lokal di `res/font/`) |
| Arsitektur | Single-module (`:app`), package-by-feature, MVVM + UDF, Room sebagai *Single Source of Truth* |
| DI & Background | Hilt, Hilt-Work, WorkManager (`GradeCheckWorker` OkHttp-only) |
| Jaringan & JSON | OkHttp 4, Retrofit 2, Kotlinx Serialization (lenient JSON), Coil 3 |
| Keamanan & Storage | Google Tink (`tink-android`) + Android Keystore untuk cookie terenkripsi, DataStore Preferences, Room + KSP |
| Pengujian | JUnit 4, Coroutines Test, MockWebServer, Room Testing, Work Testing, Robolectric |

### Struktur Proyek

```text
app/src/main/java/id/its/mia/
├── core/
│   ├── database/        # MiaDatabase, entities, DAOs, LocalDataCleaner
│   ├── designsystem/    # Color (ITS Navy/Gold), Type (Plus Jakarta Sans), Shape, Theme, Components
│   ├── network/         # MiaApiService, DTOs, EncryptedCookieStore, Interceptors, SessionCoordinator
│   └── preferences/     # UserPreferencesRepository (DataStore)
├── feature/
│   ├── auth/            # SsoLoginScreen (WebView SSO + BackHandler), ForegroundSilentRefreshHost, AuthRepository
│   ├── home/            # HomeScreen, HomeViewModel, HomeRepository, ScheduleMapper
│   ├── transcript/      # TranscriptScreen, TranscriptCalculator, GradeDiffEngine, GradeCheckWorker, Notifier
│   ├── attendance/      # AttendanceListScreen, ClassDetailScreen, AttendanceCalculator, AttendanceRepository
│   └── profile/         # ProfileScreen, BiodataScreen, CutiHistoryScreen, SettingsScreen, ProfileRepository
├── navigation/          # MiaDestinations, MiaNavHost (4-tab expressive NavigationBar)
├── MainActivity.kt
└── MiaApplication.kt
```

---

## Keamanan & Privasi

- **Zero Backend:** Seluruh permintaan langsung dari perangkat ke `https://mia.its.ac.id/api`.
- **Tanpa Penyimpanan Kredensial:** Login dilakukan melalui WebView **myITS SSO** resmi. Aplikasi tidak pernah meminta atau menyimpan username/password.
- **Penyimpanan Cookie Terenkripsi:** Cookie `myits_academics_session` (dan `CSRF-TOKEN` secara pasif) disimpan terenkripsi dengan Google Tink + Android Keystore. Cookie di WebView `CookieManager` segera dibersihkan setelah diekstrak.
- **Boundary Latar Belakang:** `GradeCheckWorker` tidak pernah membuat `WebView`; jika sesi habis, status sesi ditandai `EXPIRED` secara senyap tanpa spam notifikasi.
- **Logout Bersih:** Menghapus cookie terenkripsi, `CookieManager`, seluruh tabel Room, dan membatalkan jadwal WorkManager.
- **Backup Dimatikan:** `android:allowBackup="false"` dan aturan eksklusi di `res/xml/data_extraction_rules.xml`.
- **Logging Debug Aman:** `HttpLoggingInterceptor` hanya aktif pada `BuildConfig.DEBUG` dengan header `Cookie`, `Set-Cookie`, dan `X-CSRF-TOKEN` di-redact.

---

## Build, Run & Test

### Prasyarat
- Android Studio (disarankan menggunakan JDK bawaan Android Studio / JDK 17)
- Android SDK (`minSdk = 26`, `targetSdk = 35`)
- Perangkat Android fisik atau Emulator (mis. `Medium_Phone`)

### Menjalankan Unit Test & Build

```bash
# Jalankan seluruh unit test (31 test)
./gradlew :app:testDebugUnitTest

# Build APK debug
./gradlew :app:assembleDebug

# Install & jalankan di perangkat/emulator yang tersambung
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n id.its.mia/.MainActivity
```

> **Catatan `JAVA_HOME`:** Jika terminal memakai JDK/JRE yang tidak memiliki `javac` (mis. `/usr/lib/jvm/java-25-openjdk` pada beberapa instalasi Linux), jalankan build melalui Android Studio atau arahkan `JAVA_HOME` ke JDK 17 / JBR bawaan Android Studio sebelum menjalankan `./gradlew`.

---

## Dokumentasi Terkait

- [docs/API_NOTES.md](docs/API_NOTES.md) — Temuan skema JSON asli dari server `mia.its.ac.id`, penanganan status HTTP, dan catatan *partial sync*.
- [docs/superpowers/specs/2026-12-31-myits-academics-android-design.md](docs/superpowers/specs/2026-12-31-myits-academics-android-design.md) — Dokumen desain arsitektur v1 dan cakupan Fase 6 (*self-presensi*).
- [docs/superpowers/plans/2026-12-31-myits-academics-android.md](docs/superpowers/plans/2026-12-31-myits-academics-android.md) — Rencana implementasi bertahap v1 (Fase 1–5).

---

## Roadmap Berikutnya

- **Kesiapan Rilis Publik:** Aktifkan R8 (`isMinifyEnabled = true`), lengkapi `app/proguard-rules.pro` (Kotlinx Serialization, Retrofit, OkHttp, Tink, Room), dan konfigurasi *release signing*.
- **Pengujian UI Otomatis:** Tambahkan instrumented tests di `app/src/androidTest`.
- **Fase 6 (Self-Presensi):** *Live spike* untuk memverifikasi metode HTTP, payload (kode presensi/GPS), dan header `X-CSRF-TOKEN` pada `/api/presensi/tm/{id}/mahasiswa/self`.
