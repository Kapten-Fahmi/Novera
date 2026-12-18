package com.novera.app.update

import android.os.Handler
import android.os.Looper
import com.novera.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Hasil cek pembaruan: versi terbaru + URL aset APK di GitHub Releases. */
data class UpdateInfo(
    val versionName: String,
    val apkUrl: String,
    val apkSizeBytes: Long
)

/**
 * Pembaruan otomatis — membaca daftar rilis publik repo Novera di GitHub API.
 *
 * Aturan pemilihan rilis:
 * - Rilis draf dan prarilis (mis. v0.9.5 yang hanya berisi aset video splash)
 *   diabaikan, sehingga hanya rilis penuh (mis. v0.9.6) yang memicu dialog update.
 * - Rilis pertama yang sah dengan versi > versi terpasang dianggap "terbaru".
 *
 * Kegagalan jaringan atau respons tak terduga diperlakukan sebagai
 * "tidak ada pembaruan" (senyap) agar aplikasi tetap normal saat offline.
 */
object AppUpdate {

    /** URL API daftar rilis (publik, tanpa kredensial, HTTPS saja). */
    const val RELEASES_API =
        "https://api.github.com/repos/gorizont-sec/Novera/releases?per_page=10"

    private val pool = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** Callback hasil cek — [onResult] selalu dipanggil di main thread. */
    fun interface Listener {
        fun onResult(info: UpdateInfo?)
    }

    /** Cek versi terbaru di thread latar; hasil kembali ke main thread. */
    fun check(listener: Listener) {
        pool.execute {
            val info = try {
                fetchLatest()
            } catch (e: Exception) {
                null
            }
            main.post { listener.onResult(info) }
        }
    }

    /**
     * Blokir: ambil info pembaruan terbaru (JANGAN dipanggil di main thread).
     * Mengembalikan null bila tidak ada rilis penuh yang lebih baru dari terpasang.
     */
    fun fetchLatest(): UpdateInfo? {
        val conn = URL(RELEASES_API).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Novera-UpdateChecker")
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = latestFullRelease(body) ?: return null
            val tag = parseTag(release.optString("tag_name"))
            if (!isNewer(tag, BuildConfig.VERSION_NAME)) return null
            val apk = firstApkAsset(release) ?: return null
            val url = apk.optString("browser_download_url")
            if (url.isBlank()) return null
            return UpdateInfo(
                versionName = tag,
                apkUrl = url,
                apkSizeBytes = apk.optLong("size", 0L)
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Ambil rilis PENUH pertama (bukan draf, bukan prarilis) dari JSON daftar rilis. */
    fun latestFullRelease(body: String): JSONObject? {
        val arr = JSONArray(body)
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            if (r.optBoolean("draft", false)) continue
            if (r.optBoolean("prerelease", false)) continue
            return r
        }
        return null
    }

    /** Cari aset berkas APK pada rilis (nama berakhiran .apk, tak peka huruf besar). */
    fun firstApkAsset(release: JSONObject): JSONObject? {
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            if (a.optString("name").lowercase().endsWith(".apk")) return a
        }
        return null
    }

    /** "v0.9.6" → "0.9.6"; aman untuk tag tanpa prefiks. */
    fun parseTag(tag: String): String {
        val t = tag.trim()
        return if (t.startsWith("v") || t.startsWith("V")) t.substring(1) else t
    }

    /** Benar bila [candidate] lebih baru daripada [current] (bandingkan numerik per bagian). */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parseTag(candidate).split(".").map { it.toIntOrNull() ?: 0 }
        val b = parseTag(current).split(".").map { it.toIntOrNull() ?: 0 }
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
