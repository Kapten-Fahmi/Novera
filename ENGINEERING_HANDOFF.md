# ENGINEERING_HANDOFF — Novera

Dokumen kerja engineering, diperbarui setiap milestone. Acuan: `docs/Novera_Claude_Engineering_Master_Prompt.txt`
dan `docs/Novera_Design_Handoff.pdf`. Terakhir diperbarui: **19 Desember 2026 — Gelombang 10 (pembaruan otomatis dalam aplikasi), rilis 0.9.9, branch `feature/update-checker-v0.9.9`**. Versi di kode (`app/build.gradle.kts`): `versionCode 10`, `versionName 0.9.9`; status: di-push di branch via **PR #7**, menunggu CI hijau lalu merge ke `main` (main masih 0.9.8, release GitHub terbaru v0.9.5 — prerelease).

## 1. Status milestone

| M | Nama | Status |
|---|---|---|
| 0 | Repository audit & baseline build | **Selesai diaudit ulang** pada HEAD `df0e04b` (M0 revisi 16, 53 activity, 83 file Kotlin main). Laporan: `docs/AUDIT_BASELINE.md`. Build lokal tidak dapat dijalankan (tanpa Android SDK/wrapper); CI tetap validator. |
| 1 | Data foundation (Room, repository, UUID, Season/Arc, Music user data, DataStore) | **Implementasi selesai di branch**; menunggu CI nyata setelah push. Skema v1, 18 tabel, repository/DAO, UUID, fallback Beranda aman, `allowBackup=false`, tes JVM + Room/DataStore. Lihat bagian 1A. |
| 2–9 | Auth, CRUD, Editor, Karakter/World/Notes, File, Backup, Import/Export, QA | Belum dimulai |

## 1A. Milestone 1 — Data Foundation (branch `engineering/data-foundation-music-hardening`)

**Tujuan:** fondasi persistensi offline-first tanpa mengubah UI/desain, FAB, atau layar Music.

### Yang ditambahkan

- **Room 2.6.1 via KSP `1.9.24-1.0.20`** (cocok dengan Kotlin 1.9.24) + `exportSchema = true` ke `app/schemas`.
- **Schema v1, 18 tabel:**
  - Novel: `series`, `volume`, `season`, `arc`, `chapter` (dengan `contentFormatVersion`), `characters`, `character_appearance`, `volume_roster`, `world_entry`, `timeline_event`, `note`, `cross_reference`.
  - Music user-data: `music_playlist`, `music_playlist_track`, `music_favorite`, `music_recent`, `music_queue_state`, `music_queue_item`.
- **DAO + repository:** `SeriesDao`, `StructureDao`, `CharacterDao`, `WorldDao`, `NoteDao`, `CrossRefDao`, `MusicDao`; `NovelRepository`/`RoomNovelRepository`, `MusicUserDataRepository`/`RoomMusicUserDataRepository`.
- **DataStore Preferences:** `MusicSettingsRepository` untuk seluruh `pref*` + `excludedFolders` + last/default writing IDs. Nilai divalidasi (`repeatMode` 0..2, sesi 1..240).
- **Manual DI:** `AppContainer` lazy; `NoveraApp` hanya membuat container, tidak membuka DB di startup.
- **Perbaikan bug:** `MockData.rosterOf(vid)` memfilter `volId`; `HomeFragment` memakai `World.continueChapter(sid)` yang null-safe dan tidak lagi `first()`/`!!`.

### Data safety

- `android:allowBackup="false"` — Auto Backup OS mati untuk melindungi naskah.
- Tidak ada `fallbackToDestructiveMigration*`; dijaga `tools/check_room_safety.py` dan langkah **blocking** di CI.
- `tools/check_ui_contract.py` (blocking) menjaga FAB/BottomSheet inline `MainActivity`, 20 layar Music, dan batas M1: UI belum mengimpor repository Room/DataStore.
- UUID produksi lewat `Ids.newId()`; tidak ada ID berbasis jumlah baris di repository.
- Hapus Season/Arc memakai `SET_NULL` (Chapter tetap ada); hapus roster tidak menghapus Character global; Notes bertahan saat Series dihapus (`seriesId` null).
- `ownerId = "local"` sejak v1 untuk M2 tanpa migrasi ulang.

### Tes

- JVM: `StringListCodecTest` (5), `MusicSettingsTest` (3), `WorldLogicTest` (5), `IdsTest` (3).
- Room in-memory (Robolectric, ikut `testDebugUnitTest` CI): `NoveraDatabaseTest` (8), `MusicUserDataRepositoryTest` (4).
- DataStore (Robolectric): `MusicSettingsRepositoryTest` (3).
- Instrumentasi lama `LibraryFlowTest` (4) tetap dikompilasi; eksekusi lewat workflow emulator manual.

### Batas yang disengaja

- UI lama **belum** di-wire ke repository; wiring Series/Volume/Chapter/Character/World/Notes adalah M3+.
- Layar Music **belum** di-wire ke DataStore/Room; wiring adalah M3-Music sesuai keputusan owner.
- Belum ada auto-seed demo ke database produksi. `MockData` tetap demo/preview.
- Build lokal tidak dijalankan (tidak ada Android SDK/wrapper); hasil nyata akan dicatat dari CI setelah push.

## 2. Riwayat CI

| Run | Hasil | Keterangan |
|---|---|---|
| #1 | GAGAL `:app:processDebugResources` | 4 kelompok error `styles.xml` (bagian 3) |
| #2 | GAGAL `:app:compileDebugKotlin` | 18 error Kotlin (bagian 3A); resource linking terbukti lolos |
| #3 | Build SUKSES, lint GAGAL | 5 error lint (bagian 3B); crash di perangkat saat layar utama (bagian 3B) |
| #4 | **SUKSES penuh** | `assembleDebug` + 3/3 tes unit + `lintDebug`: 0 error, 751 warning (bagian 3C-E). Perangkat: Library crash (NPE `rvLibrary`) |
| #5 | belum dijalankan | Isi dengan hasil nyata. Jangan dianggap lulus sebelum hijau **dan** lulus uji manual (bagian 12) |

## 3. Akar masalah CI run #1 — `styles.xml`

| Error AAPT2 | Perbaikan | Catatan |
|---|---|---|
| Induk implisit tak ada: `Shape.Novera`, `TextAppearance.Novera`, `Widget.Novera` (9 style bertitik) | Tiga style dasar didefinisikan; 9 style diberi `parent` eksplisit (+ 2 style yang induknya sudah ada dibuat eksplisit) | `Shape.Novera` → `ShapeAppearance.Material3.Corner.Medium` (tiap turunan menetapkan sudutnya sendiri → geometri tetap). `TextAppearance.Novera` & `Widget.Novera` = akar netral `parent=""` agar tipografi/tampilan turunan **tidak berubah** (parent M3 akan menambah letterSpacing/lineHeight) |
| Atribut ShapeAppearance salah (`cornerTopLeftSize` …) | `cornerSizeTopLeft/TopRight/BottomLeft/BottomRight` | Geometri sama: atas 24dp, bawah 0dp |
| MaterialCardView `cardStrokeWidth/Color` | `strokeWidth` / `strokeColor` | `cardBackgroundColor`, `cardCornerRadius`, `cardElevation`, `contentPadding` dipertahankan |
| `labelVisibilityMode` = `1` | `labeled` | Keempat label nav tetap tampil |

Satu perubahan visual yang disengaja: `Widget.Novera.NavIndicator` hanya berisi `android:background`, yang **tidak dibaca**
`NavigationBarView` (ia membaca `android:width/height/color` + `shapeAppearance`). Style dilengkapi (64×32dp, warna token
`gold_dim`, bentuk pil `Shape.Novera.Pill`) agar indikator pil emas yang dirancang di Design Handoff benar-benar tampil.
Jika tidak diinginkan, kembalikan style itu ke versi minimal (cukup `parent="Widget.Novera"`).

Satu nama pustaka baru yang tidak dapat diverifikasi offline: `ShapeAppearance.Material3.Corner.Medium` (ada di tema
Material 3 1.12.0; jika AAPT2 menolaknya, ganti dengan `parent=""` pada `Shape.Novera`).

## 3A. CI run #2 — 18 error `compileDebugKotlin` (semua dari compiler asli)

| Lokasi | Error compiler | Perbaikan |
|---|---|---|
| `Adapters.kt:174, 327` | `Reference has a nullable type '((String) -> Unit)?'` | `onClick?.invoke(...)` di dalam lambda listener |
| `SearchActivity.kt:77, 154` | `Unresolved reference: VH` (`RecyclerView.VH` tidak ada; supertipe anonim tak bisa merujuk kelas miliknya) | `class VH` lokal di luar `object`, `Adapter<VH>` |
| `EditorActivity:283`, `MainActivity:74`, `SimpleSettingsActivity:85` | `Unresolved reference: minHeight` (LinearLayout tak punya) | `minimumHeight` |
| `SettingsFragment.kt:79, 83, 88×2, 102, 108×2` | `dp(36, ctx)` tidak ada; hanya extension `Int.dp(ctx)` (+ ambiguitas turunan) | `36.dp(requireContext())` |
| `SimpleSettingsActivity.kt:115` | `Val cannot be reassigned` (`text = text` di `apply{}`: parameter fungsi menimpa properti) | `this.text = text` |
| `TimelineActivity.kt:75`, `WorldListActivity.kt:48` | `String` dikirim adapter, `detail()` meminta entitas | cari entitas dari `id` (`firstOrNull{…}?.let{ detail(it) }`) |
| `BackupActivity.kt:67` | trailing lambda terikat ke `posText: String` milik `Dialogs.info` | `Dialogs.info` diberi parameter terakhir `onDone: (() -> Unit)?` |

Bug runtime ikutan (kode yang sama): chip "Pencarian terakhir" memanggil `findViewById(android.R.id.text1)` pada `TextView` yang tak punya id itu →
crash saat layar Pencarian dibuka. Diganti `v as TextView`.

## 3B. Run #3 dan uji perangkat #1

**Crash saat menekan "Mulai" (onboarding → layar utama).** Akar masalah: `SeriesAdapter` (mode `MODE_GRID_SMALL`, daftar "proyek terbaru" di beranda)
mengganti `layoutParams` view `cover` dengan `LinearLayout.LayoutParams`, padahal di `item_series_grid.xml` `cover` berada di dalam
`FrameLayout`. Saat `FrameLayout` mengukur anaknya ia melakukan cast ke `FrameLayout.LayoutParams` → `ClassCastException` → aplikasi tertutup.
Perbaikan: ubah `width/height` pada `LayoutParams` yang sudah ada; item daftar horizontal diberi lebar 150dp + jarak 12dp (sesuai ukuran cover yang dimaksud kode).
Kompiler, AAPT2, dan tes unit tidak dapat mendeteksi ini; hanya terlihat saat runtime di perangkat.

**5 error lint (`lintDebug`)**

| Lokasi | Error | Perbaikan |
|---|---|---|
| `values/styles.xml:120` | `android:lineHeight` butuh API 28 (minSdk 24) — `NewApi` | Style dasar memakai `lineSpacingExtra`; varian `values-v28/styles.xml` memakai `android:lineHeight` 30sp |
| `activity_consent.xml:41, 64, 94`, `activity_login.xml:60` | `UseAppTint`: elemen mendeklarasikan `xmlns:app="…/apk/res/android"` (URI salah) sehingga `app:tint` terbaca `android:tint` | URI diperbaiki menjadi `http://schemas.android.com/apk/res-auto` |

**Pelapor crash khusus debug** (`util/CrashReporter.kt`, dipasang di `NoveraApp`): bila aplikasi crash, stack trace disimpan di file privat. Saat aplikasi dibuka lagi,
sebuah dialog menampilkannya dengan tombol **Salin** — tempel ke chat engineer (tanpa adb/logcat). Aktif hanya pada build `debuggable`; tidak ada data keluar perangkat.

## 3C. Uji perangkat #2 (APK run #4) — revisi 5

**A. Crash Library (NPE) — akar masalah.** `fragment_library.xml` menaruh `rvLibrary` di dalam `libBody`, dan `LibraryFragment` memanggil
`States.show(libBody, …)` yang menjalankan `removeAllViews()` → `rvLibrary` **terlepas permanen**. Dua akibat: (1) render berikutnya (ketuk chip/Grid/List/Urutkan)
mendapat `findViewById(rvLibrary) == null` → NPE; (2) render pertama menjadwalkan `rv.postDelayed(...)` pada view yang sudah terlepas → callback **tidak pernah jalan**,
Library macet di "Memuat…". Perbaikan: `rvLibrary` anak permanen; keadaan loading/error/kosong hanya di wadah saudara `libStateContainer`; transisi visibilitas eksplisit;
callback tertunda memakai `Handler` yang dibatalkan di `onDestroyView` dan diperiksa `isAdded`; hanya satu jadwal loading; keadaan **kosong-karena-filter** punya tombol "Tampilkan semua".
Keputusan UI dipisah ke `util/LibraryLogic.kt` (fungsi murni) + `LibraryLogicTest` (5 tes JVM, dijalankan CI).
Audit seluruh `States.show()`: 16 pemanggilan; **hanya Library** memakai wadah yang memuat view lain; 15 lainnya memakai wadah khusus tanpa anak. Aturan audit #22 mencegah pengulangan.

**B. UI detail World.** `detail()` memakai `AlertDialog.Builder` polos + teks pengembang `[Placeholder gambar entri …]`. Diganti `util/DetailSheet.kt` + `sheet_entry_detail.xml`:
bottom sheet bertema (kategori, judul serif, panel "Belum ada ilustrasi" yang jujur bahwa unggah belum tersedia, deskripsi, relasi, catatan, **Edit** dan **Hapus**; hapus tetap lewat
konfirmasi yang menjelaskan dampak). Area gulir dibatasi tingginya agar tombol aksi tetap terlihat di layar pendek. Dipakai juga oleh detail event Timeline (tanpa panel ilustrasi).
Dialog polos lain (6 tempat: Volume, Arc, Karakter Volume ×2, Import/Export ×2) diganti `MaterialAlertDialogBuilder` (tema Novera yang sama dengan `Dialogs.*`).
Teks berbau pengembang ("Placeholder — …", "pada tahap implementasi") ditulis ulang menjadi label wajar (tetap jujur: *belum terhubung / belum tersedia di versi demo*).

**C. Audit layar** (`docs/SCREEN_MAP.md`, dihasilkan dari kode): 33 Activity + 4 Fragment. Tidak ada `RecyclerView` tanpa adapter (22 dicek), tidak ada wadah kosong berlatar yang tak terisi,
tidak ada root item `match_parent`. **Tidak terjangkau:** `WorldHubActivity` (duplikat dari Series → tab World; dibiarkan, keputusan owner) dan `ConsentActivity`
(belum tersambung ke Login; Milestone 2). Tab Series (6) terjangkau lewat `TabLayout` scrollable. **"Area abu-abu besar kosong" dari tangkapan layar tidak dapat
diidentifikasi tanpa tangkapan layarnya**; satu-satunya layar macet-kosong yang terbukti adalah Library (di atas). Kirim ulang tangkapan layar bila masih terlihat.

**D. Tes.** JVM (dijalankan CI): `ExtTest` 3 + `LibraryLogicTest` 5 = 8. Instrumentasi Espresso `LibraryFlowTest` (4 tes: Beranda memuat daftar terbaru; Library lolos filter/Grid-List/Urutkan/pindah tab;
error→retry; kosong) **sudah ditulis tetapi BELUM dijalankan** (butuh emulator). Dijalankan lewat workflow manual *Android instrumented tests (emulator, manual)* (API 33). CI utama hanya
mengompilasi kodenya (langkah informatif).

**E. Lint (751 warning, 0 error).** HardcodedText 244 · SetTextI18n 132 · RtlHardcoded 118 · UnusedResources 104 · Autofill 34 · Overdraw 31 · UseCompatLoadingForDrawables 26 · RtlSymmetry 21 ·
UseCompatTextViewDrawableXml 10 · lainnya ≤5. Tidak ada yang menyebabkan crash. **Diperbaiki:** `UnusedAttribute` (slider editor memakai `android:min`, API 26 → di Android 7.0/7.1 rentang jadi 0..22;
kini offset di kode), `SmallSp` (4× 10.5sp → 11sp), `RedundantNamespace` (2 drawable). **Ditunda:** lokalisasi (HardcodedText/SetTextI18n), RTL, resource tak terpakai, Autofill, Overdraw/DrawAllocation (performa),
`OldTargetApi`/`GradleDependency` (tidak ada upgrade sembarangan), `CustomSplashScreen`.

**F. Versi dan penandatanganan.** `versionCode 2`, `versionName 0.9.1-demo` (Tentang: "Versi 0.9.1"). APK run #3 dan #4 **bertanda tangan berbeda** (SHA-256 `7D:30:7D:3D…BA:61` vs `1A:15:AF:66…A9:CD`):
runner GitHub membuat keystore debug baru tiap run, sehingga APK baru tidak bisa menimpa yang lama. Revisi 5 memakai **keystore debug tetap** `app/debug.keystore`
(SHA-256 `BD:70:92:CA…9C:B9`; bukan rahasia; HANYA debug; rilis memakai GitHub Secrets pada Milestone 9; pengecualian `.gitignore` sudah ada; bila berkas hilang AGP memakai keystore bawaan, build tidak gagal).
**Pemasangan pertama revisi 5 WAJIB uninstall versi lama (sekali saja)**; setelahnya update langsung tanpa uninstall.

## 4. Koreksi atas klaim saya sebelumnya (jujur)

- Saya menyatakan atribut di `styles.xml` "semua valid" — **keliru**; enam atribut salah lolos dari tinjauan saya.
- Saya mengasumsikan AAPT2 menoleransi induk implisit yang tidak ada — **keliru** (bukti: log CI #1).
- Pemeriksaan statis saya sebelumnya tidak memvalidasi nama atribut/enum/induk style. Kini ada (bagian 6).

## 5. Error Kotlin tambahan yang ditemukan proaktif (belum sempat muncul di CI karena AAPT2 gagal lebih dulu)

| Lokasi | Masalah | Perbaikan |
|---|---|---|
| `util/Dialogs.kt` `View_1px.onDraw` | `ctx` hanya parameter konstruktor (bukan property) → `Unresolved reference` | `context.getColor(...)` |
| `ui/main/LibraryFragment.kt:129` | `it.opened` tidak ada di model `Series` | Opsi urut 0 "Terakhir dibuka" = urutan asli (model belum punya `lastOpenedAt` → Milestone 1) |
| `ui/main/HomeFragment.kt:96` | Trailing lambda Kotlin terikat ke parameter **terakhir** (`onMenu`) → `onClick` wajib kosong | `onClick = { … }` (argumen bernama) |
| `data/MockData.kt` | `visibleSeries()` / `arcOrder()` tanpa tipe kembalian eksplisit | Tipe eksplisit (pencegahan inferensi generik) |
| (revisi 1) 7 file | 8 import hilang; `NoteEditActivity` memakai id `ivPin` yang tidak ada (crash saat dibuka) | Import ditambah; id → `btnPin` |

## 6. Yang diverifikasi dan yang TIDAK

Sandbox pengerjaan **tidak memiliki** Gradle, Kotlin compiler, Android SDK, maupun internet. **Tidak ada** dari berikut
yang dijalankan: `./gradlew :app:processDebugResources`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`, build APK, uji perangkat.

Dijalankan (heuristik, tanpa compiler) — `tools/`:
- `static_audit.py`: XML well-formed; `R.*`/`@resource`/`?attr`; import hilang (termasuk nama bentrok `java.lang`, mis. `Character`);
  `R.id` vs layout; tipe `findViewById<T>` vs tag; custom view/Manifest; anggota objek proyek; jumlah/nama argumen (objek, fungsi
  top-level, konstruktor kelas) termasuk aturan trailing lambda; **induk style implisit/eksplisit; atribut terverifikasi;
  nilai enum/dimensi/warna; id ganda; `layout_width/height`; `ResourceAsColor`**.
- `member_scan.py`: anggota yang tidak ada pada 13 model data di lambda koleksi `World`, variabel lokal, dan alias `world`.
- `unresolved_scan.py`: parameter konstruktor non-property yang dipakai di metode; variabel tak dideklarasikan.
- Terbukti pada ZIP M0 lama: `static_audit` = 17 blocker (16 error CI #1 + `SeriesAdapter`), `member_scan` menangkap `Series.opened`,
  `unresolved_scan` menangkap `View_1px.ctx`.
- Aturan baru dari kegagalan run #3 / perangkat (bagian 3B) — id antar-layout per kelas, jenis `LayoutParams` vs jenis induk di XML, namespace `xmlns:app`,
  atribut butuh API > minSdk — masing-masing terbukti menangkap bug nyata pada ZIP r3. Alat tetap heuristik: crash runtime lain mungkin masih ada.
- **Batas yang terbukti:** sebelum run #2, alat-alat ini TIDAK menangkap 18 error `compileDebugKotlin` di atas. Setelah dilengkapi dengan
  aturan dari log nyata, `static_audit` menangkap 17 dari 18 pada ZIP r2 — artinya alat bagus untuk *mencegah pengulangan*, bukan pengganti compiler.
  **Compiler (CI) tetap satu-satunya validator yang sah.** Pohon revisi 3: semua alat 0 temuan.

Batas: tidak memeriksa tipe/overload/nullability penuh, API Android/Material, maupun aturan lint. Error lain mungkin masih muncul di
`compileDebugKotlin` / `lintDebug`; CI memberi log lengkap (artifact `novera-reports`) untuk iterasi berikutnya.

## 7. Audit awal (E1–E7) — ringkas

| ID | Temuan | Status |
|---|---|---|
| E1 | Import hilang (6 file) + `States.kt` | Diperbaiki (revisi 1) |
| E2 | Splash → Onboarding selalu; `Flags.loggedIn=true` di Onboarding | Milestone 2 |
| E3 | Editor memakai `MockData`; autosave `postDelayed` | Milestone 4 |
| E4 | Cover/portrait = integer varian | Milestone 6 |
| E5 | ID `"s"+(size+1)` di 8 lokasi; relasi `List<String>`/`Pair` | Milestone 1 |
| E6 | Wrapper tak lengkap; root terbungkus; README salah | Root diratakan; wrapper via workflow; README diperbarui |
| E7 | TOC PDF usang | Tidak diubah (sumber DOCX tidak tersedia) |
| model | `Arc.seasonId` non-null padahal `Volume.useSeason` opsional | Milestone 1 |

Ditunda (tidak memblokir): 11 warna hex hard-coded (`#F2E8CF`, tema kertas editor) → token (M3/M4); ±198 `android:text` literal →
`strings.xml`; ~~`android:allowBackup="true"` → putuskan di M7~~ **diputuskan di M1: `false`**; `NoteEditActivity` tidak menyimpan ulang status pin (demo) → M5;
`android:min` pada SeekBar butuh API 26 (minSdk 24) → lint warning.

## 8. Keputusan arsitektur (M0)

- **Root repository = isi folder proyek**; workflow tanpa `working-directory`.
- **Gradle Wrapper tidak ditulis tangan** (JAR biner butuh internet). Workflow `generate-gradle-wrapper.yml` membuat wrapper resmi 8.7 sekali jalan;
  `android-ci.yml` memakai `./gradlew` bila lengkap, selain itu Gradle 8.7 dari `setup-gradle` dengan peringatan.
- **CI:** preflight informatif → JDK 17 → SDK platform 34 → `clean testDebugUnitTest assembleDebug --continue` → unggah APK (selalu) → `lintDebug` → unggah log (selalu).
- **Tidak diubah:** `applicationId`, `compileSdk/targetSdk 34`, `minSdk 24`, `versionCode 1`, `versionName 0.9.0-demo`, AGP 8.5.2, Gradle 8.7, Kotlin 1.9.24, Material 1.12.0.
- **Dependensi (diperbarui M1):** Room 2.6.1 (runtime/ktx/compiler via KSP `1.9.24-1.0.20`), DataStore Preferences 1.1.1; tes JVM memakai `org.robolectric:robolectric:4.12.2` + `androidx.test:core:1.5.0`; `androidTest` memakai `androidx.room:room-testing:2.6.1`.

## 9. Tindakan manual pemilik proyek

1. Pastikan **`app/debug.keystore` ikut ter-push** (ada di ZIP; `.gitignore` punya pengecualian). Push revisi ini ke GitHub.
2. Jalankan **Android CI — Build APK** (wrapper sudah ada bila workflow wrapper pernah dijalankan). Unduh artifact `novera-debug-apk`.
3. **Uninstall versi lama sekali saja** (tanda tangan berbeda), pasang APK baru (versi 0.9.1-demo), lalu lakukan uji manual bagian 12.
4. Bila CI merah: kirim `build.log` / zip `novera-reports`. Bila aplikasi crash: buka lagi aplikasinya → dialog laporan → **Salin** → tempel ke chat.
5. (Opsional) Jalankan workflow manual **Android instrumented tests (emulator, manual)** dan kirim hasilnya.

## 10. Inventaris

| Bagian | Isi |
|---|---|
| Kotlin (main) | **104 file, 14.802 baris** (M1 menambah 21 file data layer) |
| Resource | **98 layout** · **145 drawable** · 1 menu · 1 mipmap · values (6) + values-night (2) + values-v28 (1) |
| Manifest | **53 `<activity>`**, 4 permission; hanya `SplashActivity` exported; `allowBackup="false"` |
| Tes | JVM: **51 tes** (Ext 3, LibraryLogic 5, MusicLogic 12, World 5, Codec 5, MusicSettings 3, Ids 3, Room 8, Music user-data 4, DataStore 3) · Instrumentasi: `LibraryFlowTest` (4, belum dijalankan) |
| Dependensi | core-ktx 1.13.1 · appcompat 1.7.0 · material 1.12.0 · constraintlayout 2.1.4 · recyclerview 1.3.2 · **Room 2.6.1** · **DataStore Preferences 1.1.1** · KSP `1.9.24-1.0.20` · (test) junit 4.13.2, Robolectric 4.12.2, androidx.test:core 1.5.0 · (androidTest) ext:junit 1.1.5, espresso-core 3.5.1, room-testing 2.6.1 |
| Versi | versionCode 4 · versionName 0.9.3-demo · keystore debug tetap (`app/debug.keystore`) |

## 11. Aturan penulisan Kotlin (pelajaran dari error CI nyata — wajib untuk milestone berikutnya)

1. **Trailing lambda selalu terikat ke parameter TERAKHIR.** Jika parameter terakhir bukan fungsi atau bukan yang dimaksud, pakai argumen bernama (`onClick = { … }`).
2. Parameter konstruktor **tanpa `val/var` tidak terlihat di dalam metode** kelas. Pakai `val`, atau (di `View`) `context`.
3. Di dalam `apply {}`, **parameter fungsi menimpa properti receiver** (`text = text` salah) → `this.text = text`.
4. Tipe fungsi **nullable** dipanggil dengan `?.invoke()` — terutama di dalam lambda listener (smart cast tidak berlaku).
5. Adapter anonim **tidak boleh** merujuk kelas ViewHolder miliknya di supertipe; deklarasikan `class VH` lokal/di luar terlebih dulu.
6. `minHeight/minWidth` hanya untuk `TextView`/`Button`/`EditText`; untuk `View`/layout pakai `minimumHeight/minimumWidth`.
7. `dp` hanyalah extension: **`36.dp(ctx)`**, bukan `dp(36, ctx)` (dan wajib `import com.novera.app.util.dp`).
8. Callback adapter berisi **id (String)**; ambil entitasnya lebih dulu sebelum memanggil fungsi yang meminta entitas.
9. Nama atribut/enum XML diverifikasi terhadap dokumentasi resmi; `AAPT2` tidak menoleransi induk style implisit yang tak ada.
10. Setiap perubahan: jalankan `python3 tools/static_audit.py .` lalu **andalkan CI** untuk kebenaran akhir.
11. **Jangan mengganti `layoutParams` view dari XML dengan kelas LayoutParams lain.** Jenis LayoutParams ditentukan INDUK view di XML; ubah `width/height/margin` pada instance yang ada.
12. `xmlns:app` selalu `http://schemas.android.com/apk/res-auto`. Atribut berAPI > 24 di `values/` harus dipindah ke `values-vNN/`.
13. Kompilasi sukses ≠ aplikasi jalan: uji alur nyata di perangkat setiap milestone dan baca laporan crash (dialog Salin) bila ada.
14. **`States.show(wadah, …)` menjalankan `removeAllViews()`** → hanya pada wadah khusus keadaan yang tidak memuat view lain di XML (aturan audit #22).
15. Callback tertunda memakai `Handler` yang dibatalkan di `onDestroyView` (+ cek `isAdded`); **jangan** `view.postDelayed` pada view yang bisa terlepas (tidak akan pernah jalan).
16. Pisahkan keputusan keadaan UI ke fungsi murni (`util/*Logic.kt`) dan uji unit; layar hanya menyajikan.
17. Atribut dengan API > minSdk (mis. `android:min`) jangan dipakai tanpa padanan lintas-API (offset di kode atau `values-vNN/`).

## 12. Langkah uji manual di perangkat (revisi 5)

1. Buka aplikasi → **Mulai** → Beranda tampil (daftar "proyek terbaru" tampil, bukan crash).
2. Tab **Library**: tunggu ±1 detik → daftar muncul (tidak macet di "Memuat…").
3. Ketuk chip **Fantasi / Sci-Fi / Semua**; ganti **Grid ↔ List** 3×; **Urutkan** → pilih setiap opsi. Tidak boleh crash.
4. Pindah ke Beranda lalu kembali ke Library → daftar muncul lagi.
5. Pengaturan → Mode Demo: aktifkan **gagal memuat** → Library menampilkan panel error + tombol coba lagi → daftar muncul. Aktifkan **pengguna baru** → panel kosong + tombol "Buat Series".
6. Worldbuilding → Lokasi → **Kota Auralin**: lembar detail bertema (tanpa teks "Placeholder"); **Edit** membuka form; **Hapus** meminta konfirmasi.
7. Series → tab **Timeline** → ketuk event: lembar detail tanpa panel ilustrasi.
8. Pengaturan → Editor: slider ukuran font 14–22sp dan jarak baris bekerja.
9. Catat layar mana pun yang masih tampak kosong (kirim tangkapan layar + langkahnya).

## 13. Gelombang 2 — M2 + M3 + M4 (status: selesai, terverifikasi build)

Baseline: `engineering/data-foundation-music-hardening` @ M1 (`188d91c`).

### M2 — UI Novel ke Room + autosave editor
- `data/NovelStore.kt` (baru): jembatan domain ↔ Room. Memuat seluruh koleksi saat
  `NoveraApp.onCreate` (`NovelStore.start()`), tanpa auto-seed demo. Setiap mutasi
  (create/update/delete) menulis lewat `NovelRepository` di IO lalu memuat ulang cache.
- Semua layar (`Series`, `Volume`, `Season`, `Arc`, `Editor`, `Character*`, `Worldbuilding`,
  `Timeline`, `Notes`, `Search`, adapter + `Dialogs.moveChapter`) membaca `NovelStore`,
  bukan `MockData.world`. Desain XML dan FAB/R6 tidak disentuh.
- `util/StoryAutosave.kt` (baru): debounce 700 ms di `Dispatchers.IO`, antrean `Channel`
  serial, versi per chapter (`versions`), `flush()` untuk paksa simpan, `status: StateFlow`
  (IDLE/TYPING/SAVED/ERROR). `wordCount` dihitung ulang dengan `NovelStore.countWords`
  yang sadar Unicode (`\\p{L}`/`\\p{N}`) dan newline.
- `EditorActivity`: menampilkan "Menyimpan…"/"Tersimpan di perangkat"/"Gagal menyimpan",
  flush saat kehilangan fokus, `onPause`, `onStop`, `onSaveInstanceState`, dan konfirmasi
  keluar. Rich text tetap HTML (`EditText` → `Html.toHtml`) dan tidak diubah.
- Hapus mengikuti aturan M1: Season/Arc dihapus → bab tetap ada (`seasonId`/`arcId` NULL),
  roster dihapus → karakter global tetap, semua dengan dialog konfirmasi dampak.

### M3 — Music Settings, scan, shuffle
- `util/MusicPrefs.kt` (baru) menjembatani `MusicMockData.pref*` ke
  `MusicSettingsRepository` (DataStore). Nilai bertahan setelah force-stop; `MusicPlayer`
  membaca shuffle/repeat awal dari sana dan menulis balik saat diubah.
- `util/MusicAccess.kt`: single-flight + waiter (`waiters`), `Executors.newSingleThreadExecutor`
  daemon, callback main thread, `generation` untuk membatalkan hasil usang, `contentUri`
  (`content://media/external/audio/media/<id>`) sebagai identitas utama.
- `util/MusicAvailability.kt` (baru): `reconcile()` hanya menandai file hilang
  ("File tidak ditemukan"); playlist/favorit/riwayat/tidak pernah dihapus.
- `util/ShuffleLogic.kt` (baru): Fisher-Yates + `history`; Previous konsisten, tidak ada
  lagu sama dua kali berurutan, kompatibel Repeat OFF/ALL/ONE. `MusicPlayer.random`
  dapat diinjeksi.

### M4 — Unduhan
- `MusicNet.download`: hanya `netFull` (bukan preview 30 dtk/stream) yang bisa diunduh;
  API 24–28 meminta `WRITE_EXTERNAL_STORAGE` lebih dulu.
- `util/MusicDownloads.kt` (baru): API 29+ `MediaStore` + `IS_PENDING=1` → alirkan 64 KB →
  `IS_PENDING=0`; API 24–28 tulis ke `Music/Novera` + sanitasi nama + `MediaScannerConnection`;
  `finally` menghapus baris pending/file sementara saat gagal atau batal.
- `util/MusicLibraryIndex.kt` (baru): setelah sukses lagu masuk koleksi dengan Content URI,
  kunci `media:<id>` sama dengan hasil pindai → tanpa scan manual, tanpa duplikasi.
- Keterbatasan jujur: tag ID3 tidak ditulis ulang (karena stream, bukan buffer penuh);
  sampul tetap sidecar.

### Verifikasi nyata (dijalankan di VM, bukan CI)
| Perintah | Hasil |
|---|---|
| `:app:testDebugUnitTest` | 80 tes, 0 gagal (sebelumnya 51) |
| `:app:assembleDebug` | BUILD SUCCESSFUL, `app-debug.apk` ±8,2 MB |
| `:app:lintDebug` | 0 error, 1136 warning (baseline M1: 0 error, ±1133) |
| `tools/static_audit.py` | LULUS, 0 blocker |
| `tools/member_scan.py` | 0 anggota hilang |
| `tools/unresolved_scan.py` | 0 temuan (daftar `INHERITED` dilengkapi getter Java/Android) |
| `tools/check_room_safety.py` | LULUS 4/4 |
| `tools/check_ui_contract.py` | LULUS 10/10 (batas baru: UI hanya lewat `NovelStore`/`MusicPrefs`) |

Belum diverifikasi: menjalankan aplikasi di perangkat/emulator (tidak ada perangkat di VM),
jadi perilaku UI nyata (dialog, status simpan, unduhan ke MediaStore) belum dilihat.

### Catatan untuk gelombang berikutnya
1. Layar Playlist/Favorit/Riwayat Music masih memakai `MusicMockData` in-memory; pindahkan
   ke `MusicUserDataRepository` (tabel M1 sudah siap).
2. `MusicAvailability` perlu dipakai UI playlist untuk label "File tidak ditemukan".
3. Tag ID3 saat unduh bisa dikembalikan bila nanti dipakai `ContentResolver.openFileDescriptor`
   + penulisan tag setelah `IS_PENDING=0`.

## 14. Gelombang 3 — M5 + M6 + M7 (selesai, build & tes hijau)

### M5 — Room Music, memori, lifecycle
- `util/MusicUserStore.kt` (baru): playlist/favorit/riwayat → `MusicUserDataRepository` (Room),
  kunci stabil `media:<id>`, migrasi sekali dari cache tampilan bila Room kosong.
  UI (Playlists, Playlist Detail/Edit, Picker, Now Playing, Track Sheet) menulis lewat store.
- `util/M4aAtoms.kt` (baru): parser atom MP4 streaming (`RandomAccessFile`), 32/64-bit size,
  batas payload 4 MB, berhenti pada atom rusak. `MusicLyrics.readM4aLyrics` memakainya —
  `readBytes()` dihapus.
- `util/ByteLruCache.kt` (baru): cache berbasis byte. `MusicCover` 24 MB + `inSampleSize`
  sesuai target 512 px + cek `coverKey`; `MusicNet` 12 MB. `NoveraApp` mendaftarkan
  `ComponentCallbacks2.onTrimMemory/onLowMemory`.
- `MusicOverlay`: referensi lemah, `detach()` melepas klik, dan **tidak memasang view** bila
  `prefDynamicBar=false`. `SplashActivity`: `Handler` dibatalkan di `onDestroy` + cek
  `isFinishing/isDestroyed`.
- 43 `catch (Throwable)` di modul Music/auth diganti `catch (Exception)` agar
  `OutOfMemoryError` dan error fatal lain tidak tertelan.

### M6 — Media3
- Dependency `media3-exoplayer`, `media3-session`, `media3-ui` 1.4.1 (compileSdk 34, targetSdk tetap 34).
- `media/NoveraMediaService.kt`: `MediaSessionService` + satu `ExoPlayer`, audio focus otomatis,
  `setHandleAudioBecomingNoisy`, `sessionActivity` ke Now Playing, `onTaskRemoved` berhenti
  bila tidak memutar. Manifest: `exported="false"`, `foregroundServiceType="mediaPlayback"`,
  izin FGS media playback.
- `util/MusicSession.kt` (baru): `MediaController` dibuka sekali di `NoveraApp` lewat
  `MusicPlayer.bindContext`; `MusicPlayer` memakai sesi sebagai engine utama (MediaPlayer
  hanya cadangan sampai koneksi siap). UI tidak berubah.

### M7 — Keamanan & dokumentasi
- Manifest: tidak ada `android:debuggable`; semua komponen `exported="false"` kecuali
  `SplashActivity` (launcher). Izin storage sudah ber-`maxSdkVersion` (28/32) + `READ_MEDIA_AUDIO`.
- `buildTypes.release`: `isDebuggable = false`, `DebugProbesKt.bin` dikecualikan dari packaging.
- `LoginActivity`: teks Indonesia dipindah ke `strings.xml`; tidak ada kata sandi/token
  yang disimpan (status prototype dinyatakan di dokumen privasi).
- Dokumen baru: `docs/ARCHITECTURE.md`, `docs/PRIVACY_BACKUP.md`, `docs/TEST_PLAN.md`,
  `docs/KNOWN_LIMITATIONS.md`; `README.md`, `docs/SCREEN_MAP.md`, `docs/DATA_MODEL.md`,
  `docs/MUSIC_RELIABILITY.md` diperbarui.

### Verifikasi gelombang 3
| Perintah | Hasil |
|---|---|
| `:app:testDebugUnitTest` | **102 tes, 0 gagal** (gelombang 2: 80) |
| `:app:assembleDebug` | BUILD SUCCESSFUL |
| `:app:lintDebug` | 0 error, 1136 warning |
| 5 skrip `tools/` | LULUS (static 0 blocker, member 0, unresolved 0, room 4/4, UI 10/10) |

Belum diverifikasi: perilaku runtime Media3/notifikasi/unduhan di perangkat (tidak ada
perangkat di VM). Lihat `docs/KNOWN_LIMITATIONS.md`.

## 15. Gelombang 4 — identitas visual, splash 4 fase, infinity loader (selesai, build & tes hijau)

### 15.1 Ikon peluncur resmi
- Master artwork diekstrak sekali dari PNG base64 di `assets_source/splash_preview.html`
  menjadi `assets_source/novera_official_logo.png` (336×336, RGBA). Logo **tidak** digambar ulang.
- `tools/make_brand_assets.py` (baru, Pillow) membuat dari master itu:
  - `mipmap-<dpi>/ic_launcher_foreground.png` (108dp, **padding 22%** → konten 56% kanvas,
    aman di adaptive-icon safe-zone),
  - `mipmap-<dpi>/ic_launcher.png` dan `ic_launcher_round.png` (legacy, latar navy + mask),
  - `drawable-nodpi/splash_logo.png` (512px, padding sama) untuk ikon splash sistem.
- `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml` memakai foreground baru;
  `AndroidManifest.xml`: `android:icon="@mipmap/ic_launcher"`, `android:roundIcon="@mipmap/ic_launcher_round"`.
- Lambang vektor lama (`drawable/ic_launcher_foreground.xml`, `mipmap/ic_launcher.xml`) dihapus.

### 15.2 Splash animasi (AndroidX SplashScreen API + animasi native)
- `values/styles.xml`: `Theme.Novera.Splash` sekarang ber-induk `Theme.SplashScreen`
  (`windowSplashScreenBackground` = `#040B24`, ikon `@drawable/splash_logo`,
  `postSplashScreenTheme` = `Theme.Novera`). Dependency baru: `androidx.core:core-splashscreen:1.0.1`.
- `ui/auth/SplashActivity.kt` ditulis ulang: `installSplashScreen()` sebelum `super.onCreate()`,
  satu `ValueAnimator` 0–2500 ms memakai konstanta fase dari HTML:
  0–450 kosmos, 250–1100 emblem reveal, 900–1850 golden light sweep + flare,
  1250–2250 tipografi merek; stabil sampai 2500 ms lalu `OnboardingActivity`.
- `ui/widget/SplashFxView.kt` (baru): port `renderCosmos`/`renderOrbit`/`renderFlares`
  (110 bintang seed 20261216, orbit elips, flare bintang 4-sudut).
- Layout `activity_splash.xml`: emblem 168dp (outline 40dp), cincin aura emas/cyan,
  sapuan cahaya diagonal -28°, teks **NOVERA** (gradasi emas) + **NOVEL WRITING STUDIO**.
- Lifecycle: semua animator dibatalkan di `onDestroy()`, navigasi dicek
  `isFinishing`/`isDestroyed`, dan *reduced motion* dihormati
  (`ANIMATOR_DURATION_SCALE == 0` atau `ValueAnimator.areAnimatorsEnabled() == false`
  → keadaan akhir langsung, lanjut setelah 350 ms).
- Resource splash lama (`drawable/bg_splash.xml`) dihapus.

### 15.3 Loader global ∞ dan pull-to-refresh
- `ui/widget/NoveraInfinityLoaderView.kt` (baru): Canvas + Path + PathMeasure, lemniskat
  Bernoulli, dua segmen gradasi (emas `#F5C767`, cyan `#60C5F1`) yang memanjang, terlepas,
  dan menyatu kembali dengan satu `ValueAnimator` 1600 ms (repeat infinite).
  Mode tarik: `setPullProgress()` menggambar ∞ secara progresif mengikuti tarikan.
- `ui/widget/InfinityLoadingOverlay.kt` (baru): latar redup + kapsul navy gelap berisi loader ∞.
- `ui/widget/InfinityRefreshLayout.kt` (baru): indikator ∞ di atas saat ditarik, lalu overlay
  di tengah layar saat jari dilepas; `onRefresh`/`stopRefreshing()`.
- Semua `ProgressBar` indeterminate diganti loader ∞: `States.loading()` (Library, Music Hub,
  layar lain yang memakai `States`), `sheet_music_scan.xml`, `activity_music_net.xml`.
  `ProgressBar` horizontal (progress karya/target/lagu) tetap karena itu indikator progres, bukan loading.
- `LibraryFragment` + `fragment_library.xml`: konten dibungkus `InfinityRefreshLayout`;
  refresh memuat ulang `NovelStore` dan overlay berhenti setelah data siap.

### Verifikasi gelombang 4
| Perintah | Hasil |
|---|---|
| `:app:testDebugUnitTest` | **102 tes, 0 gagal, 0 error** |
| `:app:assembleDebug` | BUILD SUCCESSFUL, APK 12.481.480 byte |
| `:app:lintDebug` | 0 error, 1145 warning |
| 5 skrip `tools/` | LULUS (static 0 blocker, member 0, unresolved 0, room 9/9, UI 10/10) |

Catatan alat audit: `static_audit` kini mengenal atribut gradien/teks splash, atribut
AndroidX SplashScreen, dan induk `Theme.SplashScreen`; `unresolved_scan` mengenal anggota
`Paint`/`ValueAnimator` yang dipakai di dalam `apply { }`.

Belum diverifikasi: tampilan splash dan loader di perangkat/emulator (VM ini tidak punya
perangkat). Animasi hanya diperiksa lewat build + lint, bukan dengan mata. Lihat
`docs/TEST_PLAN.md` untuk langkah uji manual.

---

## 16. Gelombang 5 — sinkronisasi Media3, gestur refresh, dan audit keamanan pra-rilis

### 16.1 Bug perangkat: notifikasi Media3 tidak menyinkronkan UI
**Gejala (dilaporkan dari HP):** tombol Next/Previous di Notifikasi Media, Lock Screen, atau
headset Bluetooth memindahkan lagu di `ExoPlayer`, tetapi Now Playing / Mini Player / Dynamic Bar
tetap menampilkan lagu lama.

**Akar masalah:** `MusicPlayer` hanya menyinkronkan `isPlaying` dan posisi. Indeks antrean tidak
pernah mengikuti `MediaItem` aktif. Dua penyebab tambahan:
1. `MusicSession.setQueue()` memakai **nomor urut** antrean sebagai indeks awal, padahal
   `MusicMediaItems.of()` melewati lagu tanpa sumber audio → indeks bergeser.
2. `STATE_ENDED` memanggil `MusicPlayer.onCompleted()` → `step(+1)` **lagi**, padahal playlist
   ExoPlayer sudah memindahkan lagu sendiri → lagu bisa tampak loncat.

**Perbaikan:**
- `util/MusicSyncLogic.kt` (baru): logika murni `resolve(queueIds, currentIndex, activeMediaId,
  isPlaying, playWhenReady)` → indeks baru, posisi 0 saat lagu berganti, status putar, dan
  penanda `trackChanged`.
- `util/MusicSession.kt`: `Player.Listener` tetap mendengar `onMediaItemTransition`,
  `onIsPlayingChanged`, `onPlaybackStateChanged`; ditambah `currentMediaId()` dan
  `playWhenReady()`. `setQueue(tracks, trackId, positionMs)` mencari indeks lewat `mediaId`.
- `util/MusicPlayer.kt`: `syncFromSession()` memakai `MusicSyncLogic` → `index`, trek aktif,
  `positionSec`, `playing` ikut sesi, riwayat & riwayat-terakhir diperbarui, lalu `broadcast()`
  (main thread). `onSessionEnded()` **tidak** memajukan indeks saat `MediaController` tersambung.
  `repeat` juga diteruskan ke sesi setiap kali diubah.
- `util/MusicMediaItems.kt`: `setMediaId(track.id)` sebagai kunci stabil (aman untuk Shuffle),
  `metadataOf()` selalu mengisi `title`, `artist` (cadangan "Artis tidak diketahui"),
  `albumTitle` (cadangan "Novera"), dan `artworkUri` bila lagu internet punya sampul.

### 16.2 Pull-to-refresh: gestur tidak bentrok + tanpa loader ganda
- `util/PullRefreshLogic.kt` (baru): `PullRefreshState` — ambang aktif 92%, progres 0..1,
  pergeseran konten diredam 0,28, `release()`/`reset()`/`finish()`.
- `ui/widget/InfinityRefreshLayout.kt` ditulis ulang:
  - `NestedScrollingParent3`: jarak tarik dibaca dari `onNestedScroll` **dy yang tidak terpakai
    RecyclerView** → gulir normal tidak dicuri;
  - hanya `TYPE_TOUCH` (fling tidak memicu tarikan);
  - tarikan hanya dimulai bila konten `canScrollVertically(-1) == false`;
  - `ACTION_UP` mereset jarak; muat ulang hanya bila ambang tercapai.
- `States.loading(ctx, label, showLoader)` — `LibraryFragment` memakai `showLoader = false`
  saat overlay ∞ tampil, sehingga satu keadaan hanya menampilkan SATU loader.
- `NoveraInfinityLoaderView`: jalur diubah dari lemniskat Bernoulli (gepeng karena pembagi
  `1+sin²t`) ke **lemniskat Gerono** `x = cx + ampX·cos t`, `y = cy + ampY·sin t·cos t` dengan
  `ampX = 0,42·w` dan `ampY = min(0,42·w, 0,84·h)` → lebar 2·ampX, tinggi ampY, simetris
  kiri-kanan dan atas-bawah.

### 16.3 Audit keamanan pra-rilis
| Area | Sebelum | Sesudah |
|---|---|---|
| Backup | `allowBackup="false"` saja | + `fullBackupContent="false"`, `dataExtractionRules` mengecualikan semua domain cloud-backup & device-transfer |
| Jaringan | HTTPS hanya di kode | + `usesCleartextTraffic="false"` + `networkSecurityConfig` (cleartext ditolak platform); semua koneksi `MusicNet` lewat `httpsConnection()` yang menolak skema non-HTTPS |
| Batas respons | tidak ada | metadata 2 MB, gambar 8 MB, audio 200 MB; unduhan berhenti di 200 MB |
| Path traversal | `sanitize()` hanya buang pemisah | + buang `..`, buang karakter kontrol, buang titik di awal; `MusicDownloads.sanitizeFileName` sama |
| Extras Intent | `getStringExtra` mentah | `IntentExtras.safeId/safeIdOrNull/safeText` di 20 Activity (batas panjang + whitelist karakter) |
| Komponen | semua `exported="false"` kecuali Splash | tetap; diverifikasi ulang |
| Kredensial / Logcat | tidak ada | tetap; satu-satunya tulis berkas adalah `CrashReporter` (file privat, hanya build debug, tanpa jaringan) |

### 16.4 Tes baru
- `app/src/test/java/com/novera/app/util/PullRefreshStateTest.kt`: 11 tes ambang, progres,
  reset, pembatalan, dan penolakan tarikan saat memuat.
- `app/src/test/java/com/novera/app/util/MusicSyncTest.kt`: 7 tes transisi dari luar UI.
- `app/src/test/java/com/novera/app/media/MusicNotificationSyncTest.kt`: 5 tes `mediaId` stabil,
  metadata notifikasi, dan resolusi indeks saat transisi eksternal.

### Verifikasi gelombang 5
| Perintah | Hasil |
|---|---|
| `:app:testDebugUnitTest` | **125 tes, 0 gagal, 0 error** (102 lama + 23 baru) |
| `:app:assembleDebug` | BUILD SUCCESSFUL, APK 14.449.810 byte |
| `:app:lintDebug` | 0 error, 1144 warning |
| 5 skrip `tools/` | LULUS (static 0 blocker, member 0, unresolved 0, room 9/9, UI 10/10) |

Belum diverifikasi: perilaku di perangkat/emulator. Bug notifikasi Media3 tidak dapat
direproduksi di VM ini (tidak ada ExoPlayer yang berjalan di luar unit test), jadi yang
terbukti baru: build, 125 tes, lint, dan audit statis. Langkah uji manual ada di
`docs/TEST_PLAN.md` — Next/Previous dari notifikasi, lock screen, dan headset; tarik
untuk memuat ulang Library saat daftar di puncak dan saat sudah digulir.

## 17. Gelombang 6 — rilis 0.9.4 (antrean sesi, versi, logo, inset)

### 17.1 Bug: playlist MediaSession tertinggal saat antrean berubah
- **Gejala.** Saat musik berjalan lalu antrean diubah dari UI (tambah lagu, putar berikutnya,
  hapus, kosongkan, pindah), playlist di `NoveraMediaService` masih berisi antrean lama.
  `MusicSession.currentMediaId()` lalu menunjuk lagu yang tidak ada di `MusicPlayer.queue`,
  sehingga `MusicSyncLogic` tidak menemukan indeks dan Next/Previous dari notifikasi bisa
  melompat ke lagu yang salah.
- **Perbaikan.** Setiap perubahan antrean memanggil `MusicPlayer.publishQueue()` →
  `MusicSession.syncQueue(queue)`. Perubahan dikirim sebagai operasi **seminimal mungkin**
  (`removeMediaItem` / `addMediaItem` / `moveMediaItem`) dari rencana murni `QueueDiff.plan`.
  `setMediaItems` **tidak** dipakai karena menyiapkan ulang lagu aktif.
  Jaring aman: `QueueDiff.keepsActive` menolak rencana yang membuang lagu yang sedang diputar.
- **Indeks UI ikut benar.** `playNextInQueue` dan `moveQueue` kini menghitung ulang `index`
  dari id lagu yang ditangkap SEBELUM antrean diubah (dulu memakai `current` pada antrean baru).

### 17.2 Versi, logo, inset
| Item | Sebelum | Sesudah |
|---|---|---|
| Teks versi Tentang | `"Versi 0.9.1 (Prototype UI)"` hardcode | `"Versi ${BuildConfig.VERSION_NAME}"` (`buildConfig = true`) |
| Logo Tentang | TextView huruf "N" di atas oval biru | `@drawable/splash_logo` (emblem resmi, 96dp) |
| Dynamic Lyrics Bar | `systemWindowInsetTop` (deprecated) + margin 3dp | `WindowInsetsCompat` `statusBars()` + `displayCutout()`, margin diselaraskan ulang lewat listener inset |
| `versionCode` / `versionName` | 4 / `0.9.3-demo` | **5 / `0.9.4`** |

Catatan: layar Tentang dibuat programatis (`SimpleSettingsActivity`), jadi tidak ada
`activity_about.xml`; perubahan logo dan versi dilakukan di `AboutActivity.build()`.

### 17.3 Tes baru
- `app/src/test/java/com/novera/app/util/QueueDiffTest.kt` — 11 tes: antrean sama (0 perintah),
  tambah di akhir, putar berikutnya (Move), hapus satu, kosongkan sisa, pindah tetangga,
  ganti seluruh antrean, lagu aktif tidak hilang, indeks mengikuti `mediaId`, playlist kosong.
  Setiap tes juga memverifikasi `QueueDiff.apply(...)` menghasilkan antrean baru persis.

### 17.4 Verifikasi rilis 0.9.4
| Perintah | Hasil |
|---|---|
| `:app:testDebugUnitTest` | **136 tes, 0 gagal, 0 error** (125 lama + 11 `QueueDiffTest`) |
| `:app:assembleDebug` | BUILD SUCCESSFUL, `app-debug.apk` 12.563.742 byte |
| `:app:lintDebug` | 0 error, 1146 issue (semua warning) |
| 5 skrip `tools/` | LULUS (static 0 blocker, member 0, unresolved 0, room 9/9, UI 10/10) |

Belum diverifikasi: perilaku di perangkat/emulator. Yang belum dilihat berjalan:
antrean diubah saat lagu berbunyi (tidak ada jeda), logo & versi di layar Tentang,
dan posisi bar lirik di perangkat ber-notch. Langkah uji manual: `docs/TEST_PLAN.md`.

---

## 18. Gelombang 7 — splash sinematik (video) + rilis 0.9.5

### 18.1 Implementasi splash video
- Sumber desain: paket pemilik `Novera_cinematic_splash_files.zip` (kode, layout, dokumen,
  dan video final — konten dipakai apa adanya; logo memakai master artwork resmi).
- `ui/auth/SplashActivity.kt` (ditulis ulang): `res/raw/novera_splash.mp4` (8 dtk, 1080×1920,
  H.264, TANPA trek suara) diputar `MediaPlayer` → `TextureView`. Splash sistem AndroidX
  ditahan (`setKeepOnScreenCondition { !videoSettled }`) sampai frame video pertama tampil
  (`MEDIA_INFO_VIDEO_RENDERING_START`) — tanpa kedip hitam. Ketuk layar = lewati.
  Selesai/lewati → `OnboardingActivity`.
- **Cadangan native 4 fase tetap ada**: bila dekoder error, frame pertama tidak muncul dalam
  `VIDEO_TIMEOUT_MS = 2000`, atau *reduced motion* aktif → koreografi 4 fase (2.500 ms) dari
  Gelombang 4 dijalankan; splash tidak pernah kosong.
- `res/layout/activity_splash.xml`: `TextureView splashVideo` sebagai anak TERAKHIR
  (alpha 0 → 1 saat frame pertama) menutupi lapisan native di bawahnya.
- Transform: center-crop pada ponsel potret, contain + latar navy pada landscape/tablet
  (`applyVideoTransform` via `Matrix` + `setTransform`).
- Lifecycle: pemutar dilepas di `navigate()`, `onStop()` (kembali → langsung lanjut, bukan
  putar ulang), `onDestroy()`; volume 0 — tidak merebut fokus audio (musik pengguna tidak
  terputus). `VideoView` sengaja dihindari karena meminta fokus audio.

### 18.2 Infra video di repo (tanpa biner besar)
- Video 3.184.506 byte (sha256 `711c2be5e56a05a95d5d6e34b7f6d74339efaaf2f5f014348af6141e21bd09bb`)
  **tidak di-commit sebagai biner**. `tools/assemble_splash.sh` (terhubung ke task Gradle
  `assembleSplashVideo` → `preBuild`, jalan otomatis di CI maupun lokal) menyiapkannya dari
  sumber berurutan — yang pertama lolos verifikasi sha256 dipakai:
  1. Part base64 `tools/splash_video/part_*.b64` (bila sudah di-push agen lain),
  2. Aset release GitHub v0.9.5 (permanen setelah terbit),
  3. URL host sementara di `tools/splash_video/SOURCE_URLS`.
  Semua sumber gagal → build **gagal keras** (APK tidak pernah berisi video rusak).
- Rilis v0.9.5 menyiapkan `novera_splash.mp4` sebagai aset release → sumber permanen untuk
  build berikutnya (lihat `SOURCE_URLS`).

### 18.3 Versi & verifikasi
- `versionCode 6`, `versionName 0.9.5` (`RELEASE_NOTES_v0.9.5.md` dibuat).
- Verifikasi VM (16 Des): `testDebugUnitTest` **136 tes, 0 gagal** · `assembleDebug` APK
  **15.765.041 byte** · `lintDebug` 0 error / 1145 warning · 5 audit `tools/` 0 temuan
  (static/member/unresolved) · room 9/9 · UI 10/10.
- Uji perangkat (butir 11-16 `docs/TEST_PLAN.md`) belum dijalankan: transisi splash → video,
  ketuk-untuk-lewati, Home/kembali saat video, reduced motion, tablet/landscape.

### 18.4 Catatan infrastruktur CI (jujur)
- Token integrasi GitHub di sandbox ini **tidak boleh menulis `.github/workflows/*`**
  (permission Workflows tidak diberikan). Karena itu langkah "rakit video" DIPINDAH ke task
  Gradle `assembleSplashVideo` di `app/build.gradle.kts` — `android-ci.yml` yang ada tidak
  perlu diubah dan video tetap tersiap sebelum build di semua runner.
- Workflow rilis otomatis (`release.yml`: build APK → tag `v<versionName>` → release + APK)
  sudah disiapkan secara lokal tetapi belum bisa di-push oleh sandbox ini; rilis 0.9.5
  diterbitkan dari APK CI (artifact `novera-debug-apk`). Bila token telah diberi izin
  Workflows, commit file itu untuk rilis otomatis berikutnya.

---

## 19. Gelombang 8 — perbaikan timeout splash video (lanjutan 0.9.5)

### 19.1 Akar masalah
- Splash v0.9.5 memakai `VIDEO_TIMEOUT_MS = 2000L` dan menjadwalkannya di `startVideo()`
  segera setelah `onCreate()` — sebelum `SurfaceTexture` tersedia dan sebelum
  `MediaPlayer.prepareAsync()` dipanggil. Di perangkat lambat (Realme C15/C21), pembuatan
  SurfaceTexture + inisialisasi dekoder bisa lebih dari 2 dtk; pada 2 dtk `onVideoFailed()`
  melepas pemutar, menyembunyikan `TextureView`, lalu menjalankan animasi native 4 fase.
  Itulah yang terlihat di perangkat, padahal APK berisi video dan SHA-256 benar.
- Sinyal frame pertama hanya `MEDIA_INFO_VIDEO_RENDERING_START`; sebagian perangkat tidak
  mengirim info ini sehingga video bisa dianggap gagal meski sebenarnya tampil.
- Tidak ada log diagnostik, jadi kegagalan tidak bisa dibedakan dari logcat.
- Bukti di VM: tidak ada perangkat/logcat fisik. Akar masalah dibuktikan dari jalur kode dan
  `SplashVideoTimeoutsTest` (batas lama 2 dtk tidak lolos batas baru). Log runtime akan tampil
  di tag `NoveraSplash` setelah APK diuji di perangkat.

### 19.2 Perbaikan
- `ui/auth/SplashVideoTimeouts.kt` (baru): pengatur waktu dua tahap —
  `WAITING_SURFACE` 5.000 ms (sejak listener dipasang) dan `WAITING_FIRST_FRAME` 8.000 ms
  (baru dimulai setelah surface siap DAN `prepareAsync()` dijalankan). `onFirstFrame()` /
  `settle()` membatalkan semua tenggat.
- `ui/auth/SplashActivity.kt` (edit terarah; fallback native tetap):
  - satu `timeoutRunnable` yang mengecek tahap; dibatalkan pada frame pertama/navigate/onStop/onDestroy;
  - `TextureView` alpha 1 pada frame pertama; frame pertama dikenali dari
    `MEDIA_INFO_VIDEO_RENDERING_START` ATAU `onSurfaceTextureUpdated` setelah `start()`;
  - log tag `NoveraSplash`: SurfaceTexture available, MediaPlayer init, prepareAsync started,
    onPrepared + dimensi/durasi, MEDIA_INFO_VIDEO_RENDERING_START, onError what/extra,
    timeout surface/first-frame, onCompletion, exception;
  - volume 0 dipertahankan; `onPrepared` memulai pemutaran; `onCompletion` → Onboarding;
  - lifecycle: `onStop` melepas pemutar + membatalkan timeout, `onRestart` langsung lanjut,
    `onSurfaceTextureDestroyed` melepas pemutar/Surface, `onDestroy` membersihkan handler;
  - `navigate(reason)` idempoten (satu perpindahan Activity).
- `app/src/test/java/com/novera/app/ui/auth/SplashVideoTimeoutsTest.kt` (baru): 9 tes batas
  surface/first-frame, timer tidak dihitung dari Activity start, callback ganda, first frame
  membatalkan timeout, kegagalan/skip, surface tidak pernah datang.

### 19.3 Verifikasi (VM, 17 Des)
| Perintah | Hasil |
|---|---|
| `:app:testDebugUnitTest` | **145 tes, 0 gagal, 0 error** (136 + 9 baru) |
| `:app:assembleDebug` | BUILD SUCCESSFUL — APK 15.765.041 byte |
| `:app:lintDebug` | 0 error, 1145 warning |
| 5 skrip `tools/` | LULUS (static, member, unresolved 0; room 9/9; UI 10/10) |
| Resource video | `res/raw/novera_splash.mp4` ada di APK, 3.184.506 byte, sha256 `711c2be5…bd09bb` sama dengan sumber |
| APK | `versionCode 6`, `versionName 0.9.5`, `minSdk 24`, `targetSdk 34` |

**Belum diuji di perangkat fisik.** Pemutaran video di Realme C15/C21, transisi splash sistem →
TextureView, alpha frame pertama, selesai 8 dtk, ketuk-untuk-lewati, dan Home/kembali harus
diverifikasi manual dengan `adb logcat -s NoveraSplash` (lihat `docs/TEST_PLAN.md` butir 11-19).

---

## 20. Gelombang 9 — perbaikan UI FAB/editor (0.9.6 → 0.9.8, branch `engineering/splash-video-fix`, PR #5)

| Versi | Commit | Isi |
|---|---|---|
| 0.9.6 (`versionCode 7`) | `b79656c` | Lepas `keepOnScreenCondition` agar video splash tampil. Dikonfirmasi user berhasil di HP (Realme C21). |
| 0.9.7 (`versionCode 8`) | `af7a183` | Tombol kembali "Buat Series", tombol rata tengah, Edit Bab di `CreateChapterActivity`, menu FAB & editor (awalnya `PopupMenu`). |
| 0.9.8 (`versionCode 9`) | `bc2612b` | Menu FAB dan menu titik tiga editor menjadi `BottomSheetDialog` sesuai referensi R6. |

### 20.1 Perubahan 0.9.8 (`bc2612b`)
- `res/layout/sheet_fab_menu.xml` + `ui/main/FabMenuLogic.kt` (+ tes): sheet FAB berisi judul, subjudul, dan 3 baris (`rowFabSeries`, `rowFabNote`, `rowFabVolume`) dengan ikon dan chevron; handle `fabHandle` berukuran tetap 40×4dp. Buat Volume memakai ID Series nyata dari `NovelStore.visibleSeries()` (bukan `"v1"`).
- `res/drawable/fg_ripple_card.xml`: ripple sudut 12dp untuk baris sheet.
- `MainActivity.kt`: `fabSheet: BottomSheetDialog?`, `fabMenu()`, `chooseSeriesForVolume()`, sheet ditutup di `onDestroy()`; Buat Catatan → `NoteEditActivity`.
- `EditorActivity.kt`: `btnMore` → `moreMenu()` bottom sheet; `sheetGrab()` diberi `LinearLayout.LayoutParams(40dp, 4dp)`. Akar masalah "sheet kosong": `View` handle polos tanpa `LayoutParams` di dalam `LinearLayout` induk AT_MOST melebar mengisi ruang dan menutupi isi. Baris menu: Edit Bab, bab sebelumnya/berikutnya, Catatan Bab, Detail Arc, Riwayat versi, Tipografi, Keluar editor.
- `strings.xml`: string `fab_*` dan `cd_fab_*`.
- `tools/check_ui_contract.py`: 15 pemeriksaan (FAB `fabMenu()`/`BottomSheetDialog`/`sheet_fab_menu.xml`/`rowFab*`/`FabMenuLogic.kt`/`fabHandle` 40×4dp, `moreMenu()` bottom sheet, `sheetGrab` 40×4dp).

### 20.2 Verifikasi
| Perintah | Hasil |
|---|---|
| `:app:compileDebugKotlin :app:assembleDebug` (VM) | BUILD SUCCESSFUL |
| `tools/static_audit.py`, `check_ui_contract.py`, `check_room_safety.py` | LULUS (UI 15/15, room 9/9) |
| GitHub Actions run #60 & #61 (`bc2612b`) | success (artifact `novera-debug-apk`) |

**Belum diuji di perangkat fisik** untuk 0.9.7 dan 0.9.8: isi sheet FAB, tombol Buat Series/Catatan/Volume, isi menu titik tiga, simpan Edit Bab, tombol kembali, dan kerapian teks tombol perlu dicek di Realme C21.

**Status rilis:** PR #5 sudah **di-merge ke `main`** (merge commit `918025f`) — `main` kini `versionName 0.9.8`, `versionCode 9`, dan `RELEASE_NOTES_v0.9.8.md` ada di root. Gelombang 10 melanjutkan ke **0.9.9 (`versionCode 10`)** dengan fitur pembaruan otomatis di dalam aplikasi.

---

## 21. Gelombang 10 — pembaruan otomatis dalam aplikasi (0.9.8 → 0.9.9, PR #7)

### 21.1 Cara kerja
1. Setiap `MainActivity` dibuka, `UpdateDialogs.checkAndOffer()` memeriksa GitHub Releases di background thread (`Thread` + guard `AtomicBoolean`, sekali per proses).
2. Sumber versi: `https://api.github.com/repos/gorizont-sec/Novera/releases/latest` (JSON: `tag_name` + asset `.apk` pertama). Bila kena rate-limit/gagal → fallback feed `releases.atom` (tanpa rate limit; tag diambil dari `releases/tag/v{versi}`). Semua koneksi HTTPS via `HttpURLConnection` — tanpa dependensi baru.
3. Bila versi terbaru > `BuildConfig.VERSION_NAME` (perbandingan numerik per segmen, `UpdateVersions.isNewer`), tampil dialog sesuai referensi owner: ikon hijau, "Update Tersedia", chip **Saat ini → Baru**, tombol **Unduh**.
4. Menekan **Unduh**: APK diunduh ke `filesDir/updates/Novera-v{versi}.apk` (chunk 8 KB, redirect CDN diikuti, APK parsial SELALU dihapus saat batal/gagal). Progres di dialog: "Mendownload…", bar, "x,8 / y,9 MB" (desimal koma), persen; tombol **Batal** membatalkan dan menutup dialog.
5. Selesai unduh → installer sistem langsung dibuka (`ApkInstaller.install`): `FileProvider` (`com.novera.app.fileprovider`, class proyek `NoveraFileProvider`, `exported=false`) + `ACTION_VIEW` `application/vnd.android.package-archive`. Android 8+: bila izin "Izinkan dari sumber ini" belum ada, halaman pengaturannya dibuka dan tombol **Pasang** dipakai lagi setelah izin diberikan. Gagal jaringan → pesan + tombol **Coba lagi**.

### 21.2 Berkas baru / berubah
| Berkas | Isi |
|---|---|
| `util/AppUpdate.kt` (baru) | `UpdateVersions` (parse/isNewer/formatMb — murni JVM), `AppUpdate` (fetch API+atom, unduh, hapus sisa APK), `ApkInstaller` (izin + pasang), `UpdateInfo`, `DownloadCancelledException` |
| `ui/main/UpdateDialogs.kt` (baru) | Cek background → dialog (`dialog_update.xml`): state Unduh / Mendownload / Pasang / Coba lagi; guard `isFinishing`/`isDestroyed` |
| `res/layout/dialog_update.xml` (baru) | Dialog sesuai referensi; warna hanya dari tokens (aksen `success`) |
| `res/drawable/{bg_icon_update,bg_chip_update,bg_chip_update_dim,ic_update_download}.xml` (baru) | Latar ikon, chip versi, ikon unduh |
| `res/xml/file_paths.xml` (baru) | `<files-path name="apk_updates" path="updates/"/>` |
| `util/NoveraFileProvider.kt` (baru) | Subclass `androidx.core.content.FileProvider` (manifest wajib merujuk class proyek — dijaga `static_audit.py`) |
| `ui/main/MainActivity.kt` | `updateDialog` + panggil `UpdateDialogs.checkAndOffer()` di `onCreate`, dismiss di `onDestroy` (kontrak FAB R6 utuh) |
| `AndroidManifest.xml` | `REQUEST_INSTALL_PACKAGES` + `<provider>` FileProvider |
| `app/build.gradle.kts` | `versionCode 10`, `versionName "0.9.9"`; `buildTypes.release` memakai `signingConfig` keystore debug TETAP agar APK rilis bisa menimpa terpasang |
| `.github/workflows/release.yml` (baru) | Rilis otomatis: baca `versionName` → bila tag `v{versi}` belum ada → `assembleRelease` → `gh release create v{versi} Novera-v{versi}.apk` (final, bukan prerelease, notes dari `RELEASE_NOTES_v{versi}.md`) — idempoten |
| `tools/static_audit.py` | Whitelist +`authorities`, +`grantUriPermissions`, +`resource`; `KNOWN_FRAMEWORK` +`FileProvider` (atribut/class resmi, sesuai instruksi pemeriksa) |
| `strings.xml` | String `update_*` + `cd_update_icon` |
| `app/src/test/.../UpdateVersionsTest.kt` (baru) | 10 tes JVM murni: patch/minor/major/digit ganda/prefiks v/sufiks/pad nol/format MB |
| `README.md` | Versi 0.9.9, baris fitur pembaruan otomatis, bagian rilis otomatis, angka aktual |

### 21.3 Verifikasi (VM, 18 Des)
| Perintah | Hasil |
|---|---|
| 5 skrip `tools/` | LULUS — static 0 blocker, member 0, unresolved 0, room 9/9, UI 15/15 |
| Statistik | 130 berkas Kotlin main (19.787 baris), 26 berkas tes (158 kasus), 100 layout, 153 drawable |

**Belum diuji di perangkat fisik** untuk 0.9.9: dialog muncul saat ada versi lebih baru, Unduh → progres → Pasang, Batal di tengah unduhan, pesan gagal saat offline, izin "Izinkan dari sumber ini" (Android 8+).

**Status rilis:** setelah PR #7 di-merge, workflow `release.yml` otomatis membuat release `v0.9.9` dengan aset `Novera-v0.9.9.apk` (dibangun `assembleRelease`, keystore debug tetap). Release HARUS final (bukan prerelease) — fitur pembaruan membaca `/releases/latest` yang hanya mengembalikan release final.
