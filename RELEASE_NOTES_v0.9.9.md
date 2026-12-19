# Novera v0.9.9 — Catatan Rilis

Rilis ini menambahkan **pembaruan otomatis di dalam aplikasi**: Novera kini mendeteksi
sendiri versi terbaru dari GitHub Releases, menampilkan dialog pembaruan, mengunduh APK
dengan progres, dan langsung membuka pemasang ketika unduhan selesai.

## Fitur Baru

- **Deteksi versi otomatis.** Setiap aplikasi dibuka, versi terbaru dicek dari
  `github.com/gorizont-sec/Novera/releases/latest` (API GitHub; bila terkena rate-limit,
  fallback ke feed `releases.atom`). Tidak ada data yang dikirim — hanya dibaca.
- **Dialog "Update Tersedia"** sesuai referensi: ikon hijau, chip versi
  **Saat ini → Baru**, dan tombol **Unduh**. Tidak muncul bila versi sudah paling baru.
- **Progres unduhan** di dalam dialog: "Mendownload…", progres bar, ukuran
  "x,8 / y,9 MB", dan persentase; tombol Batal membatalkan unduhan.
- **Pasang langsung.** Selesai unduh, installer sistem langsung dibuka. Android 8+
  meminta izin "Izinkan dari sumber ini" sekali saja; tombol **Pasang** muncul lagi
  setelah izin diberikan. APK setengah unduh selalu dihapus — tidak bisa terpasang korup.
- **Rilis otomatis.** Workflow `release.yml`: saat versi baru masuk `main`, APK release
  dibangun dan GitHub Release final (bukan prerelease) dibuat otomatis dengan aset
  `Novera-v<versi>.apk` — sumber unduhan fitur pembaruan.

## Detail Teknis

- Logika: `util/AppUpdate.kt` (`UpdateVersions` perbandingan versi murni + `AppUpdate`
  jaringan + `ApkInstaller` pemasangan via FileProvider), UI: `ui/main/UpdateDialogs.kt`
  + `res/layout/dialog_update.xml` (warna hanya dari tokens; aksen memakai token
  `success`). Wajib di manifest: `REQUEST_INSTALL_PACKAGES` + FileProvider
  (`@xml/file_paths`, filesDir/updates).
- Koneksi hanya HTTPS; unduhan memakai `HttpURLConnection` — tanpa dependensi baru.
- APK release kini ditandatangani keystore debug **tetap** sehingga bisa memperbarui
  aplikasi terpasang tanpa uninstall (kebijakan rilis berbasis Secrets tetap di Milestone 9).

## Catatan Instalasi

1. Ambil `Novera-v0.9.9.apk` dari aset GitHub Release ini (atau artifact CI
   `novera-debug-apk`).
2. APK ditandatangani keystore debug tetap — sama dengan run CI sebelumnya; bila versi
   lama terpasang dengan tanda tangan berbeda, **uninstall sekali** sebelum memasang.
3. Butuh Android 7.0 (API 24) atau lebih baru; izin pasang diminta saat update (Android 8+).
4. Ini masih build **demo**: login, Google Drive, dan import/export berkas masih simulasi.

**Verifikasi build:** 5 audit statis `tools/` LULUS (0 temuan); CI
"Build • Unit test • Lint" hijau; unit test baru `UpdateVersionsTest` (10 kasus).
Uji perangkat yang perlu dicek: dialog pembaruan muncul saat ada versi lebih baru,
Unduh → progres → Pasang, tombol Batal, dan pesan gagal saat offline.
