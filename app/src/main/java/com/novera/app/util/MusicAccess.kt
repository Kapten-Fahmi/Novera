package com.novera.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.novera.app.data.MusicAlbum
import com.novera.app.data.MusicArtist
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicFolder
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack

/**
 * AKSES MUSIK NYATA (tahap engineering r1.4): menggantikan simulasi demo pada
 * MusicPermissionActivity / MusicSheets.scanSheet dengan izin runtime Android yang
 * sesungguhnya + pemindaian MediaStore.Audio.
 *
 * Format yang terdeteksi: semua audio yang dikenal Android di perangkat — MP3, FLAC,
 * WAV, OGG, M4A/AAC, OPUS, dan lainnya (MediaStore tidak dibatasi ekstensi tertentu;
 * ringtone/notifikasi/voice note tersaring lewat IS_MUSIC + durasi minimal 30 detik).
 *
 * Prinsip jujur (handoff §11): tidak ada daftar/angka palsu — hasil pemindaian
 * MENGGANTIKAN data demo; bila hasil kosong, Hub menampilkan EMPTY_LIBRARY. Konten
 * demo tetap bisa dimuat eksplisit lewat applyDemoData() untuk peninjau tanpa file.
 */
object MusicAccess {

    private val main = Handler(Looper.getMainLooper())

    @Volatile private var generation = 0
    @Volatile private var scanning = false

    /** Benar bila ada pemindaian yang sedang berjalan (penjaga antre dobel). */
    val isScanning: Boolean get() = scanning

    /** Permission runtime sesuai API level: 33+ READ_MEDIA_AUDIO, 32- storage lama. */
    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasAccess(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, requiredPermission()) ==
            PackageManager.PERMISSION_GRANTED

    /** Buka halaman detail aplikasi (cara memberi izin setelah ditolak/permanen). */
    fun openAppSettings(activity: android.app.Activity) {
        activity.startActivity(Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", activity.packageName, null)))
    }

    /** Batalkan penerapan hasil pemindaian yang berjalan (query OS tidak dihentikan). */
    fun cancelScan() {
        generation += 1
        scanning = false
        MusicFlags.scan = MusicFlags.Scan.IDLE
    }

    /**
     * Pindai nyata di thread latar; hasil diterapkan di thread utama lalu callback.
     * updateFlags=false untuk penyegaran senyap (keadaan scan UI tidak berubah).
     * onDone menerima jumlah lagu yang ditemukan.
     */
    fun scanAsync(context: Context, updateFlags: Boolean = true,
                  onDone: (Int) -> Unit, onFail: () -> Unit) {
        if (scanning) return
        scanning = true
        if (updateFlags) MusicFlags.scan = MusicFlags.Scan.RUNNING
        val gen = ++generation
        Thread {
            val data = try { queryDeviceAudio(context.applicationContext) } catch (t: Throwable) { null }
            main.post {
                if (gen != generation) return@post   // dibatalkan lewat cancelScan()
                scanning = false
                if (data == null) {
                    if (updateFlags) MusicFlags.scan = MusicFlags.Scan.FAILED
                    onFail()
                } else {
                    apply(data)
                    if (updateFlags) MusicFlags.scan = MusicFlags.Scan.DONE
                    onDone(data.tracks.size)
                }
            }
        }.start()
    }

    /** Muat konten demo eksplisit — untuk peninjau yang tidak punya file audio. */
    fun applyDemoData() {
        generation += 1
        scanning = false
        MusicMockData.loadDemoData()
        MusicFlags.demoContent = true
        MusicFlags.permission = MusicFlags.Permission.GRANTED
        MusicFlags.scan = MusicFlags.Scan.DONE
    }

    // ---------- struktur hasil pindai ----------
    private class ScannedData(
        val tracks: List<MusicTrack>, val albums: List<MusicAlbum>,
        val artists: List<MusicArtist>, val folders: List<MusicFolder>)

    /** Durasi minimal (ms) — menyaring ringtone, notifikasi, dan rekaman pendek. */
    private const val MIN_DURATION_MS = 30_000

    private fun queryDeviceAudio(ctx: Context): ScannedData {
        // catatan: kolom DATA (path penuh) ikut diambil untuk engine playback r1.5
        val proj = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED)
        val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
            "${MediaStore.Audio.Media.DURATION} >= $MIN_DURATION_MS"

        data class Row(val mediaId: String, val title: String, val missing: Boolean,
                       val artistId: String, val artistName: String,
                       val albumId: String, val albumName: String,
                       val folderId: String, val folderName: String, val folderPath: String,
                       val durationSec: Int, val path: String)

        val rows = mutableListOf<Row>()
        ctx.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, sel, null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iArtistId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iData = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            while (c.moveToNext()) {
                val rawTitle = c.getString(iTitle) ?: ""
                val rawArtist = c.getString(iArtist) ?: ""
                val rawAlbum = c.getString(iAlbum) ?: ""
                val path = c.getString(iData) ?: ""
                val fileName = path.substringAfterLast('/')
                // Artis/album tak dikenal (sering pada FLAC hasil rekaman sendiri)
                val unknownArtist = rawArtist.isBlank() || rawArtist == "<unknown>"
                val artistName = if (unknownArtist) "Artis tidak diketahui" else rawArtist
                val artistId = if (unknownArtist) "mar0" else "mar" + c.getLong(iArtistId)
                val albumName = rawAlbum.ifBlank { "Album tidak diketahui" }
                val albumId = if (rawAlbum.isBlank()) "mal0" else "mal" + c.getLong(iAlbumId)
                val parent = path.substringBeforeLast('/')
                val folderName = parent.substringAfterLast('/')
                    .ifBlank { "Penyimpanan" }
                val folderId = "mf" + (parent.hashCode().toLong() and 0x7fffffffL)
                // Judul kosong atau sekadar nama file → metadata hilang (ditandai jujur)
                val missing = rawTitle.isBlank() ||
                    rawTitle.equals(fileName.substringBeforeLast('.'), ignoreCase = true)
                val title = rawTitle.ifBlank { MusicLogic.titleFromFile(fileName) }
                rows.add(Row(c.getString(iId), title, missing, artistId, artistName,
                    albumId, albumName, folderId, folderName, parent,
                    (c.getLong(iDur) / 1000L).toInt(), path))
            }
        }

        // addedOrder: makin besar = makin baru (urutan DATE_ADDED DESC; konvensi demo)
        val total = rows.size
        val tracks = rows.mapIndexed { i, r ->
            MusicTrack(id = "ms" + r.mediaId, title = r.title, artistId = r.artistId,
                albumId = r.albumId, folderId = r.folderId, durationSec = r.durationSec,
                tag = "Lainnya", addedOrder = total - i, favorite = false,
                missingMeta = r.missing, path = r.path)
        }

        val artists = LinkedHashMap<String, MusicArtist>()
        val albums = LinkedHashMap<String, MusicAlbum>()
        val folders = LinkedHashMap<String, MusicFolder>()
        for (r in rows) {
            artists.getOrPut(r.artistId) { MusicArtist(r.artistId, r.artistName) }
            albums.getOrPut(r.albumId) { MusicAlbum(r.albumId, r.albumName, r.artistId, "") }
            folders.getOrPut(r.folderId) { MusicFolder(r.folderId, r.folderName, r.folderPath) }
        }

        return ScannedData(tracks, albums.values.toList(),
            artists.values.toList(), folders.values.toList())
    }

    /** Ganti isi perpustakaan dengan hasil pemindaian (thread utama). */
    private fun apply(data: ScannedData) {
        MusicMockData.tracks.clear()
        MusicMockData.tracks.addAll(data.tracks)
        MusicMockData.albums.clear()
        MusicMockData.albums.addAll(data.albums)
        MusicMockData.artists.clear()
        MusicMockData.artists.addAll(data.artists)
        MusicMockData.folders.clear()
        MusicMockData.folders.addAll(data.folders)
        // Playlist demo merujuk id demo (mt*) — setelah pindai nyata, kosongkan (jujur).
        MusicMockData.playlists.clear()
        // Belum ada pemutaran riil: riwayat "Terakhir diputar" dikosongkan.
        MusicMockData.recentOrder.clear()
        MusicMockData.lastWritingTrackId = null
        MusicMockData.lastWritingPlaylistId = null
        MusicMockData.defaultWritingPlaylistId = null
        MusicFlags.demoContent = false
        // Scan nyata berhasil: simulasi "gagal pindai" dari saklar demo dimatikan agar
        // Hub tidak memalsukan keadaan gagal di atas data asli (pelajaran r1.4).
        MusicFlags.demoFailScan = false
    }
}
