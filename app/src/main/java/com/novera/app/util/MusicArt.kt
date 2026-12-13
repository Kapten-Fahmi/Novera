package com.novera.app.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.novera.app.R

/**
 * MusicArt — artwork fallback persegi (1:1) identitas Novera Music:
 * gradien navy-varian + ikon not setengah-transparan. Dipakai saat artwork asli tidak
 * tersedia (metadata file lokal sering tanpa artwork). Bitmap album asli ditampilkan
 * Claude pada tahap engineering (ImageView menggantikan view ini).
 */
class MusicArt @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var variant: Int = 0

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gradient: GradientDrawable? = null

    private val starts = intArrayOf(R.color.cover_a_start, R.color.cover_b_start, R.color.cover_c_start, R.color.cover_d_start)
    private val ends = intArrayOf(R.color.cover_a_end, R.color.cover_b_end, R.color.cover_c_end, R.color.cover_d_end)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w > 0 && h > 0) {
            val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(
                ContextCompat.getColor(context, starts[variant % 4]),
                ContextCompat.getColor(context, ends[variant % 4])))
            g.cornerRadius = 10f * resources.displayMetrics.density
            gradient = g
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        gradient?.setBounds(0, 0, width, height)
        gradient?.draw(canvas)
        val d = resources.displayMetrics.density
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
        val cx = w * 0.44f; val cy = h * 0.62f; val r = w * 0.055f
        canvas.drawCircle(cx, cy, r, paint)
        canvas.drawCircle(cx + w * 0.22f, cy - h * 0.05f, r, paint)
        canvas.drawLine(cx + r, cy, cx + r + w * 0.22f, cy - h * 0.05f, paint)
        canvas.drawLine(cx + r + w * 0.15f, cy, cx + r + w * 0.15f, cy - h * 0.02f, paint)
    }
}
