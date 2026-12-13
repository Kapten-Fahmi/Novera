package com.novera.app.util

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack

/**
 * STATE PROTOTYPE playback Music (TANPA audio engine / service).
 *
 * KONTRAK INTEGRASI CLAUDE:
 *  - Seluruh titik objek ini diganti/digerakkan oleh Media3 MediaSessionService nantinya;
 *    API sengaja dibuat mirip controller (play/toggle/next/prev/seekTo/jumpTo/queue) agar
 *    migrasi UI minim.
 *  - Ticker Handler hanya DEMO agar progress/waktu sinkron dengan state prototype
 *    (aturan: tidak menampilkan angka waktu yang tidak sinkron dengan keadaan).
 *  - Sleep timer & Writing Session punya ticker INDEPENDEN (jalan tanpa musik).
 *  - Listener pendek: layar memanggil addListener di onResume dan removeListener di onPause
 *    (tidak memegang Activity yang sudah hancur — pelajaran handoff §11.8).
 */
object MusicPlayer {

    enum class Repeat { OFF, ALL, ONE }

    private val handler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private var ticker: Runnable? = null

    var queue: List<MusicTrack> = emptyList()
    var index: Int = -1
        private set
    var playing: Boolean = false
        private set
    var positionSec: Int = 0
        private set
    var shuffle: Boolean = false
    var repeat: Repeat = Repeat.OFF

    val current: MusicTrack? get() = queue.getOrNull(index)
    val hasTrack: Boolean get() = current != null

    // ---------- listener ----------
    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun broadcast() { listeners.forEach { it() } }

    // ---------- kontrol ----------
    fun play(track: MusicTrack, newQueue: List<MusicTrack>) {
        if (track.unsupported) { playing = false; broadcast(); return }
        queue = newQueue
        val i = newQueue.indexOfFirst { it.id == track.id }
        index = if (i >= 0) i else 0
        positionSec = 0
        playing = true
        rememberRecent(track)
        startTicker()
        broadcast()
    }

    fun toggle() {
        if (current == null) return
        playing = !playing
        if (playing) startTicker() else stopTicker()
        broadcast()
    }

    fun next() { step(+1) }
    fun prev() { if (positionSec > 5) { positionSec = 0; broadcast() } else step(-1) }

    fun seekTo(sec: Int) {
        val c = current ?: return
        positionSec = sec.coerceIn(0, c.durationSec)
        broadcast()
    }

    /** Loncat ke track di antrean (dari Queue "Putar sekarang"). */
    fun jumpTo(trackId: String) {
        val i = queue.indexOfFirst { it.id == trackId }
        if (i < 0) return
        index = i; positionSec = 0; playing = true
        rememberRecent(queue[i])
        startTicker()
        broadcast()
    }

    /** Progress 0..100 untuk bar mini/hero. */
    fun positionProgress(): Int {
        val c = current ?: return 0
        if (c.durationSec <= 0) return 0
        return (positionSec * 100 / c.durationSec).coerceIn(0, 100)
    }

    /** "Tambahkan ke Antrean": bila belum ada pemutaran, mulai dengan lagu ini. */
    fun addToQueue(t: MusicTrack) {
        if (current == null) { play(t, listOf(t)); return }
        if (queue.any { it.id == t.id }) return
        val out = queue.toMutableList()
        out.add(t)
        queue = out
        broadcast()
    }

    /** "Putar Berikutnya": sisip setelah lagu berjalan. */
    fun playNextInQueue(t: MusicTrack) {
        if (current == null) { play(t, listOf(t)); return }
        val out = queue.toMutableList()
        val pos = out.indexOfFirst { it.id == t.id }
        if (pos >= 0) out.removeAt(pos)
        out.add((index + 1).coerceAtMost(out.size), t)
        queue = out
        index = queue.indexOfFirst { it.id == current?.id }
        broadcast()
    }

    /** Hapus satu lagu dari antrean (file asli tidak disentuh). */
    fun removeFromQueue(trackId: String) {
        val i = queue.indexOfFirst { it.id == trackId }
        if (i < 0 || i == index) return
        val out = queue.toMutableList()
        out.removeAt(i)
        queue = out
        if (i < index) index -= 1
        broadcast()
    }

    /** Untuk "Kosongkan Antrean": sisakan lagu berjalan saja (file asli tidak disentuh). */
    fun clearUpcoming() {
        val cur = current ?: run { queue = emptyList(); broadcast(); return }
        queue = listOf(cur)
        index = 0
        broadcast()
    }

    /** Pindahkan lagu antrean ke atas/bawah. */
    fun moveQueue(trackId: String, up: Boolean) {
        val i = queue.indexOfFirst { it.id == trackId }
        if (i < 0 || i == index) return
        val j = if (up) i - 1 else i + 1
        if (j < 0 || j >= queue.size || j == index) return
        val out = queue.toMutableList()
        val item = out.removeAt(i)
        out.add(j, item)
        queue = out
        broadcast()
    }

    fun stop() {
        playing = false
        stopTicker()
        broadcast()
    }

    /** Akhiri sesi (mini player disembunyikan). Tidak menyentuh file apa pun. */
    fun clearSession() {
        stop()
        queue = emptyList()
        index = -1
        positionSec = 0
        broadcast()
    }

    private fun rememberRecent(t: MusicTrack) {
        val rec = MusicMockData.recentOrder
        rec.remove(t.id)
        rec.add(0, t.id)
        if (rec.size > 8) rec.subList(8, rec.size).clear()
    }

    private fun step(dir: Int) {
        if (queue.isEmpty()) return
        var i = index + dir
        if (shuffle && queue.size > 1) i = (index + dir + queue.size) % queue.size
        if (i >= queue.size) {
            if (repeat == Repeat.ALL) i = 0
            else { playing = false; positionSec = 0; stopTicker(); broadcast(); return }
        }
        if (i < 0) i = if (repeat == Repeat.ALL) queue.size - 1 else 0
        index = i
        positionSec = 0
        playing = true
        current?.let { rememberRecent(it) }
        startTicker()
        broadcast()
    }

    // ---------- ticker demo playback ----------
    private fun startTicker() {
        stopTicker()
        val r = object : Runnable {
            override fun run() {
                val c = current
                if (!playing || c == null) return
                positionSec += 1
                if (positionSec >= c.durationSec) {
                    when (repeat) {
                        Repeat.ONE -> positionSec = 0
                        else -> { next(); return }
                    }
                }
                broadcast()
                handler.postDelayed(this, 1000)
            }
        }
        ticker = r
        handler.postDelayed(r, 1000)
    }

    private fun stopTicker() { ticker?.let { handler.removeCallbacks(it) }; ticker = null }

    // ---------- sleep timer (ticker independen) ----------
    object SleepTimer {
        private val h = Handler(Looper.getMainLooper())
        private var task: Runnable? = null
        var totalSec: Int = 0; var remainingSec: Int = 0
        var running: Boolean = false; var paused: Boolean = false
        var stopAndEndSession: Boolean = false
        val active: Boolean get() = totalSec > 0

        fun start(minutes: Int, stopAndEnd: Boolean) {
            totalSec = minutes * 60; remainingSec = totalSec
            stopAndEndSession = stopAndEnd
            running = true; paused = false
            tick()
        }
        fun pause() { paused = true; broadcast() }
        fun resume() { paused = false; tick(); broadcast() }
        fun cancel() { h.removeCallbacksAndMessages(null); task = null
            totalSec = 0; remainingSec = 0; running = false; paused = false; broadcast() }
        fun addMinutes(m: Int) { if (active) { totalSec += m * 60; remainingSec += m * 60; broadcast() } }

        private fun tick() {
            h.removeCallbacksAndMessages(null)
            val r = object : Runnable {
                override fun run() {
                    if (!running || paused || !active) return
                    remainingSec -= 1
                    if (remainingSec <= 0) {
                        val endSession = stopAndEndSession
                        cancel()
                        MusicPlayer.stop()
                        if (endSession && WritingSession.state == WritingSession.State.RUNNING) {
                            WritingSession.finish()
                        }
                        return
                    }
                    broadcast()
                    h.postDelayed(this, 1000)
                }
            }
            task = r
            h.postDelayed(r, 1000)
        }
        private fun broadcast() { MusicPlayer.broadcast() }
    }

    // ---------- writing session (ticker independen) ----------
    object WritingSession {
        enum class State { NOT_STARTED, RUNNING, PAUSED, DONE }
        private val h = Handler(Looper.getMainLooper())
        private var task: Runnable? = null
        var totalSec: Int = 25 * 60
        var remainingSec: Int = 25 * 60
        var state: State = State.NOT_STARTED

        fun start(minutes: Int) {
            totalSec = minutes * 60; remainingSec = totalSec
            state = State.RUNNING
            tick()
        }
        fun pause() { if (state == State.RUNNING) { state = State.PAUSED; broadcast() } }
        fun resume() { if (state == State.PAUSED) { state = State.RUNNING; tick() } }
        fun finish() {
            h.removeCallbacksAndMessages(null); task = null
            state = State.DONE; remainingSec = 0; broadcast()
        }
        fun reset() { finish(); state = State.NOT_STARTED; remainingSec = totalSec; broadcast() }

        private fun tick() {
            h.removeCallbacksAndMessages(null)
            val r = object : Runnable {
                override fun run() {
                    if (state != State.RUNNING) return
                    remainingSec -= 1
                    if (remainingSec <= 0) {
                        finish()
                        if (MusicMockData.prefStopMusicOnSessionEnd) MusicPlayer.stop()
                        return
                    }
                    broadcast()
                    h.postDelayed(this, 1000)
                }
            }
            task = r
            h.postDelayed(r, 1000)
        }
        private fun broadcast() { MusicPlayer.broadcast() }
    }
}
