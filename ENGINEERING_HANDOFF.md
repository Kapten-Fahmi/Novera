# ENGINEERING_HANDOFF — Novera

Dokumen kerja engineering. Diperbarui setiap milestone. Acuan: `docs/Novera_Claude_Engineering_Master_Prompt.txt`
dan `docs/Novera_Design_Handoff.pdf`. Terakhir diperbarui: **8 Desember 2026 — Milestone 0**.

## 1. Status milestone

| M | Nama | Status |
|---|---|---|
| 0 | Repository audit & baseline build | **Selesai secara statis. Build Gradle BELUM diverifikasi** (lihat bagian 2 dan 6) |
| 1 | Data foundation (Room, repository, UUID, model Season/Arc) | Belum dimulai |
| 2 | Navigasi first-run + Auth + Consent | Belum dimulai |
| 3 | CRUD Series/Volume/Season/Arc/Bab | Belum dimulai |
| 4 | Editor: penyimpanan nyata + rich text | Belum dimulai |
| 5 | Karakter, World, Timeline, Notes, Search | Belum dimulai |
| 6 | Cover/portrait/file storage | Belum dimulai |
| 7 | Backup & restore Google Drive | Belum dimulai |
| 8 | Import / Export | Belum dimulai |
| 9 | QA akhir, performa, dokumentasi, rilis | Belum dimulai |

## 2. Apa yang diverifikasi dan apa yang TIDAK (Milestone 0)

Sandbox pengerjaan **tidak memiliki** Gradle, Kotlin compiler, Android SDK, maupun akses internet.

**Dijalankan:**
- `tools/static_audit.py` pada source akhir: XML well-formed (semua `.xml`), semua `R.*` / `@resource` / `?attr`
  terselesaikan, import Kotlin yang hilang, `R.id` vs layout yang di-inflate, tipe `findViewById<T>` vs tag XML,
  custom view & class Manifest, kurung seimbang, anggota objek proyek (`Dialogs.x`, `States.x`, `Ext.x`, …),
  jumlah/nama argumen pemanggilan fungsi proyek. Hasil akhir: **0 blocker**.
- Pemeriksaan ad-hoc 56 pemanggilan konstruktor `data class` (jumlah argumen + tipe literal): 0 masalah.
- Inventaris atribut/tag XML dan `styles.xml` (nama atribut & parent) diperiksa manual.
- Sintaks YAML kedua workflow divalidasi.

**TIDAK dijalankan (jangan dianggap lulus):** kompilasi Kotlin, AAPT2, `lintDebug`, unit test, build APK,
uji emulator/perangkat. Pemeriksaan statis bersifat heuristik dan tidak mendeteksi tipe/overload/nullability.

## 3. Temuan audit

| ID | Temuan | Hasil verifikasi | Status |
|---|---|---|---|
| E1 | Import hilang pada 6 file (7 simbol) | Semua benar | **Diperbaiki** |
| E1+ | `States.kt` memakai `Context` tanpa import | **Temuan baru** (tidak ada di daftar awal) | **Diperbaiki** |
| baru | `NoteEditActivity` mencari `R.id.ivPin` yang hanya ada di `item_note.xml` → NPE saat membuka editor catatan | Benar, bug runtime | **Diperbaiki** (`btnPin`) |
| baru | Parent `Widget.AppCompat.LinearLayout` & `Widget.AppCompat.TextView` pada `Widget.Novera.Row` / `.Chip` tak dapat diverifikasi tanpa SDK | Tindakan pencegahan | `parent=""` (tampilan tidak berubah) |
| E2 | Splash selalu ke Onboarding; Onboarding set `Flags.loggedIn=true` lalu ke Main | Benar (`SplashActivity:19`, `OnboardingActivity:53-55`) | Milestone 2 |
| E3 | Editor memakai `MockData`, autosave `postDelayed`, simpan via `toString()` | Benar (`EditorActivity:37,71,77`) | Milestone 4 |
| E4 | Cover/portrait = integer varian; unggah = dialog simulasi | Benar | Milestone 6 |
| E5 | ID `"s"+(size+1)` dst. di 8 lokasi; relasi `List<String>`/`Pair` | Benar | Milestone 1 |
| E6 | Wrapper tak lengkap; proyek terbungkus `NoveraAndroid/`; README merujuk DOCX; angka activity salah | Benar | **Sebagian**: root diratakan, workflow & README diperbarui, wrapper via workflow (lihat 4) |
| E7 | TOC PDF berulang / nomor halaman usang | Dicatat | Tidak diubah (sumber DOCX tidak tersedia) |
| model | `Arc.seasonId` wajib (non-null) padahal `Volume.useSeason` membuat Season opsional | Benar (`Models.kt`) | Milestone 1 |

Catatan lain (ditunda, tidak memblokir):
- 11 warna hex hard-coded: `#F2E8CF` (4 layout + `CoverArt.kt`) dan 6 nilai tema kertas editor di `EditorActivity` → jadikan token (M3/M4).
- ±198 `android:text` literal di layout dan banyak literal di Kotlin → `strings.xml` (aturan #11, lokalisasi EN).
- `android:allowBackup="true"`: putuskan di Milestone 7 (Auto Backup vs format `.novera` sendiri).
- `NoteEditActivity`: status pin tidak ditulis ulang ke model setelah dibuat (perilaku demo) → Milestone 5.
- Angka activity di README/PDF lama (29) tidak akurat; aktual: **33 Activity + 4 Fragment**.

## 4. Keputusan arsitektur (Milestone 0)

- **Root repository = isi `NoveraAndroid/`.** Workflow tanpa `working-directory`; path APK `app/build/outputs/apk/debug/*.apk`.
- **Gradle Wrapper tidak ditulis tangan.** JAR biner tidak dapat dibuat tanpa internet, dan skrip tiruan bukan wrapper resmi.
  Solusi: workflow `generate-gradle-wrapper.yml` (sekali jalan) membuat wrapper resmi 8.7 di folder sementara lalu meng-commit-nya.
  `android-ci.yml` memakai `./gradlew` bila lengkap, selain itu jatuh ke Gradle 8.7 dari `setup-gradle` dengan peringatan eksplisit.
- **CI:** JDK 17 · SDK platform 34 / build-tools 34.0.0 · `clean testDebugUnitTest assembleDebug --continue` → unggah APK (selalu) → `lintDebug` → unggah log/laporan (selalu).
  `--continue` dan urutan ini agar APK tetap tersedia untuk diuji tanpa menyamarkan kegagalan (job tetap merah). Log lengkap + ringkasan error ditampilkan bila gagal.
- **Tidak diubah:** `applicationId`, `compileSdk/targetSdk 34`, `minSdk 24`, `versionCode 1`, `versionName 0.9.0-demo`, AGP 8.5.2, Kotlin 1.9.24, semua layout/drawable/tokens.
- **Dependensi:** tidak ada dependensi runtime baru. Ditambah `testImplementation junit:junit:4.13.2`.
- **Tests:** `ExtTest` (logika murni: `statusLabel`, `initials`, `chapterLabel`) sebagai smoke test jalur unit-test.
- **`tools/static_audit.py`** dipertahankan di repo sebagai preflight (tidak menjadi gerbang CI karena heuristik).

## 5. Tindakan manual pemilik proyek

1. Push repo ke GitHub dengan isi folder ini sebagai root.
2. Jalankan workflow **Generate Gradle Wrapper (sekali saja)**, lalu **Android CI — Build APK**.
3. Bila CI merah: unduh artifact `novera-reports` (atau salin ringkasan error di halaman run) dan kirim ke engineer.
   Isi hasil nyata ke tabel bagian 6.

Belum ada setup eksternal yang dibutuhkan pada Milestone 0. Firebase/Google Cloud OAuth (Milestone 2/7) dan
GitHub Secrets untuk signing rilis (Milestone 9) akan didokumentasikan saat milestone terkait.

## 6. Catatan hasil build nyata

| Tanggal | Commit | Hasil | Catatan |
|---|---|---|---|
| — | — | belum ada | CI pertama belum dijalankan; jangan dianggap lulus |

## 7. Inventaris (Milestone 0)

| Bagian | Isi |
|---|---|
| Kotlin (main) | 47 file, ±5,3 rb baris: root 1 · data 2 · util 4 · ui/adapters 2 · auth 4 · characters 3 · discover 1 · editor 1 · main 5 · notes 2 · series 8 · settings 9 · timeline 1 · tools 2 · world 2 |
| Resource | 54 layout · 120 drawable (77 ikon + 43 latar/bentuk) · 1 menu · 2 mipmap · 2 color selector · values (6) + values-night (2) |
| Manifest | 33 `<activity>`, 0 permission; hanya `SplashActivity` yang exported |
| Test | 1 file (`ExtTest`) |
| Dependensi | core-ktx 1.13.1 · appcompat 1.7.0 · material 1.12.0 · constraintlayout 2.1.4 · recyclerview 1.3.2 · (test) junit 4.13.2 |
