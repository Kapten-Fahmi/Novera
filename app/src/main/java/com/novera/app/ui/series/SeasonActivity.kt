package com.novera.app.ui.series

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.recyclerview.widget.LinearLayoutManager
import com.novera.app.R
import com.novera.app.data.MockData
import com.novera.app.ui.adapters.ArcAdapter
import com.novera.app.ui.adapters.ChapterAdapter
import com.novera.app.ui.editor.EditorActivity
import com.novera.app.util.Dialogs
import com.novera.app.util.Ext
import com.novera.app.util.States

/** SEASON DETAIL — Prolog, Arc, Bab tanpa Arc, Epilog. Arc = pengelompokan Bab, bukan dokumen. */
class SeasonActivity : AppCompatActivity() {

    private val world get() = MockData.world
    private var seid = "sn1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_season)
        seid = intent.getStringExtra("seid") ?: "sn1"
        val se = world.season(seid) ?: run { finish(); return }
        val v = world.volume(se.volId)!!

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvTopTitle).text = "Season ${se.no.toString().padStart(2, '0')} — ${se.title}"
        findViewById<TextView>(R.id.tvTopSub).text = "${v.title} · ${world.seriesById(v.seriesId)?.title}"
        Ext.setBadge(findViewById(R.id.badge), se.status)
        findViewById<TextView>(R.id.tvNo).text = "Season ${se.no.toString().padStart(2, '0')}"
        findViewById<TextView>(R.id.tvSummary).text = se.summary

        findViewById<View>(R.id.btnMenu).setOnClickListener { view -> menu(view, se.title) }
        findViewById<View>(R.id.btnAddProlog).setOnClickListener {
            Ext.go(this, CreateChapterActivity::class.java, "vid" to v.id, "seid" to seid, "kind" to "prolog")
        }
        findViewById<View>(R.id.btnAddEpilog).setOnClickListener {
            Ext.go(this, CreateChapterActivity::class.java, "vid" to v.id, "seid" to seid, "kind" to "epilog")
        }
        findViewById<View>(R.id.btnAddBab).setOnClickListener {
            Ext.go(this, CreateChapterActivity::class.java, "vid" to v.id, "seid" to seid)
        }
        findViewById<View>(R.id.btnAddArc).setOnClickListener {
            Dialogs.formSheet(this, "Buat Arc", listOf(
                Triple("Nomor Arc", (world.arcsOf(seid).size + 1).toString(), false),
                Triple("Nama Arc", "", true)
            )) { values ->
                val id = "a" + (world.arcs.size + 1)
                val no = values[0].toIntOrNull() ?: (world.arcsOf(seid).size + 1)
                world.arcs.add(com.novera.app.data.Arc(id, seid, no,
                    values[1].ifBlank { "Arc ${no.toString().padStart(2, '0')}" }, "", "", "", "direncanakan",
                    emptyList(), emptyList(), ""))
                world.season(seid)?.arcOrder?.add(id)
                Ext.demoToast(this, "Arc dibuat")
                renderAll()
            }
        }
        renderAll()
    }

    private fun renderAll() {
        val se = world.season(seid) ?: return
        val v = world.volume(se.volId)!!

        val pro = world.prologOf(seid)
        findViewById<TextView>(R.id.tvPrologEmpty).visibility = if (pro == null) View.VISIBLE else View.GONE
        val rvPro = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvProlog)
        if (pro != null) {
            rvPro.visibility = View.VISIBLE
            rvPro.layoutManager = LinearLayoutManager(this)
            rvPro.adapter = ChapterAdapter(listOf(pro)) { cid -> Ext.go(this, EditorActivity::class.java, "cid" to cid) }
        } else rvPro.visibility = View.GONE

        val arcs = world.arcsOf(seid)
        val rvArcs = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvArcs)
        val arcEmpty = findViewById<LinearLayout>(R.id.arcsEmpty)
        if (arcs.isEmpty()) {
            rvArcs.visibility = View.GONE; arcEmpty.visibility = View.VISIBLE
            States.show(arcEmpty, States.empty(this, R.drawable.ic_arc, "Belum ada Arc",
                "Arc mengelompokkan beberapa Bab menjadi satu alur cerita — bukan dokumen penyalin isi Bab.",
                "Buat Arc") { findViewById<View>(R.id.btnAddArc).performClick() })
        } else {
            rvArcs.visibility = View.VISIBLE; arcEmpty.visibility = View.GONE
            rvArcs.layoutManager = LinearLayoutManager(this)
            rvArcs.adapter = ArcAdapter(arcs) { aid -> Ext.go(this, ArcActivity::class.java, "aid" to aid) }
        }

        val loose = world.looseChapters(v.id)
        findViewById<TextView>(R.id.tvLooseEmpty).visibility = if (loose.isEmpty()) View.VISIBLE else View.GONE
        val rvLoose = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvLoose)
        rvLoose.visibility = if (loose.isEmpty()) View.GONE else View.VISIBLE
        rvLoose.layoutManager = LinearLayoutManager(this)
        rvLoose.adapter = ChapterAdapter(loose) { cid -> Ext.go(this, EditorActivity::class.java, "cid" to cid) }

        val epi = world.epilogOf(seid)
        val rvEpi = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvEpilog)
        if (epi != null) {
            rvEpi.visibility = View.VISIBLE
            rvEpi.layoutManager = LinearLayoutManager(this)
            rvEpi.adapter = ChapterAdapter(listOf(epi)) { cid -> Ext.go(this, EditorActivity::class.java, "cid" to cid) }
        } else rvEpi.visibility = View.GONE
    }

    private fun menu(v: View, title: String) {
        val pm = PopupMenu(this, v)
        pm.menu.add("Sembunyikan Season (demo)").setOnMenuItemClickListener {
            Ext.demoToast(this, "Season disembunyikan — proyek bisa ditulis tanpa Season"); true
        }
        pm.menu.add("Hapus Season…").setOnMenuItemClickListener {
            Dialogs.confirm(this, "Hapus Season?",
                "Season \u201c$title\u201d beserta struktur Arc-nya akan dihapus. Bab tetap aman dan berpindah ke daftar Bab langsung Volume.") {
                Ext.demoToast(this, "Hapus — data demo tidak benar-benar dihapus"); finish()
            }; true
        }
        pm.show()
    }
}
