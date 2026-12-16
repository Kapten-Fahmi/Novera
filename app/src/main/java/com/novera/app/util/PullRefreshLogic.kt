package com.novera.app.util

/**
 * Logika tarik-untuk-muat ulang (pull-to-refresh) murni — tanpa Android.
 *
 * Dipisah dari [com.novera.app.ui.widget.InfinityRefreshLayout] supaya ambang tarik,
 * progres, dan reset dapat diuji di JVM tanpa perangkat/emulator.
 *
 * Aturan:
 * 1. Tarikan hanya boleh dimulai bila konten tidak bisa digulir ke atas
 *    (`canScrollVertically(-1) == false`) dan tidak sedang memuat ulang.
 * 2. Ambang aktif = [thresholdPx] × [triggerRatio] (92%) — sedikit di bawah ambang penuh
 *    supaya indikator ∞ yang tampak hampir penuh tetap memicu muat ulang.
 * 3. Lepas jari SELALU mereset jarak tarik; muat ulang hanya dimulai bila ambang dicapai.
 */
class PullRefreshState(
    val thresholdPx: Float,
    private val triggerRatio: Float = TRIGGER_RATIO
) {

    /** Jarak tarik efektif (px), di-clamp ke 0..2× ambang. */
    var pullDistance: Float = 0f
        private set

    /** Benar selama muat ulang berjalan (overlay tengah layar tampil). */
    var refreshing: Boolean = false
        private set

    /** 0..1 — dipakai menggambar ∞ secara progresif dan menggeser konten. */
    val progress: Float
        get() = if (thresholdPx <= 0f) 0f else (pullDistance / thresholdPx).coerceIn(0f, 1f)

    /** Indikator tarik baru tampil bila progres melewati ambang tampil minimum. */
    val indicatorVisible: Boolean get() = progress > MIN_VISIBLE

    /** Pergeseran konten (px) — diredam agar tarikan terasa kenyal, bukan kaku. */
    val contentOffset: Float get() = pullDistance * DAMPING

    /** Boleh memulai tarikan pada gerakan ini? */
    fun canStartPull(childCanScrollUp: Boolean): Boolean = !refreshing && !childCanScrollUp

    /**
     * Tambah jarak tarik dari scroll bawaan anak (nested scroll).
     * @return true bila jarak bertambah.
     */
    fun addPull(dy: Float): Boolean {
        if (refreshing || dy <= 0f) return false
        pullDistance = (pullDistance + dy).coerceIn(0f, thresholdPx * 2f)
        return true
    }

    /** Set jarak tarik langsung dari posisi jari (sudah dikurangi touch slop). */
    fun setPull(distance: Float) {
        if (refreshing) return
        pullDistance = distance.coerceIn(0f, thresholdPx * 2f)
    }

    /**
     * Lepas jari: reset jarak lalu putuskan apakah muat ulang dimulai.
     * @return true bila ambang tercapai (pemanggil wajib menampilkan overlay).
     */
    fun release(): Boolean {
        val trigger = !refreshing && pullDistance > 0f && pullDistance >= thresholdPx * triggerRatio
        pullDistance = 0f
        if (trigger) refreshing = true
        return trigger
    }

    /** Batal (CANCEL / view dilepas): reset jarak tanpa memicu muat ulang. */
    fun reset() {
        pullDistance = 0f
    }

    /** Muat ulang selesai: overlay ditutup dan tarikan boleh dimulai lagi. */
    fun finish() {
        refreshing = false
        pullDistance = 0f
    }

    companion object {
        /** Rasio ambang aktif terhadap ambang penuh. */
        const val TRIGGER_RATIO = 0.92f
        /** Progres minimum agar indikator ∞ terlihat. */
        const val MIN_VISIBLE = 0.02f
        /** Redaman pergeseran konten. */
        const val DAMPING = 0.28f
    }
}
