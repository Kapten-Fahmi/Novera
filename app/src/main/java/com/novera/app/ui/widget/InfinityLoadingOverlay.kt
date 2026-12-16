package com.novera.app.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.novera.app.R

/**
 * Overlay loading global: latar redup transparan + kapsul kartu navy gelap dengan
 * [NoveraInfinityLoaderView] di tengah layar. Dipakai saat data dimuat ulang
 * (mis. setelah pull-to-refresh selesai ditarik).
 */
class InfinityLoadingOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val loader = NoveraInfinityLoaderView(context).apply { autoStart = false }
    private val label = TextView(context)

    init {
        visibility = GONE
        alpha = 0f
        isClickable = true                              // menahan sentuhan selama memuat
        setBackgroundColor(ContextCompat.getColor(context, R.color.loader_scrim))

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_loader_capsule)
            val padH = dp(26)
            val padV = dp(18)
            setPadding(padH, padV, padH, padV)
        }
        card.addView(loader, LinearLayout.LayoutParams(dp(48), dp(48)))
        label.apply {
            text = context.getString(R.string.loading_default)
            textSize = 12.5f
            setTextColor(ContextCompat.getColor(context, R.color.splash_gold_light))
            gravity = Gravity.CENTER
        }
        val labelLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        labelLp.topMargin = dp(10)
        card.addView(label, labelLp)

        val cardLp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        addView(card, cardLp)
    }

    var labelText: CharSequence
        get() = label.text
        set(value) {
            label.text = value
        }

    fun show() {
        visibility = VISIBLE
        animate().cancel()
        animate().alpha(1f).setDuration(180L).start()
        loader.start()
    }

    fun hide() {
        loader.stop()
        animate().cancel()
        animate().alpha(0f).setDuration(160L).withEndAction { visibility = GONE }.start()
    }

    val isShowing: Boolean get() = visibility == VISIBLE

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
