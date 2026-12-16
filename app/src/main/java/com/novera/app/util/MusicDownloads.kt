package com.novera.app.util

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Penyimpanan unduhan Music (M4) — alur aman untuk API 24-28 dan API 29+.
 *
 * Aturan yang dikunci di sini:
 * 1. **Tidak memuat seluruh file ke RAM**: byte dialirkan langsung dari koneksi ke tujuan.
 * 2. **API 29+**: `MediaStore.Audio` dengan `IS_PENDING = 1` → isi file → `IS_PENDING = 0`.
 *    Bila gagal/batal, baris pending + file sementara DIHAPUS di blok `finally`.
 * 3. **API 24-28**: tulis ke folder publik `Music/Novera/...` hanya bila izin tulis ada,
 *    nama file disanitasi, lalu `MediaScannerConnection.scanFile` dipanggil.
 * 4. Hasil = **Content URI** (`content://media/...`) untuk API 29+, path file untuk 24-28.
 *    Pemanggil memakai URI itu langsung ke koleksi aktif — tidak perlu pindai manual.
 */
object MusicDownloads {

    /** Hasil penyimpanan: [uri] dipakai untuk memutar/memasukkan lagu ke library. */
    data class Saved(val uri: String, val displayName: String, val viaContentUri: Boolean)

    /** Sink MediaStore yang dapat diganti pada tes. */
    interface Sink {
        /** Buat baris pending; kembalikan URI atau null. */
        fun begin(displayName: String, mime: String, relativeDir: String, meta: Map<String, String>): Uri?
        fun openOutput(uri: Uri): OutputStream?
        fun publish(uri: Uri)
        /** Hapus baris pending + file sementara. Wajib dipanggil saat gagal. */
        fun abort(uri: Uri)
    }

    private class AndroidSink(private val app: Context) : Sink {
        override fun begin(displayName: String, mime: String, relativeDir: String, meta: Map<String, String>): Uri? {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                meta.forEach { (key, value) -> put(key, value) }
            }
            return app.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        }

        override fun openOutput(uri: Uri): OutputStream? = app.contentResolver.openOutputStream(uri)

        override fun publish(uri: Uri) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            app.contentResolver.update(uri, values, null, null)
        }

        override fun abort(uri: Uri) {
            runCatching { app.contentResolver.delete(uri, null, null) }
        }
    }

    /**
     * Unduh [url] ke `Music/<relativeDir>`. Byte dialirkan; tidak ada buffer seluruh file.
     * @return [Saved] bila berhasil, null bila gagal (tidak ada sisa file/baris pending).
     */
    fun saveStream(
        app: Context,
        url: String,
        displayName: String,
        mime: String,
        relativeDir: String,
        meta: Map<String, String> = emptyMap(),
        sink: Sink = AndroidSink(app),
        openConnection: (String) -> HttpURLConnection? = ::openHttp
    ): Saved? {
        val safeName = sanitizeFileName(displayName)
        if (Build.VERSION.SDK_INT >= 29) {
            val connection = openConnection(url) ?: return null
            val uri = sink.begin(safeName, mime, relativeDir, meta) ?: run {
                connection.disconnect(); return null
            }
            var completed = false
            try {
                connection.inputStream.use { input ->
                    (sink.openOutput(uri) ?: throw IOException("Tidak bisa membuka output MediaStore"))
                        .use { output -> copyStream(input, output) }
                }
                sink.publish(uri)
                completed = true
                return Saved(uri.toString(), safeName, true)
            } catch (t: Exception) {
                return null
            } finally {
                // Wajib: baris IS_PENDING=1 + file sementara tidak boleh tertinggal.
                if (!completed) sink.abort(uri)
                runCatching { connection.disconnect() }
            }
        }

        // API 24-28: folder publik + MediaScanner. Izin tulis dicek pemanggil.
        if (!hasWriteAccess(app)) return null
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), relativeDir)
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = File(dir, safeName)
        val connection = openConnection(url) ?: return null
        var completed = false
        try {
            connection.inputStream.use { input ->
                FileOutputStream(file).use { output -> copyStream(input, output) }
            }
            MediaScannerConnection.scanFile(app, arrayOf(file.absolutePath), arrayOf(mime), null)
            completed = true
            return Saved(Uri.fromFile(file).toString(), safeName, false)
        } catch (t: Exception) {
            return null
        } finally {
            if (!completed) runCatching { file.delete() }
            runCatching { connection.disconnect() }
        }
    }

    /**
     * Simpan BYTES yang sudah jadi (r1.12: hasil unduhan yang diberi tag ID3 di depan)
     * ke `Music/<relativeDir>`. Disiplin sama dengan [saveStream]: MediaStore IS_PENDING
     * di API 29+, folder publik + MediaScanner di API 24-28, abort saat gagal.
     * @return [Saved] bila berhasil, null bila gagal (tidak ada sisa file/baris pending).
     */
    fun saveBytes(
        app: Context,
        bytes: ByteArray,
        displayName: String,
        mime: String,
        relativeDir: String,
        meta: Map<String, String> = emptyMap(),
        sink: Sink = AndroidSink(app)
    ): Saved? {
        val safeName = sanitizeFileName(displayName)
        if (Build.VERSION.SDK_INT >= 29) {
            val uri = sink.begin(safeName, mime, relativeDir, meta) ?: return null
            var completed = false
            try {
                (sink.openOutput(uri) ?: throw IOException("Tidak bisa membuka output MediaStore"))
                    .use { output ->
                        output.write(bytes)
                        output.flush()
                    }
                sink.publish(uri)
                completed = true
                return Saved(uri.toString(), safeName, true)
            } catch (t: Exception) {
                return null
            } finally {
                if (!completed) sink.abort(uri)
            }
        }

        // API 24-28: folder publik + MediaScanner. Izin tulis dicek pemanggil.
        if (!hasWriteAccess(app)) return null
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), relativeDir)
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = File(dir, safeName)
        return try {
            FileOutputStream(file).use { it.write(bytes) }
            MediaScannerConnection.scanFile(app, arrayOf(file.absolutePath), arrayOf(mime), null)
            Saved(Uri.fromFile(file).toString(), safeName, false)
        } catch (t: Exception) {
            runCatching { file.delete() }
            null
        }
    }

    fun hasWriteAccess(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 29 || androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /**
     * Sanitasi nama berkas: buang pemisah path, urutan `..` (path traversal), dan
     * karakter kontrol. Nama tidak boleh diawali titik agar tidak jadi berkas tersembunyi.
     */
    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .replace("..", "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimStart('.')
            .trimEnd('.')
        val base = cleaned.ifBlank { "Novera" }
        return if (base.length > 120) base.substring(0, 120) else base
    }

    private fun copyStream(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            // Batas ukuran (audit keamanan): unduhan tak dikenal tidak boleh mengisi disk.
            if (total > MAX_DOWNLOAD_BYTES) throw IOException("Unduhan melebihi batas ukuran")
            output.write(buffer, 0, read)
        }
        output.flush()
    }

    /** Hanya HTTPS. Skema lain ditolak sebelum koneksi dibuka. */
    private fun openHttp(url: String): HttpURLConnection? {
        val parsed = try { URL(url) } catch (t: Exception) { return null }
        if (!parsed.protocol.equals("https", ignoreCase = true)) return null
        return try {
            (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
        } catch (t: Exception) { null }
    }

    /** Batas ukuran satu unduhan (200 MB). */
    private const val MAX_DOWNLOAD_BYTES = 200L * 1024L * 1024L
}
