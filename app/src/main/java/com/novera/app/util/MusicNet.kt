package com.novera.app.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.widget.ImageView
import com.novera.app.data.MusicTrack
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * MusicNet (r1.8) — "Musik Internet": cari & dengarkan lagu dari internet TANPA API KEY.
 *
 * Dua API publik gratis (jujur soal batasannya, tanpa kredensial):
 * - iTunes Search API: metadata + artwork + previewUrl — potongan RESMI 30 detik dari
 *   Apple untuk preview. Streaming & unduhan memakai preview ini (±500 KB/lagu, hemat kuota).
 * - LRCLIB (lrclib.net): lirik sinkron format LRC komunitas — langsung cocok dengan
 *   parser MusicLyrics, jadi bar dinamis & layar Lirik otomatis sinkron juga untuk
 *   lagu internet.
 *
 * Pola teknis (mengikuti MusicLyrics/MusicCover):
 * - Semua jaringan di background thread (executor tunggal + thread daemon untuk artwork);
 *   callback selalu kembali di thread utama.
 * - Cache: artwork di memori (LruCache); lirik di memori + file cacheDir/netlyrics
 *   (pencarian lirik tidak diulang antar sesi — hemat kuota).
 * - Unduhan (tombol di layar Musik Internet) menulis ke Music/Novera via MediaStore
 *   (API 29+) atau folder Music publik + MediaScanner (API 24-28) — masuk perpustakaan.
 * - HTTPS saja; tidak ada cleartext, tidak ada kredensial.
 */
object MusicNet {

    const val ID_PREFIX = "net:"
    const val FOLDER_NET = "net"
    private const val UA = "Novera/1.8 (Android; music preview client)"

    private val main = Handler(Looper.getMainLooper())
    private val exec = Executors.newSingleThreadExecutor()
    private val artMem = LruCache<String, Bitmap>(24)
    private val lock = Any()
    private val lyricMem = HashMap<String, MusicLyrics.Doc?>()  // nilai boleh null: hasil negatif juga di-cache

    private val POPULAR_TERMS = arrayOf("top hits", "pop hits", "viral hits")

    private var appContext: Context? = null

    /** Ikat konteks aplikasi (dipanggil NoveraApp.onCreate) — untuk cache lirik di disk. */
    fun bindContext(ctx: Context) {
        appContext = ctx.applicationContext
    }

    // ---------- pencarian & daftar populer ----------

    /** Cari lagu di katalog iTunes (async). cb(List) di thread utama; null = jaringan gagal. */
    fun search(q: String, cb: (List<MusicTrack>?) -> Unit) {
        val term = q.trim()
        if (term.isEmpty()) { main.post { cb(emptyList()) }; return }
        exec.execute {
            val url = "https://itunes.apple.com/search?term=" +
                URLEncoder.encode(term, "UTF-8") + "&entity=song&limit=30"
            val out = parseTracks(httpGet(url))
            main.post { cb(out) }
        }
    }

    /** Daftar lagu populer (async): chart RSS Apple → lookup preview; gagal → preset pencarian. */
    fun popular(cb: (List<MusicTrack>?) -> Unit) {
        exec.execute {
            var out = tryPopularViaRss()
            if (out.isNullOrEmpty()) out = fallbackPopular()
            main.post { cb(out.ifEmpty { null }) }
        }
    }

    private fun tryPopularViaRss(): List<MusicTrack>? {
        return try {
            val feed = httpGet("https://rss.applemarketingtools.com/api/v2/us/music/most-played/30/songs.json")
                ?: return null
            val results = JSONObject(feed).optJSONObject("feed")?.optJSONArray("results") ?: return null
            val ids = StringBuilder()
            for (i in 0 until minOf(results.length(), 30)) {
                val id = results.optJSONObject(i)?.optString("id", "") ?: ""
                if (id.isNotBlank()) {
                    if (ids.isNotEmpty()) ids.append(',')
                    ids.append(id)
                }
            }
            if (ids.isEmpty()) return null
            parseTracks(httpGet("https://itunes.apple.com/lookup?id=$ids&entity=song"))
        } catch (t: Throwable) { null }
    }

    private fun fallbackPopular(): List<MusicTrack> {
        val out = ArrayList<MusicTrack>()
        for (term in POPULAR_TERMS) {
            val url = "https://itunes.apple.com/search?term=" +
                URLEncoder.encode(term, "UTF-8") + "&entity=song&limit=10"
            parseTracks(httpGet(url))?.let { out.addAll(it) }
        }
        return out.distinctBy { it.id }
    }

    private fun parseTracks(raw: String?): List<MusicTrack>? {
        if (raw.isNullOrBlank()) return null
        return try {
            val arr = JSONObject(raw).optJSONArray("results") ?: return null
            val out = ArrayList<MusicTrack>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("wrapperType", "") == "track") netTrackFrom(o)?.let { out.add(it) }
            }
            out
        } catch (t: Throwable) { null }
    }

    private fun netTrackFrom(j: JSONObject): MusicTrack? {
        val url = j.optString("previewUrl", "")
        if (url.isBlank()) return null
        val fullSec = (j.optInt("trackTimeMillis", 30000) / 1000).coerceAtLeast(1)
        return MusicTrack(
            id = ID_PREFIX + j.optInt("trackId", j.optString("trackName", "x").hashCode()),
            title = j.optString("trackName", "Tanpa judul"),
            artistId = "na:" + j.optInt("artistId", 0),
            albumId = "al:" + j.optInt("collectionId", 0),
            folderId = FOLDER_NET,
            durationSec = fullSec,
            tag = "Internet",
            addedOrder = 0,
            path = null,
            streamUrl = url,
            netArtUrl = j.optString("artworkUrl100", "").replace("100x100bb", "300x300bb"),
            netArtist = j.optString("artistName", "Artis tidak diketahui"),
            netAlbum = j.optString("collectionName", "")
        )
    }

    // ---------- lirik sinkron (LRCLIB) ----------

    /** Lirik lagu internet (async, cache memori+disk). cb(Doc?) di thread utama. */
    fun lyrics(track: MusicTrack, cb: (MusicLyrics.Doc?) -> Unit) {
        synchronized(lock) { lyricMem[track.id] }?.let { d -> main.post { cb(d) }; return }
        exec.execute {
            val d = try { loadLyrics(track) } catch (t: Throwable) { null }
            synchronized(lock) { lyricMem[track.id] = d }
            main.post { cb(d) }
        }
    }

    private fun loadLyrics(track: MusicTrack): MusicLyrics.Doc? {
        val cache = lyricCacheFile(track)
        if (cache != null && cache.exists() && cache.length() > 0) {
            try { return MusicLyrics.parse(cache.readText()) } catch (t: Throwable) { /* refetch */ }
        }
        val artistEnc = URLEncoder.encode(track.netArtist ?: "", "UTF-8")
        val titleEnc = URLEncoder.encode(track.title, "UTF-8")
        val body = lyricsFromApi(artistEnc, titleEnc) ?: return null
        if (cache != null) try { cache.writeText(body) } catch (t: Throwable) { /* cache opsional */ }
        return try { MusicLyrics.parse(body) } catch (t: Throwable) { null }
    }

    /** /api/get (exact) dulu, lalu /api/search — utamakan syncedLyrics, fallback plain. */
    private fun lyricsFromApi(artistEnc: String, titleEnc: String): String? {
        httpGet("https://lrclib.net/api/get?artist_name=$artistEnc&track_name=$titleEnc")?.let {
            try {
                val o = JSONObject(it)
                val synced = o.optString("syncedLyrics", "")
                if (synced.isNotBlank()) return synced
                val plain = o.optString("plainLyrics", "")
                if (plain.isNotBlank()) return plain
            } catch (t: Throwable) { /* lanjut ke /search */ }
        }
        val arr = httpGet("https://lrclib.net/api/search?track_name=$titleEnc&artist_name=$artistEnc")
            ?: return null
        return try {
            val a = JSONArray(arr)
            var plainFallback: String? = null
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val synced = o.optString("syncedLyrics", "")
                if (synced.isNotBlank()) return synced
                val plain = o.optString("plainLyrics", "")
                if (plainFallback == null && plain.isNotBlank()) plainFallback = plain
            }
            plainFallback
        } catch (t: Throwable) { null }
    }

    private fun lyricCacheFile(t: MusicTrack): File? {
        val ctx = appContext ?: return null
        return try {
            val dir = File(ctx.cacheDir, "netlyrics")
            if (!dir.exists()) dir.mkdirs()
            File(dir, sanitize(t.id) + ".lrc")
        } catch (t: Throwable) { null }
    }

    // ---------- artwork ----------

    /** Bitmap artwork untuk cover besar (MusicCover/Now Playing). cb di thread utama. */
    fun fetchArt(t: MusicTrack, cb: (Bitmap?) -> Unit) {
        val url = t.netArtUrl ?: run { cb(null); return }
        loadArt(url, cb)
    }

    /** Langsung ke ImageView daftar (aman untuk item yang di-recycle — pakai tag URL). */
    fun art(t: MusicTrack?, iv: ImageView) {
        val url = t?.netArtUrl
        if (url.isNullOrBlank()) { iv.setImageBitmap(null); return }
        iv.tag = url
        artMem.get(url)?.let { bm -> iv.setImageBitmap(bm); return }
        iv.setImageBitmap(null)
        loadArt(url) { bm -> if (iv.tag == url) iv.setImageBitmap(bm) }
    }

    private fun loadArt(url: String, cb: (Bitmap?) -> Unit) {
        artMem.get(url)?.let { bm -> main.post { cb(bm) }; return }
        Thread {
            val bm = httpBitmap(url)
            if (bm != null) artMem.put(url, bm)
            main.post { cb(bm) }
        }.start()
    }

    // ---------- unduh ----------

    /** Unduh preview ke Music/Novera (masuk perpustakaan lokal). cb(ok, pesan) di thread utama. */
    fun download(ctx: Context, t: MusicTrack, cb: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        exec.execute {
            val res = try { downloadNow(app, t) } catch (e: Throwable) { false to ("Gagal: " + (e.message ?: e.javaClass.simpleName)) }
            main.post { cb(res.first, res.second) }
        }
    }

    private fun downloadNow(app: Context, t: MusicTrack): Pair<Boolean, String> {
        val url = t.streamUrl ?: return false to "Lagu ini tidak punya URL unduhan"
        val bytes = httpBytes(url) ?: return false to "Unduhan gagal — cek koneksi/kuota internet"
        val fileName = sanitize((t.netArtist ?: "Internet") + " - " + t.title) + ".m4a"
        if (Build.VERSION.SDK_INT >= 29) {
            val cv = ContentValues()
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            cv.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4")
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Novera")
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1)
            val uri = app.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv)
                ?: return false to "Gagal membuat berkas di penyimpanan"
            app.contentResolver.openOutputStream(uri)?.use { os -> os.write(bytes) }
                ?: return false to "Gagal menulis berkas"
            cv.clear()
            cv.put(MediaStore.MediaColumns.IS_PENDING, 0)
            app.contentResolver.update(uri, cv, null, null)
            return true to "Tersimpan di Music/Novera: $fileName"
        }
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Novera")
        if (!dir.exists()) dir.mkdirs()
        val f = File(dir, fileName)
        FileOutputStream(f).use { it.write(bytes) }
        MediaScannerConnection.scanFile(app, arrayOf(f.absolutePath), arrayOf("audio/mp4"), null)
        return true to "Tersimpan: Music/Novera/$fileName"
    }

    // ---------- util ----------

    private fun httpGet(urlStr: String): String? {
        var c: HttpURLConnection? = null
        return try {
            c = URL(urlStr).openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", UA)
            if (c.responseCode / 100 != 2) null
            else c.inputStream.bufferedReader(Charsets.UTF_8).use { r -> r.readText() }
        } catch (t: Throwable) { null } finally {
            c?.disconnect()
        }
    }

    private fun httpBitmap(urlStr: String): Bitmap? {
        var c: HttpURLConnection? = null
        return try {
            c = URL(urlStr).openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", UA)
            if (c.responseCode / 100 != 2) null else BitmapFactory.decodeStream(c.inputStream)
        } catch (t: Throwable) { null } finally {
            c?.disconnect()
        }
    }

    private fun httpBytes(urlStr: String): ByteArray? {
        var c: HttpURLConnection? = null
        return try {
            c = URL(urlStr).openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 30000
            c.setRequestProperty("User-Agent", UA)
            if (c.responseCode / 100 != 2) null else c.inputStream.readBytes()
        } catch (t: Throwable) { null } finally {
            c?.disconnect()
        }
    }

    private fun sanitize(s: String) = s.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
}
