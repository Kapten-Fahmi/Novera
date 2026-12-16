package com.novera.app.util

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.WindowInsetsCompat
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
        // Inset bisa berubah setelah view terpasang (rotasi, status bar disembunyikan,
        // keyboard). Selaraskan ulang margin atas tanpa memakan inset.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(b) { v, insets ->
            val top = maxOf(
                insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                insets.getInsets(WindowInsetsCompat.Type.displayCutout()).top
            )
            (v.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                val want = (3 * d).toInt() + top
                if (lp.topMargin != want) { lp.topMargin = want; v.layoutParams = lp }
            }
            insets
        }
        barRef = java.lang.ref.WeakReference(b)
    }

    private fun detach() {
        val b = bar ?: return
        (b.parent as? ViewGroup)?.removeView(b)
        b.setOnClickListener(null)
        barRef = null
    }

    /**
     * Tinggi inset yang harus dilewati bar dinamis (status bar + notch).
     *
     * r1.7.4: memakai `WindowInsetsCompat.Type.statusBars()` + `displayCutout()` — bukan
     * lagi angka status bar kira-kira — supaya pil lirik tidak terpotong di perangkat
     * ber-notch, saat rotasi, atau saat status bar tersembunyi. Fallback ke identifier
     * sistem hanya bila inset belum tersedia (decorView belum terpasang).
     */
    @Suppress("DEPRECATION")
    private fun statusBarHeight(activity: Activity): Int {
        var h = 0
        try {
            val decor = activity.window.decorView
            decor.rootWindowInsets?.let { raw ->
                val insets = WindowInsetsCompat.toWindowInsetsCompat(raw, decor)
                h = maxOf(
                    insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                    insets.getInsets(WindowInsetsCompat.Type.displayCutout()).top
                )
            }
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
