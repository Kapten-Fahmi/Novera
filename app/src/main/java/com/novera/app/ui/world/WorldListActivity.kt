package com.novera.app.ui.world

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.novera.app.R
import com.novera.app.data.MockData
import com.novera.app.data.WorldEntry
import com.novera.app.ui.adapters.WorldEntryAdapter
import com.novera.app.util.Dialogs
import com.novera.app.util.Ext
import com.novera.app.util.States

/** Daftar + detail entri worldbuilding (form tambah/edit, relasi antar entri, gambar opsional placeholder). */
class WorldListActivity : AppCompatActivity() {

    private val world get() = MockData.world
    private var cat = "Lokasi"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_world_list)
        cat = intent.getStringExtra("cat") ?: "Lokasi"
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSearch).setOnClickListener { Ext.go(this, com.novera.app.ui.discover.SearchActivity::class.java) }
        findViewById<TextView>(R.id.tvCat).text = cat
        findViewById<View>(R.id.btnAddEntry).setOnClickListener { addEntry() }
        render()
    }

    private fun render() {
        val entries = world.world.filter { it.cat == cat }
        findViewById<TextView>(R.id.tvCount).text = "${entries.size} entri"
        val rv = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvEntries)
        val state = findViewById<LinearLayout>(R.id.entryState)
        if (entries.isEmpty()) {
            rv.visibility = View.GONE; state.visibility = View.VISIBLE
            States.show(state, States.empty(this, R.drawable.ic_globe, "Belum ada entri",
                "Setiap entri memiliki nama, kategori, deskripsi, gambar opsional, relasi ke entri lain, dan catatan.",
                "+ Tambah Entri") { addEntry() })
        } else {
            rv.visibility = View.VISIBLE; state.visibility = View.GONE
            rv.layoutManager = LinearLayoutManager(this)
            rv.adapter = WorldEntryAdapter(entries) { id -> entries.firstOrNull { it.id == id }?.let { detail(it) } }
        }
    }

    private fun detail(e: WorldEntry) {
        val rel = if (e.rel.isEmpty()) "—" else e.rel.joinToString("\n• ", prefix = "• ")
        val body = "${e.desc}\n\nRelasi:\n$rel" +
            (if (e.notes.isNotBlank()) "\n\nCatatan: ${e.notes}" else "") +
            "\n\n[Placeholder gambar entri — unggah gambar aktif pada tahap implementasi]"
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(e.name)
            .setMessage(body)
            .setPositiveButton("Edit") { _, _ -> editEntry(e) }
            .setNegativeButton("Tutup", null)
            .setNeutralButton("Hapus") { _, _ ->
                Dialogs.confirm(this, "Hapus entri?", "Entri \u201c${e.name}\u201d akan dihapus (demo).") {
                    world.world.remove(e); Ext.demoToast(this, "Entri dihapus"); render()
                }
            }
            .show()
    }

    private fun addEntry() {
        Dialogs.formSheet(this, "Tambah Entri — $cat", listOf(
            Triple("Nama", "", false),
            Triple("Deskripsi", "", true),
            Triple("Catatan (opsional)", "", true)
        )) { values ->
            world.world.add(WorldEntry("w" + (world.world.size + 1), cat,
                values[0].ifBlank { "Entri baru" }, values[1], emptyList(), values[2]))
            Ext.demoToast(this, "Entri ditambahkan")
            render()
        }
    }

    private fun editEntry(e: WorldEntry) {
        Dialogs.formSheet(this, "Edit Entri", listOf(
            Triple("Nama", e.name, false),
            Triple("Deskripsi", e.desc, true),
            Triple("Catatan", e.notes, true)
        )) { values ->
            e.name = values[0].ifBlank { e.name }; e.desc = values[1]; e.notes = values[2]
            Ext.demoToast(this, "Entri diperbarui")
            render()
        }
    }
}
