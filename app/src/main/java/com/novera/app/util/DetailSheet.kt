package com.novera.app.util

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.novera.app.R

/**
 * Lembar detail bertema Novera (bottom sheet) untuk entri World dan event Timeline.
 * Hierarki: kategori -> judul (serif) -> panel ilustrasi -> deskripsi -> relasi -> catatan -> aksi.
 * Konten dapat digulir (tingginya dibatasi) sehingga tombol aksi tetap terlihat di layar pendek.
 * Ilustrasi belum tersedia: panel kosong yang diberi label wajar; unggah gambar BELUM aktif dan tidak berpura-pura aktif.
 * [onEdit]/[onDelete] opsional: tombol yang tidak diberi aksi disembunyikan. Penghapusan harus dikonfirmasi oleh pemanggil.
 */
object DetailSheet {

    fun show(
        ctx: Context,
        category: String,
        title: String,
        description: String,
        relations: List<String>,
        notes: String,
        showIllustration: Boolean = true,
        footnote: String? = null,
        onEdit: (() -> Unit)? = null,
        onDelete: (() -> Unit)? = null
    ) {
        val dialog = BottomSheetDialog(ctx)
        val v = LayoutInflater.from(ctx).inflate(R.layout.sheet_entry_detail, null, false)
        val d = ctx.resources.displayMetrics.density

        v.findViewById<TextView>(R.id.tvDetailCat).text = category.uppercase()
        v.findViewById<TextView>(R.id.tvDetailTitle).text = title
        v.findViewById<View>(R.id.panelIllustration).visibility = if (showIllustration) View.VISIBLE else View.GONE

        val tvDesc = v.findViewById<TextView>(R.id.tvDetailDesc)
        if (description.isBlank()) {
            tvDesc.text = ctx.getString(R.string.detail_no_desc)
            tvDesc.setTextColor(ctx.getColor(R.color.text_tertiary))
        } else {
            tvDesc.text = description
        }

        val relBox = v.findViewById<LinearLayout>(R.id.boxDetailRel)
        if (relations.isEmpty()) {
            val none = TextView(ctx)
            none.text = ctx.getString(R.string.detail_no_rel)
            none.textSize = 13.5f
            none.setTextColor(ctx.getColor(R.color.text_tertiary))
            relBox.addView(none)
        } else {
            relations.forEach { r ->
                val chip = TextView(ctx)
                chip.text = r
                chip.textSize = 13.5f
                chip.setTextColor(ctx.getColor(R.color.text_primary))
                chip.setBackgroundResource(R.drawable.bg_chip_static)
                chip.setPadding((12 * d).toInt(), (7 * d).toInt(), (12 * d).toInt(), (7 * d).toInt())
                val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = (6 * d).toInt()
                relBox.addView(chip, lp)
            }
        }

        val hasNotes = notes.isNotBlank()
        v.findViewById<View>(R.id.labelDetailNotes).visibility = if (hasNotes) View.VISIBLE else View.GONE
        val tvNotes = v.findViewById<TextView>(R.id.tvDetailNotes)
        tvNotes.visibility = if (hasNotes) View.VISIBLE else View.GONE
        tvNotes.text = notes

        val tvFoot = v.findViewById<TextView>(R.id.tvDetailFoot)
        if (footnote.isNullOrBlank()) {
            tvFoot.visibility = View.GONE
        } else {
            tvFoot.text = footnote
            tvFoot.visibility = View.VISIBLE
        }

        val btnEdit = v.findViewById<View>(R.id.btnDetailEdit)
        val btnDelete = v.findViewById<View>(R.id.btnDetailDelete)
        btnEdit.visibility = if (onEdit != null) View.VISIBLE else View.GONE
        btnDelete.visibility = if (onDelete != null) View.VISIBLE else View.GONE
        if (onEdit == null && onDelete == null) v.findViewById<View>(R.id.rowDetailActions).visibility = View.GONE
        btnEdit.setOnClickListener { dialog.dismiss(); onEdit?.invoke() }
        btnDelete.setOnClickListener { dialog.dismiss(); onDelete?.invoke() }
        v.findViewById<View>(R.id.btnDetailClose).setOnClickListener { dialog.dismiss() }

        // Batasi tinggi area gulir agar header dan tombol aksi selalu terlihat (layar pendek / konten panjang).
        val metrics = ctx.resources.displayMetrics
        val scroll = v.findViewById<ScrollView>(R.id.scrollDetail)
        val content = v.findViewById<View>(R.id.contentDetail)
        content.measure(
            View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val maxScroll = (metrics.heightPixels * 0.55f).toInt()
        scroll.layoutParams = scroll.layoutParams.apply { height = minOf(content.measuredHeight, maxScroll) }

        dialog.setContentView(v)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.show()
    }
}
