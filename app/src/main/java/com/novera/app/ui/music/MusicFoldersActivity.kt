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

/** G. FOLDERS — folder berisi audio terdeteksi; path ditampilkan dengan ellipsis wajar. */
class MusicFoldersActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_folders)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        val rv = findViewById<RecyclerView>(R.id.rvFolders)
        val state = findViewById<ViewGroup>(R.id.foldersState)
        val folders = MusicMockData.folders
        findViewById<TextView>(R.id.tvCount).text = MusicLogic.unitCount(folders.size,
            getString(R.string.music_unit_folder))
        if (folders.isEmpty()) {
            rv.visibility = View.GONE
            state.visibility = View.VISIBLE
            States.show(state, States.empty(this, R.drawable.music_folder,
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
        rv.adapter = FolderAdapter(folders) { f ->
            com.novera.app.util.Ext.go(this, MusicFolderDetailActivity::class.java, "fid" to f.id)
        }
    }
}
