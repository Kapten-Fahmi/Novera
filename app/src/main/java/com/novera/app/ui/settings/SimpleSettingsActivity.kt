package com.novera.app.ui.settings

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.novera.app.R
import com.novera.app.util.Dialogs
import com.novera.app.util.Ext

/** Kelas dasar layar pengaturan sederhana: judul + konten programatis. */
abstract class SimpleSettingsActivity : AppCompatActivity() {

    protected abstract val titleText: String
    protected abstract fun build(content: LinearLayout)
    protected val dip: Int get() = resources.displayMetrics.density.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_simple_settings)
        findViewById<TextView>(R.id.tvTitle).text = titleText
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        build(findViewById(R.id.content))
    }

    // helper programatis
    protected fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    protected fun label(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text.uppercase(); textSize = 11f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.text_tertiary)); letterSpacing = 0.08f
            setPadding(dp(4), dp(16), 0, dp(6))
        })
    }

    protected fun card(parent: LinearLayout, vararg lines: Pair<String, String>) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.bg_card)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        lines.forEach { (k, v) ->
            if (k.isNotBlank()) c.addView(TextView(this).apply {
                text = k; textSize = 12f; setTextColor(getColor(R.color.text_tertiary))
            })
            c.addView(TextView(this).apply {
                text = v; textSize = 13.5f; setTextColor(getColor(R.color.text_secondary))
                setPadding(0, dp(2), 0, dp(4)); setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
        parent.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
    }

    protected fun rowSwitch(parent: LinearLayout, title: String, sub: String, checked: Boolean,
                            onToggle: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = getDrawable(R.drawable.bg_card)
            setPadding(dp(16), dp(12), dp(12), dp(12))
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title; textSize = 14f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
        })
        col.addView(TextView(this).apply {
            text = sub; textSize = 11.5f; setTextColor(getColor(R.color.text_tertiary))
        })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = com.google.android.material.materialswitch.MaterialSwitch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, c -> onToggle(c) }
        }
        row.addView(sw)
        parent.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
    }

    protected fun rowLink(parent: LinearLayout, title: String, sub: String, onClick: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(52); background = getDrawable(R.drawable.bg_card)
            setPadding(dp(16), dp(8), dp(12), dp(8))
            foreground = getDrawable(R.drawable.bg_btn_soft)?.apply { alpha = 0 }
            setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title; textSize = 14.5f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary))
        })
        col.addView(TextView(this).apply {
            text = sub; textSize = 11.5f; setTextColor(getColor(R.color.text_tertiary))
        })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron_right); setColorFilter(getColor(R.color.text_tertiary))
        }, LinearLayout.LayoutParams(dp(16), dp(16)))
        parent.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
    }

    protected fun noteBox(parent: LinearLayout, text: String, gold: Boolean = false) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = getDrawable(if (gold) R.drawable.bg_note_gold else R.drawable.bg_note_cyan)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        box.addView(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_info); setColorFilter(getColor(if (gold) R.color.gold_text else R.color.cyan))
        }, LinearLayout.LayoutParams(dp(15), dp(15)))
        box.addView(TextView(this).apply {
            this.text = text; textSize = 12.5f; setTextColor(getColor(R.color.text_secondary))   // this.text = properti TextView; text = parameter fungsi
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(10) })
        parent.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
    }
}
