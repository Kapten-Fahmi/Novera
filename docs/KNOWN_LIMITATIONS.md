# Batasan yang Diketahui (jujur)

Daftar ini adalah hal yang **belum** dikerjakan atau belum diverifikasi. Jangan
menganggapnya fitur selesai.

## Belum diverifikasi

1. **Tidak ada uji perangkat/emulator di VM ini.** Semua build, tes JVM, dan lint dijalankan;
   tetapi pemutaran Media3, notifikasi media, lock screen, dialog, dan unduhan ke MediaStore
   belum dilihat berjalan.
2. Uji `Media3WiringTest` membuktikan service membuat `MediaSession` + `ExoPlayer`; ia tidak
   membuktikan suara keluar dari speaker.

## Batasan fungsional

3. **Tag ID3 hanya tertulis pada unduhan versi penuh (r1.12).** MP3 versi penuh di-buffer
   (batas 48 MB) lalu diberi tag ID3v2.3 (judul/artis/album + sampul APIC + lirik USLT LRCLIB);
   bila langkah itu gagal, unduhan tetap berjalan sebagai streaming polos (tanpa tag, sampul sidecar).
4. **Equalizer/BassBoost belum dipindah ke Media3.** Panel Efek sekarang mengatur
   kecepatan/nada lewat `PlaybackParameters`; mode suara (Datar/Vokal/Bass/Treble) tersimpan
   tetapi belum memberi efek pada engine baru.
5. **Login masih prototype.** Tidak ada akun, token, atau kata sandi tersimpan.
   Backup/restore eksplisit dan sinkronisasi cloud belum ada (`allowBackup=false`).
6. **Ekstraksi string Indonesia belum tuntas.** Layar yang disentuh gelombang 2/3
   (Login, Playlist, Music) memakai `strings.xml`; beberapa layar lama masih punya teks
   langsung di Kotlin.
7. Data demo Music (`MusicMockData.loadDemoData`) masih dipakai saat pertama membuka aplikasi.
   Playlist demo disalin sekali ke Room; lagu demo tidak punya file sehingga tidak bisa diputar.
8. Queue (`music_queue_state`) sudah punya tabel dan repository, tetapi pemulihan antrean
   setelah proses mati belum di-wire ke `MusicPlayer`/`MusicSession`.
9. `MusicAvailability` menandai file hilang; pembersihan penanda hanya terjadi saat pindai
   berikutnya (tidak ada undo manual di UI).
10. Lint masih ±1.146 peringatan (0 error). Peringatan lama belum ditriase ulang di gelombang ini.

11. **Splash sinematik (video) belum diuji di perangkat.** Build, tes JVM, lint, dan audit statis
    dijalankan lokal; CI GitHub Actions adalah validator kedua sebelum merge. Belum dilihat berjalan:
    transisi splash sistem → video (kedip hitam), ketuk-untuk-lewati, keluar/kembali saat video
    berjalan, dan cadangan native bila dekoder perangkat gagal. Splash kini 8 dtk (sebelumnya 2,5 dtk).

12. **Pembaruan otomatis (0.9.6) belum diuji di perangkat.** Logika versi & parsing rilis
    tercakup 8 tes JVM baru; alur nyata (dialog muncul, unduh, installer terbuka, izin
    "instal aplikasi tidak dikenal") baru tervalidasi CI, belum di HP. Catatan penting:
    APK yang TERPASANG sebelum 0.9.6 tidak punya pemeriksa ini, jadi dialog update pertama
    yang bisa muncul adalah saat rilis **0.9.7+** terbit — v0.9.6 sendiri tetap dipasang manual.
