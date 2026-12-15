package com.novera.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.novera.app.R

/**
 * SPLASH — logo, nama, tagline. TANPA progress palsu (tidak menampilkan
 * "sinkronisasi" sungguhan): hanya memuat prototype.
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val openNext = Runnable {
        if (isFinishing || isDestroyed) return@Runnable
        startActivity(Intent(this, OnboardingActivity::class.java))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        handler.postDelayed(openNext, 1600)
    }

    override fun onDestroy() {
        // M5: Runnable tidak boleh hidup lebih lama dari Activity (navigasi/pemutaran ulang).
        handler.removeCallbacks(openNext)
        super.onDestroy()
    }
}
