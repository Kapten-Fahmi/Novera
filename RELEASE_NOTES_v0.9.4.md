# Novera v0.9.4 — Catatan Rilis

Rilis ini memperbaiki sinkronisasi antrean musik dengan sesi Media3 dan merapikan
identitas aplikasi di layar Tentang.

## Fitur Baru & Peningkatan

- **Antrean musik selalu sinkron dengan sesi Media3.** Menambah lagu, memilih "Putar
  berikutnya", menghapus, mengosongkan sisa antrean, atau memindahkan lagu kini langsung
  memperbarui playlist di `NoveraMediaService` — tanpa memutus lagu yang sedang diputar.
- **Lagu aktif terlindungi.** Perubahan antrean dikirim sebagai operasi sesempit mungkin
  (hapus/sisip/pindah item lain). Lagu yang sedang berbunyi tidak pernah disiapkan ulang,
  jadi tidak ada jeda atau potongan audio.
- **Sinkronisasi notifikasi lebih akurat.** Tombol Next/Previous di notifikasi, lock screen,
  dan headset Bluetooth kini selalu menunjuk lagu yang benar, termasuk setelah antrean diubah.
- **Kontrol antrean yang lebih jujur.** Sesudah "Putar berikutnya" atau "Pindah lagu", posisi
  lagu aktif di antrean UI dihitung ulang dari identitas lagu, bukan dari nomor urut lama.

## Perbaikan Bug

- Playlist di service tidak lagi tertinggal pada antrean lama saat musik berjalan.
- Indeks lagu aktif pada UI tidak lagi bergeser salah setelah lagu disisipkan atau dipindah.
- Nomor versi di layar **Tentang Novera** tidak lagi di-hardcode. Teks kini membaca
  `BuildConfig.VERSION_NAME` sehingga selalu sama dengan `app/build.gradle.kts`.
- Logo huruf "N" polos di layar Tentang diganti emblem resmi Novera (`splash_logo`), sama
  dengan splash screen dan ikon aplikasi.
- **Dynamic Lyrics Bar** kini memakai `WindowInsets` status bar + notch (`statusBars()`,
  `displayCutout()`) dan menyelaraskan margin saat inset berubah, jadi tidak terpotong di
  bagian atas layar.

## Keamanan & Performa

- Tidak ada perubahan izin aplikasi. `allowBackup=false`, aturan ekstraksi data, HTTPS saja,
  dan validasi extras Intent tetap berlaku.
- Perubahan antrean memakai perintah Media3 yang murah (bukan muat ulang seluruh playlist),
  sehingga tidak ada buffering ulang saat mengedit antrean.
- Tidak ada kredensial, kunci, atau data pengguna yang ditambahkan ke repo.

## Catatan Instalasi

1. Unduh `Novera-v0.9.4.apk` dari halaman Release ini.
2. Izinkan pemasangan dari sumber tidak dikenal bila diminta, lalu pasang APK.
3. APK ditandatangani dengan keystore debug tetap. Bila versi lama terpasang dengan tanda
   tangan berbeda, **uninstall sekali** sebelum memasang versi ini.
4. Butuh Android 7.0 (API 24) atau lebih baru.
5. Ini build **debug/demo**: login, Google Drive, dan import/export berkas masih simulasi.

**Verifikasi build:** `:app:testDebugUnitTest` (136 tes), `:app:assembleDebug`,
`:app:lintDebug` (0 error), dan 5 audit statis `tools/` — semua lulus di VM.
Uji perangkat (notifikasi, gestur, tampilan) belum dijalankan; lihat
[`docs/TEST_PLAN.md`](docs/TEST_PLAN.md).
