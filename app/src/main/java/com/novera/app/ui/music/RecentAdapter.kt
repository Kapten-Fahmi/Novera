package com.novera.app.ui.music

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.util.dp

/** VH di luar adapter anonim (aturan handoff §11.5); wajib publik karena
 *  menjadi type-argument supertype adapter publik (Kotlin melarang
 *  'public' API mengekspos tipe private-in-file). */
class RecentVH(v: View) : RecyclerView.ViewHolder(v)

class RecentAdapter(
    private val items: List<String>,
    private val onPick: (String) -> Unit
) : RecyclerView.Adapter<RecentVH>() {

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): RecentVH {
        val t = TextView(p.context)
        t.setPadding(13.dp(p.context), 6.dp(p.context), 13.dp(p.context), 6.dp(p.context))
        t.gravity = Gravity.CENTER
        t.textSize = 13f
        t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
        t.setBackgroundResource(R.drawable.bg_chip)
        t.setTextColor(p.context.getColor(R.color.text_secondary))
        return RecentVH(t)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: RecentVH, pos: Int) {
        (h.itemView as TextView).text = items[pos]
        h.itemView.setOnClickListener { onPick(items[pos]) }
    }
}
