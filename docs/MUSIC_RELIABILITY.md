# Music — Reliabilitas Pindai, Shuffle, dan Unduhan (M3 + M4)

Dokumen ini menjelaskan perilaku nyata kode Music setelah gelombang 2 (M3 + M4).
Sumber kode: `util/MusicAccess.kt`, `util/MusicAvailability.kt`, `util/MusicPlayer.kt`,
`util/MusicDownloads.kt`, `util/MusicLibraryIndex.kt`, `util/ShuffleLogic.kt`, `data/prefs/`.

## 1. Preferensi Music (M3) — sekarang persisten

- Sumber kebenaran: `MusicSettingsRepository` (Preferences DataStore, file `music_settings`).
- Jembatan: `util/MusicPrefs` membaca DataStore sekali saat aplikasi dibuka (`NoveraApp`),
  lalu mengikuti perubahan lewat Flow. Setter menulis ke DataStore di background.
- `MusicMockData.pref*` dan `excludedFolders` kini hanyalah **tampilan** dari `MusicPrefs`:
  kode UI lama tidak perlu diubah, tetapi nilainya bertahan setelah force-stop/restart.
- `MusicPlayer` memakai preferensi saat start (`bindContext`): shuffle default dan mode repeat.
  Mengubah shuffle/repeat dari UI juga menulis preferensi.

Batas jujur: playlist/favorit/riwayat di layar Music **masih** memakai `MusicMockData`
in-memory. Tabel Room-nya sudah ada (M1) dan dipakai untuk rekonsiliasi; pemindahan layar
playlist ke Room adalah pekerjaan lanjutan, bukan bagian M3.

## 2. Pemindaian media (M3)

| Sebelum | Sesudah |
|---|---|
| `if (scanning) return` — permintaan kedua dibuang diam-diam | peminta kedua menjadi **waiter** dan menerima hasil yang sama |
| `Thread { }` baru per pindai | satu `Executors.newSingleThreadExecutor()` (daemon) |
| hasil bisa diterapkan setelah batal | `generation` diperiksa sebelum menerapkan hasil |
| `DATA` (path) sebagai jalur utama | `contentUri` (`content://media/external/audio/media/<id>`) sebagai jalur utama; `path` hanya cadangan |

Callback `onDone(count)` / `onFail()` selalu dipanggil di main thread.

## 3. Rekonsiliasi identitas stabil (M3)

- Kunci lagu: `media:<MediaStore _ID>` (`MusicTrackKeys.media`), lihat `MusicAccess.trackKeyOf`.
- Setelah pindai sukses: `MusicAvailability.reconcile(previous, current)`.
  `missing = previous - current` (fungsi murni, diuji unit).
- **Tidak ada penghapusan**: playlist, favorit, riwayat, dan pengaturan Writing Ambience
  tidak disentuh saat file hilang. UI dapat memanggil `MusicAvailability.isMissing(key)`
  untuk menampilkan "File tidak ditemukan" (penanda, bukan hapus).

## 4. Shuffle (M3)

- `ShuffleLogic.fisherYates(size, random)` — satu permutasi penuh (Fisher-Yates).
- `ShuffleLogic.next(order, position, current, wrap, random)` — tidak pernah memutar lagu
  yang sama dua kali berturut-turut (antrean > 1), tidak mengulang sebelum putaran habis.
- `ShuffleLogic.prev(history, order, current, wrap)` — memakai riwayat; Previous kembali
  ke lagu yang benar-benar diputar sebelumnya.
- Kompatibel dengan Repeat: `OFF` berhenti di ujung permutasi, `ALL`/skip manual memutar
  putaran baru, `ONE` tetap mengulang lagu yang sama (ditangani `onCompleted`).
- `MusicPlayer.random` dapat diganti pada tes → hasil deterministik.

## 5. Unduhan (M4)

| Aspek | Perilaku |
|---|---|
| Hanya versi sah | `MusicNet.isDownloadable(track)` = `netFull && streamUrl != null && !unsupported`. Preview 30 detik ditolak dengan pesan `music_net_preview_only`. |
| API 29+ | `MediaStore.Audio` + `IS_PENDING = 1` → alirkan byte → `IS_PENDING = 0`. Tidak memuat file ke RAM (buffer 64 KB). |
| API 24-28 | Izin `WRITE_EXTERNAL_STORAGE` diminta runtime; tanpa izin unduhan ditolak dengan pesan. Nama file disanitasi; setelah tulis `MediaScannerConnection.scanFile`. |
| Gagal/batal | Blok `finally` di `MusicDownloads.saveStream` memanggil `abort(uri)` (hapus baris pending + file) atau `file.delete()`. |
| Masuk koleksi | `MusicLibraryIndex.addDownloaded` menambahkan lagu dengan **Content URI**; kunci `media:<id>` sama dengan hasil pindai → tidak duplikat saat rescan. |
| Ketergantungan `DATA` | Dihapus dari jalur unduhan. Pemutaran lokal memakai Content URI lebih dulu. |

Batas jujur: karena byte dialirkan (tidak ada file penuh di RAM), **tag ID3 tidak lagi
ditulis ulang** saat unduh. Sampul tetap disimpan sebagai sidecar `jpg` (Pictures/Novera),
lirik tetap diambil LRCLIB di layar Lirik. Perilaku ini berbeda dari r1.11 dan disengaja
demi memori + kebersihan `IS_PENDING`.

## 6. Tes yang mengunci perilaku ini

| Berkas | Yang dibuktikan |
|---|---|
| `test/.../util/MusicPrefsTest.kt` | toggle UI → DataStore → terbaca lagi; default produk |
| `test/.../util/MusicScanReconcileTest.kt` | kunci stabil, rekonsiliasi, tambah lagu unduhan tanpa duplikat, sanitasi nama |
| `test/.../util/ShuffleLogicTest.kt` | Fisher-Yates, tanpa ulangan berurutan, Previous dari riwayat, deterministik |
| `test/.../util/MusicDownloadsTest.kt` | `IS_PENDING` dipublish saat sukses, dihapus saat gagal, hanya lagu penuh boleh unduh |
