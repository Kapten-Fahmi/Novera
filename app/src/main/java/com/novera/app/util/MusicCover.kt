package com.novera.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.io.File
import java.util.concurrent.Executors
import com.novera.app.data.MusicTrack

/**
 * MusicCover (r1.6) — cover art ASLI dari file audio, tanpa jaringan.
 *
 * - Sumber: gambar tertanam di tag file (MediaMetadataRetriever.getEmbeddedPicture)
 *   untuk MP3/FLAC/M4A/OGG dan sebagainya.
 * - Cache dua lapis: memori (LruCache) + disk (cacheDir/novera_covers) agar daftar
 *   panjang tidak mengekstrak berulang.
 * - Async satu thread; hasil hanya diterapkan bila view masih terikat ke track yang
 *   sama (coverKey) — RecyclerView aman dari cover "bocor" ke baris lain.
 * - Bila file tidak punya artwork: MusicArt tetap menampilkan gradien identitas.
 */
object MusicCover {

    private val main = Handler(Looper.getMainLooper())
    private val exec = Executors.newSingleThreadExecutor()
    private val mem = LruCache<String, Bitmap>(40)
    private val inFlight = HashSet<String>()
    private var appContext: Context? = null

    /** Ikat konteks aplikasi (dipanggil NoveraApp.onCreate) untuk lokasi cache disk. */
    fun bindContext(ctx: Context) {
        appContext = ctx.applicationContext
    }

    /** Ikat cover track ke view MusicArt; fallback gradien tetap tampil sampai bitmap siap. */
    fun bind(art: MusicArt, track: MusicTrack?) {
        if (track == null) { art.setCover(null); return }
        if (track.netArtUrl != null) {  // r1.8: artwork internet via MusicNet (async, cache memori)
            art.coverKey = track.id
            val hitNet = MusicNet.cachedArt(track)
            if (hitNet != null) { art.setCover(hitNet); return }  // r1.9: cache-hit tanpa clear — bebas kedip
            art.setCover(null)
            MusicNet.fetchArt(track) { bm -> if (art.coverKey == track.id) art.setCover(bm) }
            return
        }
        if (track.path.isNullOrBlank()) { art.setCover(null); return }
        val key = track.id
        art.coverKey = key
        val hit = mem.get(key)
        if (hit != null) { art.setCover(hit); return }
        art.setCover(null)
        val fresh = synchronized(inFlight) { inFlight.add(key) }
        if (!fresh) return
        exec.execute {
            val bm = try { load(track) } catch (t: Throwable) { null }
            if (bm != null) mem.put(key, bm)
            synchronized(inFlight) { inFlight.remove(key) }
            main.post { if (art.coverKey == key) art.setCover(bm) }
        }
    }

    /** Untuk entitas koleksi (album/artis/playlist/folder): pakai cover lagu perwakilan pertama. */
    fun bindRepresentative(art: MusicArt, tracks: List<MusicTrack>?) {
        bind(art, tracks?.firstOrNull())
    }

    private fun load(t: MusicTrack): Bitmap? {
        val dir = appContext?.let { File(it.cacheDir, "novera_covers") } ?: return null
        if (!dir.exists()) dir.mkdirs()
        val f = File(dir, "cover_${t.id}.img")
        var bm = decodeFile(f)
        if (bm != null) return bm
        val mr = MediaMetadataRetriever()
        try {
            mr.setDataSource(t.path!!)
            val bytes = mr.embeddedPicture ?: return null
            try { f.writeBytes(bytes) } catch (t2: Throwable) { /* cache disk gagal: cukup memori */ }
            return decodeFile(f)
        } catch (t: Throwable) {
            return null
        } finally {
            try { mr.release() } catch (t2: Throwable) {}
        }
    }

    private fun decodeFile(f: File): Bitmap? {
        if (!f.exists() || f.length() <= 0L) return null
        val opt = BitmapFactory.Options()
        opt.inJustDecodeBounds = true
        BitmapFactory.decodeFile(f.absolutePath, opt)
        if (opt.outWidth <= 0 || opt.outHeight <= 0) return null
        var sample = 1
        while (opt.outWidth / (sample * 2) >= 640 && opt.outHeight / (sample * 2) >= 640) sample *= 2
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = sample
        return BitmapFactory.decodeFile(f.absolutePath, o2)
    }
}
