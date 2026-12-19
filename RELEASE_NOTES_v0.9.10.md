# Novera v0.9.10 — Catatan Rilis

## Apa yang baru
- **Catatan rilis di dialog update.** Dialog "Update Tersedia" kini menampilkan bagian
  **APA YANG BARU**: ringkasan fitur, perbaikan, dan keamanan diambil langsung dari
  catatan GitHub Release (Markdown dirapikan otomatis, maksimal 1.200 karakter).
- **Keamanan updater tetap ketat.** Koneksi hanya HTTPS dan tidak ada data yang dikirim;
  APK setengah unduh selalu dihapus sehingga tidak pernah ada APK korup yang bisa
  terpasang; pemasangan lewat installer sistem + FileProvider (exported=false).
- **Rantai rilis otomatis terbukti.** Workflow `release.yml` kini benar-benar membangun
  APK dan menerbitkan GitHub Release final + `Novera-v<versi>.apk` setiap kali versi
  baru masuk `main` — terbukti saat v0.9.9 terbit otomatis.

## Perbaikan
- Perbaikan pembacaan `versionName` di CI (tanda `=` kini dikenali oleh pola sed) —
  penyebab run rilis pertama gagal.
- Dialog menyembunyikan bagian catatan bila tidak tersedia (mis. mode fallback atom).
- 4 tes unit baru untuk pembersih catatan rilis (total 162 tes JVM, 26 berkas tes).

## Catatan instalasi
1. **Update otomatis:** buka Novera (v0.9.9) → dialog "Update Tersedia" muncul beserta
   catatan ini → Unduh → Pasang. Android 8+ meminta izin "Izinkan dari sumber ini" sekali.
2. Bila perlu manual: unduh `Novera-v0.9.10.apk` dari aset release ini.
3. Butuh Android 7.0 (API 24) atau lebih baru; APK bertanda tangan keystore debug tetap.
4. Masih build **demo**: login, Google Drive, dan import/export berkas masih simulasi.

**Verifikasi build:** 162 tes JVM hijau (termasuk 14 tes `UpdateVersionsTest`), lint
0 error, 5 audit statis `tools/` LULUS; CI "Build • Unit test • Lint" hijau pada PR.
