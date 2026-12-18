# Rencana & Status Tes (diperbarui: gelombang 8 — perbaikan timeout splash video)

## Tes otomatis yang ada (JVM, tanpa emulator)

| Berkas tes | Cakupan |
|---|---|
| `util/StoryAutosaveTest` | debounce, antrean serial, versi anti-timpa, flush, status simpan |
| `util/ShuffleLogicTest` | Fisher-Yates, tidak ada ulangan berurutan, Previous dari riwayat |
| `util/MusicPrefsTest` | toggle UI → DataStore → terbaca lagi; default produk |
| `util/MusicScanReconcileTest` | kunci `media:<id>`, rekonsiliasi, tambah unduhan tanpa duplikat, sanitasi nama |
| `util/MusicDownloadsTest` | `IS_PENDING` dipublikasikan/dihapus, hanya versi penuh boleh unduh |
| `util/M4aAtomsTest` | atom sah, extended size 64-bit, payload melebihi batas, **fuzz 400 file rusak + semua pemotongan** |
| `util/ByteLruCacheTest` | batas byte, eviction LRU, `trimTo`, nilai lebih besar dari anggaran |
| `media/MusicUserDataRoomTest` | playlist + track, favorit, recent **bertahan setelah DB ditutup dan dibuka ulang** |
| `media/Media3WiringTest` | mapping `MediaItem`, service membuat `MediaSession` dengan `ExoPlayer` |
| `ui/auth/SplashVideoTimeoutsTest` | timeout surface 5 dtk terpisah dari first-frame 8 dtk; timer baru mulai setelah `prepareAsync`; first frame membatalkan timeout; fallback tidak jalan sebelum batas |
| Tes M1/M2 lain | Room/DAO, NovelStore, DataStore, MusicLogic, Library, `QueueDiffTest`, dll. (total 145 tes) |

Hasil terakhir (VM, Gradle 8.7, JDK 17, gelombang 8): **145 tes, 0 gagal**; `assembleDebug` (APK 15,7 MB, video `res/raw/novera_splash.mp4` sha256 `711c2be5…bd09bb` terpaket) dan `lintDebug` (0 error, 1145 warning) juga hijau.

## Perintah verifikasi

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
python3 tools/static_audit.py .
python3 tools/member_scan.py .
python3 tools/unresolved_scan.py .
python3 tools/check_room_safety.py .
python3 tools/check_ui_contract.py .
```

## Uji manual di perangkat (belum dijalankan di VM ini)

Pemutaran & Media3:
1. Putar lagu lokal → tekan Home → lagu tetap jalan; notifikasi media tampil; kontrol play/pause/next bekerja dari notifikasi dan lock screen.
2. Cabut headphone saat memutar → audio berhenti (audio becoming noisy).
3. Datang panggilan telepon → audio dijeda, lanjut sendiri setelah panggilan.
4. Tutup Now Playing lalu buka lagi → posisi lagu benar.
5. Matikan aplikasi dari recent apps saat memutar → sesi berhenti bila tidak memutar; bila masih memutar, notifikasi tetap ada.

Playlist/favorit/riwayat:
6. Buat playlist, tambah lagu, tandai favorit, putar lagu → force-stop → buka lagi: semuanya masih ada.
7. Pindahkan file lagu di pengelola berkas → pindai ulang → baris bertanda "File tidak ditemukan", playlist tidak berubah.

Unduhan:
8. Cari lagu internet → lagu preview 30 dtk: tombol unduh nonaktif + keterangan muncul.
9. Unduh lagu penuh → muncul di koleksi tanpa pindai manual; pindai ulang tidak membuat duplikat.
10. Putus jaringan saat unduh → tidak ada file/baris setengah jadi di MediaStore.

Splash sinematik (siapkan log: `adb logcat -c && adb logcat -s NoveraSplash`):
11. Buka aplikasi dari launcher (cold start) di Realme C15/C21 → video langsung tampil tanpa kedip hitam; tulisan NOVERA utuh (juga di ponsel 20:9); diputar sampai selesai (±8 dtk) lalu masuk Onboarding.
12. Log harus memuat urutan: `Menunggu SurfaceTexture (timeout 5000 ms)` → `SurfaceTexture available` → `MediaPlayer init` → `prepareAsync started` → `Menunggu frame pertama (timeout 8000 ms)` → `onPrepared: 1080x1920` → `Pemutaran video dimulai` → `MEDIA_INFO_VIDEO_RENDERING_START` (atau `surface_texture_updated`) → `Frame pertama tampil`, lalu `onCompletion: video selesai` sekitar 8 dtk kemudian. Tidak boleh ada `First-frame timeout`/`Video gagal` saat video normal.
13. Ketuk layar saat video berjalan → langsung ke Onboarding; tombol Back dari Onboarding tidak kembali ke splash.
14. Putar musik dari aplikasi lain (mis. Spotify) lalu buka Novera → musik tidak berhenti/menurun (video tanpa suara, volume 0).
15. Tekan Home saat video berjalan, lalu buka kembali → langsung lanjut ke Onboarding (tidak memutar ulang, tidak crash).
16. Tekan Home sebelum frame pertama (mis. segera setelah ikon sistem) lalu buka kembali → tidak crash, langsung lanjut ke Onboarding.
17. Developer options → Animator duration scale = off → splash native singkat (±350 ms) lalu Onboarding.
18. Tablet/landscape → video utuh (contain) dengan latar navy, tanpa terpotong.
19. Jika muncul `First-frame timeout` di log padahal layar diam di splash sistem lebih dari 13 dtk, catat waktu log dan spesifikasi perangkat; fallback native tetap berjalan setelah batas (5 dtk surface + 8 dtk first frame).
