package com.novera.app.ui.music

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.data.MusicMockData
import com.novera.app.util.Ext
import com.novera.app.util.MusicLogic
import com.novera.app.util.States

/** N. SEARCH MUSIC — lagu/album/artis/playlist/folder pada data prototype, hasil per kategori. */
class MusicSearchActivity : AppCompatActivity() {

    private var cat: MusicLogic.ResultKind? = null
    private var query = ""
    private val recents = listOf("Midnight", "Aria", "Rain")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_search)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        buildChips()
        val rvRecent = findViewById<RecyclerView>(R.id.rvRecent)
        rvRecent.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvRecent.adapter = RecentAdapter(recents) { q ->
            findViewById<EditText>(R.id.etQuery).setText(q)
            findViewById<View>(R.id.recentBox).visibility = View.GONE
        }
        val et = findViewById<EditText>(R.id.etQuery)
        findViewById<View>(R.id.btnClearQuery).setOnClickListener {
            et.setText(""); query = ""; render()
        }
        et.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                query = s?.toString() ?: ""
                render()
            }
        })
        et.post { et.requestFocus() }
        render()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildChips() {
        val box = findViewById<LinearLayout>(R.id.searchChips)
        box.removeAllViews()
        val labels = listOf(null to getString(R.string.music_filter_all),
            MusicLogic.ResultKind.TRACK to getString(R.string.music_kind_track),
            MusicLogic.ResultKind.ALBUM to getString(R.string.music_kind_album),
            MusicLogic.ResultKind.ARTIST to getString(R.string.music_kind_artist),
            MusicLogic.ResultKind.PLAYLIST to getString(R.string.music_kind_playlist),
            MusicLogic.ResultKind.FOLDER to getString(R.string.music_kind_folder))
        labels.forEach { (kind, label) ->
            val t = TextView(this)
            t.text = label
            t.setPadding(dp(13), dp(6), dp(13), dp(6))
            t.gravity = Gravity.CENTER
            t.textSize = 13f
            t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
            t.setBackgroundResource(R.drawable.bg_chip)
            t.setTextColor(getColor(if (kind == cat) R.color.gold_text else R.color.text_secondary))
            t.setOnClickListener { cat = kind; buildChips(); render() }
            box.addView(t, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)).apply { rightMargin = dp(8) })
        }
    }

    private fun render() {
        val rv = findViewById<RecyclerView>(R.id.rvResults)
        val state = findViewById<ViewGroup>(R.id.searchState)
        val recentBox = findViewById<View>(R.id.recentBox)
        if (query.isBlank()) {
            recentBox.visibility = View.VISIBLE
            rv.visibility = View.GONE
            state.visibility = View.VISIBLE
            state.removeAllViews()
            return
        }
        recentBox.visibility = View.GONE
        val results = MusicLogic.search(query, MusicMockData.tracks, MusicMockData.albums,
            MusicMockData.artists, MusicMockData.playlists, MusicMockData.folders, cat)
        if (results.isEmpty()) {
            rv.visibility = View.GONE
            state.visibility = View.VISIBLE
            States.show(state, States.empty(this, R.drawable.ic_search,
                getString(R.string.music_search_no_results, query),
                getString(R.string.music_search_no_results_body)))
            return
        }
        state.removeAllViews()
        state.visibility = View.GONE
        rv.visibility = View.VISIBLE
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = MusicSearchAdapter(results) { r ->
            when (r.kind) {
                MusicLogic.ResultKind.TRACK -> MusicMockData.track(r.id)?.let {
                    MusicSheets.playTrackDemo(this, it, MusicMockData.tracks)
                }
                MusicLogic.ResultKind.ALBUM -> Ext.go(this, MusicAlbumDetailActivity::class.java, "aid" to r.id)
                MusicLogic.ResultKind.ARTIST -> Ext.go(this, MusicArtistDetailActivity::class.java, "arid" to r.id)
                MusicLogic.ResultKind.PLAYLIST -> Ext.go(this, MusicPlaylistDetailActivity::class.java, "pid" to r.id)
                MusicLogic.ResultKind.FOLDER -> Ext.go(this, MusicFolderDetailActivity::class.java, "fid" to r.id)
            }
        }
    }
}
