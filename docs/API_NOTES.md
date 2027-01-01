# Referensi API (`https://mia.its.ac.id/api`)

Dokumen ini merangkum endpoint yang digunakan aplikasi (mode baca / *read-only*, peran mahasiswa `active_role == "mhs"`), struktur respons yang perlu ditangani secara defensif, serta strategi sinkronisasi lokal.

---

## Header & Autentikasi

Setiap permintaan `GET` dikirim langsung dari OkHttp dengan:
- `Accept: application/json`
- `Referer: https://mia.its.ac.id/`
- Cookie `myits_academics_session` (dikelola `EncryptedCookieStore` + `MiaCookieJar`)
- `CSRF-TOKEN` disimpan secara pasif untuk kebutuhan fitur mutasi di masa mendatang.

### Penanganan Status HTTP
- **`401` atau `302` (redirect ke SSO):** Menandai `SessionCoordinator` sebagai `EXPIRED` agar UI menampilkan peringatan non-destruktif dan *foreground silent refresh* dapat mencoba 1× penyegaran sesi. Data cache lokal tetap dapat dibaca.
- **`403` JSON (`{ code: 403, data: { error, request_id } }`):** **Tidak** dianggap sesi berakhir (merupakan pembatasan akses endpoint/peran).

---

## Endpoint `GET` yang Digunakan

| # | Endpoint | Digunakan di | Catatan |
|---|---|---|---|
| 1 | `GET /api/auth/user` | Auth, Profil | Memvalidasi `active_role == "mhs"` |
| 2 | `GET /api/periode-akademik/semester` | Beranda, Transkrip | Menyediakan `tanggal_mulai`, `tanggal_selesai`, dan `is_aktif` untuk filter masa perkuliahan |
| 3 | `GET /api/frs/mahasiswa/me/informasi-terbaru` | Beranda | `ipk`, `sks_tempuh`, `sks_lulus`, `status`, `nama_dosen_wali` |
| 4 | `GET /api/frs/mahasiswa/me/biodata-kementerian` | Profil → Biodata | NIK disamarkan secara default di UI |
| 5 | `GET /api/penilaian/transkrip/daftar-nilai` | Nilai & Worker | Sumber utama daftar nilai termasuk nilai baru semester berjalan sebelum masuk transkrip resmi (fallback: `transkrip-matkul`) |
| 6 | `GET /api/presensi/dashboard` | Beranda, Presensi | `minggu_ke == 0` menandakan di luar masa perkuliahan / libur |
| 7 | `GET /api/presensi/{id_kelas}` | Detail Kelas | `dosen_pengajar` berupa `List<String>` |
| 8 | `GET /api/presensi/{id_kelas}/tm` | Riwayat Pertemuan | `status` adalah status sesi (`"selesai"`), bukan kehadiran mahasiswa |
| 9 | `GET /api/cuti/keaktifan-mhs` | Beranda, Profil | Beberapa field berupa objek/array JSON, bukan string datar |
| 10 | `GET /api/cuti/riwayat` | Profil → Cuti | Paginasi lewat `links.next` |

---

## Catatan Skema Penting

### 1. `GET /api/cuti/keaktifan-mhs`
Beberapa field pada respons asli berupa objek atau array objek:
- `$.data.semester` → objek `{"id_smt": "20261", "smt": 1, "nama": "...", ...}` (ditangani oleh `KeaktifanSemesterDto`).
- `$.data.mahasiswa.alamat[]` → array objek (ditangani sebagai `List<JsonElement>`).
- `$.data.mahasiswa.jurusan` → objek `{"id_unit_org": "...", ...}` (termasuk field sejenis: `fakultas`, `dosen_wali`, `status_aktif`, `jalur_masuk`, `sisa_masa_studi`, `tahap_kuliah`).

**Penanganan:** `AcademicDtos.kt` memakai `JsonElement?` dengan helper `extractDisplayString(...)` yang membaca teks baik dari string primitif maupun properti umum pada objek JSON (`nama`, `nama_unit`, `label`, `deskripsi`, `id_unit_org`, dan sebagainya).

### 2. `GET /api/presensi/{id_kelas}`
Field `$.data.dosen_pengajar` berupa array string nama dosen:
```json
"dosen_pengajar": ["Nama Dosen, S.Kom., M.Sc."]
```
**Penanganan:** `ClassDetailDto.dosenPengajar` dipetakan sebagai `List<String>`, dengan fallback pembacaan untuk kompatibilitas cache lama.

### 3. `GET /api/presensi/{id_kelas}/tm`
- `status` merepresentasikan **siklus sesi pertemuan** (contoh: `"selesai"`).
- Status **kehadiran mahasiswa** berada pada field **`jenis_hadir`** (`"H"`, `"I"`, `"S"`, `"A"`, dst.).
- `jam_catat` berformat ISO-8601 lengkap dengan zona waktu (contoh: `2026-09-09T08:58:34+07:00`).
- Metadata pencatatan yang tersedia: `pencatat`, `ip_address`, `user_agent`, dan `disetujui_oleh`.

**Penanganan:** `AttendanceCalculator` dan tampilan badge di `ClassDetailScreen` memprioritaskan `jenis_hadir` dan mengabaikan label siklus sesi (`"selesai"`, `"berlangsung"`, `"belum dimulai"`, `"belum mulai"`, `"terjadwal"`). `ClassMeetingDto` dan `ClassMeetingEntity` (Room schema v2) menyimpan serta menampilkan informasi pencatatan di bagian detail pertemuan.

---

## Strategi Partial Sync & Logging Aman

- `HomeRepository.syncHome()`, `ProfileRepository.syncProfileAndBiodata()`, dan `AttendanceRepository.syncClassDetail()` menjalankan setiap permintaan API **secara independen** (`runCatching` per endpoint). Jika salah satu endpoint gagal, data dari endpoint lain yang berhasil tetap tersimpan di Room.
- `HttpLoggingInterceptor` di `NetworkModule` hanya aktif pada `BuildConfig.DEBUG` dengan `Level.BASIC` serta meredaksi header `Cookie`, `Set-Cookie`, dan `X-CSRF-TOKEN`. Pada build *release*, seluruh pemanggilan `android.util.Log` dihapus oleh R8.
