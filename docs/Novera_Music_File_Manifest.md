# Novera Music — File Manifest (perubahan terhadap M0 r5)

Basis: `Novera_Android_M0_r5.zip` (Milestone 0 revisi 5). Kolom **Kritis** = file lama yang
disentuh; hanya 6 (bagian B). Semua perubahan file lama bersifat aditif/terisolasi.

## A. File baru — Kotlin (25)

| Path (app/src/main/java/com/novera/app/) | Tujuan | Hubungan Music |
|---|---|---|
| data/MusicMockData.kt | Mock satu sumber + MusicFlags | Semua layar Music |
| util/MusicPlayer.kt | State prototype playback + SleepTimer + WritingSession + listener | Mini player, NP, Queue, Hub, Editor panel |
| util/MusicAccess.kt | **(r1.4, BARU)** Izin runtime nyata (READ_MEDIA_AUDIO/32-) + pemindai MediaStore.Audio nyata → mengisi MusicMockData; applyDemoData; openAppSettings | Hub, semua layar Music |
| util/MusicLogic.kt | Logika murni (filter/sort/search/queue/hub state) | Songs/Search/Writing/Hub |
| util/MusicArt.kt | Custom view artwork fallback 1:1 | Semua daftar & NP |
| ui/music/MusicSheets.kt | 10 bottom sheet bertema + listSheet generik + playTrackDemo | Semua menu konteks |
| ui/music/MusicAdapters.kt | Track/Album/Artist/Folder/Playlist/Queue/Search adapter | Semua daftar |
| ui/music/RecentAdapter.kt | Chip pencarian terakhir (VH top-level, aturan §11.5) | Search |
| ui/music/MusicHubActivity.kt | A. Music Hub + gate keadaan | Entry point |
| ui/music/MusicSongsActivity.kt | B. Songs | |
| ui/music/MusicAlbumsActivity.kt | C. Albums | |
| ui/music/MusicAlbumDetailActivity.kt | D. Album Detail | |
| ui/music/MusicArtistsActivity.kt | E. Artists | |
| ui/music/MusicArtistDetailActivity.kt | F. Artist Detail | |
| ui/music/MusicFoldersActivity.kt | G. Folders | |
| ui/music/MusicFolderDetailActivity.kt | H. Folder Detail | |
| ui/music/MusicPlaylistsActivity.kt | I. Playlists | |
| ui/music/MusicPlaylistDetailActivity.kt | K. Playlist Detail | |
| ui/music/MusicPlaylistEditActivity.kt | J. Create/Edit Playlist | |
| ui/music/MusicNowPlayingActivity.kt | L. Now Playing | |
| ui/music/MusicQueueActivity.kt | M. Queue | |
| ui/music/MusicSearchActivity.kt | N. Search Music | |
| ui/music/MusicWritingAmbienceActivity.kt | O. Writing Ambience | |
| ui/music/MusicPickerActivity.kt | P. Picker (5 mode) | |
| ui/music/MusicSettingsActivity.kt | R. Music Settings (SimpleSettingsActivity) | |
| ui/music/MusicPermissionActivity.kt | S. Permission & Scan states | |
| app/src/test/.../util/MusicLogicTest.kt | 9 tes JVM (ikut CI) | regresi logika |

## B. File lama yang disentuh (6, kritikal dijelaskan)

| Path | Baru/Diubah | Perubahan | Alasan & risiko |
|---|---|---|---|
| app/src/main/AndroidManifest.xml | Diubah | +18 activity Music (exported=false) sebelum `</application>` | rute; tidak menyentuh activity/permission lama |
| app/src/main/res/layout/activity_main.xml | Diubah | +`<include musicMini>` (GONE) di atas BottomNav; anchor FAB `bottomNav→musicMini` | mini player. Saat GONE, FAB **identik** posisi semula (GONE=titik+margin nol); saat tampil, FAB naik di atas mini (tidak menutupi) |
| app/src/main/java/com/novera/app/ui/main/MainActivity.kt | Diubah | +import; +`musicListener`, onResume/onPause add/remove, +`renderMini()` | sinkron mini player; listener dilepas di onPause (aturan §11) |
| app/src/main/res/layout/fragment_home.xml | Diubah | +`musicBtnHome` di header (sebelum bell); +`musicCardHome` setelah baris Pintasan | titik akses; tidak menggeser/menghapus komponen lama |
| app/src/main/java/com/novera/app/ui/main/HomeFragment.kt | Diubah | +2 binding → MusicHubActivity | navigasi |
| app/src/main/res/layout/activity_editor.xml + app/src/main/java/com/novera/app/ui/editor/EditorActivity.kt | Diubah | +`musicBtnEditor` di top bar (sebelum btnFocus) + binding → `MusicSheets.editorPanel` | akses musik dari Editor; toolbar/format/autosave/word count tidak disentuh |

Tidak disentuh: bottom navigation, FAB (view/perilaku), splash, launcher icon, onboarding,
login/consent, Series/Volume/Season/Arc/Chapter, Editor inti, Character/World/Timeline/Notes,
Planning, Import/Export, Backup, Settings lama, values/styles.xml, MockData novel, README,
ENGINEERING_HANDOFF.md, workflow CI.

## C. File baru — resource

| Path (app/src/main/res/) | Isi |
|---|---|
| values/strings_music.xml | ±150 string UI Music (semua teks baru via resources) |
| values/dimens_music.xml | mini 60dp, row art 44/40dp, NP art 264dp, play 72dp, ctrl 46dp |
| layout/view_music_mini_player.xml | mini player host |
| layout/activity_music_*.xml (16) | hub, songs, albums, album_detail, artists, artist_detail, folders, folder_detail, playlists, playlist_detail, playlist_edit, now_playing, queue, search, writing_ambience, picker |
| layout/activity_music_permission.xml | gate izin 4 keadaan |
| layout/sheet_music_*.xml (11) | track_actions, album_actions, playlist_actions, queue_actions, sort_filter, sleep_timer, editor_panel, scan, track_details, permission, fx |
| layout/item_music_*.xml (8) | track, track_small, album, artist, folder, playlist, queue, search_result |
| drawable/music_*.xml (20) | 19 ikon (note, album, artist, playlist, folder, library, play, pause, skip_prev/next, shuffle, repeat, repeat_one, queue, timer, heart(+filled), hub, settings_note, edit) + 1 ikon edit |
| drawable/bg_music_*.xml (5) | seek (layer-list), play_fab, ctrl, ctrl_on, mini |

## D. Tools

| Path | Perubahan |
|---|---|
| tools/static_audit.py | Diubah: +`thumb`, `thumbOffset` ke ANDROID_ATTR_OK (atribut resmi SeekBar, diverifikasi ke dokumentasi — prosedur bawaan alat). Pulihkan entri `thumbTint` APP_ATTR_OK yang sempat tertimpa saat penyuntingan (netral terhadap baseline r5) |
| tools/unresolved_scan.py | Diubah (r1.7): +`maxWidth` (TextView.setMaxWidth) & +`cornerRadius` (GradientDrawable.setCornerRadius) ke INHERITED — keduanya API Android resmi yang dipakai MusicDynamicBarView baru; sebelumnya salah dilaporkan identifier tak dideklarasikan (false positive) |

## E. Pemeriksaan yang dijalankan

**Revisi r1.11:** TIGA KELUHAN LANJUTAN r1.10. (1) "Masih 30 detik" — uji live
api.audius.co dari sandbox: katalog Audius PUNYA banyak funk Brazil, tetapi judulnya
berantakan ("01 - DEBOXE ELETROFUNK - RITMADA SIGILOSA - DJ L30 SC") sehingga matcher
r1.10 yang butuh judul persis/saling-memuat hampir selalu gagal. Matcher baru
(audiusMatch, 2 tahap + httpGetFast 6/8 dtk): SEMUA kata judul (≥3 huruf, ternormal-
isasi) wajib ada sebagai substring di judul kandidat, durasi wajib dekat (tol =
max(8 dtk, 3%); tahap-2 judul saja dengan tol lebih longgar + artis wajib terlihat);
dipilih delta durasi terkecil. (2) "Cover & lirik gak ikut terunduh" — dua akar:
(a) sampul sidecar ditulis ke Music/Novera via MediaStore.Images → ditolak API 29+
(RELATIVE_PATH hanya Pictures/DCIM) → gagal SENYAP; kini Pictures/Novera; (b) kini
file unduhan BER-DIRI-SENDIRI: tag ID3v2.3 (TIT2/TPE1/TALB UTF-16 + APIC jpeg +
USLT lirik LRCLIB sinkron) ditempel di depan MP3 (ID3 lama dilepas) — layout
divalidasi ffprobe offline (scripts/test_id3_layout.py: title/artist/album/
lyrics/attached-pic terbaca) dan cocok dengan parser readId3Uslt MusicLyrics
(skor teks ber-timestamp = lirik sinkron hidup untuk lagu lokal); metadata
perpustakaan juga diisi langsung (TITLE/ARTIST/ALBUM) → "Artis tidak diketahui" hilang.
(3) Pertanyaan API key: dijawab di chat — key berbayar TIDAK membuka lagu penuh
Apple/Deezer (itu lisensi label); sumber penuh tanpa key = Audius (dipakai) —
archive.org dicoba tapi tak terjangkau dari sandbox (tidak dikirim buta),
Jamendo/FMA butuh key gratis. Versi: versionCode 4, versionName 0.9.3-demo.

**Revisi r1.10:** DUA KELUHAN PAKET r1.9. (1) "Putar cuma 30 detik" — akar: hasil
"Semua sumber" didominasi Apple/Deezer yang resminya hanya preview 30 dtk (durasi
di daftar = durasi penuh metadata, makanya terasa dipotong). Solusi: mesin "versi
penuh" (MusicNet.withFullStream) — lagu preview dicocokkan ke katalog Audius
(judul+artis ternormalisasi, durasi selisih ≤ max(8 dtk, 3%)), ketemu → diputar
versi penuh via Audius; tidak → preview. Lagu Audius: URL CDN diikuti ulang tiap
putar (refreshAudius, tautan ber-tanda-tangan bisa kedaluwarsa; id asal disimpan
di MusicTrack.netOriginId baru). Sisa antrean ikut dinaikkan di latar belakang
(upgradeQueue) dan antrean pemutar diganti bila lagu awal masih berjalan.
(2) "Unduhan tidak tersimpan" — file SEBENARNYA tersimpan (Music/Novera, terlihat
di tab Baru ditambahkan) tapi isinya preview 0:30; kini diunduh versi penuh bila
ada, pesan sukses menyebut "lagu penuh (Audius)", dan wadah file benar (Deezer =
.mp3 bukan .m4a; Apple = .m4a). UI jujur: baris preview bertanda "(preview 30 dtk)",
baris penuh "(penuh)"; toast "Mencari versi penuh di Audius…". Versi: versionCode 3,
versionName 0.9.2-demo. Checker: static_audit LULUS 0 blocker, member 0, unresolved
baseline, import/JVM/resource LULUS.

**Revisi r1.9:** MUSIK INTERNET GEMUK (5 permintaan pengguna). Multi-provider
MusicNet (Apple + Deezer + Audius paralel; Audius = lagu PENUH gratis/legal,
redirect CDN di-resolve dulu), mode pencarian Lagu/Album via chip + pilihan sumber
(SharedPreferences), sheet album dengan Unduh Album (berurutan + progres) atau
unduh per lagu, unduhan menyertakan gambar sampul (jpg di folder sama; album →
sub-folder Music/Novera/<Album> + cover.jpg), lirik LRCLIB dicocokkan album+durasi
(kandidat synced terdekat), dan fix cover kedip (MusicCover jalur internet tidak
lagi setCover(null) saat cache hit — MusicNet.cachedArt sinkron). Berkas: MusicNet.kt,
MusicCover.kt, MusicMockData.kt (+2 field), MusicNetActivity.kt, strings_music.xml,
activity_music_net.xml, item_music_net_album.xml (baru), sheet_music_net_album.xml
(new). Verifikasi: checker statis/member/unresolved/import/JVM/resource LULUS.

**Revisi r1.8:** MUSIK INTERNET (permintaan pengguna). Tombol globe di dashboard Home
+ quick access "Internet" di Music Studio → MusicNetActivity: daftar lagu populer
(chart RSS Apple, fallback preset), kotak pencarian (iTunes Search API), streaming
preview resmi 30 detik (pakai kuota, MediaPlayer streaming Uri), lirik sinkron
komunitas (LRCLIB → parser MusicLyrics → bar dinamis/layar Lirik/Now Playing otomatis
sinkron), unduh ke Music/Novera (MediaStore API 29+ / folder publik API 24-28) masuk
perpustakaan, sheet detail (putar/putar berikutnya/unduh/lihat lirik), stop & skip via
Now Playing dan antrean seluruh daftar. MusicNet.kt baru (search/popular/lyrics/
download/art, cache memori+disk hemat kuota); MusicPlayer realTrack/engineStart
mendukung streamUrl; MusicTrack +4 field nullable; MusicCover memuat artwork URL;
permission INTERNET + WRITE_EXTERNAL_STORAGE (maxSdk 28); 3 layout baru;
MusicNetActivity terdaftar di manifest. Verifikasi: 37 penanda + docs r1.8 di 2 dokumen.

**Revisi r1.7.3:** EMPAT PERMINTAAN r1.7.2. (1) Lirik penuh angka: parser kini
bersihkan stamp Enhanced LRC `<mm:ss.xxx>` inline + prefix bagian `v1:/Chorus:`
(MusicLyrics.cleanBody, dipakai jalur LRC & teks polos) — bar, layar Lirik, semua
konsumen otomatis bersih. (2) Pil naik: ditempel ke decorView (koordinat window,
tidak dobel) + 3dp di bawah status bar. (3) Marquee: teks kepanjangan berjalan pelan
(single-line + MARQUEE + infinite + selected). (4) Transisi antar-baris dua fase
(slide naik + fade, 120/220 ms). Verifikasi: 26 penanda + docs r1.7.3 di 2 dokumen.

**Revisi r1.7.2:** EMPAT BUG LAPANGAN r1.7.1. (1) Pil bar dinamis kosong ("titik"):
setLine tidak pernah meng-assign `text` — kini lirik/judul tampil. (2) Posisi pil:
inset status bar dari rootWindowInsets (fallback identifier) + 10dp — paling atas
tanpa mentok. (3) Setengah layar kosong di atas daftar lagu: toggle eksklusif
state/daftar kini ada di SEMUA 11 layar list (sebelumnya hanya Hub+Picker). (4) Scroll
melompat ke atas saat lagu berjalan: listener 250 ms tidak lagi membangun ulang
adapter — Hub hanya renderHero(), WA renderTick, Queue guard kunci antrean +
render(force=true) untuk aksi. Verifikasi: 22 penanda + docs r1.7.2 di 2 dokumen.

**Revisi r1.7.1:** LINT AppCompatCustomView — CI run pertama r1.7 gagal lintDebug
(1 error): MusicDynamicBarView extend TextView; supertype diganti
`androidx.appcompat.widget.AppCompatTextView` (subclass — semua properti tetap valid),
import TextView framework dihapus. 1073 warning lint lain informatif, tidak memblokir.

**Revisi r1.7:** LIMA BUG LAPANGAN + BAR GLOBAL + PANEL EFEK. (1) Ganti lagu di picker
"Pilih untuk Menulis" kini LANGSUNG memanggil MusicPlayer.play (sebelumnya hanya
menyimpan lastWritingTrackId — lagu A tidak pernah berganti ke B; pengguna harus stop
manual). (2) Skip manual next/prev SELALU berpindah: ensureSkipQueue mengisi antrean
dari perpustakaan bila antrean ≤1 lagu + wrap-around ujung antrean (auto-advance tetap
mengikuti aturan repeat). (3) Lirik telat → MusicPlayer.positionMs() presisi
(MediaPlayer currentPosition langsung; demo: anchor elapsedRealtime × kecepatan),
ticker 1 Hz → 4 Hz, pre-roll 250 ms di MusicLyrics.currentLine; Now Playing & layar
Lirik memakai positionMs. (4) Hub blank ROOT CAUSE KEDUA (selain crash r1.6):
activity_music_hub.xml — hubState & hubContent sama-sama match_parent dalam LinearLayout
vertikal → hubContent tinggi 0 → layar kosong total di state CONTENT (setelah izin +
pindai sukses); fix 0dp+weight=1 + visibilitas eksklusif. (5) Separuh atas picker
kosong: pickerState & rvPicker sama-sama weight 1 → area state kosong mengambil 50%
layar; kini state GONE bila daftar tampil. BAR DINAMIS DIRANCANG ULANG (permintaan):
pil kecil HANYA lirik, paling atas tengah (di bawah status bar), tampil GLOBAL di semua
Activity via MusicOverlay baru (ActivityLifecycleCallbacks, didaftarkan di NoveraApp;
suplai konten oleh MusicDynamicBarView yang mengetik sendiri 250 ms); disembunyikan di
Now Playing & Lirik; ketuk → Now Playing; bar inline r1.6 di Hub/NP dihapus. PANEL EFEK
BARU (tombol "Efek Audio" di Now Playing, sheet_music_fx): Kecepatan 0.50–2.00x
(PlaybackParams.setSpeed), Nada −6..+6 semitone (PlaybackParams.setPitch — keberadaan
API diverifikasi ke dokumentasi sebelum dipakai), Kunci hubungkan (menggeser kecepatan
ikut menggeser nada dan sebaliknya), Mode suara Datar/Vokal/Bass/Treble (Equalizer +
BassBoost nyata pada audioSessionId engine; bass = penguatan sub + BassBoost 800).
Efek diterapkan ulang tiap engine baru (setOnPreparedListener → applyAudioFx); track
demo mengikuti kecepatan pada simulasi (EQ/pitch no-op — jujur). CI: setup-java v4→v5
di ketiga workflow (checkout@v4 dan catatan Node 20/Gradle Wrapper adalah warning
informatif, dibiarkan). File baru: util/MusicOverlay.kt, layout/sheet_music_fx.xml.
**Revisi r1.6:** CRASH FIX — MusicArt.onSizeChanged ArrayIndexOutOfBoundsException
(index -1/-2): id hasil pemindaian nyata ber-hashCode negatif, `hashCode() % 4` → index
palet negatif saat layout (Hub Music Studio tampil KOSONG total; Writing Ambience selamat
karena kebetulan varian positif). Fix terpusat: setter `variant` dinormalisasi 0..3 —
menutup ~25 titik panggil. FITUR BARU (permintaan pengguna): (1) Cover art ASLI —
MusicCover mengekstrak gambar tertanam (MediaMetadataRetriever) untuk MP3/FLAC/M4A,
cache memori+disk, terpasang di hero, mini player, baris lagu/album/artis/playlist,
antrean, detail, sheet; (2) Lirik — MusicLyrics membaca .lrc berdampingan / tag USLT
ID3v2 / komentar vorbis FLAC / ©lyr M4A; layar MusicLyricsActivity menyorot baris aktif,
mengikuti posisi, ketuk baris = lompat; akses dari tombol "Lirik" di Now Playing + menu
Hub; (3) Bar dinamis — MusicDynamicBarView: pill gelap atas-tengah, bar beranimasi
(dekoratif, JUJUR: bukan FFT — Visualizer butuh izin mikrofon) + lirik berjalan baris
per baris sesuai stempel waktu NYATA file; tombol "Bar dinamis" di Now Playing +
saklar Pengaturan > Layar Putar; overlay aktif di Hub & Now Playing.
**Revisi r1.5:** CI run kelima gagal di lintDebug (StringFormatMatches:
music_artist_songs_albums %s menerima Int — x4 pesan, satu lokasi). Diperbaiki ke
%d. Dari lapangan: pemindai MediaStore BERHASIL (25 lagu terdeteksi, picker
"Pilih untuk Menulis" berisi lagu asli), tetapi Hub memalsukan "Pemindaian gagal"
karena saklar demo demoFailScan masih menyala — kini scan nyata yang sukses
meng-reset saklar itu (MusicAccess.apply) dan teks error States.error tidak lagi
berdemo. "Play tidak jalan" = belum ada engine: kini MediaTrack membawa `path`
(MediaStore DATA) dan MusicPlayer memainkan file NYATA via MediaPlayer — audio
focus (telepon/navigasi otomatis menjeda), lanjut antrean otomatis (OnCompletion),
repeat/shuffle nyata, seek nyata, error jujur (toast + status Now Playing + tombol
coba lagi). Konten demo tetap pakai ticker simulasi (tanpa path).
**Revisi r1.4:** CI run keempat: build sukses, APK terpasang, tetapi 2 unit test
gagal (FILTER_NEW + typo argumen test queueMoveDown) dan Studio Music kosong karena
seluruh flow masih DEMO (izin + pemindaian simulasi). Perbaikan: kontrak FILTER_NEW
(di atas baseline, 5 teratas); test typo diperbaiki; **pemindaian MediaStore nyata**
ditambahkan via util/MusicAccess.kt — izin runtime sungguhan, auto-detect MP3/FLAC/
WAV/OGG/M4A/AAC/OPUS (IS_MUSIC + durasi ≥30 dtk), pembaruan otomatis lewat
ContentObserver + refresh senyap tiap onResume, tombol "Muat Data Demo" untuk
peninjau tanpa file audio. Manifest kini memuat uses-permission audio; string
honest yang kini obsolete diperbarui.
**Revisi r1.3:** CI run ketiga (3 error) — `notifyAll()`/`notify()` menabrak metode final
`java.lang.Object`; semua direname `broadcast()`. Ditambah dua checker menyeluruh
(JVM clash + resource/manifest) yang kini menjadi bagian standar validasi: semuanya LULUS
(detail di bagian Revisi r1.3 pada Design Handoff).
**Revisi r1.2:** CI run kedua gagal (3 error) — `RecentAdapter` publik
mengekspos `RecentVH` private-in-file; `RecentVH` dibuat publik dan checker
ditambah aturan deteksi leakage (uji negatif 3/3).
**Revisi r1.1:** CI run pertama gagal (21 error kompilasi, akar masalah di bagian Revisi
r1.1 pada Design Handoff). Diperbaiki: 9 import paket salah dihapus, model `var` untuk
favorite/name/desc, companion `MusicPickerActivity.start`, `rememberRecent`,
`MusicPlayer.positionProgress()`, `clearUpcoming()`, `RecentAdapter` public.
`static_audit.py` = LULUS 0 blocker; `member_scan.py` = 0; `unresolved_scan.py` = 0.
Tidak dijalankan (tidak tersedia di sandbox): Gradle/Kotlin compiler, unit test, lintDebug,
APK, emulator. CI tetap validator akhir (handoff induk §6/§11.10).
