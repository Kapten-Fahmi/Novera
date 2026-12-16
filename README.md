# Novera — Novel Writing Studio

> *Build worlds. Write stories.* · Android native (Kotlin + XML) · `com.novera.app` · minSdk 24 / targetSdk 34

**Status: Gelombang 3 (M5 + M6 + M7) selesai di branch `engineering/data-foundation-music-hardening`.**
Layar novel memakai Room (`NovelStore`, autosave editor), preferensi Music persisten (DataStore),
playlist/favorit/riwayat Music tersimpan di Room, pemutaran memakai **AndroidX Media3**
(`NoveraMediaService` + ExoPlayer), cache artwork berbasis byte, dan parser lirik M4A streaming.
Angka aktual: **117 berkas Kotlin (17.052 baris), 19 berkas tes (102 tes), 98 layout, 53 activity
(20 layar Music), 1 MediaSessionService.** Build, tes JVM, dan lint terverifikasi di VM;
uji perangkat belum dijalankan — lihat [`docs/KNOWN_LIMITATIONS.md`](docs/KNOWN_LIMITATIONS.md).
Dokumentasi: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md),
[`docs/TEST_PLAN.md`](docs/TEST_PLAN.md), [`docs/PRIVACY_BACKUP.md`](docs/PRIVACY_BACKUP.md),
[`docs/MUSIC_RELIABILITY.md`](docs/MUSIC_RELIABILITY.md), [`ENGINEERING_HANDOFF.md`](ENGINEERING_HANDOFF.md).

## Status ringkas

| Area | Status |
|---|---|
| UI/UX, tema gelap/terang, design tokens | Ada (prototype), dipertahankan apa adanya |
| Resource linking (`styles.xml`: induk implisit, atribut salah, enum) | **Lolos di CI run #2** (terverifikasi compiler asli) |
| Compile Kotlin (8 import + 3 error + 18 error dari log CI #2) | **Lolos di CI run #3** (3/3 tes unit lulus, APK terbentuk) |
| Crash saat "Mulai" → layar utama (`LayoutParams` salah jenis di `SeriesAdapter`) | **Terbukti diperbaiki di perangkat** (Beranda tampil) |
| Crash Library (NPE `rvLibrary`; macet di "Memuat…") | Diperbaiki (revisi 5); perlu uji ulang di perangkat |
| UI detail World (dialog polos + teks "Placeholder") | Diganti lembar detail bertema (revisi 5) |
| APK tidak bisa menimpa versi lama (tanda tangan debug berubah tiap run CI) | Keystore debug tetap (revisi 5); **uninstall sekali** saat pemasangan pertama |
| Lint (revisi 4: 5 error; run #4) | **0 error, 751 warning** (tidak ada yang menyebabkan crash; triase di handoff) |
| Pelapor crash debug (dialog "Salin" saat aplikasi dibuka setelah crash) | Ditambahkan (khusus build debug) |
| Bug runtime `ivPin` (editor catatan crash) | Diperbaiki |
| CI GitHub Actions (build + unit test + lint + APK) | M0 run #4 sukses penuh (riwayat); **M1 menunggu run pada branch `engineering/...`** setelah push |
| Gradle Wrapper resmi | Dibuat lewat workflow sekali jalan (lihat di bawah); JAR belum ada di repo |
| Room schema v1 + DAO/repository + DataStore Music + tes | **Ada (M1)**; wiring UI/layar Music, Auth, Drive, Import/Export, editor permanen belum — milestone berikutnya |

## Cara build

### 1) GitHub Actions — jalur utama
1. Push isi repo ini ke GitHub. **Root repository = folder ini** (`settings.gradle.kts`, `app/`, `.github/` di root).
2. Sekali saja: tab **Actions → "Generate Gradle Wrapper (sekali saja)" → Run workflow**.
   Ini membuat dan meng-commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` (Gradle 8.7 resmi).
   Jika dilewati, CI tetap jalan memakai Gradle 8.7 dari `setup-gradle` dan menampilkan peringatan.
3. Jalankan **"Android CI — Build APK"** (otomatis saat push ke `main`/`master`, atau manual lewat *Run workflow*).
4. Ambil APK: halaman run → **Artifacts → `novera-debug-apk`**.
   Jika merah: artifact **`novera-reports`** berisi `build.log`, `lint.log`, dan laporan HTML;
   ringkasan error juga tampil di halaman ringkasan run.

### 2) Android Studio
`File → Open` → pilih folder ini → tunggu sync (AGP 8.5.2, Gradle 8.7, JDK 17) → Run pada perangkat/emulator Android 7.0+.

### 3) Termux (catatan jujur)
Termux cocok untuk edit, `git`, dan pemeriksaan statis (di bawah). **Build APK lokal di Termux tidak dijamin**:
AGP memakai binary `aapt2` x86_64 dari Maven yang tidak berjalan di Termux ARM; perlu `aapt2` versi ARM
lewat `-Pandroid.aapt2FromMavenOverride=<path>` dan SDK Android sendiri. Jalur ini tidak diuji. Gunakan GitHub Actions untuk build.

### Pemeriksaan statis (preflight)
```bash
python3 tools/static_audit.py .      # resource, atribut/enum/induk style ala AAPT2, import, id, tipe view, argumen
python3 tools/member_scan.py .       # anggota yang tidak ada pada model data (mis. Series.opened)
python3 tools/unresolved_scan.py .   # parameter konstruktor yang dipakai di metode, variabel tak dideklarasikan
python3 tools/check_room_safety.py . # BLOCKING: no destructive migration, exportSchema, allowBackup=false
python3 tools/check_ui_contract.py . # BLOCKING: FAB inline R6, 20 layar Music, batas wiring UI M1
```
Heuristik tanpa compiler; dijalankan otomatis (informatif) di awal CI. Setiap alat terbukti menangkap kesalahan
nyata pada ZIP M0 lama. **Bukan pengganti build Gradle** (tidak memeriksa tipe/overload/nullability secara penuh).

## Struktur repository (aktual)

```
.
├── .github/workflows/
│   ├── android-ci.yml                 # build + unit test + lint + unggah APK/log
│   ├── android-instrumented-tests.yml # manual: tes UI Espresso di emulator (API 33)
│   └── generate-gradle-wrapper.yml    # sekali jalan: buat & commit Gradle Wrapper resmi
├── app/
│   ├── build.gradle.kts  proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml    # 53 <activity>, 4 permission, allowBackup=false
│       │   ├── java/com/novera/app/   # 104 file Kotlin (14.802 baris)
│       │   │   ├── NoveraApp.kt       # tema DayNight, container DI lazy
│       │   │   ├── data/              # Models/MockData demo
│       │   │   │   ├── db/             # Room v1: entity, DAO, relation, migrations
│       │   │   │   ├── prefs/          # MusicSettingsRepository (DataStore)
│       │   │   │   ├── repository/     # Novel + Music user-data repository
│       │   │   │   └── di/             # AppContainer
│       │   │   ├── util/              # Ext, States, Dialogs, CoverArt, Music*
│       │   │   └── ui/                # adapters, auth, characters, discover, editor, main,
│       │   │                          # notes, series, settings, timeline, tools, world, music
│       │   └── res/                   # 98 layout, 145 drawable, menu, mipmap, color,
│       │                              # values, values-night, values-v28
│       ├── test/                      # 10 file tes JVM (51 tes; Room/DataStore via Robolectric)
│       └── androidTest/               # LibraryFlowTest (Espresso, manual)
├── docs/                              # PDF handoff, master prompt, SCREEN_MAP, DATA_MODEL, AUDIT_BASELINE
├── gradle/wrapper/gradle-wrapper.properties           # Gradle 8.7 (JAR dibuat workflow)
├── tools/                             # static_audit, member_scan, unresolved_scan, check_room_safety, check_ui_contract
├── build.gradle.kts  settings.gradle.kts  gradle.properties
└── ENGINEERING_HANDOFF.md  README.md  .gitignore
```

Komponen: **53 Activity** terdaftar di Manifest + **4 Fragment** (Home, Library, Planning, Settings)
+ 1 base class abstrak (`SimpleSettingsActivity`, induk 6 layar pengaturan).

## Dokumen acuan
- Desain/produk: [`docs/Novera_Design_Handoff.pdf`](docs/Novera_Design_Handoff.pdf) (spesifikasi layar A–AC, design system, user flow).
- Engineering: [`docs/Novera_Claude_Engineering_Master_Prompt.txt`](docs/Novera_Claude_Engineering_Master_Prompt.txt) (aturan, milestone 0–9, kriteria penerimaan).

## Konvensi yang berlaku
1. **Naskah pengguna adalah prioritas.** Tidak boleh ada penimpaan diam-diam, hapus berantai, atau migrasi destruktif.
2. **Status simpan jujur, 4 keadaan:** tersimpan lokal · menunggu sinkronisasi · tersinkron ke cloud · gagal/offline.
3. Warna/spasi hanya dari tokens (`values/colors.xml`, `values-night/colors.xml`, `dimens.xml`); jangan hard-code hex baru.
4. String UI baru wajib di `strings.xml`.
5. Hapus Arc/Season **tidak** menghapus Bab. Hapus karakter dari roster Volume **tidak** menghapus profil global.
6. Tindakan destruktif selalu lewat `Dialogs.confirm` dengan penjelasan dampak.
7. Jangan menyimpan kredensial/keystore di repo (lihat `.gitignore`).

## Fitur: nyata vs demo (per Milestone 0)

| Fitur | Keadaan |
|---|---|
| Semua layar UI, navigasi, tema, empty/loading/error/offline | Ada, berjalan pada data mock |
| Penyimpanan data, editor yang menyimpan permanen | **Demo** (memori; hilang saat proses berakhir) |
| Login email/Google, verifikasi, reset sandi | **Simulasi** (tombol hanya dialog) |
| Backup/restore Google Drive, sinkronisasi | **Simulasi** |
| Cover/portrait dari galeri, import/export file | **Simulasi** |
