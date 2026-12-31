# Keamanan — myITS Academics Companion

Dokumen ini merangkum model ancaman, kontrol keamanan yang diterapkan, batasan yang diketahui, dan prosedur pelaporan kerentanan.

## Model Ancaman
1. **Pencurian sesi** — cookie `myits_academics_session` dapat dipakai untuk membaca data akademik.
2. **Kebocoran data lokal** — NIK, telepon, alamat, nilai, dan lokasi presensi yang di-cache di perangkat.
3. **Pengalihan WebView SSO** ke halaman yang tidak sah (*phishing*).
4. **Kebocoran visual** — *screenshot*, layar *recents*, dan notifikasi di *lock screen*.

## Kontrol yang Diterapkan

| Area | Kontrol |
|---|---|
| WebView SSO | Allowlist host eksak (`mia.its.ac.id`, `my.its.ac.id`) via `WebViewSecurity` — hanya HTTPS, tanpa *userinfo*, dan tanpa pencocokan prefix. Navigasi ke host lain diblokir. Akses file/content dan popup JS dinonaktifkan. |
| Cookie | Disimpan terenkripsi (Tink AES-256-GCM, kunci di Android Keystore) di `noBackupFilesDir`. Masa hidup lokal dibatasi 30 hari; hanya domain ITS yang diterima/diinjeksi ke WebView. |
| Database | Room dienkripsi dengan **SQLCipher**. Passphrase acak 256-bit dibungkus Android Keystore (`DatabaseKeyProvider`). Database plaintext versi lama dihapus otomatis dan disinkronkan ulang. |
| Logout | Menghapus cookie (OkHttp & WebView), `WebStorage`, seluruh tabel database, jadwal WorkManager, notifikasi aktif, dan cache aplikasi (termasuk tile peta). |
| Jaringan | Trafik *cleartext* dilarang, hanya CA sistem yang dipercaya, dan **pinning SPKI** rantai CA (Sectigo R36 → R46 → USERTrust) diterapkan untuk `*.its.ac.id` (`expiration` `2027-12-31`). |
| Layar | `FLAG_SECURE` aktif secara default (dapat diatur di **Pengaturan → Lindungi layar**). |
| Notifikasi | Menggunakan `VISIBILITY_PRIVATE` dengan versi publik generik sehingga detail nilai tidak tampil di *lock screen*. |
| Backup | Seluruh domain (`root`, `file`, `database`, `sharedpref`, `external`) dikecualikan dari *cloud backup* dan *device transfer*. |
| Build Release | R8 *minify* + *shrink resources* aktif, seluruh `android.util.Log` dihapus, dan *signing* dibaca dari `keystore.properties` atau env `MIA_*` (tidak di-commit). |
| Intent | Hanya `MainActivity` yang diekspor; parameter route divalidasi terhadap allowlist; `PendingIntent` bersifat *immutable*. |
| Repositori | `.gitignore` memblokir keystore dan berkas secret; Dependabot memantau pembaruan dependensi Gradle setiap minggu. |

## Batasan & Trade-off yang Diketahui
- **Cookie SSO (`my.its.ac.id`) disimpan terenkripsi** untuk mendukung *silent refresh* di foreground (WebView dibersihkan setelah login). Mitigasi: enkripsi AES-256-GCM, batas umur 30 hari, dan dihapus saat logout.
- **Logout tidak memanggil endpoint server** karena endpoint logout MIA belum diverifikasi. Sesi di server tetap berlaku sampai kedaluwarsa; pengguna dapat mengakhirinya melalui myITS.
- **Pinning TLS menggunakan pin CA, bukan sertifikat *leaf***, agar rotasi sertifikat rutin tetap aman. Jika ITS mengganti CA, perbarui `app/src/main/res/xml/network_security_config.xml` sebelum `2027-12-31`.
- **Allowlist WebView** mengasumsikan alur SSO hanya melewati `my.its.ac.id` dan `mia.its.ac.id`. Jika alur SSO memakai host lain, tambahkan ke `WebViewSecurity.trustedHosts`.
- **Tile OpenStreetMap** mengirim koordinat tile lokasi presensi ke server OSM ketika pengguna membuka detail pertemuan yang memiliki koordinat.
- Preferensi non-sensitif (tema, interval sinkronisasi) disimpan tanpa enkripsi.

## Pertimbangan Keamanan untuk Self-Presensi
Apabila fitur mutasi *self-presensi* ditambahkan di masa mendatang, implementasi wajib menyertakan:
- Header `X-CSRF-TOKEN` yang valid.
- Konfirmasi eksplisit dari pengguna sebelum mengirim permintaan.
- Penanganan deteksi *mock location*.
- Tanpa *retry* otomatis untuk mencegah pengiriman ganda.

## Melaporkan Kerentanan
Jika Anda menemukan masalah keamanan, silakan buka *private security advisory* atau hubungi pemilik repositori secara langsung. **Jangan** menyertakan cookie sesi, token, atau data pribadi dalam laporan.
