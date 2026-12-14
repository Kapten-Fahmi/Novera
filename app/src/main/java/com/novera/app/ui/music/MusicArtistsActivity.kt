package com.novera.app.ui.music

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicMockData
import com.novera.app.util.MusicLogic
import com.novera.app.util.States

/** E. ARTISTS — daftar artis (avatar fallback inisial warna Novera). */
class MusicArtistsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_artists)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        val rv = findViewById<RecyclerView>(R.id.rvArtists)
        val state = findViewById<ViewGroup>(R.id.artistsState)
        val artists = MusicMockData.artists
        findViewById<TextView>(R.id.tvCount).text = MusicLogic.unitCount(artists.size,
            getString(R.string.music_unit_artist))
        if (artists.isEmpty()) {
            rv.visibility = View.GONE
            state.visibility = View.VISIBLE
            States.show(state, States.empty(this, R.drawable.music_artist,
                getString(R.string.music_empty_title), getString(R.string.music_empty_body),
                getString(R.string.music_act_scan_again)) {
                MusicFlags.scan = MusicFlags.Scan.RUNNING
                MusicSheets.scanSheet(this, onDone = { render() }, onFail = { render() })
            })
            return
        }
        state.removeAllViews()
        state.visibility = View.GONE
        rv.visibility = View.VISIBLE
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = ArtistAdapter(artists) { a ->
            openArtist(a)
        }
    }

    private fun openArtist(a: com.novera.app.data.MusicArtist) {
        com.novera.app.util.Ext.go(this, MusicArtistDetailActivity::class.java, "arid" to a.id)
    }
}
