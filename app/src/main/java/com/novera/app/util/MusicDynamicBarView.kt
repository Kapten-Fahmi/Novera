package com.novera.app.util

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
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
import android.view.animation.AccelerateInterpolator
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
 * - r1.7.3: (1) teks bersih — stamp Enhanced LRC dihapus di parser MusicLyrics;
 *   (2) marquee: teks yang kepanjangan (judul ATAU lirik) berjalan pelan, bukan
 *   terpotong; (3) transisi antar-baris dua fase — baris lama naik+pudar 120 ms,
 *   baris baru naik dari bawah 220 ms (DecelerateInterpolator); (4) pil ditempel ke
 *   decorView (koordinat window) sehingga tidak lagi terdorong dobel oleh status bar.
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
        // r1.7.3: marquee — teks yang melebihi lebar pil berjalan pelan terus-menerus
        // (judul panjang seperti di video pengguna). Butuh single-line + selected.
        setSingleLine(true)
        ellipsize = TextUtils.TruncateAt.MARQUEE
        marqueeRepeatLimit = -1
        isSelected = true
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
        // outPhase: hanya jika pil memang sedang tampil (baris baru menggantikan baris
        // lama); saat pil baru muncul dari GONE cukup animasi masuk.
        setLine(text ?: boundTitle, visibility == View.VISIBLE)
        if (visibility != View.VISIBLE) visibility = View.VISIBLE
    }

    /** r1.7.3: transisi antar-baris DUA FASE — baris lama naik+pudar (120 ms, fase
     *  keluar), lalu baris baru naik dari bawah+jelas (220 ms, masuk, Decelerate).
     *  outPhase=false: pil baru saja muncul → langsung animasi masuk saja. */
    private fun setLine(newText: String, outPhase: Boolean) {
        if (newText == lineText) return
        lineText = newText
        lineAnim?.cancel()
        val d = resources.displayMetrics.density
        if (!outPhase) {
            text = newText
            translationY = 8f * d
            alpha = 0f
            val a = ValueAnimator.ofFloat(0f, 1f).setDuration(240)
            a.interpolator = DecelerateInterpolator()
            a.addUpdateListener { an ->
                animFraction = an.animatedValue as Float
                alpha = animFraction
                translationY = 8f * d * (1f - animFraction)
            }
            a.start()
            lineAnim = a
            return
        }
        val out = ValueAnimator.ofFloat(0f, 1f).setDuration(120)
        out.interpolator = AccelerateInterpolator()
        out.addUpdateListener { an ->
            animFraction = an.animatedValue as Float
            alpha = 1f - animFraction
            translationY = -6f * d * animFraction
        }
        out.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (!running) return
                text = newText
                translationY = 7f * d
                alpha = 0f
                val a = ValueAnimator.ofFloat(0f, 1f).setDuration(220)
                a.interpolator = DecelerateInterpolator()
                a.addUpdateListener { an ->
                    animFraction = an.animatedValue as Float
                    alpha = animFraction
                    translationY = 7f * d * (1f - animFraction)
                }
                a.start()
                lineAnim = a
            }
        })
        out.start()
        lineAnim = out
    }
}
