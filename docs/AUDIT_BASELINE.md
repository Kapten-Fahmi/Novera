# AUDIT BASELINE — Novera

> **Catatan historis:** dokumen ini adalah snapshot M0 pada commit di bawah. Status implementasi M1
> dan hasil CI terbaru ada di [`ENGINEERING_HANDOFF.md`](../ENGINEERING_HANDOFF.md).
>
> **Status saat audit:** M0 (audit) selesai. **M1 belum dimulai.**
> **Tanggal audit:** 15 Desember 2026
> **Commit yang diaudit:** `df0e04bab8c2a6feb44fd2e2c56d595cd76da230`
> **Branch:** `main` (sama dengan `origin/main`)
> **Sifat dokumen:** audit baca-saja. Tidak ada kode aplikasi yang diubah pada M0.

---

## 0. Ringkasan eksekutif

1. Repository bersih, branch `main`, remote `origin` menunjuk ke `https://github.com/gorizont-sec/Novera.git`, dan tidak ada perubahan working tree.
2. Baseline masih berupa **prototype UI + data mock in-memory**. **Tidak ada Room, tidak ada DataStore**, dan belum ada dependency persistensi apa pun.
3. Dokumentasi handoff **tertinggal dari kode**: README/ENGINEERING_HANDOFF masih menyebut M0 revisi 5, 33 activity, 47–50 file Kotlin, dan 54–55 layout. Kondisi aktual: **53 activity, 83 file Kotlin main, 98 layout**.
4. **Perbaikan R6 tidak ada di branch ini.** Tidak ditemukan `FabMenuLogic.kt` maupun `sheet_fab_menu.xml` — baik di working tree maupun di seluruh riwayat Git. FAB saat ini masih ditangani inline di `MainActivity.fabMenu()`.
5. Dari 10 temuan P0 yang diminta: **8 terkonfirmasi sebagai risiko nyata**, **2 berstatus sebagian** (mekanisme dasarnya ada, tetapi belum aman untuk produksi). Tidak ada temuan yang boleh dianggap selesai tanpa perbaikan + uji CI/perangkat.
6. Build Gradle **tidak dapat dijalankan di lingkungan ini**: tidak ada Android SDK, `gradlew`/`gradle-wrapper.jar` tidak ada, dan Gradle lokal 9.9.3 tidak cocok dengan AGP 8.5.2. Validasi akhir tetap GitHub Actions (JDK 17, Gradle 8.7, SDK 34).
7. Risiko data terbesar untuk M1: ID berbasis `size + 1`, relasi masih `List<String>`/`Pair`, penyimpanan preferensi Music in-memory, dan `android:allowBackup="true"` tanpa aturan backup.

---

## 1. Snapshot repository

### 1.1 Git

| Item | Nilai |
|---|---|
| Branch aktif | `main` |
| HEAD | `df0e04bab8c2a6feb44fd2e2c56d595cd76da230` |
| `origin/main` | `df0e04bab8c2a6feb44fd2e2c56d595cd76da230` (sama) |
| Remote | `origin https://github.com/gorizont-sec/Novera.git` |
| Working tree | Bersih (tidak ada perubahan/untracked) |
| Tag | `v0.9.1` → commit `3a89d7f` (revisi 14), bukan HEAD |
| Commit terakhir | `fix: Novera M0 revision 16` (15 Des 2026 13:20 +0700) |
| Riwayat | 20 commit, semuanya di `main`; tidak ada branch R6/feature lain |

### 1.2 Inventaris kode

| Item | Aktual | Catatan |
|---|---:|---|
| File Kotlin total | **87** | 83 main + 4 test |
| Baris Kotlin total | **12.803** | 12.482 main + 321 test |
| File Kotlin `app/src/main` | **83** | README/handoff menyebut 47–50 |
| Layout XML | **98** | README/handoff menyebut 54–55 |
| Drawable XML | **145** | |
| Seluruh XML resource | **259** | |
| `<activity>` di Manifest | **53** | 33 lama + 20 Music |
| `<uses-permission>` | **4** | `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (≤32), `INTERNET`, `WRITE_EXTERNAL_STORAGE` (≤28) |
| Fragment | **4** | Home, Library, Planning, Settings |
| File test | **4** | 3 JVM + 1 instrumentasi |
| Method `@Test` | **24** | 20 JVM + 4 instrumentasi |

File test aktual:

- `app/src/test/java/com/novera/app/util/ExtTest.kt` (3 tes)
- `app/src/test/java/com/novera/app/util/LibraryLogicTest.kt` (5 tes)
- `app/src/test/java/com/novera/app/util/MusicLogicTest.kt` (12 tes)
- `app/src/androidTest/java/com/novera/app/LibraryFlowTest.kt` (4 tes, belum dijalankan)

### 1.3 Dependency dan toolchain

`app/build.gradle.kts` saat ini hanya memuat:

- `androidx.core:core-ktx:1.13.1`
- `androidx.appcompat:appcompat:1.7.0`
- `com.google.android.material:material:1.12.0`
- `androidx.constraintlayout:constraintlayout:2.1.4`
- `androidx.recyclerview:recyclerview:1.3.2`
- JUnit 4.13.2 (test), Espresso 3.5.1 + AndroidX Test (androidTest)

**Tidak ada** `androidx.room:*`, `androidx.datastore:*`, KSP, atau library persistensi lain.

Konfigurasi: `compileSdk 34`, `minSdk 24`, `targetSdk 34`, `versionCode 4`, `versionName 0.9.3-demo`, AGP 8.5.2, Kotlin 1.9.24, Gradle wrapper properties 8.7.

### 1.4 Lingkungan audit

| Item | Kondisi |
|---|---|
| OS | Linux ARM64 (lingkungan mirip Termux/PRoot) |
| Java | OpenJDK 21.0.13 |
| Gradle lokal | 9.9.3 (bukan 8.7; tidak kompatibel dengan AGP 8.5.2) |
| Android SDK | Tidak ada (`ANDROID_HOME`/`ANDROID_SDK_ROOT` kosong) |
| Gradle Wrapper | `gradlew` **tidak ada**, `gradle/wrapper/gradle-wrapper.jar` **tidak ada** |
| Internet/SDK besar | Tidak dipaksakan diunduh |
| Validasi yang dijalankan | `git`, pembacaan kode, `tools/static_audit.py`, `tools/member_scan.py`, `tools/unresolved_scan.py` |
| Validasi yang TIDAK dijalankan | `gradle`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`, APK, emulator |

Artinya: **status build hijau tidak diverifikasi ulang pada M0 ini.** CI tetap validator sah. Riwayat dokumen menyebut CI run #4 sukses, tetapi run #5 belum dijalankan dan tidak dapat diklaim lulus.

---

## 2. Dokumen handoff, dokumentasi, dan status R6

### 2.1 Dokumen yang dibaca

- `README.md`
- `ENGINEERING_HANDOFF.md`
- `docs/Novera_Claude_Engineering_Master_Prompt.txt`
- `docs/Novera_Music_Design_Handoff.md`
- `docs/Novera_Music_File_Manifest.md`
- `docs/SCREEN_MAP.md`
- `docs/Novera_Design_Handoff.pdf` (biner; alat ekstraksi PDF tidak tersedia di lingkungan ini — isi desain dibaca dari handoff Markdown dan prompt master)

### 2.2 Dokumentasi tertinggal

| Dokumen | Klaim lama | Aktual |
|---|---|---|
| `README.md` | M0 revisi 5; 33 activity; 47 file Kotlin; 54 layout | M0 revisi 16; 53 activity; 83 file main; 98 layout |
| `ENGINEERING_HANDOFF.md` | M0 revisi 5; 50 file Kotlin; 55 layout; 33 activity | Sama seperti di atas |
| `docs/SCREEN_MAP.md` | 33 activity + 4 fragment; tidak memuat Music | 53 activity; 20 activity Music belum tercatat |
| Tag `v0.9.1` | Revisi 14 | HEAD `versionName 0.9.3-demo` |

Dokumentasi ini **bukan blocker kompilasi**, tetapi berbahaya untuk handoff berikutnya karena angka dan status tidak lagi dapat dipercaya. M1 wajib memperbaruinya setelah ada hasil CI nyata.

### 2.3 R6 / FAB — tidak ditemukan

Yang dicari:

- `FabMenuLogic.kt`
- `sheet_fab_menu.xml`
- riwayat commit yang menyebut R6/FAB
- file apa pun dengan nama mengandung `fab`

Hasil:

- Tidak ada `FabMenuLogic.kt`.
- Tidak ada `sheet_fab_menu.xml`.
- `git log -S'FabMenuLogic' --all` dan `git log -S'sheet_fab_menu' --all`: kosong.
- Yang ada hanya `res/drawable/bg_fab.xml` dan `bg_music_play_fab.xml`.
- FAB saat ini masih inline di:
  - `MainActivity.kt:82` → `fabMenu()`
  - `MainActivity.kt:96–152` → `BottomSheetDialog` programatik berisi "Buat Series / Buat Catatan / Buat Volume".

**Konsekuensi:** perbaikan R6 yang dimaksud tidak dapat diverifikasi atau dijaga karena tidak ada di branch ini. M1 tidak akan menyentuh `MainActivity.kt`, `activity_main.xml`, atau perilaku FAB. Jika R6 ada di branch/PR lain, branch itu harus di-merge atau di-push lebih dulu sebelum M1, agar baseline yang di-hardening adalah baseline yang benar.

---

## 3. Audit 10 temuan P0

Legenda status:

- **TERKONFIRMASI** — masalah nyata di kode saat ini.
- **SEBAGIAN** — mekanisme dasar ada, tetapi belum aman/ lengkap.
- **LATEN** — belum dipanggil saat ini, tetapi akan menjadi bug saat dipakai.

### P0-01 — Preferensi Music in-memory, bukan DataStore

**Status: TERKONFIRMASI**

Bukti:

- `MusicMockData.kt:123–138` mendeklarasikan `prefResume`, `prefAutoplay`, `prefShuffleDefault`, `prefRepeatIdx`, `prefRememberQueue`, `prefStopOnExit`, `prefMediaNotification`, `prefLockScreen`, `prefHeadset`, `prefRestoreWriting`, `prefStopMusicOnSessionEnd`, `prefDynamicBar`, `prefWritingSessionMin`, `excludedFolders` sebagai `var`/`MutableList` di `object`.
- Tidak ada `DataStore` atau Room di dependency.
- Satu-satunya preferensi persisten saat ini:
  - tema di `SharedPreferences("novera")` (`NoveraApp.kt:26–33`);
  - mode/provider Music Internet di `SharedPreferences("music_net")` (`MusicNetActivity.kt:91, 114, 146`).
- `MusicPlayer` menyimpan `queue`, `index`, `shuffle`, `repeat`, posisi, dan state playback sebagai properti `object` (`MusicPlayer.kt:74–82`); semuanya hilang saat proses mati.
- Beberapa preferensi bahkan belum dihubungkan ke perilaku:
  - `prefShuffleDefault` tidak pernah diterapkan ke `MusicPlayer.shuffle`;
  - `prefRepeatIdx` tidak pernah diterapkan ke `MusicPlayer.repeat`;
  - `prefAutoplay`, `prefResume`, `prefRememberQueue`, `prefMediaNotification`, `prefLockScreen`, `prefHeadset`, `prefRestoreWriting`, `prefStopOnExit` tidak dibaca oleh engine/lifecycle;
  - `excludedFolders` tidak dipakai di `MusicAccess.queryDeviceAudio`.

Dampak: pengaturan pengguna tampak berubah, tetapi kembali ke default setelah aplikasi ditutup; antrean/playlist/favorit hilang; janji UI "ingat antrean" tidak benar.

Rencana: M1B menyiapkan `MusicPreferencesRepository` (DataStore) + schema user data Music; wiring UI/engine ke repository dilakukan pada M3-Music agar tidak mencampur perubahan data dengan 20 layar Music.

---

### P0-02 — Alur unduhan MusicNet/MediaStore: `IS_PENDING`, refresh, dan izin API 24–28

**Status: TERKONFIRMASI / SEBAGIAN**

Bukti:

- `AndroidManifest.xml:12–13` mendeklarasikan `WRITE_EXTERNAL_STORAGE` dengan `maxSdkVersion="28"`.
- `MusicAccess.kt:44–51` hanya meminta izin **baca** (`READ_MEDIA_AUDIO` atau `READ_EXTERNAL_STORAGE`).
- `MusicPermissionActivity.kt:53` dan `MusicHubActivity.kt:149` hanya meminta `MusicAccess.requiredPermission()` — **tidak pernah** meminta `WRITE_EXTERNAL_STORAGE`.
- `MusicNet.downloadNow()` (`MusicNet.kt:673–716`):
  - API 29+: memakai `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`, `RELATIVE_PATH = Music/Novera/...`, `IS_PENDING=1`, insert, tulis, lalu `IS_PENDING=0`. **Bagian ini benar secara desain.**
  - API 24–28: menulis langsung ke `Environment.getExternalStoragePublicDirectory(DIRECTORY_MUSIC)/Novera` + `MediaScannerConnection.scanFile`. Ini membutuhkan izin runtime `WRITE_EXTERNAL_STORAGE`, yang tidak pernah diminta → unduhan gagal pada perangkat Android 7–9.
  - Jika `openOutputStream()` mengembalikan `null` atau penulisan gagal setelah insert API 29+, baris `IS_PENDING=1` dibiarkan tanpa rollback/delete → muncul entri "pending" yang tidak dapat dipakai.
  - `saveCover()` (`MusicNet.kt:733–760`) memiliki pola `IS_PENDING` yang sama dan juga tidak melakukan cleanup saat gagal.
- Refresh library:
  - `MusicHubActivity` memasang `ContentObserver` MediaStore di `onStart` (`MusicHubActivity.kt:47–49, 90–96`) dan melakukan quiet rescan di `onResume` (`MusicHubActivity.kt:100–110, 178–191`).
  - `MusicNetActivity` hanya menampilkan toast sukses setelah `download` (`MusicNetActivity.kt:255–259`), tidak memperbarui `MusicMockData`/repository dan tidak memberi sinyal ke Hub.
  - Pada API 24–28, `MediaScannerConnection.scanFile` berjalan asinkron; pengguna dapat kembali ke Hub sebelum scan selesai, sehingga lagu baru belum terlihat sampai observer/refresh berikutnya.
- Konsumsi memori: `downloadNow` memanggil `httpBytes()` (`MusicNet.kt:884–892`) yang memakai `inputStream.readBytes()` — seluruh file audio masuk heap; untuk MP3, `withId3()` membuat salinan lain (`MusicNet.kt:813–825`). Unduhan album memproses lagu berurutan, tetapi tiap lagu tetap memuat seluruh byte ke memori.
- Sidecar cover ditulis ke `Pictures/Novera` (`MusicNet.kt:729–760`), bukan ke folder audio; ini disengaja karena batasan MediaStore API 29+, tetapi berarti "cover di folder yang sama" tidak lagi benar untuk semua API. Metadata APIC di ID3 tetap menjadi jalur utama.

Dampak: unduhan tidak bekerja di Android 7–9; potensi entri pending/orphan; library tidak langsung konsisten; OOM pada file besar; callback unduhan di `MusicNetActivity` menangkap `Activity` dan dapat menampilkan toast setelah Activity selesai.

Rencana: M3-Music (reliability) — minta izin write hanya pada API ≤28 dengan alur yang jelas, tulis file streaming ke `OutputStream` (bukan `readBytes`), rollback `IS_PENDING` pada semua kegagalan, gunakan Content URI/MediaStore sebagai sumber playback, dan picu refresh repository setelah sukses.

---

### P0-03 — `MockData.rosterOf(vid)` mengabaikan `vid`

**Status: TERKONFIRMASI / LATEN**

Bukti:

- `MockData.kt:214`:
  ```kotlin
  fun rosterOf(vid: String) = volChars
  ```
- `volChars` berisi roster dari beberapa volume (`MockData.kt:119–124`).
- Saat ini `rosterOf` tidak memiliki pemanggil (grep hanya menemukan definisi). `VolumeActivity.kt:133` sudah memfilter manual `volChars.filter { it.volId == vid }`.

Dampak: helper ini akan menampilkan karakter dari volume lain begitu dipakai; merupakan bug data yang tersembunyi. Perbaikan harus `volChars.filter { it.volId == vid }` (atau query Room per volume) + tes.

Rencana: M1-A safe correctness slice, dengan tes yang membuktikan roster volume A tidak memuat karakter volume B.

---

### P0-04 — Fallback chapter di `HomeFragment` tidak aman dan tidak berbasis Series

**Status: TERKONFIRMASI**

Bukti (`HomeFragment.kt:71–74`):

```kotlin
val ch = world.recentChapters(series.first().id).firstOrNull()
    ?: world.chapters.first { it.kind == ChKind.BAB }
val vol = world.volume(ch.volId)!!
val sr = world.seriesById(vol.seriesId)!!
```

Masalah:

1. Fallback memilih **Bab pertama di seluruh dunia**, bukan Bab milik Series yang sedang ditampilkan.
2. `first { ... }` melempar `NoSuchElementException` jika Series tidak punya Bab (misalnya hanya Prolog/Epilog atau Series baru kosong).
3. `volume(...)!!` dan `seriesById(...)!!` dapat melempar NPE/`NullPointerException` jika relasi tidak konsisten.
4. `recentChapters` mengurutkan `updated` sebagai string tanggal berformat Indonesia (`"6 Des 2026"`), sehingga urutan leksikografis tidak kronologis.

Dampak: crash Beranda pada data yang valid tetapi tidak memiliki Bab; "Lanjutkan menulis" dapat membuka Bab dari Series lain.

Rencana: M1-A — ekstrak keputusan ke fungsi murni `HomeLogic.continueChapter(seriesId, chapters)` yang mengembalikan `Chapter?`; tampilkan empty state yang jujur bila tidak ada; hapus `!!`; tambah tes JVM. Tidak mengubah layout/desain.

---

### P0-05 — Shuffle di `MusicPlayer.step()` bukan acak

**Status: TERKONFIRMASI**

Bukti (`MusicPlayer.kt:332–353`):

```kotlin
var i = index + dir
if (shuffle && queue.size > 1) i = (index + dir + queue.size) % queue.size
```

Dengan `dir = +1`, hasilnya selalu `index + 1` (wrap ke 0), yaitu **urutan antrean biasa**. Tidak ada pemilihan acak, tidak ada riwayat shuffle, dan tidak ada permutation. `shuffle` hanya mengubah wrap-around; `MusicPlayer.shuffle = true` dipanggil dari Now Playing/Album/Artist/Folder/Playlist. `prefShuffleDefault` juga tidak diterapkan.

Dampak: tombol "Acak" menampilkan status ON tetapi perilaku tetap berurutan; ekspektasi pengguna tidak terpenuhi.

Rencana: M3-Music — buat `ShuffleEngine`/`QueueLogic` murni (random indeks tanpa mengulang sampai antrean habis, riwayat untuk prev), tes JVM deterministik dengan seeded random, lalu integrasikan ke `step()`. Jangan mengubah UI.

---

### P0-06 — `MusicLyrics.readM4aLyrics` membaca seluruh file ke memori

**Status: TERKONFIRMASI**

Bukti (`MusicLyrics.kt:293–297`):

```kotlin
private fun readM4aLyrics(f: File): String? {
    if (f.length() > 80L * 1024L * 1024L) return null
    val all = f.readBytes()
    return walkM4a(all, 0, all.size, 0)
}
```

- Batas 80 MB hanya mencegah file >80 MB, tetapi file 70–79 MB tetap dibaca penuh ke `ByteArray`; ini dapat menyebabkan `OutOfMemoryError` pada perangkat dengan heap terbatas.
- `walkM4a` dan `findM4aData` memindai buffer penuh, bukan streaming atom.
- Jalur lain sudah dibatasi: sidecar 4 MB (`readSidecarText`), ID3 8 MB (`readId3Uslt`), FLAC 6 MB (`readFlacLyrics`). M4A adalah outlier terbesar.
- `load()` menangkap `Throwable`, tetapi OOM dapat membuat proses tidak stabil sebelum sempat ditangani dengan baik.

Dampak: membuka lirik untuk file M4A/MP4 besar dapat memicu OOM/crash.

Rencana: M3-Music — parser atom M4A streaming (`RandomAccessFile`/`FileChannel`), baca hanya header atom dan payload `©lyr`/`data` dengan batas ukuran; fallback aman bila atom rusak. Tambah tes dengan file sintetis kecil dan batas ukuran.

---

### P0-07 — Cache artwork berbasis jumlah entri, bukan byte; disk cache tanpa eviction

**Status: TERKONFIRMASI**

Bukti:

- `MusicCover.kt:29`: `LruCache<String, Bitmap>(40)` — 40 **entri**, bukan 40 MB.
- `MusicCover.kt:70–80`: mendekode sampul hingga minimal 640 px, lalu menyimpan bitmap ke `LruCache`; 40 bitmap 640×640 ARGB dapat mencapai puluhan MB, dan ukuran aktual bisa lebih besar untuk rasio non-persegi.
- `MusicCover.kt:71–73`: file cache `cacheDir/novera_covers/cover_<id>.img` tanpa batas ukuran, tanpa LRU, dan tanpa pembersihan file lama.
- `MusicNet.kt:70`: `LruCache<String, Bitmap>(24)` — 24 entri; `loadArt()` (`MusicNet.kt:613–620`) membuat `Thread` baru per permintaan, tanpa deduplikasi in-flight, dan `httpBitmap()` mendekode stream tanpa `inSampleSize`.
- `MusicNet.kt:72`: `lyricMem` adalah `HashMap` tanpa batas; file `cacheDir/netlyrics` juga tanpa batas.
- `MusicLyrics.kt:28`: cache `HashMap<String, Doc?>` tanpa batas; `clearCache()` tersedia tetapi tidak dipanggil dari lifecycle.
- `MusicCover.kt:55–56`: bila cover yang sama sedang `inFlight`, binding kedua langsung `return` tanpa callback; view kedua bisa tidak pernah menerima bitmap.

Dampak: memori naik seiring jumlah sampul; disk cache dapat tumbuh tanpa kendali; scrolling cepat dapat memicu banyak thread decode dan jank/OOM.

Rencana: M4-Performance — ganti `LruCache` dengan ukuran byte (`maxSize = 1/8 * Runtime.maxMemory()`), decode dengan `inSampleSize` + `inPreferredConfig`, single-flight map + executor terbatas, disk LRU berbasis ukuran/waktu, batas cache lirik, dan cancellation saat view terlepas. Tambah pengukuran/benchmark manual.

---

### P0-08 — `android:allowBackup="true"` tanpa aturan backup

**Status: TERKONFIRMASI**

Bukti:

- `AndroidManifest.xml:17`: `android:allowBackup="true"`.
- Tidak ada `android:fullBackupContent`, `android:dataExtractionRules`, `android:backupAgent`, atau file `res/xml/backup_rules.xml` / `data_extraction_rules.xml`.
- Saat ini data internal yang bisa ikut Auto Backup/device transfer: SharedPreferences (`novera`, `music_net`), file cache crash (jika berada di internal), dan nantinya database Room serta preferensi Music.
- `ENGINEERING_HANDOFF.md:162` hanya mencatat "putuskan di M7"; belum ada keputusan.

Dampak: data privat pengguna (naskah, catatan, preferensi) dapat ikut cloud backup/transfer perangkat tanpa kebijakan yang jelas; bertentangan dengan rencana backup eksplisit/terkontrol.

Rencana: M1-C (privacy gate) — ambil keputusan owner:
1. **Rekomendasi:** `android:allowBackup="false"` dan andalkan backup eksplisit Novera (versioned, terverifikasi) pada milestone backup; atau
2. Jika Auto Backup diinginkan: `allowBackup="true"` + `fullBackupContent`/`dataExtractionRules` eksplisit, dokumentasikan apa yang disertakan/dikecualikan (misalnya cache sampul/lirik tidak ikut).
Jangan menyalakan backup diam-diam untuk database naskah tanpa aturan dan tanpa uji restore.

---

### P0-09 — Lifecycle `MusicOverlay`

**Status: SEBAGIAN (mekanisme dasar sehat, belum production-safe)**

Bukti:

- `NoveraApp.kt:25` mendaftarkan `MusicOverlay` sebagai `ActivityLifecycleCallbacks` selama proses aplikasi.
- `MusicOverlay.kt:24–86`:
  - `attach()` dipanggil pada `onActivityResumed`, terlebih dahulu `detach()` bar lama;
  - `detach()` pada `onActivityPaused`/`onActivityDestroyed` bila bar milik Activity tersebut;
  - Now Playing dan Lyrics dikecualikan;
  - `MusicDynamicBarView.onDetachedFromWindow()` menghentikan ticker dan animasi (`MusicDynamicBarView.kt:95–106`).
- Tidak ditemukan kebocoran Activity langsung pada alur normal: bar adalah satu view, dilepas saat pause/destroy, dan ticker berhenti saat detached.

Risiko yang tersisa:

- `MusicLyrics.load(t) { ... }` di `MusicDynamicBarView.refreshSelf()` tidak dibatalkan saat view detached; callback dapat tiba setelah view tidak lagi di window (bukan kebocoran besar, tetapi objek view tertahan sampai callback selesai).
- Overlay dipasang di **semua** Activity (kecuali dua layar), termasuk layar dengan toolbar/status bar kustom; belum ada uji visual per layar.
- `onActivityStopped` tidak dipakai untuk melepas; saat ini pause sudah cukup, tetapi perilaku multi-window/ split-screen belum diuji.
- `bar` adalah strong reference; jika ada jalur lifecycle yang tidak memanggil pause/destroy (proses dimatikan paksa), tidak ada cleanup eksplisit — proses memang berakhir, tetapi state tidak dipulihkan.

Rencana: M3-Music — tambahkan guard/`WeakReference` atau cancellation token pada callback lirik, uji split-screen/multi-window, dan dokumentasikan kontrak overlay. Tidak perlu mengubah desain bar.

---

### P0-10 — Global listener dan lifecycle `MusicPlayer`

**Status: SEBAGIAN (pasangan add/remove benar, desain background belum aman)**

Bukti pasangan listener yang diperiksa:

- `MainActivity.kt:33–44` add `musicListener` di `onResume`, remove di `onPause`.
- `MusicHubActivity.kt:39–40, 100–114` add `listener` + `writeListener` di `onResume`, remove di `onPause`; `writeListener` diinisialisasi di `onCreate` sebelum dipakai.
- `MusicPlaylistDetailActivity.kt:48–52`, `MusicWritingAmbienceActivity.kt:54–59`, `MusicLyricsActivity.kt:56–61`, `MusicNowPlayingActivity.kt:97–102`, `MusicQueueActivity.kt:37–42` — add di `onResume`, remove di `onPause`.
- `MusicSheets.kt:255, 314` dan `344, 358` — add listener sheet, remove di `setOnDismissListener`.

Tidak ditemukan Activity yang lupa melepas listener pada jalur normal. Namun:

- `MusicPlayer` adalah `object` proses-global dengan `MediaPlayer`, `Handler` ticker 250 ms, `SleepTimer`, dan `WritingSession` (`MusicPlayer.kt:36–42, 489–575`). Tidak ada foreground service/MediaSession/notification; saat aplikasi di background, proses dapat dibunuh OS dan pemutaran berhenti tanpa state yang dapat dipulihkan.
- `focusListener` (`MusicPlayer.kt:429–435`) memanggil `toggle()` pada `AUDIOFOCUS_LOSS_TRANSIENT` dan `AUDIOFOCUS_LOSS`, tetapi tidak membedakan transient vs permanen dan tidak melanjutkan otomatis saat fokus kembali (`else -> {}`). `focusHeld` juga tidak direset pada loss.
- `broadcast()` (`MusicPlayer.kt:111`) tidak mengisolasi exception listener; satu listener yang melempar dapat menghentikan pembaruan listener lain.
- State `queue`/`index`/`shuffle`/`repeat`/posisi tidak dipersistensikan; `clearSession()` melepas engine, tetapi tidak ada `release()` saat proses/aktivitas berakhir (memang tidak mungkin tanpa service).
- Engine `MediaPlayer` memakai `appContext` (aman), tetapi tidak ada penanganan `onTrimMemory`, audio becoming noisy, atau headset disconnect.

Dampak: pemutaran tidak benar-benar background-safe; behavior audio focus tidak sesuai harapan; listener global tetap menjadi titik rawan regresi jika layar baru ditambahkan.

Rencana: M3-Music — pindahkan playback ke `MediaSessionService`/Media3 (sesuai kontrak Music Design Handoff §11–12), atau minimal tambahkan foreground service + notification + state persistence; perbaiki audio focus transient/permanent; tambah uji lifecycle. Jangan mengubah API UI sekarang.

---

## 4. Temuan tambahan di luar 10 P0

| ID | Temuan | Bukti | Dampak | Rencana |
|---|---|---|---|---|
| A1 | ID produksi berbasis `size + 1` | `CreateSeriesActivity.kt:88`, `CreateVolumeActivity.kt:94`, `CreateSeasonActivity.kt:32`, `CreateChapterActivity.kt:84`, `NoteEditActivity.kt:56`, `WorldListActivity.kt:70`, `TimelineActivity.kt:93`, `EditCharacterActivity.kt:61`, `CharacterProfileActivity.kt:132`, `MusicMockData.kt:175–176` | Tabrakan ID setelah hapus/restore; relasi rusak | M1: UUID generator + tes; jangan pakai ID demo untuk produksi |
| A2 | Tanggal disimpan sebagai string non-ISO lalu diurutkan leksikografis | `MockData.kt:222`, `LibraryLogic.kt` sort `updated`/`created`, data `"6 Des 2026"` | Urutan "terbaru" salah | M1: `createdAt/updatedAt` Long + mapper format; tes sort |
| A3 | `MusicMockData.init` selalu memuat demo | `MusicMockData.kt:72` | Setelah proses mati, library asli tampak kosong/diganti demo sampai scan | M1: pisahkan DemoRepository; jangan auto-seed produksi |
| A4 | `ensureSkipQueue` menduplikasi lagu current | `MusicPlayer.kt:148–158` (current ditambahkan, lalu `lib` yang juga memuat current) | Skip bisa memutar lagu yang sama dua kali | M3-Music |
| A5 | Playback memakai `MediaStore.DATA` path | `MusicAccess.kt:115–120, 146, 174`; `MusicPlayer.kt:366–368` | Path bisa tidak stabil/terbatas pada scoped storage; file hilang/pindah | M3-Music: gunakan Content URI/MediaStore ID |
| A6 | Callback unduhan menangkap Activity | `MusicNetActivity.kt:255–259` | Toast setelah Activity selesai; potensi kebocoran singkat | M3-Music |
| A7 | Dokumentasi CI/version drift | README/handoff vs `app/build.gradle.kts` | Keputusan rilis salah | M1: perbarui setelah CI nyata |
| A8 | Lint/static debt lama | `tools/static_audit.py`: 13 hardcoded hex; 6 warnings; 751 warning lint (menurut handoff) | Bukan blocker, tetapi menyulitkan perubahan besar | M4/lint triage |

---

## 5. Validasi M0 yang benar-benar dijalankan

Perintah dan hasil:

```text
git branch --show-current        -> main
git rev-parse HEAD               -> df0e04bab8c2a6feb44fd2e2c56d595cd76da230
git status --porcelain=v1        -> (kosong)
git remote -v                    -> origin https://github.com/gorizont-sec/Novera.git
git ls-remote --heads origin     -> refs/heads/main = df0e04b...
python3 tools/static_audit.py .  -> LULUS, 0 blocker, 6 peringatan heuristik
python3 tools/member_scan.py .   -> 0 anggota model hilang
python3 tools/unresolved_scan.py . -> 2 peringatan heuristik
```

`unresolved_scan.py` melaporkan `marqueeRepeatLimit` dan `translationY` sebagai "tidak dideklarasikan" di `MusicDynamicBarView.kt`; keduanya adalah properti turunan `TextView`/`View` yang sah — **false positive heuristik**, bukan error compiler yang terverifikasi. Validasi akhir tetap compiler/CI.

Tidak dijalankan:

- `./gradlew` (tidak ada)
- `gradle testDebugUnitTest`, `assembleDebug`, `lintDebug`
- tes instrumentasi/emulator
- pemasangan APK

Keterbatasan ini dicatat agar tidak ada klaim "build hijau" pada M0.

---

## 6. Rencana M1 — Room Database & Data Foundation

### 6.1 Batas milestone dan guardrail

M1 dibagi menjadi tiga checkpoint kecil agar setiap langkah tetap dapat dibangun dan direview:

- **M1-A — Novel data foundation:** Room schema, DAO, repository, mapping, UUID, tes CRUD/relasi, perbaikan aman `rosterOf` + fallback Home.
- **M1-B — Preferences & Music user-data foundation:** DataStore untuk preferensi app/Music; Room untuk playlist/favorit/recent/queue Music. **Belum** mengubah UI Music; wiring ke layar/engine adalah M3-Music.
- **M1-C — Data safety, backup policy, CI:** kebijakan `allowBackup`, guard anti-destructive migration, schema export, CI test/lint/schema artifact.

Aturan yang tidak boleh dilanggar:

1. **Tidak ada** `fallbackToDestructiveMigration()` / `fallbackToDestructiveMigrationOnDowngrade()`.
2. **Tidak ada** perubahan layout/desain, `MainActivity`, FAB, atau layar Music pada M1.
3. **Tidak ada** auto-seeding demo ke database produksi. Data demo hanya lewat `DemoRepository`/test fixture.
4. **Tidak ada** data pengguna yang dihapus/overwrite. Migrasi harus eksplisit; v1 adalah baseline baru tanpa data lama.
5. **Tidak ada** `MockData` sebagai sumber data produksi setelah repository tersedia. UI masih boleh memakai `MockData` sampai M3, tetapi repository produksi terpisah.
6. Setiap operasi multi-entitas memakai transaksi Room; kegagalan tidak boleh meninggalkan data setengah jadi.

### 6.2 Skema v1 (novel)

Semua ID produksi: `UUID.randomUUID().toString()`. Semua timestamp: `Long` epoch millis. Urutan: `sortOrder` integer, bukan `List<String>`.

| Tabel | Kolom penting | FK / onDelete | Index |
|---|---|---|---|
| `series` | `id`, `ownerId`, `title`, `description`, `status`, `language`, `coverPath`, `genresJson`, `tagsJson`, `createdAt`, `updatedAt`, `sortOrder` | — | `ownerId`, `updatedAt` |
| `volume` | `id`, `seriesId`, `number`, `title`, `synopsis`, `status`, `useSeason`, `coverPath`, `createdAt`, `updatedAt`, `sortOrder` | `seriesId → series.id CASCADE` | `seriesId`, `(seriesId, sortOrder)` |
| `season` | `id`, `volumeId`, `number`, `title`, `summary`, `status`, `sortOrder` | `volumeId → volume.id CASCADE` | `volumeId` |
| `arc` | `id`, `volumeId`, `seasonId?`, `number`, `title`, `summary`, `goal`, `period`, `status`, `notes`, `sortOrder` | `volumeId → volume.id CASCADE`; `seasonId → season.id SET_NULL` | `volumeId`, `seasonId` |
| `chapter` | `id`, `volumeId`, `seasonId?`, `arcId?`, `kind`, `number?`, `title`, `synopsis`, `status`, `wordCount`, `content`, `contentFormat`, `notes`, `createdAt`, `updatedAt`, `sortOrder` | `volumeId → volume.id CASCADE`; `seasonId/arcId → SET_NULL` | `volumeId`, `arcId`, `kind` |
| `character` | `id`, `seriesId`, `name`, `alias`, `role`, `status`, `age`, `origin`, `job`, `appearance`, `personality`, `background`, `goals`, `skills`, `notes`, `portraitPath?`, `createdAt`, `updatedAt` | `seriesId → series.id CASCADE` | `seriesId`, `name` |
| `character_version` | `id`, `characterId`, `label`, `age`, `appearance`, `notes`, `sortOrder` | `characterId → character.id CASCADE` | `characterId` |
| `volume_character` | `volumeId`, `characterId`, `roleInVolume`, `versionId?`, `sortOrder` | `volumeId CASCADE`, `characterId CASCADE`, `versionId SET_NULL` | composite PK + `characterId` |
| `character_relation` | `id`, `characterId`, `targetCharacterId?`, `targetName`, `description`, `sortOrder` | `characterId CASCADE`; `targetCharacterId SET_NULL` | `characterId` |
| `world_entry` | `id`, `seriesId`, `category`, `name`, `description`, `notes`, `sortOrder`, `createdAt`, `updatedAt` | `seriesId CASCADE` | `seriesId`, `category` |
| `timeline_event` | `id`, `seriesId`, `period`, `name`, `description`, `sortOrder`, `createdAt`, `updatedAt` | `seriesId CASCADE` | `seriesId` |
| `note` | `id`, `ownerId`, `seriesId?`, `title`, `body`, `pinned`, `createdAt`, `updatedAt` | `seriesId SET_NULL` | `ownerId`, `pinned` |
| `arc_character` | `arcId`, `characterId`, `sortOrder` | `arcId CASCADE`, `characterId CASCADE` | composite PK |
| `arc_location` | `arcId`, `worldEntryId`, `sortOrder` | `arcId CASCADE`, `worldEntryId CASCADE` | composite PK |
| `timeline_link` | `id`, `timelineId`, `targetType`, `targetId`, `label`, `sortOrder` | `timelineId CASCADE` | `(targetType, targetId)` |
| `note_link` | `id`, `noteId`, `targetType`, `targetId`, `label`, `sortOrder` | `noteId CASCADE` | `(targetType, targetId)` |
| `world_entry_link` | `id`, `worldEntryId`, `targetType`, `targetId`, `label`, `sortOrder` | `worldEntryId CASCADE` | `(targetType, targetId)` |

Catatan skema:

- `Arc.seasonId` **nullable** dan `volumeId` **wajib** → memperbaiki model Season opsional/Arc tanpa Season. Arc tidak pernah lepas dari Volume.
- Hapus Arc/Season tidak menghapus Chapter; FK `SET_NULL` + transaksi repository memindahkan Chapter ke level volume/loose.
- `ownerId` disiapkan sejak v1 (default `"local"`) agar M2 auth tidak perlu migrasi destruktif; ini bukan fitur login.
- `genresJson`/`tagsJson` memakai converter JSON kecil yang diuji; relasi karakter/lokasi/timeline/note memakai tabel link, bukan `Pair`/`List<String>`.
- `kind` disimpan sebagai string enum (`PROLOG`, `BAB`, `EPILOG`) lewat converter; `number` nullable.
- `contentFormat` disiapkan untuk format rich text di M4, bukan HTML mentah.

### 6.3 M1-A — file-by-file (novel foundation)

| File | Perubahan / isi | Kriteria selesai |
|---|---|---|
| `build.gradle.kts` | Tambah plugin KSP `1.9.24-1.0.20` (versi harus cocok Kotlin 1.9.24), tetap AGP 8.5.2 | `./gradlew` sync/CI berhasil |
| `app/build.gradle.kts` | Terapkan KSP; tambah `room-runtime`, `room-ktx` 2.6.1; `ksp room-compiler`; arg `room.schemaLocation`; test deps (`room-testing`, coroutines-test) | Room terdeteksi; schema dihasilkan |
| `app/src/main/java/com/novera/app/data/db/NoveraDatabase.kt` | `@Database(version = 1, exportSchema = true)`; daftar entity; builder tanpa fallback; `addMigrations(*MIGRATIONS)` | DB v1 terbuka; tidak ada destructive fallback |
| `.../db/Converters.kt` | Converter enum, `List<String>`/JSON teruji, timestamp | Unit test round-trip |
| `.../db/entity/SeriesEntity.kt` | Entity series + `ownerId` + timestamp + coverPath | Skema sesuai tabel |
| `.../db/entity/VolumeEntity.kt` | Entity volume + FK series + index | Cascade teruji |
| `.../db/entity/SeasonEntity.kt` | Entity season + FK volume | Cascade teruji |
| `.../db/entity/ArcEntity.kt` | Entity arc; `volumeId` wajib, `seasonId` nullable, `SET_NULL` | Arc tanpa season bisa dibuat; hapus season tidak hapus arc |
| `.../db/entity/ChapterEntity.kt` | Entity chapter; kind/no nullable; FK volume/season/arc; index | Bab tanpa Arc/Season bisa dibuat |
| `.../db/entity/CharacterEntity.kt` | Character + version + roster cross-ref + relation entity | Roster per volume benar |
| `.../db/entity/WorldEntity.kt` | WorldEntry, TimelineEvent, Note | FK series/note owner |
| `.../db/entity/LinkEntity.kt` | Link arc-character, arc-location, timeline/note/world links | Tidak ada `Pair`/list string untuk relasi |
| `.../db/relation/NovelRelations.kt` | POJO `@Relation`: SeriesWithVolumes, VolumeWithStructure, CharacterWithVersions, VolumeWithRoster, NoteWithLinks | Query aggregate tanpa N+1 |
| `.../dao/SeriesDao.kt` | Flow list/detail, upsert, delete, query by owner | CRUD + Flow |
| `.../dao/StructureDao.kt` | Volume/Season/Arc/Chapter CRUD, query struktur, pindah chapter | Transaksi delete/move |
| `.../dao/CharacterDao.kt` | Character/version/roster/relations | Roster filter volume |
| `.../dao/WorldDao.kt` | World/Timeline/link | CRUD + relasi |
| `.../dao/NoteDao.kt` | Note + link + pinned/owner | CRUD |
| `.../data/repository/NovelRepository.kt` | Interface domain: Flow, suspend CRUD, deleteWithPolicy, moveChapter | Kontrak stabil untuk UI M3 |
| `.../data/repository/RoomNovelRepository.kt` | Implementasi Room; `withContext(io)`; `withTransaction`; UUID; hapus Arc/Season aman | Tes CRUD/relasi |
| `.../data/repository/DemoNovelRepository.kt` | Implementasi read-only dari `MockData`/fixture; tanpa menulis ke Room | Demo/preview terpisah |
| `.../data/repository/NovelMappers.kt` | Entity ↔ model UI; format tanggal; jaga kompatibilitas `Models.kt` | Unit test mapping |
| `.../data/db/Migrations.kt` | `MIGRATIONS` kosong untuk v1 + dokumentasi kebijakan migrasi | Tidak ada fallback destruktif |
| `.../data/db/DemoFixtures.kt` | Fixture/demo seed eksplisit untuk test/demo | Tidak dipanggil otomatis di produksi |
| `.../data/di/AppContainer.kt` | Manual DI: database lazy, DAO, repository, DataStore; tidak buka DB di main thread | Dapat diuji; tidak mengubah UI |
| `app/schemas/com.novera.app.data.db.NoveraDatabase/1.json` | Hasil export schema (di-commit setelah build CI) | Ada di repo; CI mengunggah |
| `app/src/test/.../data/ConvertersTest.kt` | Round-trip JSON, enum, null/empty | Lulus JVM |
| `app/src/test/.../data/NovelMapperTest.kt` | Mapping entity/model, tanggal, ID | Lulus JVM |
| `app/src/androidTest/.../data/NoveraDatabaseTest.kt` | Room in-memory: schema, FK, index, delete cascade/SET_NULL | Lulus di emulator API 33 |
| `app/src/androidTest/.../data/NovelRepositoryTest.kt` | CRUD, UUID unik, season opsional, delete Arc/Season tidak hapus Bab, roster | Lulus di emulator API 33 |
| `app/src/main/java/com/novera/app/data/MockData.kt` | Perbaiki `rosterOf(vid)` menjadi filter `volId == vid`; tambah helper fallback yang aman | Tes roster |
| `app/src/main/java/com/novera/app/ui/main/HomeFragment.kt` | Ganti fallback `first { ... }`/`!!` dengan helper + empty state; tidak ubah layout/desain | Tidak crash bila tidak ada Bab; tes JVM helper |
| `app/src/test/.../ui/HomeLogicTest.kt` | Tes: pilih Bab Series yang benar, fallback aman, data kosong | Lulus JVM |

Catatan: `HomeFragment` adalah satu-satunya file UI yang disentuh di M1-A, hanya untuk crash-safety dan pemilihan Series yang benar. Tidak ada perubahan visual/komponen.

### 6.4 M1-B — file-by-file (preferences & Music user data)

| File | Perubahan / isi | Kriteria selesai |
|---|---|---|
| `.../data/prefs/UserPreferencesRepository.kt` | DataStore Preferences untuk tema; migrasi nilai lama `SharedPreferences("novera")` sekali; Flow + suspend setter | Tema tetap setelah restart; tidak ada kredensial |
| `.../data/prefs/MusicPreferencesRepository.kt` | DataStore untuk seluruh `pref*`, `excludedFolders`, `lastWriting*`, `defaultWriting*`, net mode/provider; default + validasi/clamp | Semua preferensi Music persisten; nilai invalid ditolak |
| `.../data/db/entity/MusicEntities.kt` | `music_playlist`, `music_playlist_track`, `music_favorite`, `music_recent`, `music_queue_state`, `music_queue_item` | Skema user data Music v1 |
| `.../dao/MusicDao.kt` | Flow playlist/favorit/recent/queue; transaksi tambah/hapus/urutkan | Tidak ada duplikat/posisi rusak |
| `.../data/repository/MusicUserDataRepository.kt` | Interface: playlist CRUD, favorite toggle, recent, queue snapshot | Stabil untuk M3 |
| `.../data/repository/RoomMusicUserDataRepository.kt` | Implementasi Room; key track stabil (`media:<id>`/`net:<provider>:<id>`), snapshot metadata secukupnya; bersihkan referensi yatim | Tes DAO/repository |
| `.../data/repository/MusicMappers.kt` | Mapping `MusicTrack`/`MusicPlaylist` ↔ entity; jangan mengikat ke `mt*` demo | Unit test |
| `.../data/db/MusicFixtures.kt` | Fixture demo Music eksplisit untuk test | Tidak auto-seed |
| `app/src/test/.../data/MusicPreferencesTest.kt` | Default, persist, clamp `prefRepeatIdx` 0..2, session minutes valid | Lulus JVM |
| `app/src/androidTest/.../data/MusicDaoTest.kt` | Playlist add/remove, favorite, recent order, queue restore | Lulus emulator |
| `NoveraApp.kt` | Inisialisasi `AppContainer`/DataStore secara lazy; tetap tidak mengubah UI | Startup tidak memblokir main thread |

Yang **tidak** dikerjakan di M1-B: mengubah `MusicSettingsActivity`, `MusicNowPlayingActivity`, `MusicWritingAmbienceActivity`, `MusicSheets`, `MusicDynamicBarView`, `MusicPlayer`, `MusicAccess`, atau 20 layar Music. Wiring tersebut masuk M3-Music agar perubahan data tidak bercampur dengan perubahan perilaku playback.

### 6.5 M1-C — file-by-file (data safety, privacy, CI)

| File | Perubahan / isi | Kriteria selesai |
|---|---|---|
| `app/src/main/AndroidManifest.xml` | Terapkan keputusan backup: rekomendasi `android:allowBackup="false"`; atau rules eksplisit bila owner memilih Auto Backup | Tidak ada backup liar; lint bersih |
| `app/src/main/res/xml/backup_rules.xml` | Hanya bila `allowBackup=true`: include/exclude eksplisit (DB naskah, prefs; exclude cache sampul/lirik/crash) | Uji backup/restore manual |
| `app/src/main/res/xml/data_extraction_rules.xml` | Aturan Android 12+ (cloud/device transfer) bila backup diizinkan | Uji device transfer |
| `.github/workflows/android-ci.yml` | Guard `fallbackToDestructiveMigration` (grep gagal), unggah `app/schemas/**`, tetap `testDebugUnitTest`, `assembleDebug`, `lintDebug`, `assembleDebugAndroidTest` | CI gagal bila ada fallback destruktif/schema hilang |
| `tools/check_room_safety.py` (baru) | Pemeriksaan statis: `fallbackToDestructiveMigration`, `@Database` version/exportSchema, entity/FK dasar | Dijalankan preflight; 0 temuan |
| `README.md` | Perbarui inventaris, status M1, cara build/CI, batasan | Sesuai kode aktual |
| `ENGINEERING_HANDOFF.md` | Catat skema v1, keputusan migrasi/backup, hasil CI nyata, known limitations | Tidak ada klaim tanpa bukti |
| `docs/SCREEN_MAP.md` | Tambahkan 20 layar Music + status keterjangkauan | Peta layar lengkap |

### 6.6 Urutan eksekusi M1 yang disarankan

1. **M1-A langkah 1:** dependency/plugin Room + KSP; pastikan CI compile dan schema kosong dihasilkan.
2. **M1-A langkah 2:** entity + converter + database v1; instrumented schema test.
3. **M1-A langkah 3:** DAO + relation + repository + mapper; tes CRUD/relasi.
4. **M1-A langkah 4:** safe correctness `rosterOf` + `HomeFragment` fallback + tes.
5. **M1-B:** DataStore + Music user data; tes; tidak menyentuh UI Music.
6. **M1-C:** backup policy, CI guard, schema artifact, dokumentasi.
7. **Review gate:** tunjukkan diff, hasil CI nyata, schema JSON, dan daftar file yang berubah; tunggu approval sebelum M2.

### 6.7 Kriteria penerimaan M1

M1 baru boleh dianggap selesai bila:

- `testDebugUnitTest` lulus (tes lama + tes baru).
- `assembleDebug` lulus.
- `lintDebug` tidak menambah error blocker.
- Instrumented Room/DAO test lulus di emulator API 33 (workflow manual) atau minimal dikompilasi + hasil dilampirkan.
- `app/schemas/.../1.json` ada dan tidak berubah tanpa sengaja.
- Tidak ada `fallbackToDestructiveMigration` di source.
- Tidak ada perubahan layout/desain, `MainActivity`/FAB, atau layar Music.
- `MockData` tidak dipakai oleh `RoomNovelRepository` untuk data produksi.
- Tes membuktikan: Season opsional, Arc tanpa Season, hapus Arc/Season tidak menghapus Bab, roster per Volume, UUID unik, cascade Series/Volume sesuai konfirmasi, rollback transaksi.
- `allowBackup` sudah menjadi keputusan eksplisit dan terdokumentasi.
- README/handoff/SCREEN_MAP diperbarui dengan angka aktual dan hasil CI nyata.

### 6.8 Keputusan yang perlu dari owner sebelum M1

1. **R6/FAB:** branch ini tidak memuat file R6. Apakah R6 ada di branch/PR lain yang harus di-merge lebih dulu, atau FAB inline saat ini adalah baseline yang benar?
2. **Backup:** setuju rekomendasi `android:allowBackup="false"` + backup eksplisit Novera, atau ingin Auto Backup dengan rules?
3. **Scope Music:** setuju M1 hanya menyiapkan repository/DataStore Music (tanpa wiring UI), lalu wiring ke 20 layar Music di M3-Music?
4. **ownerId:** setuju menambahkan `ownerId = "local"` sejak skema v1 agar M2 auth tidak memerlukan migrasi?
5. **KSP vs kapt:** rekomendasi KSP `1.9.24-1.0.20` + Room 2.6.1; setuju, atau ingin kapt yang lebih konservatif?

---

## 7. Lampiran — peta temuan ke milestone

| Temuan | M0 status | Target |
|---|---|---|
| P0-01 preferensi Music in-memory | Terkonfirmasi | M1-B foundation; wiring M3-Music |
| P0-02 download/refresh/izin 24–28 | Terkonfirmasi | M3-Music |
| P0-03 `rosterOf` | Terkonfirmasi/laten | M1-A |
| P0-04 fallback Home | Terkonfirmasi | M1-A |
| P0-05 shuffle | Terkonfirmasi | M3-Music |
| P0-06 M4A OOM | Terkonfirmasi | M3-Music |
| P0-07 cache artwork | Terkonfirmasi | M4-Performance |
| P0-08 `allowBackup` | Terkonfirmasi | M1-C |
| P0-09 `MusicOverlay` | Sebagian | M3-Music |
| P0-10 `MusicPlayer` lifecycle | Sebagian | M3-Music |
| A1 ID `size+1` | Terkonfirmasi | M1-A |
| A2 tanggal string | Terkonfirmasi | M1-A |
| A3 demo auto-load | Terkonfirmasi | M1-B |
| A5 MediaStore `DATA` | Terkonfirmasi | M3-Music |
| CI/lint/dokumentasi | Sebagian | M1-C + M4 |

---

## 8. Pernyataan penutup M0

- Audit ini **tidak** mengubah satu baris kode aplikasi; satu-satunya file baru adalah dokumen ini.
- Tidak ada database yang dimigrasi, tidak ada data pengguna yang dihapus, dan tidak ada working tree yang di-reset.
- Semua klaim status build yang belum dijalankan ulang diberi label eksplisit.
- M1 belum dimulai. Eksekusi menunggu konfirmasi owner, termasuk klarifikasi R6/FAB di bagian 6.8.
