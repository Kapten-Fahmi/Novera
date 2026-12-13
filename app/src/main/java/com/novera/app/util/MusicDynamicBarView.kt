package com.novera.app.util

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.novera.app.R
import com.novera.app.data.MusicTrack
import java.util.Random

/**
 * MusicDynamicBarView (r1.6) — overlay "Bar dinamis": pill gelap di atas-tengah
 * berisi bar beranimasi + lirik berjalan baris-per-baris dengan animasi masuk.
 *
 * Jujur (dua hal):
 *  - Bar adalah ANIMASI DEKORATIF mengikuti keadaan putar (bukan data FFT audio asli;
 *    Audio Visualizer butuh izin RECORD_AUDIO — tidak layak untuk aplikasi menulis).
 *  - Lirik memakai stempel waktu NYATA dari file (.lrc / tag USLT / FLAC / M4A),
 *    jadi baris berpindah persis sesuai durasi lagu, bukan perkiraan.
 */
class MusicDynamicBarView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val rnd = Random()
    private val bars = FloatArray(6)
    private val targets = FloatArray(6)
    private var running = false

    private var boundId: String? = null
    private var doc: MusicLyrics.Doc? = null
    private var lineText = ""
    private var lineAnim: ValueAnimator? = null
    private var animFraction = 1f

    init {
        bgPaint.color = ContextCompat.getColor(context, R.color.dynbar_bg)
        barPaint.color = ContextCompat.getColor(context, R.color.gold_strong)
        textPaint.color = ContextCompat.getColor(context, R.color.gold_text)
        textPaint.textSize = 13.5f * resources.displayMetrics.density
        textPaint.textAlign = Paint.Align.CENTER
        for (i in bars.indices) { bars[i] = 0.15f; targets[i] = 0.2f }
    }

    /** Ikat track (lirik dimuat sekali per track; aman dipanggil tiap tick). */
    fun bindTrack(t: MusicTrack?) {
        val id = t?.id
        if (id == boundId) return
        boundId = id
        doc = null
        MusicLyrics.load(t) { d ->
            if (t != null && t.id == boundId) doc = d
        }
    }

    /** Posisi terbaru (detik) — dipanggil dari tick layar; memindai baris aktif. */
    fun refresh(posSec: Int, fallbackTitle: String) {
        val d = doc
        var text: String? = null
        if (d != null && d.synced) {
            val idx = MusicLyrics.currentLine(d, posSec * 1000L)
            if (idx >= 0) text = d.lines[idx].text
        }
        setLine(text ?: fallbackTitle)
    }

    private fun setLine(newText: String) {
        if (newText == lineText) return
        lineText = newText
        lineAnim?.cancel()
        val a = ValueAnimator.ofFloat(0f, 1f).setDuration(240)
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener { an ->
            animFraction = an.animatedValue as Float
            invalidate()
        }
        a.start()
        lineAnim = a
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        running = false
        lineAnim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) { if (running) postInvalidateOnAnimation(); return }
        // langkah bar: random walk halus menuju target; saat dijeda tingginya mengecil
        for (i in bars.indices) {
            if (rnd.nextInt(5) == 0) targets[i] = 0.18f + rnd.nextFloat() * 0.82f
            bars[i] += (targets[i] - bars[i]) * 0.18f
        }
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, 14f * d, 14f * d, bgPaint)
        // bar (tengah, menempel dasar)
        val n = bars.size
        val barW = 4f * d; val gap = 5f * d
        val totalW = n * barW + (n - 1) * gap
        val baseY = h - 9f * d
        val maxH = 20f * d
        var x = (w - totalW) / 2f
        for (i in 0 until n) {
            val bh = 4f * d + bars[i] * maxH
            rect.set(x, baseY - bh, x + barW, baseY)
            canvas.drawRoundRect(rect, barW / 2f, barW / 2f, barPaint)
            x += barW + gap
        }
        // lirik (atas, animasi masuk baris baru)
        textPaint.alpha = ((0.25f + 0.75f * animFraction) * 255f).toInt().coerceIn(0, 255)
        val shown = TextUtils.ellipsize(lineText, textPaint, w - 26f * d, TextUtils.TruncateAt.END).toString()
        canvas.save()
        canvas.translate(0f, (1f - animFraction) * 6f * d)
        canvas.drawText(shown, w / 2f, 19f * d, textPaint)
        canvas.restore()
        if (running && visibility == VISIBLE) postInvalidateOnAnimation()
    }
}
