package com.novera.app.ui.main

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.novera.app.R
import com.novera.app.data.Flags
import com.novera.app.data.MockData
import com.novera.app.ui.adapters.SeriesAdapter
import com.novera.app.ui.discover.SearchActivity
import com.novera.app.ui.series.CreateSeriesActivity
import com.novera.app.util.Ext
import com.novera.app.util.States

/** LIBRARY — grid/list, filter genre, sort, skeleton loading, empty state, menu konteks per Series. */
class LibraryFragment : Fragment() {

    private var viewMode = 0 // 0 grid, 1 list
    private var filterGenre = "Semua"
    private var sortIdx = 0
    private var loaded = false

    private val world get() = MockData.world

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View =
        i.inflate(R.layout.fragment_library, c, false)

    override fun onViewCreated(v: View, s: Bundle?) {
        v.findViewById<View>(R.id.btnSearch).setOnClickListener { Ext.go(requireContext(), SearchActivity::class.java) }
        v.findViewById<View>(R.id.btnSort).setOnClickListener { showSortSheet() }
        v.findViewById<View>(R.id.segGrid).setOnClickListener { viewMode = 0; render() }
        v.findViewById<View>(R.id.segList).setOnClickListener { viewMode = 1; render() }
        buildChips()
        render()
    }

    private fun dip(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun buildChips() {
        val box = requireView().findViewById<LinearLayout>(R.id.chips)
        box.removeAllViews()
        val genres = mutableListOf("Semua")
        world.visibleSeries().forEach { s -> s.genre.forEach { g -> if (!genres.contains(g)) genres.add(g) } }
        genres.forEach { g ->
            val t = TextView(requireContext())
            t.text = g
            t.setPadding(dip(13), dip(6), dip(13), dip(6))
            t.minWidth = dip(34)
            t.gravity = Gravity.CENTER
            t.textSize = 13f
            t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
            t.setBackgroundResource(R.drawable.bg_chip)
            t.setTextColor(requireContext().getColor(if (g == filterGenre) R.color.gold_text else R.color.text_secondary))
            t.setOnClickListener { filterGenre = g; buildChips(); render() }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dip(34))
            lp.rightMargin = dip(8)
            box.addView(t, lp)
        }
    }

    private fun showSortSheet() {
        val opts = resources.getStringArray(R.array.sort_library)
        com.google.android.material.bottomsheet.BottomSheetDialog(requireContext()).apply {
            val box = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_sheet)
                setPadding(dip(20), dip(14), dip(20), dip(24))
            }
            box.addView(TextView(requireContext()).apply {
                text = "Urutkan berdasarkan"; textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(requireContext().getColor(R.color.text_primary))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dip(8) })
            opts.forEachIndexed { idx, label ->
                val t = TextView(requireContext()).apply {
                    text = if (idx == sortIdx) "●  $label" else "○  $label"
                    textSize = 14.5f
                    setTextColor(requireContext().getColor(if (idx == sortIdx) R.color.gold_text else R.color.text_primary))
                    minHeight = dip(44)
                    gravity = Gravity.CENTER_VERTICAL
                    setOnClickListener { sortIdx = idx; dismiss(); render() }
                }
                box.addView(t, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            setContentView(box); show()
        }
    }

    private fun render() {
        val v = requireView()
        (v.findViewById<TextView>(R.id.segGrid)).setBackgroundResource(if (viewMode == 0) R.drawable.bg_btn_primary else R.drawable.bg_btn_soft)
        (v.findViewById<TextView>(R.id.segGrid)).setTextColor(requireContext().getColor(if (viewMode == 0) R.color.gold_ink else R.color.text_primary))
        (v.findViewById<TextView>(R.id.segList)).setBackgroundResource(if (viewMode == 1) R.drawable.bg_btn_primary else R.drawable.bg_btn_soft)
        (v.findViewById<TextView>(R.id.segList)).setTextColor(requireContext().getColor(if (viewMode == 1) R.color.gold_ink else R.color.text_primary))

        val body = v.findViewById<FrameLayout>(R.id.libBody)
        val rv = v.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvLibrary)

        if (Flags.failLoad) {
            rv.visibility = View.GONE
            States.show(body, States.error(requireContext()) {
                Flags.failLoad = false; render()
            })
            return
        }
        if (!loaded) {
            rv.visibility = View.GONE
            States.show(body, States.loading(requireContext()))
            rv.postDelayed({ loaded = true; if (isAdded && view != null) render() }, 700)
            return
        }
        rv.visibility = View.VISIBLE
        var list = world.visibleSeries()
        v.findViewById<TextView>(R.id.tvCount).text = "${list.size} Series"
        if (filterGenre != "Semua") list = list.filter { filterGenre in it.genre }
        list = when (sortIdx) {
            1 -> list.sortedByDescending { it.updated }
            2 -> list.sortedBy { it.title.lowercase() }
            3 -> list.sortedBy { it.created }
            else -> list   // 'Terakhir dibuka': model belum punya lastOpenedAt -> urutan asli (Milestone 1)
        }
        if (list.isEmpty()) {
            rv.visibility = View.GONE
            States.show(body, States.empty(requireContext(), R.drawable.ic_book_open, "Belum ada karya",
                "Semua Series yang kamu buat akan tampil di sini sebagai koleksi pribadimu.",
                getString(R.string.btn_buat_series)) { Ext.go(requireContext(), CreateSeriesActivity::class.java) })
            return
        }
        rv.visibility = View.VISIBLE
        body.removeAllViews(); body.addView(rv)
        rv.adapter = SeriesAdapter(list, if (viewMode == 0) SeriesAdapter.MODE_GRID else SeriesAdapter.MODE_ROW,
            onClick = { sid -> Ext.go(requireContext(), com.novera.app.ui.series.SeriesActivity::class.java, "sid" to sid, "tab" to "overview") })
        rv.layoutManager = if (viewMode == 0) GridLayoutManager(requireContext(), 2)
        else LinearLayoutManager(requireContext())
    }
}
