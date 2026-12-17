package com.novera.app.ui.auth

/**
 * Pengatur waktu dua tahap untuk splash video.
 *
 * Tahap 1 — [Stage.WAITING_SURFACE]: menunggu TextureView menghasilkan SurfaceTexture.
 * Tahap 2 — [Stage.WAITING_FIRST_FRAME]: baru dimulai setelah Surface tersedia DAN
 *            `MediaPlayer.prepareAsync()` dijalankan. Tidak dihitung sejak Activity dibuat.
 *
 * Setelah frame pertama tampil (atau video gagal/dilewati), [settle] membatalkan semua
 * tenggat sehingga video yang sudah berputar tidak pernah diputus oleh timeout.
 */
internal class SplashVideoTimeouts(
    private val surfaceTimeoutMs: Long = SURFACE_TIMEOUT_MS,
    private val firstFrameTimeoutMs: Long = FIRST_FRAME_TIMEOUT_MS
) {
    enum class Stage { IDLE, WAITING_SURFACE, PREPARING, WAITING_FIRST_FRAME, SETTLED }

    var stage: Stage = Stage.IDLE
        private set

    private var deadlineMs: Long = NO_DEADLINE

    val isSettled: Boolean
        get() = stage == Stage.SETTLED

    /** Mulai menunggu SurfaceTexture. Kembalikan batas waktu (ms) untuk dijadwalkan. */
    fun startSurfaceWait(nowMs: Long): Long {
        if (isSettled) return 0L
        stage = Stage.WAITING_SURFACE
        deadlineMs = nowMs + surfaceTimeoutMs
        return surfaceTimeoutMs
    }

    /**
     * SurfaceTexture siap. Membatalkan timeout surface; mengembalikan false bila
     * pemanggilan ganda atau splash sudah selesai/gagal.
     */
    fun onSurfaceAvailable(): Boolean {
        if (stage != Stage.WAITING_SURFACE) return false
        stage = Stage.PREPARING
        deadlineMs = NO_DEADLINE
        return true
    }

    /**
     * Mulai menunggu frame pertama. Hanya berlaku setelah surface siap dan
     * prepareAsync() dijalankan. Kembalikan batas waktu (ms), atau 0 bila tidak valid.
     */
    fun startFirstFrameWait(nowMs: Long): Long {
        if (stage != Stage.PREPARING) return 0L
        stage = Stage.WAITING_FIRST_FRAME
        deadlineMs = nowMs + firstFrameTimeoutMs
        return firstFrameTimeoutMs
    }

    /** Frame pertama sudah tampil: batalkan timeout agar video diputar sampai selesai. */
    fun onFirstFrame() {
        settle()
    }

    /** Video gagal/timeout/dilewati: batalkan timeout. */
    fun settle() {
        stage = Stage.SETTLED
        deadlineMs = NO_DEADLINE
    }

    fun isTimedOut(nowMs: Long): Boolean =
        deadlineMs != NO_DEADLINE && nowMs >= deadlineMs

    fun remainingMs(nowMs: Long): Long =
        if (deadlineMs == NO_DEADLINE) 0L else maxOf(0L, deadlineMs - nowMs)

    companion object {
        const val NO_DEADLINE = Long.MIN_VALUE

        /** Batas TextureView menghasilkan SurfaceTexture sejak listener dipasang. */
        const val SURFACE_TIMEOUT_MS = 5_000L

        /** Batas frame pertama sejak SurfaceTexture siap dan prepareAsync() dipanggil. */
        const val FIRST_FRAME_TIMEOUT_MS = 8_000L
    }
}
