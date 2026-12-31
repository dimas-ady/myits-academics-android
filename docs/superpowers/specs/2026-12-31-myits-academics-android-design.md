# Desain Aplikasi Android Native: myITS Academics Companion (`mia`)

**Tanggal:** 2026-12-31  
**Status:** Siap Ditinjau Pengguna (Lolos Builder Check)  
**Target API:** `https://mia.its.ac.id/api`

---

## 1. Latar Belakang & Tujuan (Intent & The Why)

Mahasiswa ITS saat ini harus berulang kali membuka portal web `https://mia.its.ac.id` melalui browser ponsel untuk mengecek apakah nilai mata kuliah atau IP/IPK sudah keluar, melihat jadwal dan riwayat presensi, serta mengakses informasi akademik lainnya. Pengalaman web di mobile terasa lambat, tidak *offline-friendly*, dan menuntut login berulang kali.

Aplikasi ini dirancang sebagai **pendamping akademik Android native** untuk **mahasiswa ITS secara umum** dengan fokus pada:
1. **Memantau nilai IP/IPK dan mata kuliah tanpa bolak-balik buka web**, melalui cache lokal instan dan pengecekan otomatis di latar belakang dengan notifikasi lokal ketika nilai baru muncul.
2. **Pengalaman "cukup sekali login"** yang aman untuk publik menggunakan WebView SSO resmi ITS + penyimpanan cookie terenkripsi + penyegaran sesi otomatis (*silent refresh*).
3. **Antarmuka native yang ekspresif** menggunakan Jetpack Compose dan Material 3 Expressive agar terasa cepat, hidup, dan modern dibanding membungkus situs web.
4. **Aksi tulis (seperti self-presensi)** ditempatkan di fase terpisah setelah rilis v1 read-only selesai dan bukan prioritas awal, karena membutuhkan verifikasi payload langsung (*live spike*) dan penanganan CSRF.

---

## 2. Goals, Non-Goals, & Anti-Goals

### Goals
- Menampilkan seluruh data akademik read-only mahasiswa dari **10 endpoint `GET` aktif** (dari total 13 endpoint `GET` terverifikasi; 3 lainnya sengaja tidak dipakai pada v1 — lihat Lampiran A) secara rapi, cepat, dan bisa dibaca saat offline.
- Mendeteksi perubahan nilai mata kuliah / IPK secara berkala di latar belakang (WorkManager) dan mengirim notifikasi lokal tanpa memerlukan server backend.
- Menjaga sesi login tetap aktif selama mungkin lewat cookie terenkripsi dan *silent refresh* WebView SSO (saat aplikasi di *foreground*) tanpa pernah menyimpan kata sandi pengguna.
- Menghadirkan UI Android native yang ekspresif (Material 3 Expressive: warna dinamis, tipografi kontras tinggi, bentuk/container ekspresif, transisi berbasis *spring physics*).
- Menyediakan fondasi arsitektur yang bersih (termasuk penangkapan `CSRF-TOKEN` opsional di cookie store) sehingga fitur tulis (self-presensi) dapat ditambahkan di fase lanjutan tanpa merombak inti aplikasi.

### Non-Goals
- **Tidak ada backend / proxy server sendiri.** Seluruh panggilan API dilakukan langsung dari perangkat pengguna ke `https://mia.its.ac.id/api`.
- **Tidak mendukung role selain Mahasiswa (`mhs`)** (dosen, admin, kaprodi, dekan, dll.).
- **Tidak mencakup aksi tulis pada rilis v1** (pengisian FRS, pengisian kuesioner IPD, pengajuan cuti baru, maupun self-presensi).
- **Tidak menyediakan pemilih semester global (*semester switcher*)** karena endpoint utama (`/presensi/dashboard`, `/cuti/keaktifan-mhs`) hanya mengembalikan data semester aktif.
- **Tidak menyimpan username/password myITS** di perangkat maupun di server mana pun.

### Anti-Goals
- **Terasa seperti WebView wrapper:** WebView hanya boleh dipakai untuk alur login SSO (dan *silent refresh* di foreground), bukan untuk merender halaman akademik.
- **Merusak kepercayaan pengguna publik:** Aplikasi tidak boleh menampilkan form login buatan sendiri yang meminta kredensial myITS.
- **Gagal total saat sesi habis atau offline:** Saat offline atau sesi kedaluwarsa, data lokal yang sudah pernah diunduh tetap harus bisa dibaca; pengguna cukup diberi banner non-destruktif untuk login ulang.

---

## 3. Batasan Teknis & Temuan API (Constraints)

### Platform & UI *(Pilihan arsitek)*
- **Bahasa & UI:** Kotlin, Jetpack Compose, **Material 3 Expressive**.
- **SDK:** `minSdk = 26` (Android 8.0, untuk dukungan stabil Android Keystore, Notification Channels, dan WorkManager), `targetSdk` terbaru yang stabil.
- **Distribusi:** Target mahasiswa ITS secara umum (siap untuk rilis APK publik / Play Store).

### Jaringan & Autentikasi (`https://mia.its.ac.id/api`)
- **Mekanisme sesi:** Cookie `myits_academics_session` hasil login SSO browser.
- **Header wajib/disarankan untuk `GET`:**
  - `Cookie: myits_academics_session=<nilai>`
  - `Accept: application/json`
  - `Referer: https://mia.its.ac.id/`
- **Extension point untuk fase lanjutan (tulis):** `EncryptedCookieStore` juga menyimpan cookie `CSRF-TOKEN` jika tersedia agar nanti siap menyisipkan header `X-CSRF-TOKEN`.
- **Format amplop JSON:** `{ "code": Int, "message": String, "data": T, "links"?: { "next": String? }, "meta"?: { "total": Int } }`.
- **Catatan penting dari hasil verifikasi schema:**
  - Gunakan `GET /api/penilaian/transkrip/transkrip-matkul` (bukan `daftar-nilai`) karena hanya endpoint ini yang mengembalikan `ipk` dan `tahap_kuliah[]`.
  - Endpoint `GET /api/jadwal-perkuliahan/mahasiswa` mengembalikan `403` pada role `mhs`; sumber jadwal kelas aktif diambil dari `GET /api/presensi/dashboard` (`minggu_ke` + `kuliah[].jadwal_kuliah[]`).
  - Field numerik seperti `nilai_angka` dan `sxn` bisa muncul sebagai integer maupun desimal (`4` atau `3.5`) di respons live — wajib diparsing sebagai `Double` dengan serializer yang toleran (*lenient*).
  - Banyak field opsional bisa bernilai `null` (`judul_ta`, `beasiswa`, `catatan_biodata`, `jenis_hadir_tm`, `latitude`/`longitude`, `telepon`, dll.) — seluruh DTO wajib *null-safe*.
  - **Membedakan Sesi Habis vs `403` Hak Akses *(Pilihan arsitek)*:** Endpoint yang dilarang untuk role `mhs` mengembalikan JSON `403` (`{ code: 403, data: { error, request_id } }`). Interceptor OkHttp **tidak boleh** menganggap setiap `403` sebagai sesi habis—hanya perlakukan HTTP `401` atau redirect `302` menuju halaman login SSO sebagai indikasi sesi habis (bila ragu, verifikasi dengan `GET /api/auth/user`).

### Keamanan & Privasi *(Pilihan arsitek)*
- Semua cookie sesi dan cookie SSO disimpan **terenkripsi** di `EncryptedCookieStore` (Android Keystore / Tink).
- Setelah cookie diekstrak dari WebView login/refresh ke `EncryptedCookieStore`, **`CookieManager` WebView dibersihkan** agar cookie tidak tertinggal dalam database internal WebView yang tidak terenkripsi; cookie hanya disuntikkan kembali ke `CookieManager` sesaat sebelum *silent refresh* atau login ulang.
- **Penyimpanan data lokal (Room DB):** Menggunakan enkripsi level sistem operasi Android (File-Based Encryption bawaan Android 8+) + `android:allowBackup="false"` + `dataExtractionRules` yang mengecualikan database Room, tanpa SQLCipher agar ukuran APK & kompleksitas tetap ringan. Data sensitif pada Biodata PDDIKTI (seperti NIK) diberi *masking* default di UI dengan tombol tampilkan sementara.
- Tombol **Keluar (Logout)** wajib membersihkan `EncryptedCookieStore`, `CookieManager` WebView, seluruh tabel Room, dan membatalkan jadwal WorkManager.

---

## 4. Pendekatan yang Dipertimbangkan & Keputusan

| Pendekatan | Ringkasan | Trade-off | Status |
|---|---|---|---|
| **1. Offline-First + Background Grade Notifier** | Single-module Gradle (`app`) terstruktur per fitur (`auth`, `home`, `transcript`, `attendance`, `profile`), MVVM/UDF, Room DB sebagai *single source of truth*, WorkManager untuk cek nilai berkala + notifikasi lokal. | Sedikit lebih banyak kode awal (skema Room & worker), tetapi instan saat offline dan langsung menjawab kebutuhan pantau nilai otomatis tanpa server backend. | **Dipilih** |
| **2. Online-First Ringan** | Tanpa Room & tanpa WorkManager; hanya cache ringan di memori/DataStore. | Paling cepat dibangun, tetapi mahasiswa tetap harus membuka aplikasi & refresh manual untuk mengetahui nilai baru. | Ditolak |
| **3. Backend Proxy + Multi-Module Berat** | Server perantara untuk menyimpan sesi/polling + arsitektur banyak module Gradle. | Tidak dapat diterima secara privasi/keamanan (cookie mahasiswa lewat server pihak ketiga) dan overhead build berlebihan untuk tahap awal. | Dieliminasi |

---

## 5. Rancangan Produk & Arsitektur

### 5.1 Alur Autentikasi & Batasan Background Refresh
1. **Login Awal:** Pengguna mengetuk "Masuk dengan myITS SSO" → membuka layar WebView ke `https://mia.its.ac.id`.
2. **Penangkapan Sesi:** Setelah login SSO selesai dan WebView mendarat di `mia.its.ac.id` dengan cookie `myits_academics_session` terdeteksi, aplikasi memverifikasi sesi via `GET /api/auth/user` (`200 OK`, `active_role == "mhs"`), menyimpan seluruh cookie domain `mia.its.ac.id` dan domain SSO ITS (`*.its.ac.id`) ke `EncryptedCookieStore`, membersihkan `CookieManager` WebView, lalu menutup layar login.
3. **Permintaan API Rutin:** OkHttp memakai `CookieJar` kustom berbasis `EncryptedCookieStore` dan menyisipkan header `Accept: application/json` serta `Referer: https://mia.its.ac.id/`.
4. **Silent Refresh (Foreground Only) *(Pilihan arsitek)*:**
   - Saat aplikasi sedang **terbuka di foreground** dan API mendeteksi sesi habis (`401` / redirect SSO), aplikasi menyuntikkan kembali cookie `*.its.ac.id` ke WebView tersembunyi yang terikat ke lifecycle Activity untuk memuat `https://mia.its.ac.id` sekali secara diam-diam.
   - Jika cookie baru didapat → simpan ke `EncryptedCookieStore`, bersihkan `CookieManager`, dan ulangi request otomatis.
   - Jika gagal (SSO ITS juga sudah kedaluwarsa) → tampilkan banner *"Sesi berakhir — Masuk ulang untuk memperbarui data"* sementara cache Room tetap dapat dibaca.
5. **Perilaku di Background (`GradeCheckWorker`) *(Pilihan arsitek)*:**
   - WorkManager **tidak boleh** memunculkan headless WebView di background (rawan crash/diblokir Android).
   - Worker hanya menggunakan OkHttp + `EncryptedCookieStore`. Jika sesi masih valid, worker mengecek nilai seperti biasa. Jika sesi sudah habis (`401`/redirect), worker menandai status sesi sebagai `EXPIRED` di metadata tanpa mengirim notifikasi error berulang, lalu berhenti mencoba sampai pengguna membuka aplikasi kembali.

### 5.2 Struktur Navigasi & Fitur (Rilis v1 Read-Only)
Navigasi utama memakai **4 tab** (`NavigationBar` Material 3 Expressive):

1. **Beranda (`home`)**
   - **Endpoint:** `/api/cuti/keaktifan-mhs`, `/api/frs/mahasiswa/me/informasi-terbaru`, `/api/presensi/dashboard`, `/api/periode-akademik/semester` *(sebagai tabel referensi nama/rentang tanggal semester aktif)*.
   - **Konten:** Hero card ekspresif menampilkan **IPK**, **SKS Lulus/Tempuh**, **Status Aktif**, dan **Minggu Kuliah ke-N**; kartu **Jadwal Hari Ini** + pintasan jadwal mingguan (hari, jam, ruangan); indikator *last synced* dan *pull-to-refresh*.
2. **Nilai & Transkrip (`transcript`)**
   - **Endpoint:** `/api/penilaian/transkrip/transkrip-matkul`, `/api/periode-akademik/semester` *(referensi pengurutan/label semester)*.
   - **Konten:** Ringkasan IPK, breakdown per **Tahap Kuliah** (`tahap_kuliah[]`), **Estimasi IPS per semester** dihitung lokal dari `transkrip[]`, grafik tren IPS antar semester, pencarian & filter mata kuliah (per semester / nilai huruf), serta badge penanda **nilai baru/berubah**.
   - **Aturan Domain Nilai *(Pilihan arsitek)*:**
     - Estimasi IPS per semester dihitung dari `sum(sxn) / sum(sks)` untuk baris mata kuliah dalam `id_smt` yang memiliki nilai huruf/angka valid (`sks > 0` dan `nilai_huruf` bukan kosong/pending seperti `T`/`BL`/`null`), dengan label jelas *"Estimasi IPS (berdasarkan transkrip)"*.
     - Kunci unik baris transkrip di Room memakai kunci komposit `(id_mk, id_smt, kode_mk)` untuk mencegah tabrakan jika mata kuliah diulang di semester berbeda.
     - `GradeCheckWorker` berjalan berkala (default setiap 6 jam saat jaringan tersedia; dapat diatur/dimatikan di Pengaturan) dan membandingkan `(nilai_huruf, nilai_angka)` terhadap snapshot sebelumnya sebelum mengirim notifikasi lokal.
3. **Presensi (`attendance`)**
   - **Endpoint:** `/api/presensi/dashboard`, `/api/presensi/{id_kelas}`, `/api/presensi/{id_kelas}/tm`.
   - **Konten:** Daftar seluruh kelas semester ini (kode MK, nama kelas, bentuk kelas, wajib presensi/PJJ, jadwal). Mengetuk kelas membuka **Detail Kelas & Riwayat Tatap Muka**: daftar dosen pengajar, ringkasan kehadiran, dan daftar pertemuan (`pertemuan_ke`, tanggal, topik kuliah, status hadir, metode/via, jam catat, serta detail izin jika ada).
   - **Aturan Domain Kehadiran *(Pilihan arsitek)*:** Tampilkan rincian jumlah per status secara eksplisit (`Hadir`, `Izin`/`Sakit`, `Alpa`/lainnya) di samping persentase `Hadir / total pertemuan dengan status tercatat`, agar tidak menimbulkan ambiguitas dengan perhitungan portal resmi.
4. **Profil (`profile`)**
   - **Endpoint:** `/api/auth/user`, `/api/cuti/keaktifan-mhs`, `/api/frs/mahasiswa/me/biodata-kementerian`, `/api/cuti/riwayat` *(mendukung paginasi `links.next` / `meta.total`)*.
   - **Konten:** Identitas mahasiswa (foto profil `/auth/user`, nama, NRP, jurusan, fakultas, dosen wali, jalur masuk, sisa masa studi, status beasiswa), sub-halaman **Biodata PDDIKTI** (dengan *masking* default untuk NIK), sub-halaman **Riwayat Cuti**, dan **Pengaturan** (interval notifikasi nilai, tema dinamis/mode gelap, tombol Logout).

### 5.3 Arah Desain UI Ekspresif (Material 3 Expressive)
- **Warna:** Dynamic Color (Material You) di Android 12+ dengan *fallback* palet warna khas ITS (biru tua akademik + aksen hangat untuk nilai/highlight) yang mendukung Light & Dark mode.
- **Tipografi & Hierarki:** Skala tipografi ekspresif (*display/headline* tebal untuk angka IPK, minggu kuliah, dan kelas berikutnya; *tabular figures* agar angka sejajar rapi).
- **Bentuk & Gerak:** Kontainer dengan variasi sudut organik/ekspresif, *spring-based motion* untuk ekspansi kartu, transisi tab, dan animasi perubahan angka.
- **Status UI Jelas:** *Shimmer/skeleton* saat muat pertama, chip status *"Offline · Diperbarui X menit lalu"*, serta *empty state* yang informatif.

### 5.4 Pemodelan Data Lokal (Room DB — Single Source of Truth)
UI selalu mengamati `Flow` dari Room:
- `StudentProfileEntity` (`/auth/user`, `/cuti/keaktifan-mhs`, `/frs/mahasiswa/me/informasi-terbaru`)
- `SemesterRefEntity` (`/periode-akademik/semester`)
- `TranscriptCourseEntity` & `TahapKuliahEntity` (`/penilaian/transkrip/transkrip-matkul`, dilengkapi `isNew` & `lastChangedAt`)
- `ActiveClassEntity` (`/presensi/dashboard` + `/presensi/{id_kelas}`)
- `ClassMeetingEntity` (`/presensi/{id_kelas}/tm`, foreign key ke `id_kelas`)
- `BiodataEntity` (`/frs/mahasiswa/me/biodata-kementerian`)
- `CutiHistoryEntity` (`/cuti/riwayat`)
- `SyncMetadataEntity` (timestamp sinkronisasi terakhir per fitur & status sesi `ACTIVE`/`EXPIRED`)

### 5.5 Cakupan Rencana Implementasi (Phased Delivery)
Rencana implementasi **v1** mencakup **Fase 1 hingga Fase 5** (rilis read-only lengkap dengan *extension point* untuk fase tulis):
- **Fase 1 — Fondasi, Tema Ekspresif & Autentikasi SSO:** Setup proyek Android Compose + Material 3 Expressive, OkHttp/Retrofit + `EncryptedCookieStore` (termasuk simpan `CSRF-TOKEN` pasif), alur WebView SSO + foreground *silent refresh*, verifikasi `/api/auth/user`, dan Logout bersih.
- **Fase 2 — Beranda, Jadwal & Cache Offline:** Room DB, sinkronisasi `keaktifan-mhs` + `informasi-terbaru` + `presensi/dashboard` + `periode-akademik/semester`, tampilan Beranda ekspresif & jadwal harian/mingguan.
- **Fase 3 — Transkrip, Analisis IP/IPS & Notifikasi Nilai Otomatis:** Sinkronisasi `transkrip-matkul`, tampilan transkrip + grafik Estimasi IPS + pencarian/filter, serta `GradeCheckWorker` (WorkManager) + notifikasi lokal.
- **Fase 4 — Presensi & Riwayat Tatap Muka:** Daftar kelas aktif, detail kelas (`/presensi/{id_kelas}`), riwayat pertemuan (`/presensi/{id_kelas}/tm`), dan rincian statistik kehadiran.
- **Fase 5 — Profil Lengkap, Biodata PDDIKTI, Riwayat Cuti & Polish:** Halaman Profil, Biodata (masked), Riwayat Cuti (paginated), Pengaturan notifikasi/tema, pengujian menyeluruh, dan kesiapan rilis v1.

**Fase Lanjutan *(Di Luar Rencana v1 — Prioritas Terakhir)*:**
- **Fase 6 — Spike & Implementasi Self-Presensi:** Eksplorasi langsung (*live spike*) untuk memverifikasi metode HTTP, payload (kode presensi / GPS / izin runtime jika ada), dan `X-CSRF-TOKEN` pada `/api/presensi/tm/{id}/mahasiswa/self`, baru dilanjutkan implementasi UI presensi mandiri.

---

## 6. Yang Diserahkan ke Builder (Left to the Builder)

- Pemilihan versi pasti dependensi Gradle (Kotlin, Compose BOM, Material 3 Expressive, Room, WorkManager, Retrofit/OkHttp, Kotlinx Serialization, Coil).
- Pilihan framework Dependency Injection (Hilt atau Koin).
- Struktur paket internal di dalam module `app`, detail query DAO, dan strategi migrasi Room.
- Implementasi komponen grafik tren IPS (Canvas Compose kustom atau pustaka chart Compose ringan).
- Strategi *unit test* (parser DTO dengan field null/numerik campuran, logika diff nilai, estimasi IPS) dan *UI test*.
- Detail copywriting notifikasi, konfigurasi backoff WorkManager, dan parameter kurva *spring* animasi.

---

## Lampiran A: Kontrak Endpoint API Terverifikasi (Self-Contained)

Dari 13 endpoint `GET` mahasiswa yang terverifikasi (`200 OK`), **10 endpoint digunakan pada v1**:

| # | Endpoint | Digunakan di | Paginasi | Field Kunci Respons (`data`) |
|---|---|---|---|---|
| 1 | `GET /api/auth/user` | Auth, Profil | Tidak | `active_role`, `name`, `preferred_username`, `picture`, `need_biodata_verification`, `sub`, `roles[]` |
| 2 | `GET /api/periode-akademik/semester` | Referensi Semester | Tidak | Array: `id`, `nama`, `nama_en`, `is_aktif`, `tanggal_mulai`, `tanggal_selesai` |
| 3 | `GET /api/frs/mahasiswa/me/informasi-terbaru` | Beranda | Tidak | `mahasiswa_id`, `status`, `sks_tempuh`, `sks_lulus`, `ipk` (`Double`), `nama_dosen_wali` |
| 4 | `GET /api/frs/mahasiswa/me/biodata-kementerian` | Profil → Biodata | Tidak | `nama_smt`, `nama_lengkap`, `tempat_lahir`, `tanggal_lahir`, `nama_ibu`, `jenis_kelamin`, `nik_paspor`, `nim`, `dikti_sks_smt_terakhir`, `id_status_persetujuan`, `catatan_biodata?`, `updated_at` |
| 5 | `GET /api/penilaian/transkrip/transkrip-matkul` | Nilai & Worker | Tidak | `id_mhs`, `nrp`, `nama`, `tahun_masuk`, `status`, `sks_tempuh`, `sks_lulus`, `ipk` (`Double`), `transkrip[]` (`id_mk`, `kode_mk`, `smt_mk`, `nama`, `nama_en`, `sks`, `nilai_huruf`, `nilai_angka: Double`, `sxn: Double`, `id_smt`, `semester`, `id_tahap_kuliah`), `tahap_kuliah[]` (`id_tahap_kuliah`, `nama`, `total_sks`, `ip: Double`) |
| 6 | `GET /api/presensi/dashboard` | Beranda, Presensi | Tidak | `minggu_ke`, `kuliah[]` (`id_kelas`, `kode_mk`, `nama_mk`, `nama_mk_en`, `nama_kelas`, `jml_terisi`, `bidang_studi`, `is_permanen`, `is_wajib_presensi`, `is_pjj`, `bentuk_kelas`, `jadwal_kuliah[]`: `hari`, `hari_en`, `jam_mulai`, `jam_selesai`, `ruangan`) |
| 7 | `GET /api/presensi/{id_kelas}` | Detail Kelas | Tidak | Sama seperti item `kuliah[]` + `dosen_pengajar[]`, `dosen_pengajar_rencana[]` (`id_pegawai`, `nama`, `rencana_tm`) |
| 8 | `GET /api/presensi/{id_kelas}/tm` | Riwayat Pertemuan | Tidak | Array: `id_tatap_muka`, `id_kelas`, `pertemuan_ke`, `tanggal`, `hari`, `jam_mulai`, `jam_selesai`, `tm_mulai`, `tm_selesai`, `dosen`, `ruangan`, `topik_kuliah`, `jenis_hadir`, `status`, `via`, `jam_catat`, `latitude?`, `longitude?`, `jenis_izin?`, `alasan?`, `bukti_dokumen?`, `is_izin_disetujui?` |
| 9 | `GET /api/cuti/keaktifan-mhs` | Beranda, Profil | Tidak | `semester`, `mahasiswa` (`id`, `nrp`, `nama`, `telepon?`, `alamat[]`, `jurusan`, `fakultas`, `dosen_wali`, `id_user_sso`), `smt_tempuh`, `sks_tempuh`, `sks_lulus`, `sks_tanpa_c`, `ipk`, `sisa_masa_studi`, `tahap_kuliah`, `is_beasiswa`, `beasiswa?`, `jalur_masuk`, `status_aktif`, `riwayat_bss` |
| 10 | `GET /api/cuti/riwayat` | Profil → Cuti | **Ya** (`links.next`, `meta.total`) | Array riwayat pengajuan cuti (dapat kosong) |

**3 endpoint `GET` terverifikasi yang sengaja tidak dipakai di v1:**
- `/api/penilaian/transkrip/daftar-nilai` — redundan, sudah dicakup penuh oleh `transkrip-matkul` (yang juga menyertakan `ipk` dan `tahap_kuliah`).
- `/api/cuti/alasan-cuti` & `/api/cuti/semester?limit=20` — data referensi khusus form pengajuan cuti baru (fitur tulis di luar cakupan v1).
