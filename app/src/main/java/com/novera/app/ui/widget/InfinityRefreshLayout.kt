package com.novera.app.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.min

/**
 * Pull-to-refresh khas Novera.
 *
 * - Saat ditarik: indikator di atas berupa garis Infinity (∞) yang tergambar
 *   progresif mengikuti jarak tarikan jari.
 * - Saat dilepas: indikator tarik menghilang dan muncul overlay loading di
 *   TENGAH layar ([InfinityLoadingOverlay]) sampai [stopRefreshing] dipanggil.
 *
 * Pemakaian:
 * ```
 * refresh.onRefresh = { muatUlang() }
 * refresh.stopRefreshing()        // setelah data dari NovelStore siap
 * ```
 */
class InfinityRefreshLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    /** Dipanggil ketika tarikan melewati ambang dan jari dilepas. */
    var onRefresh: (() -> Unit)? = null

    private val indicator = NoveraInfinityLoaderView(context).apply { autoStart = false }
    private val overlay = InfinityLoadingOverlay(context)

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val threshold = 110f * resources.displayMetrics.density
    private val density = resources.displayMetrics.density

    private var downY = 0f
    private var pullDistance = 0f
    private var pulling = false
    private var refreshing = false

    init {
        indicator.visibility = INVISIBLE
        val size = (48 * density).toInt()
        val lp = LayoutParams(size, size, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        lp.topMargin = (16 * density).toInt()
        addView(indicator, lp)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        // overlay paling atas: selalu anak terakhir
        addView(overlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    // ------------------------------------------------------------- publik

    fun stopRefreshing() {
        if (!refreshing && !overlay.isShowing) return
        refreshing = false
        overlay.hide()
    }

    fun setRefreshing(value: Boolean) {
        if (value) startRefreshing() else stopRefreshing()
    }

    val isRefreshing: Boolean get() = refreshing

    // ------------------------------------------------------------- sentuh

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (refreshing) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.y
                pulling = !canChildScrollUp()
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (pulling && !canChildScrollUp() && ev.y - downY > touchSlop) {
                    pullDistance = 0f
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pulling = false
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (refreshing) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.y
                pullDistance = 0f
                pulling = !canChildScrollUp()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pulling) return false
                pullDistance = (ev.y - downY).coerceAtLeast(0f)
                val progress = min(1f, pullDistance / threshold)
                indicator.visibility = if (progress > 0.02f) VISIBLE else INVISIBLE
                indicator.setPullProgress(progress)
                contentView()?.translationY = pullDistance * 0.28f
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val complete = pullDistance >= threshold * 0.92f
                resetPull()
                if (complete) startRefreshing()
                return true
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun resetPull() {
        pulling = false
        pullDistance = 0f
        indicator.visibility = INVISIBLE
        contentView()?.animate()?.translationY(0f)?.setDuration(150L)?.start()
    }

    private fun startRefreshing() {
        if (refreshing) return
        refreshing = true
        indicator.visibility = INVISIBLE
        overlay.show()
        onRefresh?.invoke()
    }

    /** Anak pertama (di bawah indikator & overlay) = konten yang digeser. */
    private fun contentView(): View? {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child !== indicator && child !== overlay) return child
        }
        return null
    }

    private fun canChildScrollUp(): Boolean {
        val content = contentView() ?: return false
        return content.canScrollVertically(-1)
    }

    override fun onDetachedFromWindow() {
        overlay.hide()
        super.onDetachedFromWindow()
    }
}
