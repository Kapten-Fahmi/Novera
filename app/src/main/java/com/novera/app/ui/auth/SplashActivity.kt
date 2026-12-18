package com.novera.app.ui.auth

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.util.Log
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.novera.app.R
import com.novera.app.ui.widget.SplashFxView
import kotlin.math.sin

/**
 * SPLASH NOVERA — sinematik (video) + cadangan native 4 fase.
 *
 * JALUR UTAMA: `res/raw/novera_splash.mp4` (8 dtk, 1080×1920, H.264, TANPA trek suara) diputar
 * dengan [MediaPlayer] ke [TextureView]. Tanpa suara = tidak ada fokus audio yang direbut, jadi
 * musik yang sedang diputar pengguna tidak terganggu. Layar penuh dengan center-crop pada ponsel
 * potret; pada layar landscape/tablet video dipasang utuh (contain) di atas latar navy.
 * Ketuk layar = lewati. Splash sistem AndroidX TIDAK ditahan sampai frame video pertama:
 * menahan gambar jendela membuat TextureView tidak pernah membuat SurfaceTexture (lihat
 * [startVideo]). Selesai/dilewati → [OnboardingActivity].
 *
 * CADANGAN (koreografi native di bawah, tidak dihapus): dipakai bila video gagal disiapkan/diputar
 * (error decoder, frame pertama tak muncul dalam [SplashVideoTimeouts.FIRST_FRAME_TIMEOUT_MS]) dan
 * bila "reduced motion" aktif.
 *
 * ---- Koreografi native (cadangan) ----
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

    // --- splash video ---
    private lateinit var video: TextureView
    private var player: MediaPlayer? = null
    private var videoSurface: Surface? = null
    private var videoWidth = 0
    private var videoHeight = 0
    private var videoFailed = false
    private var nativeFallbackStarted = false
    private var leftWhilePlaying = false
    private var destroyed = false
    private val timeouts = SplashVideoTimeouts()
    private var playbackStarted = false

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

    private val goNext = Runnable { navigate("splash native selesai") }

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

        video = findViewById(R.id.splashVideo)

        if (reducedMotion()) {
            // Tanpa animasi: tampilkan keadaan akhir (native) lalu langsung lanjut.
            video.visibility = View.GONE
            applyFrame(TOTAL)
            handler.postDelayed(goNext, 350)
        } else {
            // JANGAN pakai setKeepOnScreenCondition sampai frame video pertama. Kondisi itu
            // mengembalikan false di onPreDraw sehingga jendela tidak digambar; TextureView baru
            // membuat SurfaceTexture di onDraw, jadi onSurfaceTextureAvailable tidak pernah
            // terpanggil -> timeout surface -> video selalu jatuh ke cadangan native.
            // Biarkan jendela menggambar (latar navy; lapisan native masih alpha 0) agar video mulai.
            startVideo()
        }
    }

    // ----------------------------------------------------------------- video

    private val timeoutRunnable = Runnable {
        val now = SystemClock.uptimeMillis()
        if (!timeouts.isTimedOut(now)) return@Runnable
        when (timeouts.stage) {
            SplashVideoTimeouts.Stage.WAITING_SURFACE -> {
                Log.w(
                    TAG,
                    "Surface timeout: TextureView belum siap setelah " +
                        "${SplashVideoTimeouts.SURFACE_TIMEOUT_MS} ms"
                )
                onVideoFailed("surface-timeout")
            }
            SplashVideoTimeouts.Stage.WAITING_FIRST_FRAME -> {
                Log.w(
                    TAG,
                    "First-frame timeout: frame pertama belum tampil setelah " +
                        "${SplashVideoTimeouts.FIRST_FRAME_TIMEOUT_MS} ms"
                )
                onVideoFailed("first-frame-timeout")
            }
            else -> Unit
        }
    }

    private fun scheduleTimeout(delayMs: Long) {
        handler.removeCallbacks(timeoutRunnable)
        if (delayMs > 0L) handler.postDelayed(timeoutRunnable, delayMs)
    }

    private fun cancelTimeout() {
        handler.removeCallbacks(timeoutRunnable)
    }

    private fun startVideo() {
        video.setOnClickListener { navigate("ketuk layar") } // ketuk = lewati
        video.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applyVideoTransform() }
        video.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                Log.i(TAG, "SurfaceTexture available: ${width}x${height}")
                if (!timeouts.onSurfaceAvailable()) {
                    Log.d(TAG, "SurfaceTexture diabaikan (sudah ditangani atau splash selesai)")
                    return
                }
                cancelTimeout()
                prepareVideo(Surface(st))
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                Log.d(TAG, "SurfaceTexture size changed: ${width}x${height}")
                applyVideoTransform()
            }

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                Log.d(TAG, "SurfaceTexture destroyed")
                if (!navigated) releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                // Cadangan sinyal frame pertama bila perangkat tidak mengirim MEDIA_INFO_VIDEO_RENDERING_START.
                if (playbackStarted) onVideoFirstFrame("surface_texture_updated")
            }
        }
        // Timeout tahap 1: hanya menunggu SurfaceTexture tersedia.
        val wait = timeouts.startSurfaceWait(SystemClock.uptimeMillis())
        scheduleTimeout(wait)
        Log.i(TAG, "Menunggu SurfaceTexture (timeout ${wait} ms)")
    }

    private fun prepareVideo(surface: Surface) {
        if (videoFailed || navigated || player != null) {
            surface.release()
            return
        }
        try {
            videoSurface = surface
            val mp = MediaPlayer()
            player = mp
            mp.setSurface(surface)
            mp.setDataSource(this, Uri.parse("android.resource://$packageName/${R.raw.novera_splash}"))
            mp.setVolume(0f, 0f)
            mp.isLooping = false
            Log.i(TAG, "MediaPlayer init: res/raw/novera_splash, volume=0")
            mp.setOnVideoSizeChangedListener { _, w, h ->
                Log.i(TAG, "onVideoSizeChanged: ${w}x${h}")
                videoWidth = w
                videoHeight = h
                applyVideoTransform()
            }
            mp.setOnPreparedListener { prepared ->
                Log.i(
                    TAG,
                    "onPrepared: ${prepared.videoWidth}x${prepared.videoHeight}, " +
                        "durasi ${prepared.duration} ms"
                )
                videoWidth = prepared.videoWidth
                videoHeight = prepared.videoHeight
                applyVideoTransform()
                if (!navigated && !videoFailed) {
                    playbackStarted = true
                    prepared.start()
                    Log.i(TAG, "Pemutaran video dimulai")
                }
            }
            mp.setOnInfoListener { _, what, extra ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    Log.i(TAG, "MEDIA_INFO_VIDEO_RENDERING_START (what=$what, extra=$extra)")
                    onVideoFirstFrame("rendering_start")
                }
                false
            }
            mp.setOnCompletionListener {
                Log.i(TAG, "onCompletion: video selesai")
                navigate("video selesai")
            }
            mp.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "onError: what=$what, extra=$extra")
                onVideoFailed("mediaplayer-error what=$what extra=$extra")
                true
            }
            Log.i(TAG, "prepareAsync started")
            mp.prepareAsync()
            // Timeout tahap 2: baru dimulai setelah prepareAsync() dijalankan.
            val wait = timeouts.startFirstFrameWait(SystemClock.uptimeMillis())
            scheduleTimeout(wait)
            Log.i(TAG, "Menunggu frame pertama (timeout ${wait} ms)")
        } catch (e: Exception) {
            Log.e(TAG, "Exception saat menyiapkan video: ${e.javaClass.simpleName}: ${e.message}", e)
            onVideoFailed("exception ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun onVideoFirstFrame(source: String) {
        if (videoFailed || navigated) return
        if (timeouts.stage != SplashVideoTimeouts.Stage.WAITING_FIRST_FRAME) return
        timeouts.onFirstFrame()
        cancelTimeout()
        video.alpha = 1f
        Log.i(TAG, "Frame pertama tampil ($source); alpha=1; video diputar sampai selesai")
    }

    /** Video gagal: lepas pemutar, sembunyikan TextureView, jalankan koreografi native 4 fase. */
    private fun onVideoFailed(reason: String) {
        if (videoFailed || navigated) return
        videoFailed = true
        timeouts.settle()
        cancelTimeout()
        Log.w(TAG, "Video gagal ($reason) -> splash native 4 fase")
        releasePlayer()
        video.alpha = 0f
        video.visibility = View.GONE
        if (!nativeFallbackStarted) {
            nativeFallbackStarted = true
            playChoreography()
        }
    }

    /** Center-crop pada layar potret; contain pada landscape/tablet (video 9:16 tidak terpotong). */
    private fun applyVideoTransform() {
        val vw = video.width.toFloat()
        val vh = video.height.toFloat()
        if (vw <= 0f || vh <= 0f || videoWidth <= 0 || videoHeight <= 0) return
        val scale = if (vw <= vh) {
            maxOf(vw / videoWidth, vh / videoHeight)
        } else {
            minOf(vw / videoWidth, vh / videoHeight)
        }
        val matrix = Matrix()
        // TextureView meregangkan video ke seluruh view; skala balik ke rasio asli lalu perbesar sesuai mode.
        matrix.setScale(videoWidth * scale / vw, videoHeight * scale / vh, vw / 2f, vh / 2f)
        video.setTransform(matrix)
    }

    private fun releasePlayer() {
        playbackStarted = false
        player?.let {
            it.setOnCompletionListener(null)
            it.setOnErrorListener(null)
            it.setOnInfoListener(null)
            it.setOnPreparedListener(null)
            it.setOnVideoSizeChangedListener(null)
            try {
                it.release()
            } catch (e: Exception) {
                Log.w(TAG, "MediaPlayer release: ${e.message}")
            }
        }
        player = null
        val surface = videoSurface
        videoSurface = null
        try {
            surface?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Surface release: ${e.message}")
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
                if (!navigated && !leftWhilePlaying) handler.post(goNext)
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

    private fun navigate(reason: String) {
        if (navigated) return
        if (destroyed || isFinishing ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && isDestroyed)
        ) return
        navigated = true
        timeouts.settle()
        cancelTimeout()
        Log.i(TAG, "Pindah ke Onboarding ($reason)")
        releasePlayer()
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

    /** Pengguna keluar saat video berjalan: lepas dekoder; saat kembali langsung lanjut (bukan putar ulang). */
    override fun onStop() {
        super.onStop()
        if (!navigated) {
            leftWhilePlaying = true
            cancelTimeout()
            releasePlayer()
            Log.i(TAG, "onStop saat splash: pemutar dilepas, lanjut ke Onboarding saat kembali")
        }
    }

    override fun onRestart() {
        super.onRestart()
        if (leftWhilePlaying) {
            leftWhilePlaying = false
            navigate("kembali dari latar belakang")
        }
    }

    override fun onDestroy() {
        destroyed = true
        animators.forEach { it.cancel() }
        animators.clear()
        handler.removeCallbacksAndMessages(null)
        cancelTimeout()
        releasePlayer()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "NoveraSplash"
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
