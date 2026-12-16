package com.novera.app.ui.auth

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.novera.app.R
import com.novera.app.ui.widget.SplashFxView
import kotlin.math.sin

/**
 * SPLASH RESMI NOVERA — 4 fase, total 2.500 ms.
 *
 * Sumber koreografi: `assets_source/splash_preview.html` (objek T dan G di sana).
 *   Fase 1  0–450 ms    bintang kosmik + pendar royal
 *   Fase 2  250–1100 ms logo fade+scale, cincin aura, orbit komet
 *   Fase 3  900–1850 ms sapuan cahaya emas diagonal + flare bintang
 *   Fase 4  1250–2250 ms tipografi merek (NOVERA + NOVEL WRITING STUDIO)
 *
 * Lifecycle: semua animator dibatalkan di [onDestroy], pindah layar dicek
 * isFinishing/isDestroyed, dan "reduced motion" sistem dihormati (tanpa animasi).
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val animators = ArrayList<ValueAnimator>()
    private var navigated = false

    private lateinit var fx: SplashFxView
    private lateinit var glow: View
    private lateinit var ringGold: View
    private lateinit var ringBlue: View
    private lateinit var logoFrame: FrameLayout
    private lateinit var logoSheen: View
    private lateinit var title: TextView
    private lateinit var divider: LinearLayout
    private lateinit var subtitle: TextView

    private val density by lazy { resources.displayMetrics.density }

    private val goNext = Runnable { navigate() }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Wajib SEBELUM super.onCreate: memasang postSplashScreenTheme (Theme.Novera).
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        window.statusBarColor = ContextCompat.getColor(this, R.color.splash_navy)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.splash_navy)

        fx = findViewById(R.id.splashFx)
        glow = findViewById(R.id.splashGlow)
        ringGold = findViewById(R.id.ringGold)
        ringBlue = findViewById(R.id.ringBlue)
        logoFrame = findViewById(R.id.logoFrame)
        logoSheen = findViewById(R.id.logoSheen)
        title = findViewById(R.id.brandTitle)
        divider = findViewById(R.id.brandDivider)
        subtitle = findViewById(R.id.brandSubtitle)

        // Sudut membulat 40dp pada bingkai emblem; sapuan cahaya ikut terpotong rapi.
        logoFrame.clipToOutline = true
        logoFrame.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: View, outline: android.graphics.Outline) {
                val radius = 40 * density
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        logoSheen.rotation = -28f
        logoSheen.translationX = -250f * density

        title.post { applyGoldGradient(title) }

        if (reducedMotion()) {
            // Tanpa animasi: tampilkan keadaan akhir lalu langsung lanjut.
            applyFrame(TOTAL)
            handler.postDelayed(goNext, 350)
        } else {
            playChoreography()
        }
    }

    // --------------------------------------------------------------- animasi

    private fun playChoreography() {
        val animator = ValueAnimator.ofFloat(0f, TOTAL)
        animator.duration = TOTAL.toLong()
        animator.interpolator = LinearInterpolator()
        animator.addUpdateListener { applyFrame(it.animatedValue as Float) }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                handler.post(goNext)
            }
        })
        animators.add(animator)
        animator.start()
    }

    /** Satu frame penuh. Nilai easing sama dengan mesin timeline di HTML. */
    private fun applyFrame(t: Float) {
        fx.timeMs = t

        // Fase 1 — pendar royal
        glow.alpha = easeOutCubic(win(t, 0f, 600f)) * (0.90f + 0.10f * sin(t * 0.0021f))

        // Fase 2 — emblem reveal
        val reveal = easeOutCubic(win(t, 250f, 900f))
        logoFrame.alpha = reveal
        logoFrame.scaleX = 0.86f + 0.14f * reveal
        logoFrame.scaleY = 0.86f + 0.14f * reveal

        val ringIn = easeOutCubic(win(t, 450f, 800f))
        val breathing = if (t > 900f) 0.82f + 0.18f * sin((t - 900f) * 0.0055f) else 1f
        ringGold.alpha = 0.85f * ringIn * breathing
        ringBlue.alpha = 0.55f * ringIn * breathing
        listOf(ringGold, ringBlue).forEach {
            it.scaleX = 0.86f + 0.14f * reveal
            it.scaleY = 0.86f + 0.14f * reveal
        }

        // Fase 3 — sapuan cahaya emas diagonal
        val sweep = win(t, 900f, 1850f)
        if (sweep > 0f && sweep < 1f) {
            logoSheen.alpha = sin(Math.PI.toFloat() * sweep)
            logoSheen.translationX = lerp(-250f, 250f, easeInOutCubic(sweep)) * density
        } else {
            logoSheen.alpha = 0f
        }

        // Fase 4 — tipografi merek
        val titleIn = easeOutCubic(win(t, 1250f, 1650f))
        title.alpha = titleIn
        title.letterSpacing = lerp(0.28f, 0.10f, easeOutCubic(win(t, 1250f, 1900f)))

        val dividerIn = easeOutCubic(win(t, 1400f, 1750f))
        divider.alpha = dividerIn
        divider.scaleX = 0.6f + 0.4f * dividerIn

        val subIn = easeOutCubic(win(t, 1500f, 1900f))
        subtitle.alpha = subIn
        subtitle.translationY = 14f * density * (1f - subIn)
    }

    /** Judul NOVERA memakai gradasi emas vertikal (#FCE5A8 → #F5C767 → #D49B35). */
    private fun applyGoldGradient(view: TextView) {
        if (view.width == 0) return
        view.paint.shader = LinearGradient(
            0f, 0f, 0f, view.textSize,
            intArrayOf(
                ContextCompat.getColor(this, R.color.splash_gold_light),
                ContextCompat.getColor(this, R.color.splash_gold),
                ContextCompat.getColor(this, R.color.splash_gold_deep)
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        view.invalidate()
    }

    // --------------------------------------------------------------- navigasi

    private fun navigate() {
        if (navigated) return
        if (isFinishing || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && isDestroyed)) return
        navigated = true
        startActivity(Intent(this, OnboardingActivity::class.java))
        finish()
    }

    /** Reduced motion: skala durasi animator sistem 0, atau animator dimatikan. */
    private fun reducedMotion(): Boolean {
        val scale = try {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (e: SecurityException) {
            1f
        }
        if (scale == 0f) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()
    }

    override fun onDestroy() {
        animators.forEach { it.cancel() }
        animators.clear()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private companion object {
        const val TOTAL = 2500f

        fun win(t: Float, start: Float, end: Float): Float =
            if (t <= start) 0f else if (t >= end) 1f else (t - start) / (end - start)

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
    }
}
