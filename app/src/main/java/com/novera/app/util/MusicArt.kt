package com.novera.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.novera.app.R

/**
 * MusicArt — artwork persegi (1:1) identitas Novera Music.
 * r1.6: (1) `variant` dinormalisasi 0..3 di setter — id hasil pemindaian nyata sering
 * ber-hashCode negatif sehingga `hashCode() % 4` menghasilkan index -1/-2 dan memicu
 * ArrayIndexOutOfBoundsException saat layout (crash lapangan, Hub tampil kosong);
 * (2) mendukung cover ASLI: bila bitmap sudah diekstrak (MusicCover), digambar
 * memenuhi view (center-crop) dengan sudut membulat; bila tidak ada, kembali ke
 * gradien varian + ikon not (fallback identitas).
 */
class MusicArt @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var variant: Int = 0
        set(v) {
            val n = ((v % 4) + 4) % 4
            if (field != n) {
                field = n
                gradient = null
                if (width > 0 && height > 0) buildGradient()
                invalidate()
            }
        }

    /** Identitas binding cover (id track) — agar bitmap lama tidak menempel di lagu lain. */
    var coverKey: String? = null

    private var cover: Bitmap? = null
    private val coverPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val clipPath = Path()
    private val bounds = RectF()
    private val matrix = Matrix()

    fun setCover(bm: Bitmap?) {
        cover = bm
        invalidate()
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gradient: GradientDrawable? = null

    private val starts = intArrayOf(R.color.cover_a_start, R.color.cover_b_start, R.color.cover_c_start, R.color.cover_d_start)
    private val ends = intArrayOf(R.color.cover_a_end, R.color.cover_b_end, R.color.cover_c_end, R.color.cover_d_end)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w > 0 && h > 0) buildGradient()
    }

    private fun buildGradient() {
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(
            ContextCompat.getColor(context, starts[variant]),
            ContextCompat.getColor(context, ends[variant])))
        g.cornerRadius = 10f * resources.displayMetrics.density
        gradient = g
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        val bm = cover
        if (bm != null && !bm.isRecycled) {
            val r = 10f * d
            bounds.set(0f, 0f, w, h)
            clipPath.reset()
            clipPath.addRoundRect(bounds, r, r, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)
            val scale = maxOf(w / bm.width.toFloat(), h / bm.height.toFloat())
            matrix.reset()
            matrix.setScale(scale, scale)
            matrix.postTranslate((w - bm.width * scale) / 2f, (h - bm.height * scale) / 2f)
            canvas.drawBitmap(bm, matrix, coverPaint)
            canvas.restore()
            return
        }
        gradient?.setBounds(0, 0, width, height)
        gradient?.draw(canvas)
        // lingkaran disc halus
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.4f * d
        paint.color = ContextCompat.getColor(context, R.color.gold_strong)
        paint.alpha = 110
        canvas.drawCircle(w / 2f, h / 2f, w * 0.26f, paint)
        canvas.drawCircle(w / 2f, h / 2f, w * 0.09f, paint)
        // titik cahaya
        paint.style = Paint.Style.FILL
        paint.alpha = 170
        canvas.drawCircle(w * 0.78f, h * 0.2f, 1.6f * d, paint)
        // not ikon sederhana (dua lingkaran + tangkai) agar tidak bergantung ikon teks
        paint.alpha = 200
        paint.color = ContextCompat.getColor(context, R.color.gold_text)
        val cx = w * 0.44f; val cy = h * 0.62f; val r2 = w * 0.055f
        canvas.drawCircle(cx, cy, r2, paint)
        canvas.drawCircle(cx + w * 0.22f, cy - h * 0.05f, r2, paint)
        canvas.drawLine(cx + r2, cy, cx + r2 + w * 0.22f, cy - h * 0.05f, paint)
        canvas.drawLine(cx + r2 + w * 0.15f, cy, cx + r2 + w * 0.15f, cy - h * 0.02f, paint)
    }
}
