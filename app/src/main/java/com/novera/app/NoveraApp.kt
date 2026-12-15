package com.novera.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.novera.app.data.Flags
import com.novera.app.data.NovelStore
import com.novera.app.data.di.AppContainer
import com.novera.app.util.CrashReporter
import com.novera.app.util.MusicPrefs
import com.novera.app.util.MusicCover
import com.novera.app.util.MusicNet
import com.novera.app.util.MusicOverlay
import com.novera.app.util.MusicPlayer

/**
 * Novera — Novel Writing Studio (Prototype UI Native Android).
 * Tema gelap adalah default identitas; tema terang mengikuti DayNight resources.
 */
class NoveraApp : Application() {

    /** M1: akses repository Room/DataStore tanpa membuka DB di main thread (semua lazy). */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.create(this)
        CrashReporter.install(this)   // hanya build debug: simpan stack trace crash + tampilkan dialog 'Salin' saat dibuka lagi
        // M2: muat data novel dari Room sebelum layar pertama (tidak ada auto-seed demo).
        NovelStore.start(this)
        // M3: preferensi Music dari DataStore (persisten setelah force-stop).
        MusicPrefs.bind(this)
        MusicPlayer.bindContext(this) // engine playback: konteks untuk audio focus + toast error
        MusicCover.bindContext(this)  // cover art: konteks untuk cache disk
        MusicNet.bindContext(this)    // musik internet (r1.8): konteks untuk cache lirik LRCLIB
        // Bar dinamis global (r1.7): pil lirik kecil otomatis terpasang di semua layar
        registerActivityLifecycleCallbacks(MusicOverlay)
        val prefs = getSharedPreferences("novera", MODE_PRIVATE)
        Flags.theme = prefs.getString("theme", "dark") ?: "dark"
        applyTheme()
    }

    fun saveTheme(theme: String) {
        Flags.theme = theme
        getSharedPreferences("novera", MODE_PRIVATE).edit().putString("theme", theme).apply()
        applyTheme()
    }

    fun applyTheme() {
        AppCompatDelegate.setDefaultNightMode(when (Flags.theme) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "system" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_YES
        })
    }
}
