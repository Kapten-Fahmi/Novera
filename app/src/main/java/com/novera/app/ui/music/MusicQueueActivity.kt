package com.novera.app.ui.music

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.data.MusicMockData
import com.novera.app.util.Dialogs
import com.novera.app.util.Ext
import com.novera.app.util.MusicLogic
import com.novera.app.util.MusicPlayer
import com.novera.app.util.States

/** M. PLAYBACK QUEUE — lagu berjalan + berikutnya; aksi per item; clear dengan konfirmasi. */
class MusicQueueActivity : AppCompatActivity() {

    private val listener = { if (!isFinishing) render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_queue)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnClear).setOnClickListener { confirmClear() }
    }

    override fun onResume() {
        super.onResume()
        MusicPlayer.addListener(listener)
        render()
    }

    override fun onPause() {
        MusicPlayer.removeListener(listener)
        super.onPause()
    }

    private fun confirmClear() {
        if (MusicPlayer.queue.isEmpty()) return
        Dialogs.confirm(this, getString(R.string.music_queue_clear_title),
            getString(R.string.music_queue_clear_body), getString(R.string.music_act_clear_queue), danger = true) {
            val cur = MusicPlayer.current
            if (cur != null) {
                MusicPlayer.queue = listOf(cur)
                MusicPlayer.index = 0
                MusicPlayer.stop()
            } else {
                MusicPlayer.queue = emptyList()
            }
            Ext.demoToast(this, getString(R.string.music_act_clear_queue) + " (demo)")
            render()
        }
    }

    private fun render() {
        val cur = MusicPlayer.current
        val rv = findViewById<RecyclerView>(R.id.rvQueue)
        val state = findViewById<ViewGroup>(R.id.queueState)
        if (cur == null) {
            findViewById<View>(R.id.cardNow).visibility = View.GONE
            findViewById<TextView>(R.id.tvCount).text = ""
            rv.visibility = View.GONE
            States.show(state, States.empty(this, R.drawable.music_queue,
                getString(R.string.music_queue_empty_title), getString(R.string.music_queue_empty_body),
                getString(R.string.music_act_open_music_studio)) {
                Ext.go(this, MusicHubActivity::class.java)
            })
            return
        }
        findViewById<View>(R.id.cardNow).visibility = View.VISIBLE
        findViewById<com.novera.app.util.MusicArt>(R.id.nowArt).variant = cur.id.hashCode() % 4
        findViewById<TextView>(R.id.nowTitle).text = cur.title
        findViewById<TextView>(R.id.nowMeta).text =
            (MusicMockData.artist(cur.artistId)?.name ?: getString(R.string.music_unknown_artist)) +
                " · " + MusicLogic.durationLabel(cur.durationSec) + " · " +
                getString(if (MusicPlayer.playing) R.string.music_state_playing else R.string.music_state_paused)
        val upcoming = MusicPlayer.queue.filterIndexed { i, _ -> i != MusicPlayer.index }
        findViewById<TextView>(R.id.tvCount).text = MusicLogic.countLabel(upcoming.size)
        if (upcoming.isEmpty()) {
            rv.visibility = View.GONE
            States.show(state, States.empty(this, R.drawable.music_queue,
                getString(R.string.music_queue_empty_title), getString(R.string.music_queue_empty_body),
                null, null))
            return
        }
        state.removeAllViews()
        rv.visibility = View.VISIBLE
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = QueueAdapter(upcoming, currentId = null,
            onOpen = { t -> MusicPlayer.jumpTo(t.id) },
            onMore = { t ->
                MusicSheets.queueActions(this, t,
                    onPlayNow = { MusicPlayer.jumpTo(t.id) },
                    onMoveUp = { MusicPlayer.moveQueue(t.id, up = true); render() },
                    onMoveDown = { MusicPlayer.moveQueue(t.id, up = false); render() },
                    onRemove = {
                        MusicPlayer.removeFromQueue(t.id)
                        Ext.demoToast(this, getString(R.string.music_act_remove_queue) + " (demo)")
                        render()
                    })
            })
    }
}
