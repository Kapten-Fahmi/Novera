# ENGINEERING_HANDOFF — Novera

Dokumen kerja engineering, diperbarui setiap milestone. Acuan: `docs/Novera_Claude_Engineering_Master_Prompt.txt`
dan `docs/Novera_Design_Handoff.pdf`. Terakhir diperbarui: **9 Desember 2026 — Milestone 0, revisi 3 (setelah CI run #2)**.

## 1. Status milestone

| M | Nama | Status |
|---|---|---|
| 0 | Repository audit & baseline build | **Revisi 3.** Run #1 gagal di resource linking → diperbaiki dan **terbukti lolos** di run #2. Run #2 gagal di `:app:compileDebugKotlin` (18 error) → diperbaiki. **Belum ada build hijau** (menunggu CI run #3) |
| 1 | Data foundation (Room, repository, UUID, model Season/Arc) | Belum dimulai — tidak dimulai sebelum M0 build hijau |
| 2–9 | Auth, CRUD, Editor, Karakter/World/Notes, File, Backup, Import/Export, QA | Belum dimulai |

## 2. Riwayat CI

| Run | Hasil | Keterangan |
|---|---|---|
| #1 | **GAGAL** `:app:processDebugResources` (AAPT2 resource linking) | 4 kelompok error di `values/styles.xml` (bagian 3). Log `novera-reports.zip` tidak sampai ke engineer; daftar error berasal dari laporan pemilik proyek dan **direproduksi 1:1** oleh validator baru pada ZIP M0 lama (16 blocker) |
| #2 | **GAGAL** `:app:compileDebugKotlin` (18 error Kotlin) | Log `build.log` diterima. **Semua task resource/manifest lolos**, termasuk `processDebugResources` → perbaikan `styles.xml` terverifikasi compiler asli. Error Kotlin pada bagian 3A; diperbaiki di revisi 3 |
| #3 | belum dijalankan | Isi dengan hasil nyata. Jangan dianggap lulus sebelum hijau |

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
`strings.xml`; `android:allowBackup="true"` → putuskan di M7; `NoteEditActivity` tidak menyimpan ulang status pin (demo) → M5;
`android:min` pada SeekBar butuh API 26 (minSdk 24) → lint warning.

## 8. Keputusan arsitektur (M0)

- **Root repository = isi folder proyek**; workflow tanpa `working-directory`.
- **Gradle Wrapper tidak ditulis tangan** (JAR biner butuh internet). Workflow `generate-gradle-wrapper.yml` membuat wrapper resmi 8.7 sekali jalan;
  `android-ci.yml` memakai `./gradlew` bila lengkap, selain itu Gradle 8.7 dari `setup-gradle` dengan peringatan.
- **CI:** preflight informatif → JDK 17 → SDK platform 34 → `clean testDebugUnitTest assembleDebug --continue` → unggah APK (selalu) → `lintDebug` → unggah log (selalu).
- **Tidak diubah:** `applicationId`, `compileSdk/targetSdk 34`, `minSdk 24`, `versionCode 1`, `versionName 0.9.0-demo`, AGP 8.5.2, Gradle 8.7, Kotlin 1.9.24, Material 1.12.0.
- **Dependensi:** tanpa dependensi runtime baru; `testImplementation junit:junit:4.13.2`.

## 9. Tindakan manual pemilik proyek

1. Push revisi ini ke GitHub (root repo = isi ZIP).
2. Jalankan **Generate Gradle Wrapper (sekali saja)**, lalu **Android CI — Build APK**.
3. Bila merah: kirim `build.log` (artifact `novera-reports`), atau tempel baris `e:` / `error:` / `What went wrong` dari ringkasan run.
   Catat hasil nyata pada tabel bagian 2.

## 10. Inventaris

| Bagian | Isi |
|---|---|
| Kotlin (main) | 47 file, ±5,3 rb baris |
| Resource | 54 layout · 120 drawable (77 ikon + 43 latar/bentuk) · 1 menu · 2 mipmap · 2 color selector · values (6) + values-night (2) |
| Manifest | 33 `<activity>`, 0 permission; hanya `SplashActivity` exported |
| Test | `ExtTest` (logika murni) |
| Dependensi | core-ktx 1.13.1 · appcompat 1.7.0 · material 1.12.0 · constraintlayout 2.1.4 · recyclerview 1.3.2 · (test) junit 4.13.2 |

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
