package com.novera.app.util

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import com.novera.app.R
import com.novera.app.data.MusicMockData
import com.novera.app.ui.music.MusicNowPlayingActivity

/**
 * MusicDynamicBarView (r1.7) — pil KECIL di paling atas tengah yang HANYA menampilkan
 * lirik baris-per-baris (revisi pengguna: bar r1.6 terlalu besar dan menutupi konten).
 *
 * - Mengetik sendiri tiap 250 ms dari MusicPlayer.positionMs() (presisi ms, pre-roll
 *   250 ms di MusicLyrics.currentLine) — tanpa listener layar, aman dipasang GLOBAL
 *   di semua Activity lewat MusicOverlay (NoveraApp.registerActivityLifecycleCallbacks).
 * - Hanya tampak saat ada lagu yang DIPUTAR dan saklar "Bar dinamis" menyala; ketuk
 *   untuk membuka Now Playing.
 * - Lirik dimuat sekali per track via MusicLyrics.load (cache proses di MusicLyrics).
 * - Jujur: tanpa bar dekoratif r1.6 — hanya teks lirik; judul sebagai fallback bila
 *   belum ada baris berstempel waktu.
 * - Supertype AppCompatTextView (r1.7.1): lint AppCompatCustomView menuntut padanan
 *   AppCompat untuk custom view berbasis widget framework.
 * - r1.7.2: setLine kini BENAR-BENAR meng-assign text — sebelumnya string hanya
 *   disimpan ke lineText sehingga pil tampil kosong seperti titik hitam; posisi pil
 *   kini dari inset status bar perangkat (bukan identifier yang bisa gagal) + 10dp.
 */
class MusicDynamicBarView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs) {

    private val handler = Handler(Looper.getMainLooper())
    private var boundId: String? = null
    private var boundDoc: MusicLyrics.Doc? = null
    private var boundTitle = ""
    private var lineText = ""
    private var lineAnim: ValueAnimator? = null
    private var animFraction = 1f
    private var running = false

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            refreshSelf()
            handler.postDelayed(this, 250)
        }
    }

    init {
        val d = resources.displayMetrics.density
        textSize = 11.5f
        setTextColor(ContextCompat.getColor(context, R.color.gold_text))
        gravity = Gravity.CENTER
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setTypeface(typeface, Typeface.BOLD)
        setPadding((14 * d).toInt(), (4 * d).toInt(), (14 * d).toInt(), (4 * d).toInt())
        maxWidth = (resources.displayMetrics.widthPixels * 0.72f).toInt()
        background = GradientDrawable().apply {
            setColor(ContextCompat.getColor(context, R.color.dynbar_bg))
            cornerRadius = 15f * d
        }
        elevation = 4f * d
        visibility = View.GONE
        setOnClickListener {
            (context as? Activity)?.startActivity(
                Intent(context, MusicNowPlayingActivity::class.java))
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        running = false
        handler.removeCallbacks(ticker)
        lineAnim?.cancel()
        super.onDetachedFromWindow()
    }

    /** Satu langkah: cek lagu/saklar/lirik → teks pil (lirik aktif, atau judul fallback). */
    private fun refreshSelf() {
        val t = MusicPlayer.current
        val show = t != null && MusicPlayer.playing && MusicMockData.prefDynamicBar
        if (!show) {
            if (visibility != View.GONE) visibility = View.GONE
            return
        }
        if (t!!.id != boundId) {
            boundId = t.id
            boundTitle = t.title
            boundDoc = null
            MusicLyrics.load(t) { doc ->
                if (t.id == boundId) boundDoc = doc
            }
        }
        val doc = boundDoc
        val text = if (doc != null && doc.synced) {
            val idx = MusicLyrics.currentLine(doc, MusicPlayer.positionMs())
            if (idx >= 0) doc.lines[idx].text else null
        } else null
        setLine(text ?: boundTitle)
        if (visibility != View.VISIBLE) visibility = View.VISIBLE
    }

    private fun setLine(newText: String) {
        if (newText == lineText) return
        lineText = newText
        // r1.7.2: teks lirik/judul kini benar-benar ditampilkan di pil (sebelumnya
        // hanya disimpan ke lineText + animasi alpha — pil kosong = "titik hitam").
        text = newText
        lineAnim?.cancel()
        val a = ValueAnimator.ofFloat(0f, 1f).setDuration(220)
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener { an ->
            animFraction = an.animatedValue as Float
            alpha = 0.4f + 0.6f * animFraction
        }
        a.start()
        lineAnim = a
    }
}
