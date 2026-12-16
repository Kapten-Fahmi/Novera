package com.novera.app.util

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import com.novera.app.ui.music.MusicLyricsActivity
import com.novera.app.ui.music.MusicNowPlayingActivity

/**
 * MusicOverlay (r1.7) — pemasang GLOBAL "Bar dinamis".
 *
 * Revisi pengguna: bar dinamis harus TETAP ADA di semua layar Novera (menulis cerita,
 * menjelajah aplikasi) sampai dimatikan — bukan hanya di Hub/Now Playing.
 *
 * Mekanisme: ActivityLifecycleCallbacks yang didaftarkan di NoveraApp.onCreate.
 * Setiap Activity saat resumed mendapat satu pil lirik kecil di paling atas tengah
 * (3dp di bawah status bar, diukur dari decorView — r1.7.3); saat paused/destroyed
 * pil dilepas. Isi pil (lirik berjalan) dikelola sendiri oleh MusicDynamicBarView —
 * objek ini hanya menempel/melepas.
 * Disembunyikan di Now Playing & Lirik (keduanya sudah menampilkan lirik penuh).
 */
object MusicOverlay : Application.ActivityLifecycleCallbacks {

    private var barRef: java.lang.ref.WeakReference<MusicDynamicBarView>? = null

    private val bar: MusicDynamicBarView? get() = barRef?.get()

    private fun attach(activity: Activity) {
        detach()
        // M5: saklar "Bar dinamis" OFF = tidak ada view yang dipasang sama sekali.
        if (!com.novera.app.data.MusicMockData.prefDynamicBar) return
        if (activity is MusicNowPlayingActivity || activity is MusicLyricsActivity) return
        // r1.7.3: ditempel ke decorView (KOORDINAT WINDOW). Sebelumnya ke android.R.id.content:
        // pada activity non-edge-to-edge konten sudah bergeser di bawah status bar, sehingga
        // topMargin inset+10dp terukur dobel dan pil tampak terlalu rendah (minta pengguna:
        // "naikan lagi"). Sekarang 3dp di bawah status bar — paling atas, tidak mentok.
        val root = activity.window.decorView as? ViewGroup ?: return
        val d = activity.resources.displayMetrics.density
        val b = MusicDynamicBarView(activity)
        root.addView(b, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL
        ).apply {
            topMargin = (3 * d).toInt() + statusBarHeight(activity)
            leftMargin = (16 * d).toInt()
            rightMargin = (16 * d).toInt()
        })
        barRef = java.lang.ref.WeakReference(b)
    }

    private fun detach() {
        val b = bar ?: return
        (b.parent as? ViewGroup)?.removeView(b)
        b.setOnClickListener(null)
        barRef = null
    }

    /** r1.7.2/r1.7.3: inset status bar dari rootWindowInsets (akurat di semua perangkat,
     *  termasuk punch-hole/notch) dengan fallback identifier sistem. Dipakai oleh attach()
     *  yang kini mengukur dari decorView — 3dp di bawah status bar, tidak mentok. */
    @Suppress("DEPRECATION")
    private fun statusBarHeight(activity: Activity): Int {
        var h = 0
        try {
            h = activity.window.decorView.rootWindowInsets?.systemWindowInsetTop ?: 0
        } catch (e: IllegalStateException) {
            /* decorView belum terpasang — pakai fallback */
        }
        if (h <= 0) try {
            val id = activity.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id > 0) h = activity.resources.getDimensionPixelSize(id)
        } catch (e: android.content.res.Resources.NotFoundException) {
            /* tetap 0 — pil menempel atas (perangkat tanpa inset) */
        }
        return h
    }

    private fun mine(activity: Activity): Boolean =
        bar?.context === activity

    override fun onActivityResumed(activity: Activity) { attach(activity) }
    override fun onActivityPaused(activity: Activity) { if (mine(activity)) detach() }
    override fun onActivityDestroyed(activity: Activity) { if (mine(activity)) detach() }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
}
