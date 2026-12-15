# Novera Music — Design & Prototype Handoff untuk Claude

> Tahap: UI/UX + prototype native Android (Kotlin + XML) untuk modul **Novera Music Studio**
> pada proyek induk Novera (M0 r5 sebagai basis). Dibuat oleh Z.ai, 12 Desember 2026.
> Dokumen pendamping: `docs/Novera_Music_File_Manifest.md` (daftar file baru/berubah).

## 1. Tujuan Music Studio

Pemutar musik lokal perangkat yang terintegrasi ke Novel Writing Studio:
1. **Local Music Player** — pindai & tampilkan audio lokal (lagu/album/artis/folder), playlist,
   antrean, kontrol pemutaran, Now Playing.
2. **Writing Ambience** — musik pendamping menulis: pilih lagu/playlist, panel musik dari Editor,
   sleep timer, timer sesi menulis (15/25/45/60/kustom).

Pernyataan produk: “Your Music. Your Stories. Your World.” — Bahasa UI: Indonesia.

## 2. Batas scope yang dikerjakan Z.ai

- UI lengkap + navigasi + state, dengan **mock data satu sumber** (`MusicMockData`, contoh orisinal).
- Interaksi pemutaran adalah **prototype state** (`util/MusicPlayer`) — TIDAK ada audio engine,
  TIDAK ada service, TIDAK ada permission runtime nyata, TIDAK ada dependency baru (tanpa Media3).
- Integrasi ke aplikasi induk dibatasi 6 titik (bagian 10). Tidak ada tab kelima; FAB utama,
  splash, launcher icon, dan seluruh fitur novel tidak berubah.

## 3. Peta navigasi Music

```
Home (ikon header + kartu pintasan) ─┐
Editor (ikon music → panel sheet) ───┤
                                     ▼
                    Music Hub (gate izin/pindai/kosong/gagal → konten)
   ├─ Songs (chips filter, sort/filter sheet)  ─ Track Actions sheet ─ Detail/Album/Artis
   ├─ Albums → Album Detail (Play All/Acak, track list)
   ├─ Artists → Artist Detail (album horizontal + lagu)
   ├─ Folders → Folder Detail
   ├─ Playlists → Playlist Detail ─ Playlist Edit (buat/edit) ─ Picker
   ├─ Writing Ambience (presets, sesi menulis) ─ Picker (track/playlist)
   ├─ Search Music (kategori, recent, no-results)
   └─ Now Playing ─ Queue (aksi per item, clear w/ konfirmasi) ─ Sleep Timer sheet
Mini Player (Home/Library/Planning/Settings; GONE saat idle) → Now Playing
Music Settings (dari overflow Hub; 6 grup + keadaan demo)
```

Back stack: masuk dari Editor → back kembali ke Editor (panel sheet menutup ke konteks Bab);
masuk dari Home → back ke Home. Semua activity Music memakai `finish()` biasa.

## 4. Daftar layar / layout / class

| Spesifikasi | Layar | Layout | Class |
|---|---|---|---|
| A | Music Hub | activity_music_hub.xml | MusicHubActivity |
| B | Songs | activity_music_songs.xml | MusicSongsActivity |
| C | Albums | activity_music_albums.xml | MusicAlbumsActivity |
| D | Album Detail | activity_music_album_detail.xml | MusicAlbumDetailActivity |
| E | Artists | activity_music_artists.xml | MusicArtistsActivity |
| F | Artist Detail | activity_music_artist_detail.xml | MusicArtistDetailActivity |
| G | Folders | activity_music_folders.xml | MusicFoldersActivity |
| H | Folder Detail | activity_music_folder_detail.xml | MusicFolderDetailActivity |
| I | Playlists | activity_music_playlists.xml | MusicPlaylistsActivity |
| J | Create/Edit Playlist | activity_music_playlist_edit.xml | MusicPlaylistEditActivity |
| K | Playlist Detail | activity_music_playlist_detail.xml | MusicPlaylistDetailActivity |
| L | Now Playing | activity_music_now_playing.xml | MusicNowPlayingActivity |
| M | Queue | activity_music_queue.xml | MusicQueueActivity |
| N | Search Music | activity_music_search.xml | MusicSearchActivity |
| O | Writing Ambience | activity_music_writing_ambience.xml | MusicWritingAmbienceActivity |
| P | Picker (track/playlist) | activity_music_picker.xml | MusicPickerActivity (5 mode) |
| Q | Sleep Timer | sheet_music_sleep_timer.xml | MusicSheets.sleepTimerSheet |
| R | Music Settings | activity_simple_settings.xml (basis induk) | MusicSettingsActivity |
| S | Permission & Scan | activity_music_permission.xml + sheet_music_permission.xml | MusicPermissionActivity + MusicSheets.permissionSheet |

Sheet/dialog: Track Actions, Album Actions, Playlist Actions, Queue Actions, Sort/Filter,
Sleep Timer, Editor Panel, Scan Progress, Track Details, Permission — semua layout XML bertema
(`bg_sheet`, handle, close). Konfirmasi (hapus playlist, keluarkan lagu, clear queue, dsb.)
memakai `MaterialAlertDialogBuilder` bertema tema Novera (pola DetailSheet r5).

Keadaan yang didesain: gate izin (belum/ditolak/permanen), pindai (progress jujur, tanpa
persentase palsu), gagal pindai (+detail), perpustakaan kosong (2 CTA), kosong-karena-filter
(+kembali ke Semua), kosong playlist/antrean, error pemutaran (+retry demo), format tidak
didukung (dialog), metadata hilang (judul = nama file, “Artis tidak diketahui”), artwork
hilang (MusicArt fallback), penyimpanan tak terbaca (retry), sesi selesai.

## 5. Komponen reusable Music

- `util/MusicArt` — artwork fallback 1:1 (gradien cover token + disc/not), varian via hash id.
- `util/MusicSheets` — semua bottom sheet bertema + `listSheet()` generik untuk menu overflow
  (mendukung item disabled “· Segera tersedia”, item danger).
- `util/MusicPlayer` — state prototype (bagian 11) + SleepTimer + WritingSession (ticker independen).
- `util/MusicLogic` + `MusicLogicTest` (9 tes JVM, ikut CI) — filter/sort/search/queue/durasi/keadaan hub.
- Adapter: `TrackAdapter` (grid/list/mini + fav + badge unsupported + long-press), `AlbumAdapter`,
  `ArtistAdapter`, `FolderAdapter`, `PlaylistAdapter`, `QueueAdapter`, `MusicSearchAdapter`,
  `RecentAdapter` (chip pencarian terakhir).
- Layout dasar: `bg_music_mini`, `bg_music_seek` (layer-list), `bg_music_play_fab`, `bg_music_ctrl(_on)`,
  `view_music_mini_player.xml`; ikon `music_*` (19 vektor, stroke keluarga proyek).

## 6. Design tokens yang dipakai

Semua warna dari token induk (values/values-night): bg/surface/surface_2/surface_3, border,
text_primary/secondary/tertiary, gold(+grad, dim, line), cyan, success/warning/error, cover_a..d.
Tidak ada hex baru di drawable/layout Music; `MusicArt` memakai R.color.gold_strong/gold_text.
Dimensi baru: `dimens_music.xml` (mini 60dp, row art 44/40dp, NP art 264dp, play 72dp, ctrl 46dp).
Semua string Music ada di `values/strings_music.xml` (±150 entri) — tidak ada teks hard-coded
di layout/Kotlin baru. Radius/elevation mengikuti token (kartu 16dp, sheet 24dp atas).

## 7. Interaksi prototype yang sudah berfungsi

- Hub: gate izin → izinkan (simulasi) → pindai (sheet, cancel) → konten; overflow (pindai ulang,
  pengaturan, bantuan); hero Now Playing (play/pause mock, progress, buka Now Playing);
  5 akses cepat; terakhir diputar/baru ditambahkan (horizontal); kartu Writing Ambience; status.
- Songs/Albums/Artists/Folders: buka detail, putar (queue = daftar konteks), menu per item,
  sort (6 opsi) & filter (3) via sheet; kosong-karena-filter punya tombol kembali.
- Album/Artist/Folder Detail: Play All, Acak (set shuffle), daftar lagu, overflow tambah antrean.
- Playlists: buat/edit (validasi nama), detail (play/acak/tambah lagu via Picker, keluarkan
  lagu dengan konfirmasi — file asli aman, hapus playlist dengan konfirmasi).
- Now Playing: play/pause (ikon berubah), next/prev, seek (SeekBar 0–100 → detik), waktu
  saat ini/total sinkron state, favorit (isi ikon), shuffle/repeat (OFF→ALL→ONE, latar aktif),
  queue, sleep timer, overflow (detail/album/artis/pengaturan + Output perangkat disabled
  “Segera tersedia”), panel error demo + retry, tanpa lagu = kontrol disabled + petunjuk.
- Queue: kartu “Sedang diputar”, daftar berikutnya, putar sekarang (jumpTo), naik/turun,
  hapus item, kosongkan (konfirmasi; file asli aman), kosong state.
- Search: realtime, kategori chips, recent (klik mengisi query), tanpa hasil menyertakan query.
- Writing Ambience: pilihan lagu/playlist (dari Music Library/Picker), preset chips (hanya
  mengelompokkan tag), daftar lagu preset, play/pause, sesi menulis 15/25/45/60/kustom,
  mulai/jeda/lanjut/akhiri, countdown, catatan target kata “tidak tersambung (demo)”.
- Editor: ikon music → panel (track terakhir, play/pause, pilih lagu/playlist, sesi,
  Buka Music Studio; tutup kembali ke Bab tanpa kehilangan konteks).
- Mini Player: muncul saat ada track, sinkron judul/artis/ikon, tap → Now Playing, close →
  clearSession, hidden saat idle (FAB kembali persis ke posisi semula).
- Music Settings: 6 grup lengkap + saklar keadaan demo (gagal pindai, error pemutaran,
  lagu tidak didukung, izin ditolak) + reset keadaan demo.

## 8. Mock data & keterbatasannya

Satu sumber: `data/MusicMockData.kt` (in-memory; hilang saat proses mati — sama seperti
`MockData` novel). Isi: 10 track orisinal (“Midnight Pages”, “Quiet Orbit”, “Rain on the
Window”, “First Light”, “Paper Lanterns”, “Ink and Ember”, “Café at Wintertime”, “Nightfall
Typing”, “Gentle Static”, “audio_2026_rec” [metadata sebagian]), 3 artis, 3 album, 3 folder,
3 playlist (satu kosong untuk state), urutan recent, konteks Writing terakhir, preferensi.
Keterbatasan: tidak ada artwork bitmap, tidak ada durasi nyata, `mt10` sengaja
`unsupported=true` untuk demo dialog, recents/added adalah label contoh.

## 9. Permission states yang didesain (UI, belum runtime)

Belum diminta (penjelasan + “Izinkan Akses Musik” + “Nanti Saja”), Granted→pindai (progress
indeterminate jujur + cancel), Denied (coba lagi + buka pengaturan), Permanently (panduan
bahasa awam), gagal pindai (pesan ramah + detail tersembunyi), audio tidak ditemukan (2 CTA),
format tidak didukung, metadata/artwork hilang, penyimpanan tak terbaca.
CATATAN KONTRAK: prototype TIDAK mendeklarasikan permission di manifest; Claude menambahkan
`READ_MEDIA_AUDIO` (API 33+) + `READ_EXTERNAL_STORAGE` maxSdk 32 saat implementasi.

## 10. Integrasi ke aplikasi induk — 6 titik (file lama yang disentuh)

| # | File lama | Perubahan | Alasan |
|---|---|---|---|
| 1 | AndroidManifest.xml | +18 `<activity>` Music (semua exported=false) | rute navigasi |
| 2 | res/layout/activity_main.xml | +`<include musicMini>` (GONE) di atas BottomNav; anchor FAB: `bottomNav → musicMini` | host mini player; saat GONE posisi FAB identik persis (widget GONE = titik, margin nol) |
| 3 | ui/main/MainActivity.kt | +`renderMini()` + listener add/remove di onResume/onPause | sinkron state, tanpa listener menggantung |
| 4 | res/layout/fragment_home.xml | +`musicBtnHome` (ikon header, sebelum bel) +`musicCardHome` (kartu penuh di bawah Pintasan) | titik akses Home; tidak menggeser komponen lama |
| 5 | ui/main/HomeFragment.kt | +2 binding → MusicHubActivity | navigasi |
| 6 | res/layout/activity_editor.xml + ui/editor/EditorActivity.kt | +`musicBtnEditor` di top bar + binding → `MusicSheets.editorPanel` | akses Writing Ambience dari Editor |
Tidak disentuh: bottom nav (4 item), FAB (view & perilaku), splash, launcher, fitur novel lain.

## 11. Kontrak UI: mini player / notifikasi / lock screen / background

- Mini player (view_music_mini_player): state idle=GONE; playing/paused=ikon music_play/pause;
  tap area → Now Playing; close → clearSession. Buffering tidak dipalsukan; error memakai
  panel Now Playing.
- Notifikasi media (spesifikasi, bukan implementasi): MediaStyle — artwork, title, artist,
  prev, play/pause, next; action tap content → Now Playing; dibuat Claude via
  Media3 `MediaSessionService` + `MediaStyleNotificationHandler`.
- Lock screen/headset/Bluetooth: kontrol transport via MediaSession (play/pause/next/prev);
  Settings Music hanya menampilkan preferensi deskriptif.
- Background: UI saat ini menahan state di `MusicPlayer` (object); Claude mengganti dengan
  service sehingga pemutaran lanjut antar Activity — panel editor tidak menghentikan musik.
- State service (untuk Claude): serviceActive / playbackActive / paused / stopped / error →
  UI yang sama dengan state MusicPlayer (satu pemetaan).

## 12. Belum terhubung ke engine audio (pekerjaan Claude)

MediaStore discovery, runtime permission, Media3 ExoPlayer, MediaSessionService, media
notification, lock-screen & BT controls, audio focus, playlist & queue persistence,
background lifecycle, sleep timer nyata (di komponen playback/WorkManager), sinkron target
kata Writing Session dengan Editor (kontrak: Editor menyediakan wordcount per Bab; saat ini
UI menampilkan “tidak tersambung (demo)”).

Pemetaan migrasi `MusicPlayer` → controller: play(track,queue)→setMediaItem+prepare+play;
toggle→play/pause; next/prev→seekToNext/Previous; seekTo→seek; jumpTo→seekTo(index);
addToQueue/playNextInQueue→addMediaItem; removeFromQueue/moveQueue→moveMediaItem;
clearSession→stop+clear; positionProgress→currentPosition/duration; SleepTimer/WritingSession
→ komponen playback/WorkManager.

## 13. Pemeriksaan yang benar-benar dijalankan (jujur)

Lingkungan Z.ai TIDAK memiliki Gradle/Kotlin compiler/Android SDK — build & tes APK adalah
tugas CI (aturan handoff induk §6: compiler = satu-satunya validator sah). Yang dijalankan:
- `tools/static_audit.py .` → **LULUS, 0 blocker** (XML well-formed, referensi R/@resource,
  import, R.id per layout, manifest, kurung, induk style, atribut terverifikasi, enum,
  id ganda, dimens). Tambahan terverifikasi: `thumb`, `thumbOffset` (atribut resmi SeekBar).
- `tools/member_scan.py .` → 0 anggota hilang; `tools/unresolved_scan.py .` → 0.
- Warning tersisa: kategori yang sudah ditunda di handoff induk (hex tema kertas editor,
  heuristik anggota framework). Tidak ada blocker baru.
- `./gradlew`, unit test, lintDebug: **tidak dijalankan** (tidak tersedia) — jalankan CI.
- Screenshot: tidak dapat diambil (tidak ada emulator) — daftar 20 titik QA visual ada di
  spesifikasi §15.D dan siap diuji setelah APK dari CI dipasang.

### Revisi r1.1 — perbaikan kompilasi CI (21 error, 7 akar masalah)
CI pertama modul Music gagal di `compileDebugKotlin` (21 error unik). Semua telah diperbaiki:
(1) 9 import paket salah `com.novera.app.util.MusicSheets` dihapus — kelasnya satu paket
`ui.music` dengan pemakainya (checker import baru mencegah kejadian ulang);
(2) `MusicTrack.favorite` & `MusicPlaylist.name/desc` menjadi `var` (fitur favorit & edit
playlist); (3) `MusicPickerActivity.start(context, mode)` ditambahkan di companion;
(4) `MusicPlayer.rememberRecent` memakai receiver eksplisit (bukan `with` tanpa cakupan);
(5) progress hero memakai `MusicPlayer.positionProgress()` (bukan di MusicTrack);
(6) "Kosongkan Antrean" memakai `MusicPlayer.clearUpcoming()` (index tidak lagi diisi dari
luar objek); (7) `RecentAdapter` tidak lagi `private` di file terpisah.
Tools ditambah `scripts`-ekuivalen: cek import-paket & cek visibilitas (0 temuan).

### Revisi r1.2 — kebocoran visibilitas di RecentAdapter (3 error CI)
Membuat `RecentAdapter` publik (r1.1) mengekspos `RecentVH` yang masih
`private-in-file` sebagai type-argument supertype + tipe kembalian/parameter.
Perbaikan: `RecentVH` menjadi publik (satu-satunya pola serupa di proyek; VH lain
adalah `inner class` di dalam adapter sehingga aman). Checker import/visibilitas
kini juga mendeteksi "publik mengekspos tipe private-in-file" — diuji negatif
terhadap pola lama: 3/3 lokasi tertangkap (supertype, return type, parameter).

### Revisi r1.3 — benturan signature JVM (3 error CI) + sapu menyeluruh
`MusicPlayer.notifyAll()` dan helper `notify()` di objek nested `SleepTimer`/`WritingSession`
menabrak metode **final** `java.lang.Object` (Accidental override — tidak bisa ditimpa di
Kotlin). Semua diganti nama menjadi `broadcast()` (29 referensi, seluruhnya internal
MusicPlayer.kt; tidak ada pemanggil di luar objek). Pelajaran penting: K2 melaporkan
diagnostik "fase lanjut" (accidental override, platform clash, visibility leakage) hanya
setelah diagnostik fase awal pada file itu bersih — itulah kenapa error muncul bergelombang
antara run CI. Dua checker baru menutup kategori itu:
`check_jvm_clashes.py` (metode final Object, duplikat signature terhapus, val↔fun clash,
getter clash — uji negatif 4/4 kategori & 0 false positive pada objek anonim/local fun/
kelas lokal/companion) dan `check_resources.py` (referensi R.* vs res, duplikat values
per-qualifier, @ref layout, manifest↔kelas Activity termasuk resolve nama relatif dan
skip kelas abstract; uji negatif 2/2). Sapu menyeluruh hasil: LULUS — 368 string,
41 color (termasuk ColorStateList di res/color: chip_text, nav_item), 145 drawable,
91 layout, 531 id, 51 activity, XML valid, 0 duplikat values.

### Revisi r1.7 — lima bug lapangan + bar dinamis global kecil + panel Efek Audio
Laporan lapangan r1.6 (4 screenshot) mengungkap LIMA akar berbeda. (1) "Ganti lagu A→B
di Bab tidak bisa": MusicPickerActivity MODE_WRITING_TRACK hanya menyimpan
lastWritingTrackId tanpa memanggil MusicPlayer.play — pengguna harus buka Now Playing,
tekan silang, baru pilih lagu. Kini memilih lagu/playlist LANGSUNG memindahkan
pemutaran (queue = seluruh perpustakaan / lagu playlist). (2) "Next malah berhenti":
step() dengan antrean 1 lagu langsung stop. Kini skip manual (next/prev) SELALU
berpindah — ensureSkipQueue mengisi antrean dari perpustakaan bila ≤1 lagu dan ujung
antrean berputar; maju otomatis di akhir lagu tetap menghormati repeat. (3) "Lirik
telat": posisi hanya di-refresh 1 Hz dan dibulatkan detik. Kini MusicPlayer.positionMs()
— engine nyata membaca currentPosition saat diminta (presisi penuh), demo memakai
anchor elapsedRealtime × kecepatan; ticker 250 ms; MusicLyrics.currentLine ber-pre-roll
250 ms; Now Playing & layar Lirik memakai ms. (4) "Studio music kosong" — ROOT CAUSE
KEDUA layar kosong (r1.6 sudah benar memperbaiki crash MusicArt, tapi ada bug layout
terpisah): activity_music_hub.xml menyusun hubState (FrameLayout) DAN hubContent
(NestedScrollView) sama-sama layout_height="match_parent" dalam LinearLayout vertikal →
hubContent selalu tinggi 0 → state CONTENT (izin + pindai sukses) merender layar kosong;
fix: 0dp + weight=1 + visibilitas eksklusif di render(). (5) "Bagian atas picker
kosong": pickerState & rvPicker sama-sama weight 1 → FrameLayout state yang kosong
mengambil separuh layar; kini state GONE bila daftar tampil. BAR DINAMIS (permintaan
"kecil, di paling atas tengah, hanya menampilkan lirik, tetap ada saat menulis/
menjelajah kecuali dimatikan"): MusicDynamicBarView dirancang ulang menjadi TextView
pil kecil (teks lirik 11.5sp, lebar maks 72% layar, fallback judul) yang mengetik
sendiri 250 ms; dipasang GLOBAL oleh MusicOverlay (baru, ActivityLifecycleCallbacks di
NoveraApp) di setiap Activity kecuali Now Playing & Lirik; ketuk membuka Now Playing;
bar besar r1.6 di Hub/NP dihapus; saklar tetap di Pengaturan & tombol NP. PANEL EFEK
(permintaan "atur kecepatan lambat–cepat, nada, suara/vokal, kunci agar connect"):
tombol "Efek Audio" di Now Playing membuka sheet_music_fx — Kecepatan 0.50–2.00x via
PlaybackParams.setSpeed (API 23; minSdk 24 aman), Nada −6..+6 semitone via
PlaybackParams.setPitch (keberadaan metode DIVERIFIKASI ke dokumentasi sebelum
dipakai), Kunci hubungkan (speed ↔ pitch saling mengikuti), Mode suara
Datar/Vokal/Bass/Treble via Equalizer + BassBoost nyata pada audioSessionId engine
(penguatan pita per frekuensi tengah; Bass = sub +5000 mdB + BassBoost 800).
Efek diterapkan ulang pada setiap engine baru; track demo mengikuti kecepatan pada
simulasi (EQ/pitch no-op jujur). CI: setup-java v4→v5 di 3 workflow (checkout@v4 dan
catatan Node 20 / "Gradle Wrapper belum lengkap" adalah warning informatif — workflow
Generate Gradle Wrapper tetap tersedia untuk menstabilkan wrapper).

### Revisi r1.11 — matcher Audius berbasis kata + unduhan ber-diri-sendiri (ID3: sampul & lirik)

Tiga keluhan lanjutan r1.10. (1) Masih 30 detik: uji live `api.audius.co/v1/tracks/
search?query=FUNK SIGILO` dari sandbox menunjukkan katalog Audius memang gemuk (genre
"Funk" langsung muncul) tetapi judul Audius berantakan ("01 - DEBOXE ELETROFUNK -
RITMADA SIGILOSA - DJ L30 SC") — matcher r1.10 (judul persis/saling-memuat) tak mungkin
menemukannya. `fullSync` baru: `audiusMatch(q, nt, artist, durSec, tol, needArtist)` —
kandidat diterima bila SEMUA kata judul ternormalisasi (≥3 huruf; `normText` membuang
isi kurung/tanda baca) muncul sebagai SUBSTRING di judul kandidat, durasi selisih ≤
max(8 dtk, 3%), delta terkecil yang menang; dua tahap — (1) query "artis judul" tol
ketat tanpa syarat artis, (2) query "judul" saja tol max(2×, 15 dtk) dengan artis
wajib terlihat (nama user Audius / di dalam judul); `httpGetFast` (6/8 dtk) supaya
fallback preview tidak membuat pengguna menunggu lama. (2) Cover & lirik tidak ikut:
sampul sidecar sebelumnya ke Music/Novera via MediaStore.Images — API 29+ menolak
RELATIVE_PATH di luar Pictures/DCIM (gagal senyap) → kini Pictures/Novera. Tambahan
utama: unduhan MP3 kini BER-DIRI-SENDIRI — `id3Tag()` menyusun ID3v2.3 (TIT2/TPE1/
TALB enc 0x01 UTF-16LE+BOM; APIC enc 0x00 mime image/jpeg type 3; USLT "eng" berisi
LRC LRCLIB — parser `readId3Uslt` MusicLyrics memilih teks ber-timestamp sehingga
lirik sinkron hidup untuk lagu lokal) dan `withId3()` menyisipkan di depan sambil
melepas ID3 lama; layout DIVALIDASI offline `scripts/test_id3_layout.py` + ffprobe
(title/artist/album/lyrics/attached-pic terbaca semua) sebelum transkripsi ke Kotlin.
Kolom MediaStore TITLE/ARTIST/ALBUM juga diisi saat insert → perpustakaan tak lagi
"Artis tidak diketahui". (3) API key: key berbayar TIDAK membuka lagu penuh Apple/
Deezer (perlu lisensi label); sumber penuh tanpa key tetap Audius; archive.org tak
terjangkau dari sandbox (tidak dikirim tanpa verifikasi); Jamendo/FMA butuh key gratis.
Versi: versionCode 4, versionName 0.9.3-demo.

### Revisi r1.10 — versi penuh otomatis via Audius + unduhan penuh + badge preview

Dua keluhan paket r1.9: putar internet cuma 30 detik, dan unduhan "tidak tersimpan".
Akar keduanya satu: sumber Apple/Deezer resminya hanya menyediakan preview 30 detik
(`netFull = false` di `dzTrackFrom`/`netTrackFrom`), durasi di daftar adalah durasi
penuh metadata — dan unduhan pun menyimpan file preview 0:30 ke Music/Novera (itu
terlihat sebagai entri "· Novera 0:30" di perpustakaan, bukan hilang).

Mekanisme (MusicNet): `withFullStream(t, cb)` — (a) lagu Audius: `refreshAudius()`
mengikuti ulang redirect `/tracks/{id}/stream` tiap diputar/unduh agar URL CDN yang
ber-tanda-tangan selalu segar (id asal baru disimpan di `MusicTrack.netOriginId`);
(b) preview Apple/Deezer: `fullSync()` mencari `audius.co/v1/tracks/search?query=
"artis judul"` (limit 10), menyaring kandidat dengan durasi selisih ≤ max(8 dtk, 3%),
menskor judul ternormalisasi (`normText`: huruf kecil, buang isi kurung/tanda baca;
`titleScore` persis=2, memuat=1) + kecocokan artis (`artistMatch`); diterima bila
skor ≥ 2 (judul persis, ATAU judul mirip + artis cocok) → `copy(streamUrl = CDN,
netFull = true, netOriginId = id)`. Hasil (termasuk negatif) di-memo per sesi
(`fullMemo`) agar pencarian tak diulang antar putar. Fallback selalu lagu asli.

Pemakaian (MusicNetActivity): `playFrom()` memanggil `withFullStream` sebelum
`MusicPlayer.play` (toast "Mencari versi penuh di Audius…" untuk kandidat preview),
lalu `upgradeQueueInBackground` menaikkan sisa antrean (`MusicNet.upgradeQueue`) dan
mengganti `MusicPlayer.queue` hanya bila lagu awal masih berjalan dan antrean belum
diganti pengguna; "Putar berikutnya" dan jalur Lirik juga lewat `withFullStream`.
Unduhan: `download()` dan `downloadAlbum()` memakai `fullSyncNow` per lagu sehingga
file yang tersimpan versi penuh bila ada; wadah byte benar (Audius/Deezer = .mp3,
Apple = .m4a) dan pesan sukses menyebut "— lagu penuh (Audius)". UI: baris preview
bertanda "(preview 30 dtk)" (Apple kini juga membawa `netProvider`), baris penuh
"(penuh)". Versi: versionCode 3, versionName 0.9.2-demo.

### Revisi r1.9 — Musik Internet gemuk: multi-provider, lagu penuh, album, sampul, lirik pas, fix kedip
Lima permintaan pengguna setelah r1.8 jalan di CI:
(1) MULTI-PROVIDER + LAGU PENUH — MusicNet kini adapter tiga sumber digabung paralel
(CountDownLatch, timeout 9 dtk, sumber gagal diabaikan): Apple iTunes (preview resmi
30 dtk), Deezer public API (preview resmi 30 dtk; CDN bisa diblok operator — jika
gagal sumber lain tetap tampil), dan Audius api.audius.co — musisi independen,
streaming & unduhan lagu PENUH gratis/legal; endpoint /v1/tracks/{id}/stream berupa
redirect 302 ke CDN sehingga resolveStream() mengikuti redirect (maks 5) paralel per
lagu agar MediaPlayer/unduhan langsung memakai URL final (terverifikasi curl:
search 200 OK, stream 302 → creatornode). MusicTrack +2 field (netProvider, netFull);
badge sumber + "penuh" tampil di baris daftar; Toast pemutar membedakan lagu penuh.
(2) MODE LAGU/ALBUM + UNDUH ALBUM — chip pencarian di dashboard Musik Internet
(Lagu | Album + chip sumber Semua/Apple/Deezer/Audius, tersimpan SharedPreferences
"music_net"); mode Album mencari entity=album (Apple) + /search/album (Deezer)
→ item_music_net_album; ketuk album → sheet_music_net_album: daftar lagu album
(albumTracks: lookup entity=song / album/{id}, preview kosong di-fetch per track),
tombol Unduh Album berurutan dengan progres per lagu, atau unduh satu lagu saja
(dua-duanya dipenuhi). Audius tidak punya album → empty state jujur.
(3) SAMPUL IKUT UNDUH — downloadNow menyimpan gambar sampul ukuran terbesar
(bigArt: Apple 600x600, Deezer cover_xl, Audius 1000x1000) sebagai jpg di folder
yang sama; lagu tunggal → "<Artis - Judul>.jpg", album → sub-folder
Music/Novera/<Album>/ berisi lagu-lagu + cover.jpg sekali di depan (MediaStore
Images API 29+ / file+MediaScanner API 24-28); unduhan Audius .mp3 (audio/mpeg).
(4) LIRIK PAS — LRCLIB /api/get kini menyertakan album_name + duration;
/api/search memilih kandidat synced dengan durasi PALING DEKAT ke lagu (bukan
sekadar hasil pertama), fallback plain terdekat.
(5) FIX COVER KEDIP — akar: MusicCover.bind jalur internet selalu setCover(null)
dulu lalu bitmap via main.post (terlambat 1 frame), dan Now Playing/mini player
re-bind tiap tick → kedip tiap detik (terlihat di video pengguna). Kini:
MusicNet.cachedArt() sinkron — cache hit langsung setCover tanpa clear;
MusicNet.art() direfactor ke artFromUrl() (pola tag sama, dipakai baris album).

### Revisi r1.8 — Musik Internet: cari & dengarkan pakai kuota, lirik sinkron, unduh
Fitur lengkap baru atas permintaan pengguna ("tombol lagu dengan internet di Music
Studio, mencari + mendengarkan dengan kuota + ada lirik, bisa download, menu detail
dari dashboard home, saat mendengarkan ada lirik + stop + skip"):
(1) SUMBER JUJUR TANPA API KEY — iTunes Search API (metadata + artwork + previewUrl:
potongan RESMI 30 detik dari Apple untuk preview) dan LRCLIB lrclib.net (lirik sinkron
format LRC komunitas — langsung cocok dengan parser MusicLyrics, jadi bar dinamis r1.7,
layar Lirik, dan Now Playing otomatis sinkron juga untuk lagu internet). Deezer diblokir
CDN dari sandbox — dipilih iTunes+LRCLIB yang terverifikasi via curl (search, lookup
batch, dan LRCLIB bahkan menemukan lagu contoh pengguna dengan syncedLyrics=true).
(2) MusicNet.kt (util) — search(q), popular(), lyrics(track), download(track), art:
executor tunggal + callback thread utama (pola MusicLyrics.load); artwork via thread
daemon + LruCache memori; lirik di-cache memori + file cacheDir/netlyrics (hemat kuota,
tak diulang antar sesi); daftar populer = chart RSS Apple → lookup batch, fallback
3 preset pencarian; unduhan menulis ke Music/Novera via MediaStore (API 29+) atau
folder Music publik + MediaScanner (API 24-28) — masuk perpustakaan lokal.
(3) MusicPlayer — realTrack() sekarang = path lokal ATAU streamUrl; engineStart()
setDataSource(Uri) untuk streaming; lagu internet tidak masuk riwayat perpustakaan
lokal (rememberRecent guard). Kontrol stop/skip/antrean/lirik sama persis dengan lagu
lokal (permintaan "lirik bisa stop dan skip ke lagu selanjutnya" otomatis terpenuhi).
(4) MusicNetActivity + 3 layout — daftar populer + kotak pencarian + empty/error state
jujur (cek kuota) + tombol unduh per baris + sheet detail (Putar sekarang / Putar
berikutnya / Unduh / Lihat Lirik + keterangan sumber). Ketuk baris = putar dengan
antrean seluruh daftar lalu buka Now Playing.
(5) ENTRY — tombol globe di dashboard Home (netBtnHome, HomeFragment) dan quick access
"Internet" di Hub (qaNet, item keenam row quick access); Now Playing menampilkan
artis/album internet (netArtist/netAlbum di MusicTrack) dan menonaktifkan pintasan
album/artis yang tak ada di katalog lokal.
(6) MANIFEST — permission INTERNET + WRITE_EXTERNAL_STORAGE (maxSdk 28) + activity
terdaftar; HTTPS saja tanpa cleartext. MusicTrack bertambah 4 field nullable
(streamUrl, netArtUrl, netArtist, netAlbum) — semua default null, model lokal tak berubah.

### Revisi r1.7.3 — lirik bersih dari stamp, pil naik ke status bar, marquee, transisi halus
Empat permintaan pengguna pada r1.7.2, semua terbukti lewat screenshot:
(1) LIRIK "DIBACA" PENUH ANGKA: lagu "Oh My Little Baby Boy" memakai Enhanced LRC
(A2 extension) — stamp per kata `<mm:ss.xxx>` inline + penanda bagian `v1:` hidup DI
DALAM teks baris. Parser hanya menangkap stamp `[...]` di awal baris, jadi seluruh
stamp inline bocor ke pil dinamis dan layar Lirik. Fix: `MusicLyrics.cleanBody` —
hapus `<mm:ss(.xxx)>` mana pun (wordTag, run duplikat diruntuhkan dulu via stampRun),
penanda bagian di awal baris (v1/V.., Verse/Chorus/Bridge/Intro/Outro/Hook —
sectionTag), rapikan spasi ganda. Stamp dihapus TANPA spasi (converter menjaga spasi
antar kata di sumber; stamp menempel di antara SUKU KATA karaoke "lit|tle" →
"little"), kecuali kiri berakhir vokal/y dan kanan mulai konsonan → sisipkan spasi
("baby|boy" → "baby boy"). Dipakai di jalur LRC sinkron DAN teks polos. Perbaikan di
level parser → bar dinamis, layar Lirik, dan konsumen lain otomatis bersih; lagu tanpa
angka tampil tanpa angka. Diuji terhadap 7 baris nyata dari screenshot pengguna.
(2) PIL "NAIKAN LAGI": akar masalahnya pil ditempel ke android.R.id.content yang pada
activity non-edge-to-edge SUDAH bergeser di bawah status bar → topMargin inset+10dp
terukur dobel. Fix: ditempel ke `window.decorView` (koordinat window absolut, konsisten
untuk edge-to-edge maupun tidak) + 3dp di bawah inset — paling atas, tidak mentok.
(3) JUDUL KEPANJANGAN BERJALAN: pil kini single-line + ellipsize MARQUEE +
marqueeRepeatLimit infinite + isSelected — teks yang melebihi lebar pil berjalan pelan
seperti di video pengguna (berlaku untuk judul DAN lirik panjang).
(4) TRANSISI ANTAR-BARIS HALUS: setLine dua fase — baris lama naik 6dp + pudar (120 ms,
Accelerate), baris baru naik dari 7dp di bawah + jelas (220 ms, Decelerate); saat pil
baru muncul dari GONE hanya animasi masuk. Guard `running` mencegah animasi melanjut
setelah pil dilepas dari window.

### Revisi r1.7.2 — empat bug lapangan: bar titik, posisi pil, layar terbelah, scroll lompat
Empat laporan pengguna pada r1.7.1, semua terkonfirmasi lewat screenshot + kode:
(1) PIL BAR DINAMIS KOSONG ("seperti titik"): `MusicDynamicBarView.setLine` hanya
menyimpan `lineText` dan menjalankan animasi alpha — string TIDAK PERNAH di-assign ke
TextView (`text = newText` hilang saat penulisan r1.7) → pil berisi padding saja,
hitam kecil di atas greeting. Fix: `text = newText` di setLine; lirik berjalan dan
fallback judul kini benar-benar tampil. (2) POSISI PIL: topMargin lama bergantung pada
identifier sistem `status_bar_height` yang bisa gagal/berbeda perangkat → pil mendarat
menimpa konten. Fix: `decorView.rootWindowInsets.systemWindowInsetTop` (fallback
identifier) + 10dp — paling atas tapi tidak mentok. (3) SETENGAH LAYAR KOSONG DI ATAS
DAFTAR LAGU: fix r1.7 hanya menyentuh Hub & Picker; 10 layar list lainnya (Songs,
Albums, Artists, Folders, Playlists, Search, dan 4 detail) punya kontainer state
`0dp+weight=1` yang tetap VISIBLE-but-kosong saat daftar tampil — memakan separuh
layar atas. Fix: toggle eksklusif (state GONE saat rv VISIBLE, VISIBLE saat rv GONE)
di semua cabang render, pola yang sama dengan Hub/Picker. (4) SCROLL MLOMPAT KE ATAS
SAAT LAGU BERJALAN: listener pemutar (broadcast tiap 250 ms) memanggil render() penuh
yang MEMBANGUN ULANG adapter daftar tiap tick — Hub (rvHubRecent/rvHubAdded), Queue
(rvQueue), Writing Ambience (rvPresetTracks) → RecyclerView di-reset dan scroll
kembali ke atas. Fix: tick kini hanya menyegarkan bagian yang berubah (Hub: kartu hero
via renderHero(); WA: renderTick = kartu+sesi); Queue memakai kunci
`(idLagu, jumlahAntrean)` — adapter hanya dibangun ulang saat antrean benar-benar
berubah atau lewat render(force=true) untuk aksi pindah/hapus. PlaylistDetail aman
(hanya notifyDataSetChanged). Pelajaran: listener pemutar = tick berdenyut; JANGAN
pernah membangun ulang adapter di jalur tick — pisahkan render ringan dan render penuh.

### Revisi r1.7.1 — lint AppCompatCustomView pada bar dinamis
CI run pertama r1.7 gagal di lintDebug: `MusicDynamicBarView` extend `TextView` dan lint
menuntut custom view berbasis widget framework memakai padanan AppCompat
(`AppCompatCustomView`, 1 error — 1073 warning lain bersifat informatif dan tidak
memblokir). Fix: supertype diganti `androidx.appcompat.widget.AppCompatTextView`
(subclass TextView — seluruh properti yang dipakai bar tetap valid: textSize, ellipsize,
maxWidth, gravity, alpha, setTypeface) dan import TextView framework dihapus. Tidak ada
perubahan perilaku; sekaligus menyelaraskan bar dengan inflasi AppCompat di seluruh
aplikasi. Pelajaran untuk custom view berikutnya: berbasis TextView/ImageView/Button/
EditText/SeekBar → langsung pakai varian AppCompat sejak awal.

### Revisi r1.6 — fix crash MusicArt + cover asli + lirik sinkron + bar dinamis
Crash lapangan (dua stack, index -1 dan -2): MusicArt.onSizeChanged mengindeks palet
dengan `variant % 4`; variant diisi `id.hashCode() % 4` di ~25 titik — id MediaStore asli
sering ber-hashCode negatif → ArrayIndexOutOfBoundsException → Activity mati saat layout
pertama → Hub Music Studio kosong (penyebab "lagu gak muncul di music studio"; bukti
screenshot: hub blank sementara Writing Ambience/picker normal). Fix: normalisasi di
setter variant (0..3) + rebuild gradien saat varian berubah (sekalian memperbaiki
recycler yang lama tak memperbarui gradien). Cover: MusicCover (MediaMetadataRetriever,
LruCache 40 entri + cache disk cacheDir/novera_covers, in-flight guard, coverKey guard
untuk RecyclerView) — fallback gradien tetap ada. Lirik: MusicLyrics — prioritas .lrc
berdampingan, USLT ID3v2.3/2.4 (encoding latin1/UTF-16/UTF-16BE/UTF-8, de-unsync,
extended header), vorbis comment FLAC, ©lyr M4A; parser LRC (multi-stempel, meta
[ti/ar/al/by/offset], offset dikurangkan sesuai konvensi); MusicLyricsActivity sorot
baris + auto-scroll (jeda 3,5 dtk saat pengguna menggulir) + ketuk-baris-seek. Bar
dinamis: MusicDynamicBarView (pill gelap, 6 bar random-walk, animasi masuk baris 240 ms);
posisi baris via MusicPlayer tick 1 Hz; JUJUR: bar dekoratif bukan FFT (Visualizer
butuh RECORD_AUDIO — ditolak untuk aplikasi menulis); lirik memakai stempel waktu nyata.
Prasyarat lirik sinkron di file pengguna: MP3 dengan USLT berisi teks [mm:ss.xx],
FLAC dengan LYRICS=, M4A dengan ©lyr, atau .lrc berdampingan.

### Revisi r1.5 — lint StringFormatMatches + playback nyata (MediaPlayer)
Lint abort build: string `music_artist_songs_albums` memakai %1$s/%2$s padahal
menerima Int → diganti %1$d/%2$d (4 pesan lint = satu lokasi). Dua laporan lapangan:
(1) Hub "Pemindaian gagal (simulasi kegagalan)" padahal toast menyatakan 25 lagu
terdeteksi — akar: saklar demo `demoFailScan` (Music Settings > Keadaan demo)
menimpa keadaan nyata; kini scan nyata yang berhasil me-reset saklar tersebut dan
States.error memakai teks keadaan nyata. (2) "Play tidak jalan" — sebelumnya
prototype state tanpa engine. Kini: MusicTrack.path (MediaStore DATA) + engine
MediaPlayer di MusicPlayer (prepareAsync, audio focus AudioFocusRequest/AudioManager
versi-aware, OnCompletion → next/repeat, OnError → lastError + toast jujur +
retryFromError di Now Playing, seek nyata, ticker membaca currentPosition untuk
track nyata dan tetap simulasi untuk konten demo tanpa path). NoveraApp.onCreate
memanggil MusicPlayer.bindContext. Catatan: pemutaran latar saat app keluar masih
butuh Media3 MediaSessionService + foreground service (tahap integrasi berikut).

### Revisi r1.4 — unit test + Studio Music kosong (demo → MediaStore nyata)
Dua kegagalan test: (1) `applyFilter(FILTER_NEW)` harus mengembalikan HANYA lagu yang
ditambahkan di atas baseline terlama (maks. 5 teratas) — bukan sekadar urutan terbaru;
(2) argumen test `queueMoveDown(ids, "b")` adalah typo (expected `[a,b,d,c]` = hasil
moveDown("c"); semantik impl sudah benar). Akar masalah UX "Studio Music kosong":
flow izin + pindai seluruhnya simulasi demo (scanSheet timer 1,4 dtk; tombol izin
mengeset flag memori tanpa dialog Android; data selalu mock). Sekarang:
`util/MusicAccess.kt` meminta READ_MEDIA_AUDIO (API 33+) / READ_EXTERNAL_STORAGE
(≤32) sungguhan, memindai MediaStore.Audio (IS_MUSIC + durasi ≥30 dtk, SEMUA format
yang dikenal Android — MP3/FLAC/WAV/OGG/M4A/AAC/OPUS), memetakan baris ke
MusicTrack/MusicAlbum/MusicArtist/MusicFolder (id ms*/mal*/mar*/mf*, unknown
"<unknown>"→"Artis tidak diketahui", judul = nama file → missingMeta jujur,
addedOrder = ranking DATE_ADDED, tag "Lainnya" otomatis jadi chip preset), dan
MENGGANTI isi MusicMockData (playlist demo dikosongkan — merujuk id demo).
Pembaruan otomatis: ContentObserver MediaStore (debounce 700 ms) + refresh senyap
(updateFlags=false) tiap onResume; pindai penuh saat scan==IDLE. Konten demo tetap
tersedia eksplisit: menu Hub → "Muat Data Demo" (flag demoContent melindungi dari
re-sync izin). Tidak ada angka palsu: hasil kosong → EMPTY_LIBRARY.

## 14. Langkah implementasi yang disarankan untuk Claude

1. Push tree ini; jalankan Android CI; benar bila hijau.
2. M1-Music: Room (Track/Playlist/Queue/Preference), repository MediaStore, permission runtime
   (READ_MEDIA_AUDIO/legacy), scan flow nyata menggantikan `MusicFlags`.
3. M2-Music: Media3 ExoPlayer + MediaSessionService; pindahkan `MusicPlayer` API ke controller
   (pemetaan bagian 12); notifikasi MediaStyle; audio focus; BT/headset.
4. M3-Music: playlist & queue persistence; sleep timer di komponen playback; Writing Ambience
   ↔ Editor (wordcount + auto-start sesi dari Editor, opsi stop-musik-saat-selesai).
5. QA: 20 titik screenshot (§15.D prompt), uji perangkat manual ala bagian 12 handoff induk.
