# Rencana & Status Tes (diperbarui: gelombang 8 — pembaruan otomatis)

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
| `update/AppUpdateTest` | pemilihan rilis penuh (draf/prarilis diabaikan), aset APK, parsing tag, perbandingan versi, format MB |
| Tes M1/M2 lain | Room/DAO, NovelStore, DataStore, MusicLogic, Library, `QueueDiffTest`, dll. |

Hasil terakhir (VM, Gradle 8.7, JDK 17, gelombang 8): **144 tes, 0 gagal**; `assembleDebug` (APK 15,8 MB) hijau; `lintDebug` divalidasi CI.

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

Splash sinematik:
11. Buka aplikasi dari launcher (cold start) → video langsung tampil tanpa kedip hitam; tulisan NOVERA utuh (juga di ponsel 20:9); setelah ±8 dtk masuk Onboarding.
12. Ketuk layar saat video berjalan → langsung ke Onboarding; tombol Back dari Onboarding tidak kembali ke splash.
13. Putar musik dari aplikasi lain (mis. Spotify) lalu buka Novera → musik tidak berhenti/menurun (video tanpa suara).
14. Tekan Home saat video berjalan, lalu buka kembali → langsung lanjut ke Onboarding (tidak memutar ulang, tidak crash).
15. Developer options → Animator duration scale = off → splash native singkat (±350 ms) lalu Onboarding.
16. Tablet/landscape → video utuh (contain) dengan latar navy, tanpa terpotong.

Pembaruan otomatis (0.9.6):
17. Pasang v0.9.6, lalu ada rilis penuh lebih baru di GitHub → buka aplikasi → dialog "Update Tersedia" tampil di layar utama dengan pil "Saat ini → Baru" dan tombol Unduh.
18. Ketuk Unduh → tampilan berubah "Mendownload…" + progress bar + "x / y MB" + persentase yang bertambah.
19. Tunggu selesai → installer sistem LANGSUNG terbuka; pasang → aplikasi ter-update tanpa uninstall.
20. Ketuk Batal saat unduh berjalan → unduhan berhenti, dialog menutup, tidak ada pemasangan setengah jadi.
21. Mode pesawat saat buka aplikasi → tidak ada dialog, aplikasi normal (cek gagal = senyap).
22. Versi terpasang sudah terbaru → tidak ada dialog sama sekali.
