package com.novera.app.util

import android.Manifest
import android.content.ContentUris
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
import com.novera.app.data.repository.MusicTrackKeys
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Akses MediaStore nyata + rekonsiliasi hasil pindai (M3).
 *
 * Perbaikan reliabilitas dibanding r1.x:
 * 1. **Satu pemindaian fisik saja.** Peminta berikutnya menjadi *waiter* dan menerima hasil
 *    yang sama (onDone/onFail) — tidak ada callback yang dibuang diam-diam.
 * 2. **Executor terbatas** (`newSingleThreadExecutor`, thread daemon) — bukan `new Thread`
 *    liar per permintaan.
 * 3. Callback selalu di main thread; hasil diabaikan bila pemindaian dibatalkan.
 * 4. **Rekonsiliasi identitas stabil** (`media:<id>`): kunci yang hilang dari perangkat
 *    dicatat di [MusicAvailability] dan TIDAK menghapus playlist/favorit/riwayat/pengaturan.
 * 5. Setiap lagu membawa **Content URI** (`content://media/external/audio/media/<id>`);
 *    kolom DATA hanya cadangan, bukan sumber utama lagi.
 */
object MusicAccess {

    // Lazy: objek ini juga disentuh tes JVM yang tidak punya Looper utama.
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "novera-media-scan").apply { isDaemon = true }
    }

    private data class Waiter(val onDone: (Int) -> Unit, val onFail: () -> Unit)

    private val lock = Any()
    private val waiters = CopyOnWriteArrayList<Waiter>()

    @Volatile private var generation = 0
    @Volatile private var scanning = false

    /** Benar bila ada pemindaian yang sedang berjalan. */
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

    /** Batalkan penerapan hasil pemindaian (query OS tidak dihentikan). */
    fun cancelScan() {
        synchronized(lock) {
            generation += 1
            scanning = false
            waiters.clear()
        }
        MusicFlags.scan = MusicFlags.Scan.IDLE
    }

    /**
     * Pindai perpustakaan. Bila pemindaian sedang berjalan, permintaan ini MENUNGGU
     * (callback tetap dipanggil dengan hasil pemindaian yang sedang berjalan).
     */
    fun scanAsync(
        context: Context,
        updateFlags: Boolean = true,
        onDone: (Int) -> Unit,
        onFail: () -> Unit
    ) {
        val app = context.applicationContext
        val waiter = Waiter(onDone, onFail)
        val gen: Int
        synchronized(lock) {
            waiters += waiter
            if (scanning) {
                if (updateFlags) MusicFlags.scan = MusicFlags.Scan.RUNNING
                return
            }
            scanning = true
            gen = ++generation
        }
        if (updateFlags) MusicFlags.scan = MusicFlags.Scan.RUNNING
        executor.execute { runScan(app, gen, updateFlags) }
    }

    private fun runScan(app: Context, gen: Int, updateFlags: Boolean) {
        val data = try { queryDeviceAudio(app) } catch (t: Exception) { null }
        main.post { deliver(gen, data, updateFlags) }
    }

    private fun deliver(gen: Int, data: ScannedData?, updateFlags: Boolean) {
        val targets: List<Waiter>
        synchronized(lock) {
            if (gen != generation) return                    // dibatalkan
            targets = waiters.toList()
            waiters.clear()
            scanning = false
        }
        if (data == null) {
            if (updateFlags) MusicFlags.scan = MusicFlags.Scan.FAILED
            targets.forEach { it.onFail() }
            return
        }
        apply(data)
        if (updateFlags) MusicFlags.scan = MusicFlags.Scan.DONE
        targets.forEach { it.onDone(data.tracks.size) }
    }

    /** Muat konten demo eksplisit — untuk peninjau yang tidak punya file audio. */
    fun applyDemoData() {
        synchronized(lock) {
            generation += 1
            scanning = false
            waiters.clear()
        }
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

    /** Kunci perpustakaan stabil yang dipakai tabel user-data Music. */
    fun trackKeyOf(track: MusicTrack): String =
        if (track.id.startsWith("ms")) MusicTrackKeys.media(track.id.removePrefix("ms"))
        else track.id

    private fun queryDeviceAudio(ctx: Context): ScannedData {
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
                val unknownArtist = rawArtist.isBlank() || rawArtist == "<unknown>"
                val artistName = if (unknownArtist) "Artis tidak diketahui" else rawArtist
                val artistId = if (unknownArtist) "mar0" else "mar" + c.getLong(iArtistId)
                val albumName = rawAlbum.ifBlank { "Album tidak diketahui" }
                val albumId = if (rawAlbum.isBlank()) "mal0" else "mal" + c.getLong(iAlbumId)
                val parent = path.substringBeforeLast('/')
                val folderName = parent.substringAfterLast('/').ifBlank { "Penyimpanan" }
                val folderId = "mf" + (parent.hashCode().toLong() and 0x7fffffffL)
                val missing = rawTitle.isBlank() ||
                    rawTitle.equals(fileName.substringBeforeLast('.'), ignoreCase = true)
                val title = rawTitle.ifBlank { MusicLogic.titleFromFile(fileName) }
                rows.add(Row(c.getString(iId), title, missing, artistId, artistName,
                    albumId, albumName, folderId, folderName, parent,
                    (c.getLong(iDur) / 1000L).toInt(), path))
            }
        }

        val total = rows.size
        val tracks = rows.mapIndexed { i, r ->
            MusicTrack(
                id = "ms" + r.mediaId, title = r.title, artistId = r.artistId,
                albumId = r.albumId, folderId = r.folderId, durationSec = r.durationSec,
                tag = "Lainnya", addedOrder = total - i, favorite = false,
                missingMeta = r.missing, path = r.path,
                contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, r.mediaId.toLong()
                ).toString()
            )
        }

        val artists = LinkedHashMap<String, MusicArtist>()
        val albums = LinkedHashMap<String, MusicAlbum>()
        val folders = LinkedHashMap<String, MusicFolder>()
        for (r in rows) {
            artists.getOrPut(r.artistId) { MusicArtist(r.artistId, r.artistName) }
            albums.getOrPut(r.albumId) { MusicAlbum(r.albumId, r.albumName, r.artistId, "") }
            folders.getOrPut(r.folderId) { MusicFolder(r.folderId, r.folderName, r.folderPath) }
        }

        return ScannedData(tracks, albums.values.toList(), artists.values.toList(), folders.values.toList())
    }

    /** Ganti isi perpustakaan dengan hasil pemindaian (thread utama). */
    private fun apply(data: ScannedData) {
        val previous = MusicMockData.tracks.map { trackKeyOf(it) }.toSet()
        val current = data.tracks.map { trackKeyOf(it) }.toSet()

        MusicMockData.tracks.clear()
        MusicMockData.tracks.addAll(data.tracks)
        MusicMockData.albums.clear()
        MusicMockData.albums.addAll(data.albums)
        MusicMockData.artists.clear()
        MusicMockData.artists.addAll(data.artists)
        MusicMockData.folders.clear()
        MusicMockData.folders.addAll(data.folders)
        MusicMockData.recentOrder.retainAll(data.tracks.map { it.id }.toSet())

        MusicFlags.demoContent = false
        MusicFlags.demoFailScan = false

        // Rekonsiliasi: hanya penanda. Playlist/favorit/riwayat/pengaturan TIDAK dihapus.
        if (previous.isNotEmpty()) MusicAvailability.reconcile(previous, current)
    }
}
