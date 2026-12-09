package com.novera.app.ui.discover

import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.data.ChKind
import com.novera.app.data.MockData
import com.novera.app.ui.adapters.ChapterAdapter
import com.novera.app.util.Ext
import com.novera.app.util.States
import com.novera.app.util.chapterLabel

/**
 * GLOBAL SEARCH — pencarian lintas Series/Bab/Karakter/World/Notes (data dummy lokal),
 * highlight istilah, filter kategori, recent search, empty result.
 */
class SearchActivity : AppCompatActivity() {

    private val world get() = MockData.world
    private var query = ""
    private var cat = "Semua"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val et = findViewById<EditText>(R.id.etQuery)
        et.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                query = s?.toString()?.trim() ?: ""
                render()
            }
        })
        et.post { et.requestFocus() }
        buildChips()
        renderRecent()
        render()
    }

    private fun dip(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildChips() {
        val box = findViewById<LinearLayout>(R.id.searchChips)
        box.removeAllViews()
        listOf("Semua", "Series", "Bab", "Karakter", "World", "Notes").forEach { c ->
            val t = TextView(this)
            t.text = c
            t.setPadding(dip(13), dip(6), dip(13), dip(6))
            t.minWidth = dip(34); t.gravity = Gravity.CENTER
            t.textSize = 13f; t.setTypeface(t.typeface, Typeface.BOLD)
            t.setBackgroundResource(R.drawable.bg_chip)
            t.setTextColor(getColor(if (c == cat) R.color.gold_text else R.color.text_secondary))
            t.setOnClickListener { cat = c; buildChips(); render() }
            box.addView(t, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dip(34)).apply { rightMargin = dip(8) })
        }
    }

    // recent search demo
    private fun renderRecent() {
        val rv = findViewById<RecyclerView>(R.id.rvRecent)
        val recents = listOf("Peta Hidup", "Lira", "Bab 02")
        rv.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        // VH lokal di luar object (supertipe anonim tak bisa merujuk kelas miliknya). 'v' ADALAH TextView chip itu sendiri
        // (tanpa id text1) -> findViewById(android.R.id.text1) mengembalikan null (crash) -> pakai cast.
        class VH(v: View) : RecyclerView.ViewHolder(v) { val t: TextView = v as TextView }
        rv.adapter = object : RecyclerView.Adapter<VH>() {
            override fun onCreateViewHolder(p: ViewGroup, vt: Int) = VH(TextView(this@SearchActivity).apply {
                setPadding(dip(13), dip(6), dip(13), dip(6)); textSize = 13f; setTypeface(typeface, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_chip); setTextColor(getColor(R.color.text_secondary))
            })
            override fun getItemCount() = recents.size
            override fun onBindViewHolder(h: VH, pos: Int) {
                h.t.text = recents[pos]
                h.t.setOnClickListener {
                    findViewById<EditText>(R.id.etQuery).setText(recents[pos]); findViewById<View>(R.id.recentBox).visibility = View.GONE
                }
            }
        }
    }

    private data class Res(val icon: Int, val title: String, val sub: String, val cat: String, val go: () -> Unit)

    private fun search(): List<Res> {
        val q = query.lowercase()
        if (q.isEmpty()) return emptyList()
        val out = mutableListOf<Res>()
        val want = { c: String -> cat == "Semua" || cat == c }
        if (want("Series")) world.visibleSeries().forEach { s ->
            if (s.title.lowercase().contains(q) || s.desc.lowercase().contains(q))
                out.add(Res(R.drawable.ic_book_open, s.title, s.genre.joinToString(" · "), "Series") {
                    Ext.go(this, com.novera.app.ui.series.SeriesActivity::class.java, "sid" to s.id, "tab" to "overview")
                })
        }
        if (want("Bab")) world.chapters.forEach { c ->
            if (c.title.lowercase().contains(q) || c.content.lowercase().contains(q))
                out.add(Res(R.drawable.ic_file_text, "${chapterLabel(c.no, c.kind)} — ${c.title}",
                    "${Ext.fmt(c.words)} kata · ${Ext.statusLabel(c.status)}", "Bab") {
                    Ext.go(this, com.novera.app.ui.editor.EditorActivity::class.java, "cid" to c.id)
                })
        }
        if (want("Karakter")) world.characters.forEach { c ->
            if (c.name.lowercase().contains(q) || c.alias.lowercase().contains(q))
                out.add(Res(R.drawable.ic_users, c.name, "${c.role} · ${c.age} th", "Karakter") {
                    Ext.go(this, com.novera.app.ui.characters.CharacterProfileActivity::class.java, "chid" to c.id)
                })
        }
        if (want("World")) world.world.forEach { e ->
            if (e.name.lowercase().contains(q) || e.desc.lowercase().contains(q))
                out.add(Res(R.drawable.ic_globe, e.name, e.cat, "World") {
                    Ext.go(this, com.novera.app.ui.world.WorldListActivity::class.java, "cat" to e.cat)
                })
        }
        if (want("Notes")) world.notes.forEach { n ->
            if (n.title.lowercase().contains(q) || n.body.lowercase().contains(q))
                out.add(Res(R.drawable.ic_note, n.title, n.labels.joinToString(", ").ifBlank { "Catatan" }, "Notes") {
                    Ext.go(this, com.novera.app.ui.notes.NoteEditActivity::class.java, "nid" to n.id)
                })
        }
        return out
    }

    private fun render() {
        val body = findViewById<android.view.ViewGroup>(R.id.searchBody)
        val rv = findViewById<RecyclerView>(R.id.rvResults)
        val noRes = findViewById<LinearLayout>(R.id.noResults)
        val recentBox = findViewById<View>(R.id.recentBox)
        if (query.isEmpty()) {
            recentBox.visibility = View.VISIBLE
            rv.visibility = View.GONE; noRes.visibility = View.GONE
            return
        }
        recentBox.visibility = View.GONE
        val results = search()
        if (results.isEmpty()) {
            rv.visibility = View.GONE; noRes.visibility = View.VISIBLE
            States.show(noRes, States.empty(this, R.drawable.ic_search, "Tidak ada hasil",
                "Tidak ditemukan \u201c$query\u201d pada kategori $cat. Coba kata kunci atau kategori lain."))
            return
        }
        noRes.visibility = View.GONE; rv.visibility = View.VISIBLE
        rv.layoutManager = LinearLayoutManager(this)
        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val icon: ImageView = v.findViewById(R.id.ivIcon)
            val title: TextView = v.findViewById(R.id.tvTitle)
            val sub: TextView = v.findViewById(R.id.tvSub)
            val catTv: TextView = v.findViewById(R.id.tvCat)
        }
        rv.adapter = object : RecyclerView.Adapter<VH>() {
            override fun onCreateViewHolder(p: ViewGroup, vt: Int) = VH(layoutInflater.inflate(R.layout.item_search_result, p, false))
            override fun getItemCount() = results.size
            override fun onBindViewHolder(h: VH, pos: Int) {
                val r = results[pos]
                h.icon.setImageResource(r.icon)
                h.title.text = highlight(r.title, query)
                h.sub.text = r.sub
                h.catTv.text = r.cat
                h.itemView.setOnClickListener { r.go() }
            }
        }
    }

    /** Highlight istilah pencarian dengan bold. */
    private fun highlight(text: String, q: String): SpannableStringBuilder {
        val sb = SpannableStringBuilder(text)
        val idx = text.lowercase().indexOf(q.lowercase())
        if (idx >= 0 && q.isNotEmpty()) {
            sb.setSpan(StyleSpan(Typeface.BOLD), idx, idx + q.length, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }
}
