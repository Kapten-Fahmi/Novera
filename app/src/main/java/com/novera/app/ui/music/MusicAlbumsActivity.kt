package com.novera.app.ui.music

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicMockData
import com.novera.app.util.Ext
import com.novera.app.util.MusicLogic
import com.novera.app.util.States

/** C. ALBUMS — grid 2 kolom (ponsel); artwork 1:1 fallback MusicArt. */
class MusicAlbumsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_albums)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        val rv = findViewById<RecyclerView>(R.id.rvAlbums)
        val state = findViewById<ViewGroup>(R.id.albumsState)
        val albums = MusicMockData.albums
        findViewById<TextView>(R.id.tvCount).text = MusicLogic.unitCount(albums.size,
            getString(R.string.music_unit_album))
        if (albums.isEmpty()) {
            rv.visibility = View.GONE
            state.visibility = View.VISIBLE
            States.show(state, States.empty(this, R.drawable.music_album,
                getString(R.string.music_empty_title), getString(R.string.music_empty_body),
                getString(R.string.music_act_scan_again)) { rescan() })
            return
        }
        state.removeAllViews()
        state.visibility = View.GONE
        rv.visibility = View.VISIBLE
        rv.layoutManager = GridLayoutManager(this, 2)
        rv.adapter = AlbumAdapter(albums) { a ->
            Ext.go(this, MusicAlbumDetailActivity::class.java, "aid" to a.id)
        }
    }

    private fun rescan() {
        MusicFlags.scan = MusicFlags.Scan.RUNNING
        MusicSheets.scanSheet(this, onDone = { render() }, onFail = { render() })
    }
}
