# Catatan API Live (`https://mia.its.ac.id/api`)

Dokumen ini mencatat **kontrak nyata** yang ditemukan saat pengujian langsung di emulator menggunakan akun mahasiswa ITS (`active_role == "mhs"`). Beberapa field pada respons asli berbeda dari asumsi awal sehingga perlu ditangani secara defensif di lapisan DTO dan repository.

---

## Header & Autentikasi

Setiap permintaan `GET` dikirim langsung dari OkHttp dengan:
- `Accept: application/json`
- `Referer: https://mia.its.ac.id/`
- Cookie `myits_academics_session` (dikelola `EncryptedCookieStore` + `MiaCookieJar`)
- `CSRF-TOKEN` disimpan secara pasif sebagai *extension point* untuk Fase 6 (*self-presensi*).

### Penanganan Status HTTP
- **`401` atau `302` (redirect ke SSO):** menandai `SessionCoordinator` sebagai `EXPIRED` agar UI menampilkan banner non-destruktif dan *foreground silent refresh* dapat mencoba 1x penyegaran sesi. Data lokal Room tetap dapat dibaca.
- **`403` JSON (`{ code: 403, data: { error, request_id } }`):** **tidak** dianggap sesi berakhir (pembatasan role/endpoint).

---

## 10 Endpoint `GET` Aktif di v1

| # | Endpoint | Digunakan di | Catatan Live |
|---|---|---|---|
| 1 | `GET /api/auth/user` | Auth, Profil | Memvalidasi `active_role == "mhs"` |
| 2 | `GET /api/periode-akademik/semester` | Beranda, Transkrip | Menyediakan `tanggal_mulai`, `tanggal_selesai`, `is_aktif` untuk filter masa perkuliahan |
| 3 | `GET /api/frs/mahasiswa/me/informasi-terbaru` | Beranda | `ipk`, `sks_tempuh`, `sks_lulus`, `status`, `nama_dosen_wali` |
| 4 | `GET /api/frs/mahasiswa/me/biodata-kementerian` | Profil → Biodata | NIK dimasking default di UI |
| 5 | `GET /api/penilaian/transkrip/transkrip-matkul` | Nilai & Worker | `nilai_angka` dan `sxn` dapat berupa `Int` atau `Double` campuran |
| 6 | `GET /api/presensi/dashboard` | Beranda, Presensi | `minggu_ke == 0` menandakan di luar masa perkuliahan / libur |
| 7 | `GET /api/presensi/{id_kelas}` | Detail Kelas | **`dosen_pengajar` berupa `List<String>`** (bukan array objek) |
| 8 | `GET /api/presensi/{id_kelas}/tm` | Riwayat Pertemuan | **`status` adalah status sesi** (`"selesai"`), bukan kehadiran mahasiswa |
| 9 | `GET /api/cuti/keaktifan-mhs` | Beranda, Profil | **Banyak field berupa objek JSON**, bukan string datar |
| 10 | `GET /api/cuti/riwayat` | Profil → Cuti | Paginasi lewat `links.next` |

---

## Temuan Schema Penting (Hasil Debug Live)

### 1. `GET /api/cuti/keaktifan-mhs`
Respons asli mengembalikan beberapa field sebagai objek/array objek:
- `$.data.semester` → objek `{"id_smt": "20261", "smt": 1, "nama": "...", ...}` (ditangani oleh `KeaktifanSemesterDto`).
- `$.data.mahasiswa.alamat[]` → array objek (ditangani dengan `List<JsonElement>`).
- `$.data.mahasiswa.jurusan` → objek `{"id_unit_org": "...", ...}` (dan field sejenis seperti `fakultas`, `dosen_wali`, `status_aktif`, `jalur_masuk`, `sisa_masa_studi`, `tahap_kuliah`).

**Solusi di kode:** `AcademicDtos.kt` memakai `JsonElement?` dengan helper `extractDisplayString(...)` yang mengekstrak teks baik dari primitive string maupun objek JSON (`nama`, `nama_unit`, `label`, `deskripsi`, `id_unit_org`, dll.).

### 2. `GET /api/presensi/{id_kelas}`
- `$.data.dosen_pengajar` berupa array string nama dosen, misalnya:
  ```json
  "dosen_pengajar": ["Ir. Misbakhul Munir Irfan Subakti, S.Kom., M.Sc., M.Phil."]
  ```
- **Solusi di kode:** `ClassDetailDto.dosenPengajar` diubah menjadi `List<String>`, dan `AttendanceDetailViewModel` tetap memiliki fallback baca untuk format cache lama.

### 3. `GET /api/presensi/{id_kelas}/tm`
- Field `status` merepresentasikan **siklus sesi pertemuan** (contoh: `"selesai"`).
- Status **kehadiran mahasiswa** berada di field **`jenis_hadir`** (`"H"`, `"I"`, `"S"`, `"A"`, dst.).
- `jam_catat` berformat ISO-8601 lengkap dengan zona waktu (contoh: `2026-09-09T08:58:34.474171+07:00`).
- Field pencatatan tambahan yang tersedia dari server asli: `pencatat`, `ip_address`, `user_agent`, dan `disetujui_oleh`.
- **Solusi di kode:** `AttendanceCalculator` dan badge di `ClassDetailScreen` memprioritaskan `jenis_hadir` dan mengabaikan kata siklus sesi (`"selesai"`, `"berlangsung"`, `"belum dimulai"`, `"belum mulai"`, `"terjadwal"`). `ClassMeetingDto` & `ClassMeetingEntity` (Room schema v2) menyimpan dan menampilkan `pencatat`, `user_agent`, `ip_address`, dan `disetujui_oleh`.

---

## Strategi Partial Sync & Logging Aman

- `HomeRepository.syncHome()`, `ProfileRepository.syncProfileAndBiodata()`, dan `AttendanceRepository.syncClassDetail()` menjalankan setiap request API **secara independen** (`runCatching` per endpoint). Jika satu endpoint gagal, endpoint lain yang sukses tetap disimpan ke Room.
- Kegagalan dicatat via `Log.e(...)` untuk diagnosa cepat.
- `HttpLoggingInterceptor` di `NetworkModule` hanya aktif pada `BuildConfig.DEBUG` dengan `Level.BASIC` serta header `Cookie`, `Set-Cookie`, dan `X-CSRF-TOKEN` di-redact.
