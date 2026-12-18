# Novera v0.9.8 — Catatan Rilis

Rilis ini memperbaiki UI menu FAB `+` dan menu titik tiga di editor bab, melanjutkan 0.9.6
(splash video tampil) dan 0.9.7 (perbaikan alur Series/Bab).

## Fitur Baru & Peningkatan

- **Menu FAB `+` menjadi bottom sheet.** Judul, subjudul, dan 3 baris berikon: Buat Series,
  Buat Catatan, Buat Volume. Handle 40×4dp berukuran tetap sehingga tidak menutupi isi.
- **Buat Volume memakai Series nyata.** Volume baru memakai ID Series yang dipilih dari data
  tersimpan (`NovelStore.visibleSeries()`), bukan ID palsu `"v1"`.
- **Menu titik tiga editor menjadi bottom sheet.** Berisi Edit Bab, bab sebelumnya/berikutnya,
  Catatan Bab, Detail Arc, Riwayat versi, Tipografi, dan Keluar editor. Handle 40×4dp juga
  diperbaiki.
- **Tombol kembali di layar Buat Series berfungsi.**
- **Teks tombol lebih rapi** (rata tengah konsisten di layar utama terkait).
- **Edit Bab** menambahkan mode sunting di `CreateChapterActivity` (dari 0.9.7).
- **Splash video tampil di perangkat** (dari 0.9.6; sudah dikonfirmasi di Realme C21).

## Perbaikan Bug

- Sheet menu FAB dan menu editor tidak lagi kosong atau tertutup handle raksasa. Handle adalah
  `View` polos tanpa `LayoutParams` di `LinearLayout` induk; ukuran eksplisit 40×4dp
  menyelesaikannya.
- Menu FAB tidak lagi bergantung pada anchor FAB dan tidak memakai `PopupMenu` lama.

## Catatan Instalasi

1. Ambil APK dari artifact CI `novera-debug-apk` (run terakhir yang hijau untuk commit `bc2612b`).
2. APK ditandatangani keystore debug tetap. Bila versi lama terpasang dengan tanda tangan
   berbeda, **uninstall sekali** sebelum memasang versi ini.
3. Butuh Android 7.0 (API 24) atau lebih baru.
4. Ini build **debug/demo**: login, Google Drive, dan import/export berkas masih simulasi.

**Verifikasi build:** `:app:compileDebugKotlin :app:assembleDebug` BUILD SUCCESSFUL, 3 audit
statis `tools/` LULUS (static, room 9/9, UI 15/15), GitHub Actions run #60/#61 hijau.
Uji perangkat 0.9.8 belum dijalankan; yang perlu dicek: isi sheet FAB, tombol Buat
Series/Catatan/Volume, isi menu titik tiga editor, simpan Edit Bab, tombol kembali, dan
kerapian teks tombol.
