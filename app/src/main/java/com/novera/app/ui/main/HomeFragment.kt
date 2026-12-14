package com.novera.app.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.novera.app.R
import com.novera.app.data.ChKind
import com.novera.app.data.Flags
import com.novera.app.data.MockData
import com.novera.app.ui.adapters.SeriesAdapter
import com.novera.app.ui.discover.SearchActivity
import com.novera.app.ui.editor.EditorActivity
import com.novera.app.ui.notes.NotesActivity
import com.novera.app.ui.series.CreateSeriesActivity
import com.novera.app.ui.series.SeriesActivity
import com.novera.app.ui.settings.NotificationsActivity
import com.novera.app.ui.settings.ProfileActivity
import com.novera.app.util.Ext
import com.novera.app.util.States
import com.novera.app.util.chapterLabel

/** HOME — sapaan, pencarian global, lanjutkan menulis, proyek terbaru, ringkasan, pintasan, status jujur. */
class HomeFragment : Fragment() {

    private val world get() = MockData.world

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View =
        i.inflate(R.layout.fragment_home, c, false)

    override fun onViewCreated(v: View, s: Bundle?) {
        val series = world.visibleSeries()
        v.findViewById<TextView>(R.id.tvName).text = world.user.name
        v.findViewById<View>(R.id.avatar).setOnClickListener { Ext.go(requireContext(), ProfileActivity::class.java) }
        v.findViewById<View>(R.id.btnBell).setOnClickListener { Ext.go(requireContext(), NotificationsActivity::class.java) }
        v.findViewById<View>(R.id.musicBtnHome).setOnClickListener { Ext.go(requireContext(), com.novera.app.ui.music.MusicHubActivity::class.java) }
        v.findViewById<View>(R.id.musicCardHome).setOnClickListener { Ext.go(requireContext(), com.novera.app.ui.music.MusicHubActivity::class.java) }
        v.findViewById<View>(R.id.netBtnHome).setOnClickListener { Ext.go(requireContext(), com.novera.app.ui.music.MusicNetActivity::class.java) }
        v.findViewById<View>(R.id.searchBar).setOnClickListener { Ext.go(requireContext(), SearchActivity::class.java) }
        v.findViewById<View>(R.id.btnCreate).setOnClickListener { Ext.go(requireContext(), CreateSeriesActivity::class.java) }
        v.findViewById<View>(R.id.shortcutLibrary).setOnClickListener { (activity as? MainActivity)?.switchTab(R.id.nav_library) }
        v.findViewById<View>(R.id.shortcutPlanning).setOnClickListener { (activity as? MainActivity)?.switchTab(R.id.nav_planning) }
        v.findViewById<View>(R.id.shortcutNotes).setOnClickListener { Ext.go(requireContext(), NotesActivity::class.java) }
        v.findViewById<View>(R.id.btnSeeAll).setOnClickListener { (activity as? MainActivity)?.switchTab(R.id.nav_library) }

        val storage = v.findViewById<TextView>(R.id.tvStorage)
        if (Flags.offline) {
            storage.text = getString(R.string.demo_offline) + " · Cloud menunggu koneksi"
            v.findViewById<ImageView>(R.id.icStorage).setImageResource(R.drawable.ic_cloud_off)
        }

        val content = v.findViewById<View>(R.id.homeContent)
        val stateBox = v.findViewById<LinearLayout>(R.id.homeState)
        if (series.isEmpty()) {
            content.visibility = View.GONE
            States.show(stateBox, States.empty(requireContext(), R.drawable.ic_book_open,
                "Mulai dari Series pertamamu",
                "Series adalah wadah utama ceritamu — di dalamnya ada Volume, Season, Arc, Bab, karakter, dan dunia.",
                getString(R.string.btn_buat_series)) { Ext.go(requireContext(), CreateSeriesActivity::class.java) })
            return
        }
        content.visibility = View.VISIBLE
        stateBox.removeAllViews()

        // Lanjutkan menulis — bab terakhir yang berisi naskah
        val ch = world.recentChapters(series.first().id).firstOrNull()
            ?: world.chapters.first { it.kind == ChKind.BAB }
        val vol = world.volume(ch.volId)!!
        val sr = world.seriesById(vol.seriesId)!!
        v.findViewById<com.novera.app.util.CoverArt>(R.id.coverContinue).apply {
            variant = sr.cover; title = vol.title
        }
        v.findViewById<TextView>(R.id.tvContinueSeries).text =
            "${sr.title.uppercase()} · VOLUME ${vol.no.toString().padStart(2, '0')}"
        v.findViewById<TextView>(R.id.tvContinueChapter).text =
            "${chapterLabel(ch.no, ch.kind)} — ${ch.title}"
        v.findViewById<TextView>(R.id.tvContinueMeta).text =
            "${Ext.fmt(ch.words)} kata · ${Ext.statusLabel(ch.status)}"
        v.findViewById<android.widget.ProgressBar>(R.id.pbContinue).progress =
            (ch.words * 100 / 2500).coerceAtMost(100)
        v.findViewById<View>(R.id.cardContinue).setOnClickListener {
            Ext.go(requireContext(), EditorActivity::class.java, "cid" to ch.id)
        }
        v.findViewById<View>(R.id.btnContinue).setOnClickListener {
            Ext.go(requireContext(), EditorActivity::class.java, "cid" to ch.id)
        }

        v.findViewById<TextView>(R.id.statSeries).text = Ext.fmt(series.size)
        v.findViewById<TextView>(R.id.statDocs).text = Ext.fmt(world.docsOf(series.first().id).size)
        v.findViewById<TextView>(R.id.statWords).text = world.wordSummary(series.first().id)

        val rv = v.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvRecent)
        rv.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        // trailing lambda di Kotlin terikat ke parameter TERAKHIR (onMenu), bukan onClick -> pakai argumen bernama
        rv.adapter = SeriesAdapter(series, mode = SeriesAdapter.MODE_GRID_SMALL, onClick = { sid ->
            Ext.go(requireContext(), SeriesActivity::class.java, "sid" to sid, "tab" to "overview")
        })
    }
}
