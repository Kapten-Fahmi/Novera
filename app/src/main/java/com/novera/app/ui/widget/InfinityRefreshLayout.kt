package com.novera.app.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.core.view.NestedScrollingParent3
import androidx.core.view.NestedScrollingParentHelper
import androidx.core.view.ViewCompat
import com.novera.app.util.PullRefreshState

/**
 * Pull-to-refresh khas Novera.
 *
 * - Saat ditarik: indikator di atas berupa garis Infinity (∞) yang tergambar
 *   progresif mengikuti jarak tarikan jari.
 * - Saat dilepas: indikator tarik menghilang dan muncul overlay loading di
 *   TENGAH layar ([InfinityLoadingOverlay]) sampai [stopRefreshing] dipanggil.
 *
 * Gestur aman terhadap konten yang bisa digulir:
 * 1. Tarikan hanya dimulai bila konten TIDAK bisa digulir ke atas.
 * 2. Bila konten adalah nested-scrolling child (RecyclerView), tarikan dibaca dari
 *    `onNestedScroll` — jarak yang tidak terpakai anak — bukan dari sentuhan mentah.
 *    Jadi gulir normal RecyclerView tidak pernah "dicuri".
 * 3. Hanya sentuhan (TYPE_TOUCH) yang boleh menarik; fling tidak memicu tarikan.
 * 4. Ambang & reset dihitung [PullRefreshState] (diuji unit di JVM).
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
) : FrameLayout(context, attrs), NestedScrollingParent3 {

    /** Dipanggil ketika tarikan melewati ambang dan jari dilepas. */
    var onRefresh: (() -> Unit)? = null

    private val indicator = NoveraInfinityLoaderView(context).apply { autoStart = false }
    private val overlay = InfinityLoadingOverlay(context)

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val threshold = 110f * density
    private val state = PullRefreshState(threshold)
    private val parentHelper = NestedScrollingParentHelper(this)

    private var downY = 0f
    /** Benar bila gerakan ini BOLEH menjadi tarikan (dimulai saat konten di puncak). */
    private var mayPull = false
    /** Benar bila parent sudah mengambil alih sentuhan sebagai tarikan. */
    private var dragActive = false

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
        if (!state.refreshing && !overlay.isShowing) return
        state.finish()
        overlay.hide()
    }

    fun setRefreshing(value: Boolean) {
        if (value) {
            if (!state.refreshing) {
                state.setPull(threshold)
                state.release()
                beginLoading()
            }
        } else {
            stopRefreshing()
        }
    }

    val isRefreshing: Boolean get() = state.refreshing

    /** Progres tarik 0..1 (dipakai tes/telemetri UI). */
    val pullProgress: Float get() = state.progress

    // ------------------------------------------------------------- sentuh

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.y
                dragActive = false
                mayPull = state.canStartPull(canChildScrollUp())
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!mayPull || state.refreshing) return false
                if (canChildScrollUp()) {   // konten bergulir naik: jangan curi gestur
                    mayPull = false
                    return false
                }
                val distance = ev.y - downY - touchSlop
                if (distance <= 0f) return false
                dragActive = true
                state.setPull(distance)
                render()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> mayPull = false
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.y
                dragActive = false
                mayPull = state.canStartPull(canChildScrollUp())
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!mayPull || state.refreshing) return dragActive
                if (canChildScrollUp()) {
                    mayPull = false
                    return dragActive
                }
                state.setPull(ev.y - downY - touchSlop)
                dragActive = state.pullDistance > 0f
                render()
                return true
            }
            MotionEvent.ACTION_UP -> {
                finishDrag()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelDrag()
                return true
            }
        }
        return super.onTouchEvent(ev)
    }

    // ---------------------------------------------- nested scroll (RecyclerView)

    override fun onStartNestedScroll(child: View, target: View, axes: Int): Boolean =
        onStartNestedScroll(child, target, axes, ViewCompat.TYPE_TOUCH)

    override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int): Boolean {
        if (!isEnabled || type != ViewCompat.TYPE_TOUCH) return false
        if (axes and ViewCompat.SCROLL_AXIS_VERTICAL == 0) return false
        return !state.refreshing
    }

    override fun onNestedScrollAccepted(child: View, target: View, axes: Int) {
        parentHelper.onNestedScrollAccepted(child, target, axes)
    }

    override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
        parentHelper.onNestedScrollAccepted(child, target, axes, type)
    }

    override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray) {
        // Tarikan tidak pernah mendahului scroll anak — gulir RecyclerView tetap utama.
    }

    override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) {
    }

    override fun onNestedFling(target: View, velocityX: Float, velocityY: Float, consumed: Boolean): Boolean = false

    override fun onNestedPreFling(target: View, velocityX: Float, velocityY: Float): Boolean = false

    override fun onStopNestedScroll(target: View) {
        parentHelper.onStopNestedScroll(target)
    }

    override fun onStopNestedScroll(target: View, type: Int) {
        parentHelper.onStopNestedScroll(target, type)
        if (type == ViewCompat.TYPE_TOUCH) finishDrag()
    }

    override fun onNestedScroll(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int
    ) {
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, ViewCompat.TYPE_TOUCH)
    }

    override fun onNestedScroll(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int
    ) {
    }

    override fun onNestedScroll(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int,
        consumed: IntArray
    ) {
        if (type != ViewCompat.TYPE_TOUCH || !isEnabled) return
        if (state.refreshing) return
        // dyUnconsumed < 0 = konten sudah di puncak, jari masih menarik ke bawah.
        if (dyUnconsumed >= 0 || canChildScrollUp()) return
        if (!state.canStartPull(false)) return
        if (state.addPull((-dyUnconsumed).toFloat())) {
            consumed[1] += dyUnconsumed
            dragActive = true
            render()
        }
    }

    override fun getNestedScrollAxes(): Int = parentHelper.nestedScrollAxes

    // ------------------------------------------------------------- internal

    private fun finishDrag() {
        if (!dragActive && state.pullDistance <= 0f) {
            mayPull = false
            return
        }
        dragActive = false
        mayPull = false
        indicator.visibility = INVISIBLE
        contentView()?.animate()?.translationY(0f)?.setDuration(150L)?.start()
        if (state.release()) beginLoading()
    }

    private fun cancelDrag() {
        dragActive = false
        mayPull = false
        state.reset()
        indicator.visibility = INVISIBLE
        contentView()?.animate()?.translationY(0f)?.setDuration(150L)?.start()
    }

    private fun beginLoading() {
        if (overlay.isShowing) return
        overlay.show()
        onRefresh?.invoke()
    }

    private fun render() {
        indicator.visibility = if (state.indicatorVisible) VISIBLE else INVISIBLE
        indicator.setPullProgress(state.progress)
        contentView()?.translationY = state.contentOffset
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
        state.reset()
        dragActive = false
        mayPull = false
        overlay.hide()
        super.onDetachedFromWindow()
    }
}
