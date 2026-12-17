package com.novera.app.ui.main

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.novera.app.R
import com.novera.app.data.Flags
import com.novera.app.data.MusicMockData
import com.novera.app.ui.notes.NotesActivity
import com.novera.app.ui.music.MusicNowPlayingActivity
import com.novera.app.ui.series.CreateSeriesActivity
import com.novera.app.ui.series.CreateVolumeActivity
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
        findViewById<ImageButton>(R.id.fab).setOnClickListener { v -> fabMenu(v) }
    }

    private fun show(f: Fragment) {
        supportFragmentManager.beginTransaction().replace(R.id.container, f).commit()
    }

    fun switchTab(itemId: Int) {
        findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = itemId
    }

    /**
     * FAB kontekstual: Buat Series / Buat Catatan / Buat Volume.
     * Memakai PopupMenu (sama seperti menu titik tiga di Series/Volume/Season) — bottom sheet
     * programatik sebelumnya tampil kosong di perangkat pengguna.
     */
    private fun fabMenu(anchor: View) {
        val pm = PopupMenu(this, anchor)
        fun item(label: String, onClick: () -> Unit) {
            pm.menu.add(label).setOnMenuItemClickListener { onClick(); true }
        }
        item("Buat Series") { com.novera.app.util.Ext.go(this, CreateSeriesActivity::class.java) }
        item("Buat Catatan") { com.novera.app.util.Ext.go(this, NotesActivity::class.java) }
        if (!Flags.freshMode) {
            item("Buat Volume") {
                com.novera.app.util.Ext.go(this, CreateVolumeActivity::class.java, "vid" to "v1")
            }
        }
        pm.show()
    }
}
