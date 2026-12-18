package com.novera.app.ui.main

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.novera.app.R
import com.novera.app.data.Flags
import com.novera.app.data.MusicMockData
import com.novera.app.ui.notes.NotesActivity
import com.novera.app.ui.music.MusicNowPlayingActivity
import com.novera.app.ui.series.CreateSeriesActivity
import com.novera.app.ui.series.CreateVolumeActivity
import com.novera.app.ui.update.UpdateDialog
import com.novera.app.update.AppUpdate
import com.novera.app.util.MusicPlayer

/**
 * MAIN — bottom navigation: Beranda, Library, Planning, Pengaturan + FAB "+".
 * FAB membuka pilihan kontekstual, bukan satu form campur aduk.
 * Catatan tablet: gunakan navigation rail (dokumentasi handoff, P2).
 */
class MainActivity : AppCompatActivity() {

    // ===== Integrasi Music: mini player (GONE saat idle; tidak menutupi FAB/nav) =====
    private val musicListener = { if (!isFinishing) renderMini() }

    override fun onResume() {
        super.onResume()
        MusicPlayer.addListener(musicListener)
        renderMini()
    }

    override fun onPause() {
        MusicPlayer.removeListener(musicListener)
        super.onPause()
    }

    private fun renderMini() {
        val mini = findViewById<android.widget.LinearLayout?>(R.id.musicMini) ?: return
        val cur = MusicPlayer.current
        if (cur == null) {
            mini.visibility = View.GONE
            return
        }
        mini.visibility = View.VISIBLE
        val miniArt = mini.findViewById<com.novera.app.util.MusicArt>(R.id.musicMiniArt)
        miniArt.variant = cur.id.hashCode() % 4
        com.novera.app.util.MusicCover.bind(miniArt, cur)
        mini.findViewById<android.widget.TextView>(R.id.musicMiniTitle).text = cur.title
        mini.findViewById<android.widget.TextView>(R.id.musicMiniArtist).text =
            MusicMockData.artist(cur.artistId)?.name ?: getString(com.novera.app.R.string.music_unknown_artist)
        val toggle = mini.findViewById<android.widget.ImageButton>(R.id.musicMiniToggle)
        toggle.setImageResource(if (MusicPlayer.playing) com.novera.app.R.drawable.music_pause else com.novera.app.R.drawable.music_play)
        toggle.contentDescription = getString(if (MusicPlayer.playing) com.novera.app.R.string.music_cd_pause else com.novera.app.R.string.music_cd_play)
        toggle.setOnClickListener { MusicPlayer.toggle() }
        mini.findViewById<android.widget.ImageButton>(R.id.musicMiniClose).setOnClickListener { MusicPlayer.clearSession() }
        mini.setOnClickListener { com.novera.app.util.Ext.go(this, MusicNowPlayingActivity::class.java) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> show(HomeFragment())
                R.id.nav_library -> show(LibraryFragment())
                R.id.nav_planning -> show(PlanningFragment())
                R.id.nav_settings -> show(SettingsFragment())
            }
            true
        }
        show(HomeFragment())
        findViewById<ImageButton>(R.id.fab).setOnClickListener { fabMenu() }

        // Pembaruan otomatis (0.9.6): sekali per masuk layar utama, cek rilis penuh
        // terbaru di GitHub. Senyap bila tidak ada yang lebih baru / sedang offline.
        AppUpdate.check { info ->
            if (info != null && !isFinishing) UpdateDialog(this@MainActivity, info).show()
        }
    }

    private fun show(f: Fragment) {
        supportFragmentManager.beginTransaction().replace(R.id.container, f).commit()
    }

    fun switchTab(itemId: Int) {
        findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = itemId
    }

    private fun dip(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** FAB kontekstual: Buat Series / Buat Catatan / Buat Volume. */
    private fun fabMenu() {
        val sheet = BottomSheetDialog(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_sheet)
            setPadding(dip(20), dip(12), dip(20), dip(24))
        }
        box.addView(menuGrab())
        val title = TextView(this).apply {
            text = "Buat baru"; textSize = 16f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
        }
        box.addView(title, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dip(10); bottomMargin = dip(4)
        })
        fun item(label: String, icon: Int, sub: String? = null, onClick: (() -> Unit)? = null) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dip(48); setPadding(dip(4), dip(4), dip(4), dip(4))
                background = getDrawable(R.drawable.bg_btn_soft)?.apply { alpha = 0 }
                setOnClickListener {
                    sheet.dismiss(); onClick?.invoke()
                        ?: Toast.makeText(this@MainActivity, "$label — demo", Toast.LENGTH_SHORT).show()
                }
            }
            val iv = ImageView(this).apply {
                setImageResource(icon); setColorFilter(getColor(R.color.gold_text))
                background = getDrawable(R.drawable.bg_tile_gold)
                setPadding(dip(8), dip(8), dip(8), dip(8))
            }
            row.addView(iv, LinearLayout.LayoutParams(dip(36), dip(36)))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val tv = TextView(this).apply {
                text = label; textSize = 15f
                setTextColor(getColor(R.color.text_primary)); setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            col.addView(tv)
            if (sub != null) col.addView(TextView(this).apply {
                text = sub; textSize = 11.5f; setTextColor(getColor(R.color.text_tertiary))
            })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dip(14) })
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dip(6) })
        }
        item("Buat Series", R.drawable.ic_book_open, "Wadah utama karya") {
            com.novera.app.util.Ext.go(this, CreateSeriesActivity::class.java)
        }
        item("Buat Catatan", R.drawable.ic_note, "Ide, referensi, dialog") {
            com.novera.app.util.Ext.go(this, NotesActivity::class.java)
        }
        if (!Flags.freshMode) {
            item("Buat Volume", R.drawable.ic_layers, "Di dalam Series aktif (demo)") {
                com.novera.app.util.Ext.go(this, CreateVolumeActivity::class.java, "vid" to "v1")
            }
        }
        sheet.setContentView(box)
        sheet.show()
    }

    private fun menuGrab(): android.view.View {
        val v = android.view.View(this)
        v.setBackgroundResource(R.drawable.bg_nav_pill)
        return v
    }
}
