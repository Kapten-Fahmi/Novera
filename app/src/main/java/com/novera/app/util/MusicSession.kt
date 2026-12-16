package com.novera.app.util

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.novera.app.data.MusicTrack
import com.novera.app.media.NoveraMediaService

/**
 * M6: klien `MediaController` untuk `NoveraMediaService`.
 *
 * - Koneksi dibuka sekali di `NoveraApp` dan dipakai bersama semua layar → pemutaran tidak
 *   bergantung pada Activity yang sedang terbuka (pindah layar, kunci layar, Activity ditutup).
 * - Semua call aman dipanggil sebelum koneksi siap (no-op), sehingga UI tidak pernah crash.
 * - Callback [onStateChanged]/[onEnded] memakai main thread.
 *
 * Fallback: bila controller belum tersambung (mis. proses baru dibuka), `MusicPlayer`
 * memakai engine lama sementara sampai sesi siap — dijaga di satu tempat, bukan di UI.
 */
object MusicSession {

    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    @Volatile
    var connected: Boolean = false
        private set

    var onStateChanged: (() -> Unit)? = null
    var onEnded: (() -> Unit)? = null

    fun connect(context: Context) {
        if (future != null) return
        val app = context.applicationContext
        val token = SessionToken(
            app,
            ComponentName(app, NoveraMediaService::class.java)
        )
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            runCatching {
                val c = f.get()
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) onEnded?.invoke()
                        onStateChanged?.invoke()
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        onStateChanged?.invoke()
                    }

                    override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                        onStateChanged?.invoke()
                    }
                })
                connected = true
                onStateChanged?.invoke()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    /**
     * Ganti antrean dan mulai dari trek [trackId] pada posisi [positionMs].
     *
     * Indeks awal dicari lewat `mediaId`, BUKAN nomor urut: lagu tanpa sumber audio
     * dilewati saat konversi `MediaItem`, jadi nomor urut antrean bisa bergeser.
     */
    fun setQueue(tracks: List<MusicTrack>, trackId: String?, positionMs: Long = 0L) {
        val c = controller ?: return
        val items = MusicMediaItems.of(tracks)
        if (items.isEmpty()) return
        val found = if (trackId == null) -1 else items.indexOfFirst { it.mediaId == trackId }
        val start = if (found >= 0) found else 0
        c.setMediaItems(items, start, positionMs)
    }

    /** `mediaId` lagu yang sedang aktif di ExoPlayer (null = belum ada). */
    fun currentMediaId(): String? = controller?.currentMediaItem?.mediaId

    /** Niat memutar menurut sesi; tetap true selama buffering setelah transisi lagu. */
    fun playWhenReady(): Boolean = controller?.playWhenReady == true

    fun play() { controller?.play() }

    fun pause() { controller?.pause() }

    fun seekTo(positionMs: Long) { controller?.seekTo(positionMs.coerceAtLeast(0L)) }

    fun positionMs(): Long = controller?.currentPosition ?: 0L

    fun durationMs(): Long = controller?.duration?.takeIf { it > 0L } ?: 0L

    fun isPlaying(): Boolean = controller?.isPlaying == true

    /** 0 = OFF, 1 = ALL, 2 = ONE — sama dengan enum `MusicPlayer.Repeat`. */
    fun setRepeatMode(mode: Int) {
        controller?.repeatMode = when (mode) {
            1 -> Player.REPEAT_MODE_ALL
            2 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackParams(speed: Float, pitchSemitone: Int) {
        val pitch = Math.pow(2.0, pitchSemitone / 12.0).toFloat()
        controller?.setPlaybackParameters(PlaybackParameters(speed, pitch))
    }

    fun release() {
        future?.let { f -> runCatching { MediaController.releaseFuture(f) } }
        future = null
        controller = null
        connected = false
    }
}
