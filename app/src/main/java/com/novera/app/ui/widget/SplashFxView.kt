package com.novera.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.novera.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lapisan efek splash: bintang kosmik (fase 1), jejak orbit elips emas (fase 2), dan
 * flare bintang 4-sudut (fase 3). Port langsung dari renderCosmos()/renderOrbit()/
 * renderFlares() di `assets_source/splash_preview.html`.
 *
 * Waktu digerakkan dari luar lewat [timeMs] (0..2500) oleh satu ValueAnimator di
 * SplashActivity, sehingga urutan fase identik dengan sumber desain.
 */
class SplashFxView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    /** Waktu timeline splash dalam milidetik (0..[TOTAL]). */
    var timeMs: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density

    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = gold
    }
    private val starPath = Path()

    private val white = ContextCompat.getColor(context, R.color.splash_star_white)
    private val gold = ContextCompat.getColor(context, R.color.splash_gold)
    private val goldLight = ContextCompat.getColor(context, R.color.splash_gold_light)
    private val cyan = ContextCompat.getColor(context, R.color.splash_cyan)

    private class Star(
        val x: Float,
        val y: Float,
        val r: Float,
        val color: Int,
        val base: Float,
        val speed: Float,
        val phase: Float,
        val big: Boolean
    )

    private val stars = ArrayList<Star>(110)

    init {
        val rnd = Random(20261216)                       // seed tetap: hasil identik tiap muat
        val palette = intArrayOf(white, white, white, gold, gold, cyan)
        repeat(110) {
            val isBig = rnd.nextFloat() < 0.12f
            stars += Star(
                x = rnd.nextFloat(),                     // ternormalisasi 0..1
                y = rnd.nextFloat(),
                r = if (isBig) 1.4f + rnd.nextFloat() * 0.9f else 0.4f + rnd.nextFloat() * 0.85f,
                color = palette[rnd.nextInt(palette.size)],
                base = 0.22f + rnd.nextFloat() * 0.6f,
                speed = 0.0012f + rnd.nextFloat() * 0.0028f,
                phase = rnd.nextFloat() * TAU,
                big = isBig
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = timeMs
        // Skala desain 360x800 -> ukuran view sebenarnya.
        val s = min(w / 360f, h / 800f)
        val cx = w / 2f
        val cy = h * 0.335f                             // pusat logo (268/800)

        drawStars(canvas, t, w, h)
        drawOrbit(canvas, t, cx, cy, s)
        drawFlares(canvas, t, cx, cy, s)
    }

    // ---------------------------------------------------------------- fase 1
    private fun drawStars(canvas: Canvas, t: Float, w: Float, h: Float) {
        val fadeIn = easeOutCubic(win(t, 0f, 450f))
        for (star in stars) {
            val twinkle = 0.30f + 0.70f * (0.5f + 0.5f * sin(t * star.speed + star.phase))
            val alpha = min(1f, star.base * twinkle * fadeIn)
            if (alpha <= 0.01f) continue
            val x = star.x * w
            val y = star.y * h
            val r = star.r * density
            starPaint.color = star.color
            if (star.big) {
                starPaint.alpha = (alpha * 0.25f * 255).toInt()
                canvas.drawCircle(x, y, r * 3f, starPaint)
            }
            starPaint.alpha = (alpha * 255).toInt()
            canvas.drawCircle(x, y, r, starPaint)
        }
    }

    // ---------------------------------------------------------------- fase 2
    private fun drawOrbit(canvas: Canvas, t: Float, cx: Float, cy: Float, s: Float) {
        val flash = if (t >= FLASH_START && t <= FLASH_END) {
            sin(PI.toFloat() * (t - FLASH_START) / (FLASH_END - FLASH_START))
        } else 0f
        val progress = win(t, ORBIT_START, ORBIT_END)

        if ((progress > 0f && progress < 1f) || flash > 0f) {
            val sc = lerp(0.86f, 1f, easeOutCubic(win(t, LOGO_IN_START, LOGO_IN_END)))
            val rx = 146f * s * sc
            val ry = 52f * s * sc
            val rot = -0.32f
            val base = easeOutCubic(win(t, ORBIT_IN_START, ORBIT_IN_END)) *
                (1f - easeInOutCubic(win(t, ORBIT_OUT_START, ORBIT_OUT_END)))

            if (base > 0.004f) {
                val angle = easeInOutCubic(progress) * TAU * 1.75f - 0.6f

                canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(rot * 180f / PI.toFloat())
                trackPaint.alpha = (0.10f * base * 255).toInt()
                trackPaint.style = Paint.Style.STROKE
                val oval = android.graphics.RectF(-rx, -ry, rx, ry)
                canvas.drawOval(oval, trackPaint)
                canvas.restore()

                // ekor komet: 26 segmen memudar
                val segments = 26
                val trail = 1.9f
                for (i in segments - 1 downTo 0) {
                    val k = 1f - i / segments.toFloat()
                    val a0 = angle - trail * (i + 1) / segments
                    val a1 = angle - trail * i / segments
                    val p0x = cx + rx * cos(a0) * cos(rot) - ry * sin(a0) * sin(rot)
                    val p0y = cy + rx * cos(a0) * sin(rot) + ry * sin(a0) * cos(rot)
                    val p1x = cx + rx * cos(a1) * cos(rot) - ry * sin(a1) * sin(rot)
                    val p1y = cy + rx * cos(a1) * sin(rot) + ry * sin(a1) * cos(rot)
                    arcPaint.color = Color.rgb(
                        (245 + 7 * k).toInt().coerceIn(0, 255),
                        (199 + 30 * k).toInt().coerceIn(0, 255),
                        (103 + 65 * k).toInt().coerceIn(0, 255)
                    )
                    arcPaint.alpha = (base * Math.pow(k.toDouble(), 1.7).toFloat() * 0.9f * 255).toInt()
                    arcPaint.strokeWidth = (0.4f + 2.6f * k) * density
                    canvas.drawLine(p0x, p0y, p1x, p1y, arcPaint)
                }

                val hx = cx + rx * cos(angle) * cos(rot) - ry * sin(angle) * sin(rot)
                val hy = cy + rx * cos(angle) * sin(rot) + ry * sin(angle) * cos(rot)
                headPaint.shader = RadialGradient(
                    hx, hy, 10f * density,
                    intArrayOf(withAlpha(goldLight, 0.9f * base), withAlpha(gold, 0f)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(hx, hy, 10f * density, headPaint)
            }

            if (flash > 0f) {                                   // kilatan menyatu ke bingkai
                flarePaint.shader = RadialGradient(
                    cx, cy, 98f * s,
                    intArrayOf(
                        withAlpha(gold, 0f),
                        withAlpha(goldLight, 0.32f * flash),
                        withAlpha(gold, 0f)
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, 98f * s, flarePaint)
            }
        }
    }

    // ---------------------------------------------------------------- fase 3
    private fun drawFlares(canvas: Canvas, t: Float, cx: Float, cy: Float, s: Float) {
        val f1 = flareState(t, FLARE1_START)
        val f2 = flareState(t, FLARE2_START)
        if (f1.a > 0.004f) {
            drawFlare(canvas, cx + 0f, cy - 63f * s, 27f * s * f1.s, 0.35f + t * 0.00045f, min(1f, f1.a))
        }
        if (f2.a > 0.004f) {
            drawFlare(canvas, cx, cy + 47f * s, 21f * s * f2.s, -0.5f - t * 0.0004f, min(1f, f2.a) * 0.85f)
        }
    }

    private fun flareState(t: Float, start: Float): FlareState {
        val rise = easeOutBack(clamp01((t - start) / 240f))
        val late = 1f - 0.5f * easeInOutCubic(win(t, FLARE_END, TOTAL - 100f))
        val pulse = if (t < FLARE_END) {
            0.86f + 0.14f * sin((t - start) * 0.012f)
        } else {
            0.72f + 0.28f * sin((t - FLARE_END) * 0.006f + 1.2f)
        }
        return FlareState(clamp01(rise) * late * pulse, 0.5f + 0.5f * clamp01(rise))
    }

    private fun drawFlare(canvas: Canvas, x: Float, y: Float, r: Float, rot: Float, a: Float) {
        if (a <= 0.004f || r <= 0f) return
        flarePaint.shader = RadialGradient(
            x, y, r * 2.4f,
            intArrayOf(withAlpha(goldLight, 0.50f * a), withAlpha(gold, 0.20f * a), withAlpha(gold, 0f)),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, r * 2.4f, flarePaint)

        // garis lensa silang
        canvas.save()
        arcPaint.strokeWidth = 1.6f * density
        arcPaint.shader = LinearGradient(
            x - r * 3.1f, y, x + r * 3.1f, y,
            intArrayOf(withAlpha(goldLight, 0f), withAlpha(white, 0.85f * a * 0.55f), withAlpha(goldLight, 0f)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawLine(x - r * 3.1f, y, x + r * 3.1f, y, arcPaint)
        arcPaint.shader = LinearGradient(
            x, y - r * 2.3f, x, y + r * 2.3f,
            intArrayOf(withAlpha(goldLight, 0f), withAlpha(white, 0.85f * a * 0.40f), withAlpha(goldLight, 0f)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawLine(x, y - r * 2.3f, x, y + r * 2.3f, arcPaint)
        canvas.restore()

        // bintang 4 sudut
        starPath.reset()
        starPath.moveTo(0f, -r)
        starPath.quadTo(0.16f * r, -0.16f * r, r, 0f)
        starPath.quadTo(0.16f * r, 0.16f * r, 0f, r)
        starPath.quadTo(-0.16f * r, 0.16f * r, -r, 0f)
        starPath.quadTo(-0.16f * r, -0.16f * r, 0f, -r)
        starPath.close()
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rot * 180f / PI.toFloat())
        flarePaint.shader = RadialGradient(
            0f, 0f, r,
            intArrayOf(withAlpha(white, 0.95f * a), withAlpha(goldLight, 0.5f * a), withAlpha(gold, 0f)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(starPath, flarePaint)
        canvas.restore()

        starPaint.shader = null
        starPaint.color = white
        starPaint.alpha = (0.9f * a * 255).toInt()
        canvas.drawCircle(x, y, maxOf(1f, r * 0.16f), starPaint)
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or (((alpha.coerceIn(0f, 1f) * 255).toInt()) shl 24)

    private class FlareState(val a: Float, val s: Float)

    private companion object {
        const val TAU = (2 * PI).toFloat()
        const val TOTAL = 2500f
        const val LOGO_IN_START = 250f
        const val LOGO_IN_END = 900f
        const val ORBIT_START = 250f
        const val ORBIT_END = 1250f
        const val ORBIT_IN_START = 300f
        const val ORBIT_IN_END = 560f
        const val ORBIT_OUT_START = 1020f
        const val ORBIT_OUT_END = 1250f
        const val FLASH_START = 1060f
        const val FLASH_END = 1280f
        const val FLARE1_START = 1100f
        const val FLARE2_START = 1260f
        const val FLARE_END = 2160f

        fun win(t: Float, start: Float, end: Float): Float =
            if (t <= start) 0f else if (t >= end) 1f else (t - start) / (end - start)

        fun clamp01(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v

        fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        fun easeOutCubic(x: Float): Float {
            val p = 1f - x
            return 1f - p * p * p
        }

        fun easeInOutCubic(x: Float): Float =
            if (x < 0.5f) 4f * x * x * x else {
                val p = -2f * x + 2f
                1f - p * p * p / 2f
            }

        fun easeOutBack(x: Float): Float {
            val c = 1.70158f
            val p = x - 1f
            return 1f + (c + 1f) * p * p * p + c * p * p
        }
    }
}
