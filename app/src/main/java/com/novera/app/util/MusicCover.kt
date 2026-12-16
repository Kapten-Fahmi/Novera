package com.novera.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.Executors
import com.novera.app.data.MusicTrack

/**
 * MusicCover — cover art ASLI dari file audio, tanpa jaringan.
 *
 * M5 (memory safety):
 * - cache memori berbasis BYTE ([ByteLruCache], anggaran 24 MB), bukan jumlah item —
 *   bitmap besar tidak lagi bisa menghabiskan heap hanya karena "24 item";
 * - decode memakai `inSampleSize` yang dihitung dari ukuran target tampilan (default 512 px),
 *   jadi bitmap di memori tidak lebih besar dari yang bisa ditampilkan;
 * - [trimMemory] dipanggil `ComponentCallbacks2` di `NoveraApp` saat memori menipis;
 * - hasil async hanya diterapkan bila view masih terikat ke track yang sama (`coverKey`) —
 *   RecyclerView yang me-recycle baris tidak menampilkan cover lagu lain.
 */
object MusicCover {

    /** Anggaran cache memori artwork (byte). Konservatif untuk perangkat 2 GB. */
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024

    /** Ukuran sisi target decode; lebih besar dari ini tidak berguna untuk layar ponsel. */
    const val DEFAULT_TARGET_PX = 512

    private val main = Handler(Looper.getMainLooper())
    private val exec = Executors.newSingleThreadExecutor { r ->
        Thread(r, "novera-cover").apply { isDaemon = true }
    }
    private val mem = ByteLruCache<String, Bitmap>(MAX_CACHE_BYTES) { it.byteCount }
    private val inFlight = HashSet<String>()
    private var appContext: Context? = null

    fun bindContext(ctx: Context) {
        appContext = ctx.applicationContext
    }

    /** Ikat cover track ke view MusicArt; fallback gradien tetap tampil sampai bitmap siap. */
    fun bind(art: MusicArt, track: MusicTrack?, targetPx: Int = DEFAULT_TARGET_PX) {
        if (track == null) { art.setCover(null); return }
        if (track.netArtUrl != null) {
            art.coverKey = track.id
            val hitNet = MusicNet.cachedArt(track)
            if (hitNet != null) { art.setCover(hitNet); return }
            art.setCover(null)
            MusicNet.fetchArt(track) { bm -> if (art.coverKey == track.id) art.setCover(bm) }
            return
        }
        if (track.path.isNullOrBlank() && track.contentUri.isNullOrBlank()) {
            art.setCover(null); return
        }
        val key = track.id
        art.coverKey = key
        val hit = mem.get(key)
        if (hit != null) { art.setCover(hit); return }
        art.setCover(null)
        val fresh = synchronized(inFlight) { inFlight.add(key) }
        if (!fresh) return
        exec.execute {
            val bm = safeLoad(track, targetPx)
            if (bm != null) mem.put(key, bm)
            synchronized(inFlight) { inFlight.remove(key) }
            main.post { if (art.coverKey == key) art.setCover(bm) }
        }
    }

    fun bindRepresentative(art: MusicArt, tracks: List<MusicTrack>?) {
        bind(art, tracks?.firstOrNull())
    }

    /** Kurangi cache saat sistem meminta memori (TRIM_MEMORY_*). */
    fun trimMemory(level: Int) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) mem.clear()
        else mem.trimTo(0.25f)
    }

    private fun safeLoad(t: MusicTrack, targetPx: Int): Bitmap? = try {
        load(t, targetPx)
    } catch (e: java.io.IOException) {
        null
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalStateException) {
        null
    }

    private fun load(t: MusicTrack, targetPx: Int): Bitmap? {
        val dir = appContext?.let { File(it.cacheDir, "novera_covers") } ?: return null
        if (!dir.exists()) dir.mkdirs()
        val f = File(dir, "cover_${t.id}.img")
        decodeFile(f, targetPx)?.let { return it }
        val mr = MediaMetadataRetriever()
        try {
            when {
                !t.contentUri.isNullOrBlank() && appContext != null ->
                    mr.setDataSource(appContext, android.net.Uri.parse(t.contentUri))
                !t.path.isNullOrBlank() -> mr.setDataSource(t.path)
                else -> return null
            }
            val bytes = mr.embeddedPicture ?: return null
            try { f.writeBytes(bytes) } catch (e: java.io.IOException) { /* cache disk opsional */ }
            return decodeFile(f, targetPx)
        } finally {
            try { mr.release() } catch (e: IllegalStateException) { /* sudah dilepas */ }
        }
    }

    private fun decodeFile(f: File, targetPx: Int): Bitmap? {
        if (!f.exists() || f.length() <= 0L) return null
        val opt = BitmapFactory.Options()
        opt.inJustDecodeBounds = true
        BitmapFactory.decodeFile(f.absolutePath, opt)
        if (opt.outWidth <= 0 || opt.outHeight <= 0) return null
        var sample = 1
        val target = targetPx.coerceAtLeast(64)
        while (opt.outWidth / (sample * 2) >= target && opt.outHeight / (sample * 2) >= target) {
            sample *= 2
        }
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = sample
        return BitmapFactory.decodeFile(f.absolutePath, o2)
    }
}
