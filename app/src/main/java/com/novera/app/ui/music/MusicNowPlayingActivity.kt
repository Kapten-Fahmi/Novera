package com.novera.app.ui.music

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import com.novera.app.R
import com.novera.app.data.MusicMockData
import com.novera.app.util.Ext
import com.novera.app.util.MusicLogic
import com.novera.app.util.MusicPlayer

/**
 * L. NOW PLAYING — layar inti Music: artwork, seek, transport, favorit, queue, timer.
 * Keadaan jujur: tanpa lagu = kontrol disabled; error demo = panel error + retry.
 */
class MusicNowPlayingActivity : AppCompatActivity() {

    private val listener = { if (!isFinishing) render() }
    private var userSeeking = false
    private var dynBar: com.novera.app.util.MusicDynamicBarView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_now_playing)
        findViewById<View>(R.id.btnCollapse).setOnClickListener { finish() }
        findViewById<View>(R.id.btnOverflow).setOnClickListener { v -> overflow(v) }
        findViewById<ImageButton>(R.id.npToggle).setOnClickListener { MusicPlayer.toggle() }
        findViewById<ImageButton>(R.id.npNext).setOnClickListener { MusicPlayer.next() }
        findViewById<ImageButton>(R.id.npPrev).setOnClickListener { MusicPlayer.prev() }
        findViewById<ImageButton>(R.id.npShuffle).setOnClickListener {
            MusicPlayer.shuffle = !MusicPlayer.shuffle
            Ext.demoToast(this, getString(R.string.music_cd_shuffle) + ": " +
                if (MusicPlayer.shuffle) "ON" else "OFF")
            render()
        }
        findViewById<ImageButton>(R.id.npRepeat).setOnClickListener {
            MusicPlayer.repeat = when (MusicPlayer.repeat) {
                MusicPlayer.Repeat.OFF -> MusicPlayer.Repeat.ALL
                MusicPlayer.Repeat.ALL -> MusicPlayer.Repeat.ONE
                else -> MusicPlayer.Repeat.OFF
            }
            render()
        }
        findViewById<ImageButton>(R.id.npFav).setOnClickListener {
            val c = MusicPlayer.current ?: return@setOnClickListener
            c.favorite = !c.favorite
            Ext.demoToast(this, getString(if (c.favorite) R.string.music_act_favorite_add
            else R.string.music_act_favorite_remove))
            render()
        }
        findViewById<View>(R.id.btnNpQueue).setOnClickListener {
            Ext.go(this, MusicQueueActivity::class.java)
        }
        findViewById<View>(R.id.btnNpTimer).setOnClickListener { MusicSheets.sleepTimerSheet(this) }
        findViewById<View>(R.id.btnNpLyrics).setOnClickListener {
            if (MusicPlayer.current != null) Ext.go(this, MusicLyricsActivity::class.java)
            else Ext.demoToast(this, getString(R.string.music_np_no_track))
        }
        findViewById<View>(R.id.btnNpDynBar).setOnClickListener {
            com.novera.app.data.MusicMockData.prefDynamicBar = !com.novera.app.data.MusicMockData.prefDynamicBar
            Ext.demoToast(this, getString(R.string.music_np_btn_dynbar) + ": " +
                if (com.novera.app.data.MusicMockData.prefDynamicBar) "ON" else "OFF")
            render()
        }
        // Overlay "Bar dinamis" di atas-tengah (r1.6)
        dynBar = com.novera.app.util.MusicDynamicBarView(this)
        findViewById<android.view.ViewGroup>(android.R.id.content).addView(dynBar,
            android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (64 * resources.displayMetrics.density).toInt(),
                android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL).apply {
                topMargin = (60 * resources.displayMetrics.density).toInt()
                leftMargin = (22 * resources.displayMetrics.density).toInt()
                rightMargin = (22 * resources.displayMetrics.density).toInt()
            })
        findViewById<View>(R.id.btnNpRetry).setOnClickListener {
            com.novera.app.data.MusicFlags.demoPlaybackError = false
            MusicPlayer.retryFromError()
            render()
        }
        val seek = findViewById<SeekBar>(R.id.npSeek)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) {
                    findViewById<TextView>(R.id.npCur).text = MusicLogic.clockLabel(
                        (p / 100f * (MusicPlayer.current?.durationSec ?: 0)).toInt())
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) { userSeeking = true }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                userSeeking = false
                val c = MusicPlayer.current ?: return
                MusicPlayer.seekTo(((sb?.progress ?: 0) / 100f * c.durationSec).toInt())
            }
        })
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

    private fun overflow(v: View) {
        val c = MusicPlayer.current
        MusicSheets.listSheet(this, getString(R.string.music_title_now_playing),
            c?.let { it.title } ?: getString(R.string.music_write_none), listOf(
            MusicSheets.SheetItem(R.drawable.ic_info, getString(R.string.music_act_details), onClick = {
                c?.let { MusicSheets.trackDetails(this, it) }
            }, enabled = c != null),
            MusicSheets.SheetItem(R.drawable.music_album, getString(R.string.music_act_open_album), onClick = {
                c?.albumId?.let { a -> Ext.go(this, MusicAlbumDetailActivity::class.java, "aid" to a) }
            }, enabled = c?.albumId != null),
            MusicSheets.SheetItem(R.drawable.music_artist, getString(R.string.music_act_open_artist), onClick = {
                c?.let { Ext.go(this, MusicArtistDetailActivity::class.java, "arid" to it.artistId) }
            }, enabled = c != null),
            MusicSheets.SheetItem(R.drawable.music_settings_note, getString(R.string.music_act_settings), onClick = {
                Ext.go(this, MusicSettingsActivity::class.java)
            })
        ))
    }

    private fun render() {
        dynBar?.let { bar ->
            val curNow = MusicPlayer.current
            val show = com.novera.app.data.MusicMockData.prefDynamicBar && curNow != null
            bar.visibility = if (show) View.VISIBLE else View.GONE
            if (show && curNow != null) {
                bar.bindTrack(curNow)
                bar.refresh(MusicPlayer.positionSec, curNow.title)
            }
            findViewById<View>(R.id.btnNpDynBar).alpha =
                if (com.novera.app.data.MusicMockData.prefDynamicBar) 1f else 0.55f
        }
        val c = MusicPlayer.current
        val art = findViewById<com.novera.app.util.MusicArt>(R.id.npArt)
        val title = findViewById<TextView>(R.id.npTitle)
        val artist = findViewById<TextView>(R.id.npArtist)
        val album = findViewById<TextView>(R.id.npAlbum)
        val state = findViewById<TextView>(R.id.tvState)
        val toggle = findViewById<ImageButton>(R.id.npToggle)
        val seek = findViewById<SeekBar>(R.id.npSeek)
        val cur = findViewById<TextView>(R.id.npCur)
        val dur = findViewById<TextView>(R.id.npDur)
        val fav = findViewById<ImageButton>(R.id.npFav)
        val err = findViewById<View>(R.id.npError)
        val emptyHint = findViewById<TextView>(R.id.npEmptyHint)

        err.visibility = if ((com.novera.app.data.MusicFlags.demoPlaybackError && com.novera.app.data.MusicFlags.demoContent) ||
            MusicPlayer.lastError != null && c != null) View.VISIBLE else View.GONE
        state.text = getString(when {
            (com.novera.app.data.MusicFlags.demoPlaybackError && com.novera.app.data.MusicFlags.demoContent ||
                MusicPlayer.lastError != null) && c != null -> R.string.music_state_error
            c == null -> R.string.music_state_stopped
            MusicPlayer.playing -> R.string.music_state_playing
            else -> R.string.music_state_paused
        })
        if (c == null) {
            art.variant = 0
            art.setCover(null)
            title.text = getString(R.string.music_np_fallback_title)
            artist.text = getString(R.string.music_write_none)
            album.text = ""
            dur.text = "0:00"; cur.text = "0:00"; seek.progress = 0
            toggle.isEnabled = false; toggle.alpha = 0.4f
            emptyHint.visibility = View.VISIBLE
            fav.isEnabled = false; fav.alpha = 0.4f
            findViewById<ImageButton>(R.id.npNext).isEnabled = false
            findViewById<ImageButton>(R.id.npNext).alpha = 0.4f
            findViewById<ImageButton>(R.id.npPrev).isEnabled = false
            findViewById<ImageButton>(R.id.npPrev).alpha = 0.4f
            renderModeButtons()
            return
        }
        emptyHint.visibility = View.GONE
        art.variant = c.id.hashCode() % 4
        com.novera.app.util.MusicCover.bind(art, c)
        title.text = c.title
        artist.text = MusicMockData.artist(c.artistId)?.name ?: getString(R.string.music_unknown_artist)
        album.text = MusicMockData.album(c.albumId)?.name ?: getString(R.string.music_no_album)
        dur.text = MusicLogic.clockLabel(c.durationSec)
        if (!userSeeking) {
            cur.text = MusicLogic.clockLabel(MusicPlayer.positionSec)
            seek.progress = MusicPlayer.positionProgress()
        }
        toggle.isEnabled = true; toggle.alpha = 1f
        toggle.setImageResource(if (MusicPlayer.playing) R.drawable.music_pause else R.drawable.music_play)
        toggle.contentDescription = getString(if (MusicPlayer.playing) R.string.music_cd_pause else R.string.music_cd_play)
        findViewById<ImageButton>(R.id.npNext).isEnabled = true
        findViewById<ImageButton>(R.id.npNext).alpha = 1f
        findViewById<ImageButton>(R.id.npPrev).isEnabled = true
        findViewById<ImageButton>(R.id.npPrev).alpha = 1f
        fav.setImageResource(if (c.favorite) R.drawable.music_heart_filled else R.drawable.music_heart)
        fav.setColorFilter(getColor(if (c.favorite) R.color.gold_text else R.color.text_secondary))
        fav.isEnabled = true; fav.alpha = 1f
        renderModeButtons()
    }

    private fun renderModeButtons() {
        val sh = findViewById<ImageButton>(R.id.npShuffle)
        sh.setBackgroundResource(if (MusicPlayer.shuffle) R.drawable.bg_music_ctrl_on else R.drawable.bg_music_ctrl)
        sh.setColorFilter(getColor(if (MusicPlayer.shuffle) R.color.gold_text else R.color.text_secondary))
        val rp = findViewById<ImageButton>(R.id.npRepeat)
        val on = MusicPlayer.repeat != MusicPlayer.Repeat.OFF
        rp.setBackgroundResource(if (on) R.drawable.bg_music_ctrl_on else R.drawable.bg_music_ctrl)
        rp.setColorFilter(getColor(if (on) R.color.gold_text else R.color.text_secondary))
        rp.setImageResource(if (MusicPlayer.repeat == MusicPlayer.Repeat.ONE) R.drawable.music_repeat_one else R.drawable.music_repeat)
        rp.contentDescription = getString(
            if (MusicPlayer.repeat == MusicPlayer.Repeat.ONE) R.string.music_cd_repeat_one else R.string.music_cd_repeat)
    }
}
