package com.novera.app.util

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Typeface
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Pelapor crash KHUSUS build debug (FLAG_DEBUGGABLE). Saat aplikasi crash, stack trace disimpan ke file privat;
 * pada peluncuran berikutnya sebuah dialog menampilkannya dengan tombol "Salin" supaya bisa ditempel ke engineer
 * (tanpa adb/logcat). Build rilis tidak memasang apa pun. Tidak ada data yang dikirim ke jaringan.
 */
object CrashReporter {

    private const val FILE_NAME = "last_crash.txt"

    fun install(app: Application) {
        val debuggable = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable) return

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(app.filesDir, FILE_NAME).writeText("Thread: ${thread.name}\n\n$sw")
            } catch (ex: Throwable) {
                // jangan sampai pelapor sendiri menutupi crash aslinya
            }
            previous?.uncaughtException(thread, error)
        }

        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                // Splash berpindah otomatis; tampilkan dialog pada layar berikutnya
                if (activity.javaClass.simpleName == "SplashActivity") return
                val report = consume(activity) ?: return
                show(activity, report)
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    private fun consume(context: Context): String? {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return null
        val content = try { file.readText() } catch (ex: Throwable) { null }
        file.delete()
        return content
    }

    private fun show(activity: Activity, report: String) {
        val pad = (16 * activity.resources.displayMetrics.density).toInt()
        val body = TextView(activity).apply {
            text = report
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(pad, pad, pad, pad)
        }
        val scroll = ScrollView(activity).apply { addView(body) }
        MaterialAlertDialogBuilder(activity)
            .setTitle("Aplikasi sempat berhenti (laporan debug)")
            .setView(scroll)
            .setPositiveButton("Salin") { _, _ ->
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Novera crash", report))
                Toast.makeText(activity, "Laporan disalin. Tempel ke chat engineer.", Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Tutup", null)
            .show()
    }
}
