# DATA MODEL — Novera

> **Milestone:** M1 (Data Foundation) · **Schema:** Room v1 · **Status:** fondasi tersedia, UI lama belum di-wire.
> **Sumber kebenaran:** `app/src/main/java/com/novera/app/data/db/`.
> Dokumen ini menjelaskan struktur, relasi, dan kebijakan data — bukan klaim bahwa layar produksi sudah memakainya.

---

## 1. Prinsip

1. **Offline-first.** Semua data naskah disimpan lokal di Room; tidak ada ketergantungan jaringan untuk membaca/menulis.
2. **ID stabil.** Semua ID produksi memakai `UUID.randomUUID().toString()` lewat `Ids.newId()`. Tidak ada lagi `"s" + size` atau `"c" + size`.
3. **Timestamp mesin.** `createdAt`/`updatedAt` memakai epoch millis (`Long`), bukan string tanggal berbahasa Indonesia. Format tampilan dilakukan di UI.
4. **Tidak ada migrasi destruktif.** `fallbackToDestructiveMigration` dilarang dan dijaga `tools/check_room_safety.py` + langkah blocking CI.
5. **Demo terpisah dari produksi.** `MockData`/`MusicMockData` tetap untuk demo dan preview; `RoomNovelRepository` tidak membacanya.
6. **Hapus aman.** Hapus Series/Volume boleh cascade sesuai konfirmasi pengguna; hapus Season/Arc tidak boleh menghapus Chapter.
7. **Auto Backup OS mati.** `android:allowBackup="false"` sampai backup eksplisit Novera dibangun dan diuji restore.

---

## 2. Peta tabel Room v1

### 2.1 Novel

| Tabel | Entity | Kolom penting | FK / onDelete | Index |
|---|---|---|---|---|
| `series` | `SeriesEntity` | `id`, `ownerId`, `title`, `description`, `status`, `language`, `coverPath`, `genresJson`, `tagsJson`, `createdAt`, `updatedAt`, `sortOrder` | — | `ownerId`, `updatedAt` |
| `volume` | `VolumeEntity` | `id`, `seriesId`, `number`, `title`, `synopsis`, `status`, `useSeason`, `coverPath`, `createdAt`, `updatedAt`, `sortOrder` | `seriesId → series.id` **CASCADE** | `seriesId`, `(seriesId, sortOrder)` |
| `season` | `SeasonEntity` | `id`, `volumeId`, `number`, `title`, `summary`, `status`, `createdAt`, `updatedAt`, `sortOrder` | `volumeId → volume.id` **CASCADE** | `volumeId` |
| `arc` | `ArcEntity` | `id`, `volumeId`, `seasonId?`, `number`, `title`, `summary`, `goal`, `period`, `status`, `notes`, `createdAt`, `updatedAt`, `sortOrder` | `volumeId → volume.id` **CASCADE**; `seasonId → season.id` **SET_NULL** | `volumeId`, `seasonId` |
| `chapter` | `ChapterEntity` | `id`, `volumeId`, `seasonId?`, `arcId?`, `kind`, `number?`, `title`, `synopsis`, `status`, `wordCount`, `content`, `contentFormatVersion`, `notes`, `createdAt`, `updatedAt`, `sortOrder` | `volumeId → volume.id` **CASCADE**; `seasonId → season.id` **SET_NULL**; `arcId → arc.id` **SET_NULL** | `volumeId`, `seasonId`, `arcId`, `(volumeId, kind, number)` |
| `characters` | `CharacterEntity` | `id`, `seriesId`, `name`, `alias`, `role`, `status`, `age`, `origin`, `job`, `appearance`, `personality`, `background`, `goals`, `skills`, `notes`, `portraitPath`, `createdAt`, `updatedAt`, `sortOrder` | `seriesId → series.id` **CASCADE** | `seriesId`, `(seriesId, name)` |
| `character_appearance` | `CharacterAppearanceEntity` | `id`, `characterId`, `volumeId?`, `label`, `age`, `appearance`, `notes`, `createdAt`, `updatedAt`, `sortOrder` | `characterId → characters.id` **CASCADE**; `volumeId → volume.id` **SET_NULL** | `characterId`, `volumeId` |
| `volume_roster` | `VolumeRosterEntity` | `volumeId`, `characterId`, `roleInVolume`, `appearanceId?`, `sortOrder` — **PK gabungan** | `volumeId → volume.id` **CASCADE**; `characterId → characters.id` **CASCADE**; `appearanceId → character_appearance.id` **SET_NULL** | `volumeId`, `characterId`, `appearanceId` |
| `world_entry` | `WorldEntryEntity` | `id`, `seriesId`, `category`, `name`, `description`, `notes`, `createdAt`, `updatedAt`, `sortOrder` | `seriesId → series.id` **CASCADE** | `seriesId`, `(seriesId, category)` |
| `timeline_event` | `TimelineEventEntity` | `id`, `seriesId`, `period`, `name`, `description`, `createdAt`, `updatedAt`, `sortOrder` | `seriesId → series.id` **CASCADE** | `seriesId` |
| `note` | `NoteEntity` | `id`, `ownerId`, `seriesId?`, `title`, `body`, `pinned`, `createdAt`, `updatedAt`, `sortOrder` | `seriesId → series.id` **SET_NULL** | `ownerId`, `seriesId`, `pinned` |
| `cross_reference` | `CrossRefEntity` | `id`, `ownerType`, `ownerId`, `targetType`, `targetId`, `label`, `createdAt`, `sortOrder` | Tanpa FK (target polimorfik) | `(ownerType, ownerId)`, `(targetType, targetId)` |

#### Catatan model

- **Season opsional:** `ArcEntity.seasonId` dan `ChapterEntity.seasonId` nullable. Arc wajib berada di bawah Volume (`volumeId` non-null).
- **`contentFormatVersion`:** disiapkan untuk rich text. Versi 1 = teks polos. Kenaikan versi harus disertai strategi migrasi/konversi konten.
- **Roster per Volume:** Character adalah entitas global tingkat Series; `volume_roster` hanya tautan. Menghapus tautan tidak menghapus karakter.
- **Appearance/version:** `character_appearance` menyimpan versi penampilan; dapat dikaitkan ke Volume dan dipilih oleh roster.
- **Relasi generik:** `cross_reference` menggantikan `List<String>`/`Pair<String,String>` untuk relasi karakter/lokasi/bab/arc/timeline/note. Repository menghapus link milik owner saat entitas owner dihapus.
- **Catatan bertahan:** menghapus Series tidak menghapus Note; `note.seriesId` menjadi null. Ini disengaja agar catatan pengguna tidak hilang diam-diam.

### 2.2 Music user-data

| Tabel | Entity | Kolom penting | FK / onDelete | Index |
|---|---|---|---|---|
| `music_playlist` | `MusicPlaylistEntity` | `id`, `name`, `description`, `createdAt`, `updatedAt`, `sortOrder` | — | `updatedAt` |
| `music_playlist_track` | `MusicPlaylistTrackEntity` | `playlistId`, `trackKey`, `sortOrder`, `addedAt` — **PK gabungan** | `playlistId → music_playlist.id` **CASCADE** | `playlistId`, `trackKey` |
| `music_favorite` | `MusicFavoriteEntity` | `trackKey` (PK), `title`, `artist`, `album`, `durationSec`, `artworkUrl`, `source`, `addedAt` | — | `addedAt` |
| `music_recent` | `MusicRecentEntity` | `trackKey` (PK), metadata snapshot, `playedAt`, `playCount` | — | `playedAt` |
| `music_queue_state` | `MusicQueueStateEntity` | `id` (selalu 1), `currentIndex`, `positionMs`, `shuffle`, `repeatMode`, `updatedAt` | — | — |
| `music_queue_item` | `MusicQueueItemEntity` | `position` (PK), `trackKey`, metadata snapshot, `source`, `streamUrl` | — | `trackKey` |

- **`trackKey` stabil:** `media:<MediaStore id>` untuk lagu lokal, `net:<provider>:<id>` untuk lagu internet (`MusicTrackKeys`). Tidak memakai ID demo `mt*`.
- **Snapshot metadata:** favorit/recent/queue tetap dapat ditampilkan saat file sementara tidak tersedia. Pemutaran tetap memerlukan resolusi library (M3).
- **Queue atomik:** `MusicDao.replaceQueue()` menghapus item lama dan menulis snapshot baru dalam satu transaksi.
- **Playlist atomik:** `MusicDao.replacePlaylistTracks()` menulis ulang urutan dalam satu transaksi; track duplikat dinormalisasi repository.

---

## 3. Generic relation types

Nilai `ownerType`/`targetType` yang disarankan (disepakati di repository, bukan enum DB agar mudah diperluas):

`SERIES`, `VOLUME`, `SEASON`, `ARC`, `CHAPTER`, `CHARACTER`, `WORLD_ENTRY`, `TIMELINE_EVENT`, `NOTE`.

Contoh:

```kotlin
repo.addCrossRef(
    ownerType = "CHARACTER",
    ownerId = characterId,
    targetType = "WORLD_ENTRY",
    targetId = worldEntryId,
    label = "Kota Auralin"
)
```

---

## 4. DAO dan repository

| Komponen | Tanggung jawab |
|---|---|
| `SeriesDao` | Series CRUD + Flow + `SeriesWithVolumes` |
| `StructureDao` | Volume/Season/Arc/Chapter CRUD, `VolumeWithStructure`, `deleteSeasonSafely`, `deleteArcSafely`, `moveChapter` |
| `CharacterDao` | Character/appearance/roster CRUD + JOIN roster per Volume |
| `WorldDao` | WorldEntry + TimelineEvent CRUD/Flow |
| `NoteDao` | Note CRUD/Flow, urutan pinned |
| `CrossRefDao` | Link generik per owner |
| `MusicDao` | Playlist/favorit/recent/queue + transaksi penggantian isi |
| `NovelRepository` | Kontrak domain novel; implementasi `RoomNovelRepository` |
| `MusicUserDataRepository` | Kontrak playlist/favorit/recent/queue; implementasi Room |
| `MusicSettingsRepository` | DataStore Preferences untuk seluruh `pref*` + `excludedFolders` |
| `AppContainer` | Manual DI lazy; DB/DataStore tidak dibuka saat startup |

Semua operasi tulis repository memakai `withContext(Dispatchers.IO)` (dispatcher dapat diinjeksi untuk tes). Operasi multi-tabel memakai `withTransaction`.

---

## 5. DataStore Music

File: `music_settings` (`Preferences DataStore`).

| Field | Key | Default |
|---|---|---|
| `resume` | `pref_resume` | `true` |
| `autoplay` | `pref_autoplay` | `false` |
| `shuffleDefault` | `pref_shuffle_default` | `false` |
| `repeatMode` | `pref_repeat_idx` | `0` (0..2) |
| `rememberQueue` | `pref_remember_queue` | `true` |
| `stopOnExit` | `pref_stop_on_exit` | `false` |
| `mediaNotification` | `pref_media_notification` | `true` |
| `lockScreen` | `pref_lock_screen` | `true` |
| `headset` | `pref_headset` | `true` |
| `restoreWriting` | `pref_restore_writing` | `true` |
| `stopMusicOnSessionEnd` | `pref_stop_music_on_session_end` | `false` |
| `dynamicBar` | `pref_dynamic_bar` | `false` |
| `writingSessionMinutes` | `pref_writing_session_min` | `25` (1..240) |
| `excludedFolders` | `excluded_folders` | `emptySet()` |
| `lastWritingTrackId` | `last_writing_track_id` | `null` |
| `lastWritingPlaylistId` | `last_writing_playlist_id` | `null` |
| `defaultWritingPlaylistId` | `default_writing_playlist_id` | `null` |

Semua nilai melewati `MusicSettings.normalized()` sebelum ditulis: repeat mode dijepit 0..2, durasi sesi 1..240, folder di-trim/di-deduplikasi, ID kosong menjadi null.

**Belum di-wire di M1:** `MusicSettingsActivity`, `MusicPlayer`, `MusicDynamicBarView`, dan layar Music lain masih memakai `MusicMockData`. Wiring ke repository adalah M3-Music.

---

## 6. Kebijakan migrasi

1. Perubahan schema → naikkan `@Database(version = ...)`.
2. Tambahkan `Migration(n, n+1)` eksplisit di `Migrations.ALL`.
3. Tambahkan tes migrasi (schema usang → data utuh).
4. **Dilarang:** `fallbackToDestructiveMigration()` / `fallbackToDestructiveMigrationOnDowngrade()`.
5. Schema JSON diekspor ke `app/schemas/com.novera.app.data.db.NoveraDatabase/` oleh KSP dan diunggah CI. Schema yang dihasilkan build nyata harus di-commit sebelum rilis.
6. Data pengguna tidak boleh dihapus/overwrite oleh migrasi tanpa persetujuan eksplisit.

---

## 7. Backup & privasi

- `android:allowBackup="false"` (M1-C). Tidak ada Auto Backup/device transfer diam-diam untuk naskah.
- Backup eksplisit Novera (versioned + verifikasi restore) adalah milestone terpisah.
- Tidak ada rahasia/auth di DataStore Room ini. `ownerId="local"` adalah placeholder sampai M2.
- Cache sampul/lirik/crash bukan bagian database dan tidak ikut skema.

---

## 8. Cakupan tes M1

Tes JVM (dijalankan `testDebugUnitTest` di CI):

- `StringListCodecTest` — round-trip JSON list (kutip, backslash, newline, unicode, malformed).
- `MusicSettingsTest` — default, clamp repeat/session, pembersihan folder/ID.
- `WorldLogicTest` — `rosterOf(vid)` per Volume, fallback Beranda null-safe dan tidak bocor antar-Series.
- `IdsTest` — UUID valid + 1.000 ID unik.
- `NoveraDatabaseTest` (Room in-memory + Robolectric) — CRUD, relasi, hapus Arc/Season mempertahankan Chapter, hapus roster mempertahankan Character, cascade Series/Volume, appearance SET_NULL, UUID, cross-reference.
- `MusicUserDataRepositoryTest` (Room in-memory + Robolectric) — playlist/urutan/cascade, favorit, recent + playCount, queue normalisasi + clear.
- `MusicSettingsRepositoryTest` (DataStore + Robolectric) — default, persistensi file, validasi nilai.

Tes instrumentasi lama (`LibraryFlowTest`) tetap ada dan dikompilasi CI; eksekusinya lewat workflow emulator manual.

---

## 9. Yang belum dikerjakan (sengaja)

- Wiring UI lama ke `NovelRepository` (Series/Volume/Chapter/Character/World/Notes) — M3+.
- Wiring layar Music ke `MusicUserDataRepository`/`MusicSettingsRepository` — M3-Music.
- Migrasi data demo `MockData` ke database produksi. Demo tetap demo; tidak ada auto-seed ke DB.
- Auth/multi-user nyata (`ownerId` masih `"local"`) — M2.
- Backup eksplisit, import/export, rich text, MediaStore repository — milestone berikutnya.

---

## 7. Lapisan akses UI setelah M2 (NovelStore)

Layar novel tidak lagi membaca `MockData.world`. Semua layar memakai
`com.novera.app.data.NovelStore` — satu jembatan yang:

1. memuat model domain (`Series`, `Volume`, `Season`, `Arc`, `Chapter`, `Character`,
   `VolumeChar`, `WorldEntry`, `TimelineEvent`, `Note`) dari Room saat aplikasi dibuka
   (`NoveraApp.onCreate` → `NovelStore.start`), tanpa auto-seed demo;
2. menulis setiap buat/ubah/hapus lewat `NovelRepository` (`RoomNovelRepository`) di
   dispatcher IO dengan id UUID dan `ownerId = "local"`;
3. menyimpan cache tampilan di memori dan memuat ulang dari Room setelah tulis berhasil.

Pemetaan penting domain ↔ Room:

| Domain | Entity | Catatan |
|---|---|---|
| `Series.genre` / `.tags` | `SeriesEntity.genresJson` / `.tagsJson` | `StringListCodec` |
| `Series.cover` / `Character.portrait` | `coverPath` / `portraitPath` (belum dipakai) | varian tampilan dihitung stabil dari hash id |
| `Chapter.words` / `.content` | `ChapterEntity.wordCount` / `.content` | dihitung ulang saat simpan |
| `Chapter.seasonId`, `.arcId` | kolom nullable | dihapus Season/Arc → NULL, bab tetap ada |
| `VolumeChar` | `VolumeRosterEntity` (PK gabungan) | hapus roster ≠ hapus karakter |
| `Arc.seasonId` | nullable + `volumeId` | Arc bisa langsung di bawah Volume |

Rencana berikutnya (belum dikerjakan): menghubungkan layar Playlist Music ke
`MusicUserDataRepository` sehingga playlist/favorit/riwayat pindah dari `MusicMockData`
ke tabel Room yang sudah ada.
