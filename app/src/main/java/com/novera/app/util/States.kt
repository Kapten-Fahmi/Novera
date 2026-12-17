package com.novera.app.util

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.novera.app.R
import com.novera.app.ui.widget.NoveraInfinityLoaderView

/**
 * Keadaan UI (empty / loading / error) dibangun programatis agar konsisten di seluruh layar.
 * Spesifikasi: empty state harus informatif + tombol aksi; error punya retry.
 */
object States {

    fun show(container: ViewGroup, view: View) {
        container.removeAllViews()
        container.addView(view, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun empty(ctx: Context, iconRes: Int, title: String, desc: String,
              btnText: String? = null, onClick: (() -> Unit)? = null): View {
        val d = ctx.resources.displayMetrics.density
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((24 * d).toInt(), (40 * d).toInt(), (24 * d).toInt(), (40 * d).toInt())
        }
        val ic = ImageView(ctx).apply {
            setImageResource(iconRes)
            setColorFilter(ContextCompat.getColor(ctx, R.color.gold))
            alpha = 0.9f
        }
        box.addView(ic, LinearLayout.LayoutParams((110 * d).toInt(), (86 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(titleView(ctx, title))
        if (desc.isNotBlank()) box.addView(descView(ctx, desc))
        if (btnText != null) {
            val b = TextView(ctx).apply {
                text = btnText
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_btn_primary)
                setTextColor(ContextCompat.getColor(ctx, R.color.gold_ink))
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                minHeight = (44 * d).toInt()
                minWidth = (120 * d).toInt()
                setPadding((18 * d).toInt(), 0, (18 * d).toInt(), 0)
                includeFontPadding = false
                setOnClickListener { onClick?.invoke() }
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = (18 * d).toInt()
            box.addView(b, lp)
        }
        return box
    }

    /**
     * Keadaan memuat. [showLoader] = false dipakai bila layar sudah menampilkan overlay
     * loader ∞ global (mis. pull-to-refresh) — supaya tidak ada DUA loader sekaligus.
     */
    fun loading(ctx: Context, label: String? = null, showLoader: Boolean = true): View {
        val d = ctx.resources.displayMetrics.density
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((24 * d).toInt(), (70 * d).toInt(), (24 * d).toInt(), (70 * d).toInt())
        }
        if (showLoader) {
            // Loader tunggal Novera (∞) — bukan spinner lingkaran standar.
            val loader = NoveraInfinityLoaderView(ctx)
            box.addView(loader, LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL })
            box.addView(descView(ctx, label ?: ctx.getString(R.string.loading_default)))
        }
        return box
    }

    fun error(ctx: Context, title: String? = null, body: String? = null, onRetry: () -> Unit): View {
        val d = ctx.resources.displayMetrics.density
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundResource(R.drawable.bg_offline)
            setPadding((20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt())
        }
        val t = TextView(ctx).apply {
            text = title ?: "Gagal memuat data"
            setTextColor(ContextCompat.getColor(ctx, R.color.error))
            textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        box.addView(t)
        box.addView(descView(ctx, body ?: "Gagal memuat. Ketuk tombol di bawah untuk mencoba lagi."))
        val b = TextView(ctx).apply {
            text = "Coba muat ulang"
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_btn_soft)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
            textSize = 13.5f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            minHeight = (40 * d).toInt()
            setPadding((16 * d).toInt(), 0, (16 * d).toInt(), 0)
            includeFontPadding = false
            setOnClickListener { onRetry() }
        }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = (12 * d).toInt()
        box.addView(b, lp)
        val outer = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        outer.setMargins((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), 0)
        val wrap = LinearLayout(ctx).apply { addView(box, outer) }
        return wrap
    }

    private fun titleView(ctx: Context, text: String): TextView {
        val d = ctx.resources.displayMetrics.density
        val t = TextView(ctx).apply {
            this.text = text
            textSize = 16f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
            gravity = Gravity.CENTER
        }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = (16 * d).toInt()
        t.layoutParams = lp
        return t
    }

    private fun descView(ctx: Context, text: String): TextView {
        val d = ctx.resources.displayMetrics.density
        val t = TextView(ctx).apply {
            this.text = text
            textSize = 13f
            setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            gravity = Gravity.CENTER
            setLineSpacing(2 * d, 1f)
        }
        val lp = LinearLayout.LayoutParams((280 * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = (8 * d).toInt()
        t.layoutParams = lp
        return t
    }
}
