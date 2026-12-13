package com.novera.app.ui.music

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.novera.app.R
import com.novera.app.data.MusicTrack
import com.novera.app.util.MusicLyrics
import com.novera.app.util.MusicPlayer

/**
 * M2. LIRIK (r1.6) — layar lirik dari file asli (.lrc berdampingan / tag USLT MP3 /
 * komentar vorbis FLAC / ©lyr M4A). Sinkron: baris aktif disorot emas, bergeser otomatis
 * mengikuti posisi lagu, ketuk baris untuk melompat ke posisi itu. Tanpa stempel waktu:
 * teks biasa. Keadaan jujur: memuat / belum ada lagu / tidak ada lirik.
 */
class MusicLyricsActivity : AppCompatActivity() {

    private var doc: MusicLyrics.Doc? = null
    private var loadedTrackId: String? = null
    private var loading = false
    private var lastActive = -2
    private var userScrollUntil = 0L

    private lateinit var linesBox: LinearLayout
    private lateinit var scroller: ScrollView
    private lateinit var stateText: TextView
    private lateinit var subText: TextView

    private val listener = { if (!isFinishing) onTick() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_lyrics)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        linesBox = findViewById(R.id.lyricsBox)
        scroller = findViewById(R.id.lyricsScroll)
        stateText = findViewById(R.id.lyricsState)
        subText = findViewById(R.id.lyricsSub)
        scroller.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE)
                userScrollUntil = System.currentTimeMillis() + 3500L
            false
        }
    }

    override fun onResume() {
        super.onResume()
        MusicPlayer.addListener(listener)
        onTick()
    }

    override fun onPause() {
        MusicPlayer.removeListener(listener)
        super.onPause()
    }

    private fun onTick() {
        val cur = MusicPlayer.current
        if (cur?.id != loadedTrackId && !loading) loadDoc(cur)
        val d = doc
        if (d != null && d.synced && cur != null) {
            val idx = MusicLyrics.currentLine(d, MusicPlayer.positionSec * 1000L)
            if (idx != lastActive) {
                lastActive = idx
                restyle(d, idx)
                if (idx >= 0 && System.currentTimeMillis() > userScrollUntil) {
                    linesBox.post {
                        val v = linesBox.getChildAt(idx) ?: return@post
                        scroller.smoothScrollTo(0, v.top - scroller.height / 3)
                    }
                }
            }
        }
    }

    private fun loadDoc(t: MusicTrack?) {
        loading = true
        loadedTrackId = t?.id
        lastActive = -2
        doc = null
        subText.text = t?.title ?: getString(R.string.music_write_none)
        linesBox.removeAllViews()
        renderState()
        if (t == null) { loading = false; renderState(); return }
        MusicLyrics.load(t) { d ->
            if (!isFinishing) {
                loading = false
                doc = d
                renderState()
            }
        }
    }

    private fun renderState() {
        val d = doc
        val hint = findViewById<TextView>(R.id.lyricsHint)
        hint.visibility = if (d != null && d.synced) View.VISIBLE else View.GONE
        stateText.visibility = if (d == null || !d.synced) View.VISIBLE else View.GONE
        stateText.text = when {
            loading -> getString(R.string.music_lyrics_loading)
            loadedTrackId == null -> getString(R.string.music_np_no_track)
            d == null -> getString(R.string.music_lyrics_empty) + "\n\n" + getString(R.string.music_lyrics_empty_note)
            else -> getString(R.string.music_lyrics_unsynced)
        }
        if (d != null && linesBox.childCount == 0 && d.lines.isNotEmpty()) buildLines(d)
    }

    private fun buildLines(d: MusicLyrics.Doc) {
        val dp = resources.displayMetrics.density
        linesBox.removeAllViews()
        for (line in d.lines) {
            val tv = TextView(this).apply {
                text = line.text
                textSize = 15.5f
                setTextColor(getColor(R.color.text_secondary))
                setLineSpacing(3 * dp, 1f)
                if (d.synced) {
                    gravity = Gravity.CENTER
                    setOnClickListener {
                        MusicPlayer.seekTo((line.timeMs / 1000L).toInt())
                        userScrollUntil = 0L
                    }
                } else {
                    gravity = Gravity.START
                }
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = if (d.synced) (16 * dp).toInt() else (8 * dp).toInt()
            linesBox.addView(tv, lp)
        }
        if (d.synced) {
            val idx = MusicLyrics.currentLine(d, MusicPlayer.positionSec * 1000L)
            restyle(d, idx)
            lastActive = idx
        }
    }

    private fun restyle(d: MusicLyrics.Doc, idx: Int) {
        val active = getColor(R.color.gold_text)
        val normal = getColor(R.color.text_secondary)
        for (i in 0 until linesBox.childCount) {
            val tv = linesBox.getChildAt(i) as TextView
            val isActive = i == idx
            tv.setTextColor(if (isActive) active else normal)
            tv.setTypeface(tv.typeface, if (isActive) Typeface.BOLD else Typeface.NORMAL)
            tv.textSize = if (isActive) 17.5f else 15.5f
            tv.alpha = if (idx < 0 || isActive) 1f else 0.72f
        }
    }
}
