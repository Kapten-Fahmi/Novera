# Novera v0.9.11 — Catatan Rilis

## Apa yang baru
- **Now Playing didesain ulang — cover BESAR selebar layar.** Artwork kini penuh,
  persegi dengan sudut membulat (menyesuaikan lebar perangkat), diikuti judul serif,
  bar waktu dengan **chip kualitas/sumber** (mis. `Audius · penuh`,
  `Apple · preview 30 dtk`, `Novera · lokal`), transport **pil kapsul** (prev / PLAY
  lebar emas / next), **bar volume** nyata (Stream Musik) dan bar ikon bawah
  (Lirik · Acak · Ulang · Antrean). Tema tetap khas Novera: krem + emas.
- **Menu titik tiga kini KAYA (12 aksi, 3 grup kartu, muncul dari bawah).**
  Unduh dari Internet · Ke Album · Ke Artis · Detail · **Bagikan lagu** (berkas lokal
  atau teks) · **Bagikan lirik** · Timer Tidur · Equalizer · Kecepatan dan nada ·
  **Bar dinamis ON/OFF** · **Sembunyikan/Tampilkan volume** · Lirik · Antrean ·
  **Buka di pemutar eksternal** · Pengaturan. Semua tombol lama tetap ada —
  hanya pindah ke menu yang lebih lengkap.
- **Layar baru "Repo Sumber".** Kartu katalog 12 ekstensi dengan chip filter
  **Semua / Metadata / Unduhan**, hitungan "N ekstensi", chip versi, dan pil status
  **Terinstal / Pasang / Segera**. Sumber yang dilepas benar-benar hilang dari pemilih
  sumber pencarian & sheet unduhan; dipasang lagi → kembali. Tombol tautan di kanan
  atas menyimpan URL repo kustom.
- **Sheet "Download Dari" dengan pilihan kualitas.** Mengetuk unduh pada lagu internet
  membuka sheet beranimasi dari bawah: chip sumber bertitik hijau
  (Audius · Internet Archive; Apple/Deezer meredup karena hanya preview 30 dtk) dan
  daftar **Pilih Kualitas**: MP3 320 kbps (Audius) atau FLAC Hi-Res 24-bit /
  FLAC Lossless / MP3 VBR (Internet Archive) — kualitas yang benar-benar tersimpan
  selalu disebut di pesan hasil (jujur bila fallback terjadi).
- **Provider baru: Internet Archive (legal, tanpa API key).** Pencarian `mediatype:audio`
  → berkas FLAC/MP3 lagu penuh, durasi dicocokkan dengan lagu sumber, unduhan mengalir
  ke Music/Novera + sidecar sampul di Pictures/Novera + otomatis masuk perpustakaan.

## Dipertahankan (tidak dihapus)
- **Fitur Dynamic Bar tetap utuh** — overlay lirik berjalan global tak berubah; saklar
  ON/OFF kini ada di menu titik tiga (dan di Pengaturan Music seperti sebelumnya).
- Seluruh alur unduhan lama (MusicNet: Audius penuh + tag ID3 sampul & lirik) tetap
  dipakai; sheet baru hanya menjadi depannya.

## Perbaikan kecil
- Tombol unduh di Musik Internet kini aktif untuk semua lagu internet (sumber & kualitas
  dipilih di sheet), bukan hanya lagu Audius.
- 17 tes unit baru (total 179 tes JVM, 28 berkas tes): katalog Repo, filter chip,
  opsi kualitas per sumber, query/durasi/format/pemilihan berkas/URL/sanitasi/parsing
  metadata Internet Archive.

## Catatan instalasi
1. **Update otomatis:** buka Novera (v0.9.10) → dialog "Update Tersedia" menampilkan
   catatan ini → Unduh → Pasang.
2. Bila perlu manual: unduh `Novera-v0.9.11.apk` dari aset release ini.
3. Butuh Android 7.0 (API 24) atau lebih baru; APK bertanda tangan keystore debug tetap
   sehingga bisa dipasang di atas v0.9.10 tanpa uninstall.
4. Masih build **demo**: login, Google Drive, dan import/export berkas masih simulasi;
   sumber Repo bertanda "Segera" memang belum punya backend (jujur di UI).

**Verifikasi build:** 179 tes JVM hijau (2 berkas tes baru: `MusicRepoTest`,
`MusicArchiveTest`), lint 0 error, 5 audit statis `tools/` LULUS; rilis otomatis
`release.yml` menerbitkan APK ke GitHub Release ini.
