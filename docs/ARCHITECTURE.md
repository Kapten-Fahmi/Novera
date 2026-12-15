# Arsitektur Novera (gelombang 3 — M5 + M6 + M7)

Angka di dokumen ini dihitung dari kode pada commit gelombang 3:
**117 berkas Kotlin utama, 17.052 baris; 19 berkas tes, 1.699 baris; 98 layout XML; 53 `<activity>` di manifest (20 di antaranya modul Music); 1 `MediaSessionService`.**

## Lapisan

```
UI (Activity/Fragment/Adapter, XML)
   │  hanya membaca/menulis lewat jembatan resmi
   ├── data.NovelStore        (novel: cache domain + tulis Room)
   ├── util.MusicPrefs        (toggle Music → DataStore)
   └── util.MusicUserStore    (playlist/favorit/riwayat Music → Room)
          │
   data.repository.*  (RoomNovelRepository, RoomMusicUserDataRepository)
          │
   data.db.*          (Room schema v1, 17 tabel, DAO, tanpa destructive fallback)
   data.prefs.*       (Preferences DataStore: music_settings)
```

Aturan yang dijaga `tools/check_ui_contract.py`: berkas di `ui/` **tidak boleh** mengimpor
`data.repository`, `data.db`, atau `data.prefs` langsung, dan tidak boleh memakai
`MockData.world`.

## Alur data penting

| Alur | Jalur |
|---|---|
| Editor menulis bab | `EditorActivity` → `StoryAutosave` (debounce 700 ms, antrean serial, versi per bab) → `NovelStore.saveContent` → `RoomNovelRepository` |
| Pindai musik | `MusicAccess.scanAsync` (single-flight + waiter, 1 thread) → MediaStore → `MusicAvailability.reconcile` → daftar tampilan |
| Playlist/favorit/riwayat | UI → `MusicUserStore` (cache langsung, tulis Room di IO) |
| Pemutaran | UI → `MusicPlayer` (state, antrean, shuffle) → `MusicSession` (`MediaController`) → `NoveraMediaService` (`ExoPlayer` + `MediaSession`) |
| Unduhan | `MusicNet.download` → `MusicDownloads.saveStream` (MediaStore `IS_PENDING`) → `MusicLibraryIndex` (Content URI) |

## Thread

- Semua penulisan Room/DataStore berjalan di `Dispatchers.IO`; UI hanya menerima hasil.
- `MusicAccess` memakai satu `ExecutorService` (daemon); `MusicCover`/`MusicNet` juga satu thread.
- Callback ke UI selalu di main thread (`Handler(Looper.getMainLooper())`).

## Memori

- Artwork: `ByteLruCache` 24 MB (`MusicCover`) dan 12 MB (`MusicNet`), bukan hitungan item.
- `onTrimMemory`/`onLowMemory` didaftarkan di `NoveraApp` (ComponentCallbacks2) → cache dikecilkan.
- Parser lirik M4A membaca atom secara streaming (`M4aAtoms`, `RandomAccessFile`) dengan batas payload 4 MB.

## Pemutaran (Media3)

- `NoveraMediaService` (`MediaSessionService`, `exported="false"`, `foregroundServiceType="mediaPlayback"`)
  memiliki satu `ExoPlayer` + `MediaSession`.
- `MusicSession` membuka `MediaController` sekali saat aplikasi mulai; UI dan `MusicPlayer`
  memakai facade itu, jadi pemutaran tidak bergantung pada Activity yang terbuka.
- Audio focus dan "audio becoming noisy" ditangani ExoPlayer.

## Struktur folder

```
app/src/main/java/com/novera/app/
  data/            model, NovelStore, MusicMockData, db/, repository/, prefs/, di/
  media/           NoveraMediaService (Media3)
  ui/              53 layar: auth, main, series, editor, characters, world, timeline,
                   notes, discover, settings, tools, music (20 layar)
  util/            MusicPlayer, MusicSession, MusicAccess, MusicDownloads, MusicLyrics,
                   M4aAtoms, ByteLruCache, StoryAutosave, ShuffleLogic, ...
```
