# Keamanan — myITS Academics Companion

Dokumen ini merangkum model ancaman, kontrol yang diterapkan, dan batasan yang diketahui.
Hasil audit statis (31 Des 2026) telah ditindaklanjuti; lihat tabel di bawah.

## Model ancaman
1. **Pencurian sesi** — cookie `myits_academics_session` dipakai untuk membaca data akademik.
2. **Kebocoran data lokal** — NIK, telepon, alamat, nilai, lokasi presensi.
3. **Pengalihan WebView SSO** ke halaman yang tidak sah (phishing).
4. **Kebocoran visual** — screenshot, recents, notifikasi di lock screen.

## Kontrol yang diterapkan
| Area | Kontrol |
|---|---|
| WebView SSO | Allowlist host eksak (`mia.its.ac.id`, `my.its.ac.id`) via `WebViewSecurity` — HTTPS saja, tanpa userinfo, tanpa pencocokan prefix. Navigasi ke host lain diblokir. Akses file/content dan popup JS dimatikan. |
| Cookie | Disimpan terenkripsi (Tink AES-256-GCM, kunci di Android Keystore) di `noBackupFilesDir`. Masa hidup lokal dibatasi 30 hari; hanya domain ITS yang diterima/diinjeksi ke WebView. |
| Database | Room dienkripsi dengan SQLCipher. Passphrase acak 256-bit dibungkus Keystore (`DatabaseKeyProvider`). DB plaintext versi lama dihapus otomatis dan disinkronkan ulang. |
| Logout | Hapus cookie (OkHttp + WebView), `WebStorage`, seluruh tabel, WorkManager, notifikasi tampil, dan cache aplikasi (termasuk tile peta). |
| Jaringan | Cleartext dilarang, hanya CA sistem, **pinning SPKI** rantai CA (Sectigo R36 → R46 → USERTrust) untuk `*.its.ac.id` dengan `expiration` 2027-12-31. |
| Layar | `FLAG_SECURE` aktif secara default (Pengaturan → *Lindungi layar*). |
| Notifikasi | `VISIBILITY_PRIVATE` + versi publik generik; detail nilai tidak tampil di lock screen. |
| Backup | Seluruh domain (root/file/database/sharedpref/external) dikecualikan dari cloud-backup & device-transfer. |
| Release | R8 minify + shrink resources, seluruh `android.util.Log` dihapus, signing via `keystore.properties`/env `MIA_*` (tidak di-commit). |
| Intent | Hanya `MainActivity` yang diekspor; route dari extra divalidasi allowlist; `PendingIntent` immutable. |
| Repo | `.gitignore` memblokir keystore/secret; Dependabot mingguan untuk dependensi Gradle. |

## Batasan & trade-off yang diketahui
- **Cookie SSO (`my.its.ac.id`) tetap disimpan terenkripsi.** Dibutuhkan *silent refresh* di foreground
  (WebView dibersihkan setelah login). Mitigasi: enkripsi, TTL 30 hari, dihapus saat logout.
- **Logout tidak memanggil endpoint server** karena endpoint logout MIA belum diverifikasi. Sesi server
  tetap berlaku sampai kedaluwarsa; pengguna dapat mengakhirinya lewat myITS.
- **Pinning memakai pin CA, bukan leaf**, agar rotasi sertifikat rutin aman. Jika ITS pindah CA,
  perbarui `network_security_config.xml` sebelum 2027-12-31 (pin kedaluwarsa otomatis lalu nonaktif).
- **Allowlist WebView** mengasumsikan alur SSO hanya melewati `my.its.ac.id` dan `mia.its.ac.id`.
  Jika SSO memakai host lain, tambahkan ke `WebViewSecurity.trustedHosts`.
- Tile OpenStreetMap mengirim koordinat tile lokasi presensi ke server OSM.
- Preferensi non-sensitif (tema, interval sync) tidak dienkripsi.

## Phase 6 (self-presensi) — syarat keamanan
Endpoint mutasi wajib: `X-CSRF-TOKEN`, konfirmasi pengguna, penanganan mock-location, dan tidak ada retry otomatis.

## Melaporkan kerentanan
Buka issue privat atau hubungi pemilik repositori; jangan sertakan cookie/token dalam laporan.
