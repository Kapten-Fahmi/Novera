package com.novera.app.update

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Pengunduh APK pembaruan dengan progres dan pembatalan, lalu pemasangan
 * melalui installer sistem (APK dibagikan via FileProvider dari cache privat).
 */
class UpdateDownloader(private val listener: Listener) {

    /** Callback unduhan — semua metode dipanggil di main thread. */
    interface Listener {
        fun onProgress(doneBytes: Long, totalBytes: Long, percent: Int)
        fun onDone(file: File)
        fun onError(message: String)
    }

    @Volatile private var cancelled = false
    @Volatile private var conn: HttpURLConnection? = null
    private val pool = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** Batalkan unduhan yang sedang berjalan (aman dipanggil kapan pun). */
    fun cancel() {
        cancelled = true
        try {
            conn?.disconnect()
        } catch (e: Exception) {
            // pembatalan — biarkan senyap
        }
    }

    /** Unduh APK ke cacheDir/update/ di thread latar. */
    fun download(context: Context, info: UpdateInfo) {
        val app = context.applicationContext
        cancelled = false
        pool.execute {
            if (cancelled) return@execute
            val result = runCatching { perform(app, info) }
            result.fold(
                onSuccess = { f ->
                    if (!cancelled) main.post { listener.onDone(f) }
                },
                onFailure = { e ->
                    if (!cancelled) {
                        val msg = e.message ?: "Kesalahan jaringan tidak diketahui"
                        main.post { listener.onError(msg) }
                    }
                }
            )
        }
    }

    /** Blokir: unduh berkas APK; melempar Exception bila gagal. */
    private fun perform(app: Context, info: UpdateInfo): File {
        val dir = File(app.cacheDir, "update")
        if (!dir.exists()) dir.mkdirs()
        val out = File(dir, "Novera-v" + info.versionName + ".apk")
        if (out.exists()) out.delete()

        val c = URL(info.apkUrl).openConnection() as HttpURLConnection
        conn = c
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "Novera-UpdateChecker")
            c.connect()
            val total = if (c.contentLength > 0) c.contentLength.toLong() else info.apkSizeBytes
            var done = 0L
            var lastPercent = -1
            c.inputStream.use { input ->
                FileOutputStream(out).use { fos ->
                    val buf = ByteArray(8192)
                    while (true) {
                        if (cancelled) return out
                        val r = input.read(buf)
                        if (r < 0) break
                        fos.write(buf, 0, r)
                        done += r
                        if (total > 0) {
                            val p = ((done * 100) / total).toInt().coerceIn(0, 100)
                            if (p != lastPercent) {
                                lastPercent = p
                                main.post {
                                    if (!cancelled) listener.onProgress(done, total, p)
                                }
                            }
                        }
                    }
                }
            }
            if (cancelled) return out
            if (out.length() == 0L) throw IOException("Berkas unduhan kosong")
            return out
        } finally {
            c.disconnect()
        }
    }

    companion object {
        /**
         * Buka installer sistem untuk [apk]. Di Android 8+ pengguna melihat alur
         * "instal aplikasi tidak dikenal" karena izin REQUEST_INSTALL_PACKAGES
         * sudah dideklarasikan di manifest.
         */
        fun install(context: Context, apk: File) {
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", apk
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    context.getString(com.novera.app.R.string.update_installer_missing),
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        /** Format "45.8 / 89.9 MB" untuk tampilan progres. */
        fun formatMb(doneBytes: Long, totalBytes: Long): String {
            val mb = 1_048_576.0
            return String.format(
                java.util.Locale.US, "%.1f / %.1f MB", doneBytes / mb, totalBytes / mb
            )
        }
    }
}
