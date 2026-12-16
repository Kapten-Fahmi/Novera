# Novera v0.9.5 — Catatan Rilis

Rilis ini mengganti splash screen dengan **animasi sinematik berbasis video** (aset dari
`Novera_cinematic_splash_files.zip`) — dibuka dengan koreografi native 4 fase sebagai cadangan,
tanpa menyentuh fitur lain.

## Fitur Baru & Peningkatan

- **Splash sinematik video 8 detik.** Adegan: bintang + sinar cahaya, logo masuk dengan putaran
  3D (ekstrusi tepi), dentuman cahaya + cincin kejut + flare anamorfik + percikan emas, sapuan
  kilau, judul **NOVERA** muncul huruf demi huruf, garis ornamen, **WRITING STUDIO**, lalu logo
  melayang dengan pantulan. Logo memakai master artwork resmi — tidak digambar ulang.
- **Musik yang sedang diputar tidak terganggu.** Video tanpa trek suara dan diputar dengan
  volume nol — tidak ada fokus audio yang direbut. `VideoView` sengaja dihindari karena ia
  meminta fokus audio.
- **Tanpa kedip hitam.** Splash sistem AndroidX ditahan (`setKeepOnScreenCondition`) sampai
  frame video pertama benar-benar tampil.
- **Ketuk layar = lewati.** Bisa langsung masuk Onboarding tanpa menunggu 8 detik.
- **Cadangan native 4 fase tetap ada.** Bila video gagal disiapkan/diputar (dekoder error, frame
  pertama tak muncul dalam 2 dtk) atau pengguna mengaktifkan *reduced motion*, koreografi native
  2.500 ms dijalankan — splash tidak pernah blank.
- **Aman di semua bentuk layar.** Center-crop pada ponsel potret (judul dijaga utuh sampai 21:9),
  contain dengan latar navy pada landscape/tablet.
- **Manajemen lifecycle rapi.** Pemutar dilepas di `navigate()`, `onStop()` (keluar saat video
  berjalan → saat kembali langsung lanjut, bukan putar ulang), dan `onDestroy()`.

## Perbaikan Bug

- Tidak ada perubahan perilaku di luar splash (layar Music, Room/DataStore, Media3, dan alur
  Splash → Onboarding tidak disentuh).
- Dokumentasi keterbatasan diperbarui: butir **Tag ID3** di `docs/KNOWN_LIMITATIONS.md` kini
  mencerminkan perilaku r1.12 yang sebenarnya (tag tertulis pada unduhan versi penuh, fallback
  streaming tanpa tag bila gagal).

## Keamanan & Performa

- **Tanpa dependency baru** — `MediaPlayer`/`TextureView` adalah bagian framework Android.
- Tidak ada izin aplikasi baru. `allowBackup=false`, aturan ekstraksi data, HTTPS saja, dan
  validasi extras Intent tetap berlaku.
- Renderer `SplashFxView` dan semua animator native tetap dibatalkan di `onDestroy`; tidak ada
  thread/background work yang menggantung setelah splash selesai.
- Ukuran APK bertambah ±3,2 MB (video splash 8 dtk, 1080×1920, H.264).

## Catatan Instalasi

1. Unduh `Novera-v0.9.5.apk` dari halaman Release ini.
2. Izinkan pemasangan dari sumber tidak dikenal bila diminta, lalu pasang APK.
3. APK ditandatangani dengan keystore debug tetap. Bila versi lama terpasang dengan tanda
   tangan berbeda, **uninstall sekali** sebelum memasang versi ini.
4. Butuh Android 7.0 (API 24) atau lebih baru.
5. Ini build **debug/demo**: login, Google Drive, dan import/export berkas masih simulasi.
6. Splash kini 8 detik; gunakan ketuk-untuk-lewati bila ingin langsung masuk aplikasi.

**Verifikasi build:** `:app:testDebugUnitTest` (136 tes, 0 gagal), `:app:assembleDebug`
(APK `Novera-v0.9.5.apk`, 15,7 MB), `:app:lintDebug` (0 error, 1145 warning), dan 5 audit
statis `tools/` - semua lulus di VM. CI GitHub Actions wajib hijau sebelum merge.
Uji perangkat (transisi splash ke video, ketuk-untuk-lewati) belum dijalankan; lihat
[`docs/TEST_PLAN.md`](docs/TEST_PLAN.md) butir 11-16.
