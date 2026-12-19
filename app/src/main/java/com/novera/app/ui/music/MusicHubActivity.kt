package com.novera.app.ui.music

import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.novera.app.R
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicMockData
import com.novera.app.util.Dialogs
import com.novera.app.util.Ext
import com.novera.app.util.MusicAccess
import com.novera.app.util.MusicLogic
import com.novera.app.util.MusicPlayer
import com.novera.app.util.States

/** A. MUSIC HUB — pusat musik lokal; gerbang izin/pindai/kosong/error lalu konten. */
class MusicHubActivity : AppCompatActivity() {

    /** r1.7.2: tick pemutar (250 ms) hanya menyegarkan kartu hero — renderContent()
     *  penuh membangun ulang adapter rvHubRecent/rvHubAdded setiap tick sehingga
     *  scroll halaman melompat ke atas saat lagu berjalan (bug lapangan r1.7). */
    private val listener = { if (!isFinishing) renderHero() }
    private var writeListener: (() -> Unit)? = null
    private val RC_AUDIO = 4701
    private val uiHandler = Handler(Looper.getMainLooper())
    private val pendingRescan = Runnable {
        if (!isFinishing && MusicAccess.hasAccess(this)) autoScan(quiet = true)
    }
    // File musik baru/terhapus saat layar terbuka -> pindai ulang otomatis (debounce 700 ms)
    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            uiHandler.removeCallbacks(pendingRescan)
            uiHandler.postDelayed(pendingRescan, 700)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_hub)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSearch).setOnClickListener {
            Ext.go(this, MusicSearchActivity::class.java)
        }
        findViewById<View>(R.id.btnOverflow).setOnClickListener { overflow() }
        listOf(
            R.id.qaSongs to MusicSongsActivity::class.java,
            R.id.qaAlbums to MusicAlbumsActivity::class.java,
            R.id.qaArtists to MusicArtistsActivity::class.java,
            R.id.qaFolders to MusicFoldersActivity::class.java,
            R.id.qaPlaylists to MusicPlaylistsActivity::class.java,
            R.id.qaNet to MusicNetActivity::class.java,
            R.id.qaRepo to MusicRepoActivity::class.java  // v0.9.11: Repo Sumber
        ).forEach { (id, cls) ->
            findViewById<View>(id).setOnClickListener { Ext.go(this, cls) }
        }
        findViewById<View>(R.id.cardWriting).setOnClickListener {
            Ext.go(this, MusicWritingAmbienceActivity::class.java)
        }
        findViewById<View>(R.id.heroToggle).setOnClickListener {
            val cur = MusicPlayer.current
            if (cur != null) MusicPlayer.toggle()
            else MusicMockData.recentOrder.firstOrNull()?.let { MusicMockData.track(it) }?.let { playDemo(it) }
        }
        findViewById<MaterialCardView>(R.id.cardHero).setOnClickListener {
            Ext.go(this, MusicNowPlayingActivity::class.java)
        }
        writeListener = { if (!isFinishing) renderWritingCard() }
        // r1.7: bar dinamis tidak lagi ditempel per-layar — MusicOverlay memasang
        // pil lirik kecil GLOBAL di semua Activity (NoveraApp.registerActivityLifecycleCallbacks).
    }

    override fun onStart() {
        super.onStart()
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, mediaObserver)
    }

    override fun onStop() {
        contentResolver.unregisterContentObserver(mediaObserver)
        uiHandler.removeCallbacks(pendingRescan)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        MusicPlayer.addListener(listener)
        MusicPlayer.addListener(writeListener!!)
        syncPermission()
        if (MusicFlags.permission == MusicFlags.Permission.GRANTED) {
            if (MusicFlags.scan == MusicFlags.Scan.IDLE) autoScan(quiet = false)
            else if (MusicFlags.scan == MusicFlags.Scan.DONE && !MusicAccess.isScanning) autoScan(quiet = true)
        }
        render()
    }

    override fun onPause() {
        MusicPlayer.removeListener(listener)
        writeListener?.let { MusicPlayer.removeListener(it) }
        super.onPause()
    }

    private fun playDemo(t: com.novera.app.data.MusicTrack) {
        MusicSheets.playTrackDemo(this, t, MusicMockData.tracks)
    }

    private fun overflow() {
        MusicSheets.listSheet(this, getString(R.string.music_name), getString(R.string.music_tagline), listOf(
            MusicSheets.SheetItem(R.drawable.ic_refresh, getString(R.string.music_act_scan_again), onClick = { rescan() }),
            MusicSheets.SheetItem(R.drawable.music_note, getString(R.string.music_act_load_demo), onClick = { loadDemo() }),
            MusicSheets.SheetItem(R.drawable.ic_archive, getString(R.string.music_qa_repo), onClick = {
                Ext.go(this, MusicRepoActivity::class.java)
            }),
            MusicSheets.SheetItem(R.drawable.ic_settings, getString(R.string.music_act_settings), onClick = {
                Ext.go(this, MusicSettingsActivity::class.java)
            }),
            MusicSheets.SheetItem(R.drawable.music_note, getString(R.string.music_act_open_lyrics), onClick = {
                if (MusicPlayer.current != null) Ext.go(this, MusicLyricsActivity::class.java)
                else Ext.demoToast(this, getString(R.string.music_np_no_track))
            }),
            MusicSheets.SheetItem(R.drawable.ic_help, getString(R.string.music_act_help), onClick = {
                Dialogs.info(this, getString(R.string.music_perm_title), getString(R.string.music_perm_body))
            })
        ))
    }

    private fun rescan() {
        if (MusicFlags.permission != MusicFlags.Permission.GRANTED) {
            render()   // gerbang izin menangani alur permintaan
            return
        }
        autoScan(quiet = false)
    }

    /** Permintaan izin Android yang sesungguhnya (r1.4; sebelumnya simulasi demo). */
    private fun grantAndScan() {
        ActivityCompat.requestPermissions(this, arrayOf(MusicAccess.requiredPermission()), RC_AUDIO)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>,
                                            grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != RC_AUDIO) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            MusicFlags.permission = MusicFlags.Permission.GRANTED
            autoScan(quiet = false)
        } else {
            MusicFlags.permission =
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, MusicAccess.requiredPermission()))
                    MusicFlags.Permission.DENIED else MusicFlags.Permission.PERMANENT
        }
        render()
    }

    /** Selaraskan MusicFlags.permission dengan izin Android yang nyata. */
    private fun syncPermission() {
        if (MusicAccess.hasAccess(this)) {
            MusicFlags.permission = MusicFlags.Permission.GRANTED
        } else if (MusicFlags.permission == MusicFlags.Permission.GRANTED && !MusicFlags.demoContent) {
            MusicFlags.permission = MusicFlags.Permission.NOT_REQUESTED
        }
    }

    /** quiet=true: segarkan senyap tanpa mengganti keadaan scan UI (konten tetap tampil). */
    private fun autoScan(quiet: Boolean) {
        if (!MusicAccess.hasAccess(this) || MusicAccess.isScanning) return
        if (quiet) {
            MusicAccess.scanAsync(this, updateFlags = false,
                onDone = { if (!isFinishing) render() },
                onFail = { if (!isFinishing) render() })
        } else {
            MusicAccess.scanAsync(this,
                onDone = { n ->
                    if (!isFinishing) {
                        Toast.makeText(this, getString(R.string.music_scan_done) + " · " +
                            MusicLogic.countLabel(n), Toast.LENGTH_SHORT).show()
                        render()
                    }
                },
                onFail = { if (!isFinishing) render() })
        }
    }

    private fun loadDemo() {
        MusicAccess.applyDemoData()
        render()
    }

    private fun render() {
        val state = MusicLogic.hubState(MusicFlags.permission, MusicFlags.scan,
            MusicMockData.tracks.size, MusicFlags.demoFailScan)
        val stateBox = findViewById<ViewGroup>(R.id.hubState)
        val content = findViewById<View>(R.id.hubContent)
        // r1.7: kedua kontainer saling eksklusif — akar bug layar kosong sebelumnya adalah
        // hubState match_parent memakan seluruh tinggi sehingga hubContent berukuran 0.
        stateBox.visibility = View.VISIBLE
        content.visibility = View.GONE
        when (state) {
            MusicLogic.HubState.PERMISSION_GATE -> {
                renderGate(stateBox)
            }
            MusicLogic.HubState.SCANNING -> {
                States.show(stateBox, States.loading(this, getString(R.string.music_scan_loading)))
            }
            MusicLogic.HubState.SCAN_FAILED -> {
                States.show(stateBox, States.error(this, getString(R.string.music_scan_failed_title),
                    getString(R.string.music_scan_failed_body)) {
                    autoScan(quiet = false)
                })
            }
            MusicLogic.HubState.EMPTY_LIBRARY -> {
                renderEmpty(stateBox)
            }
            MusicLogic.HubState.CONTENT -> {
                stateBox.removeAllViews()
                stateBox.visibility = View.GONE
                content.visibility = View.VISIBLE
                renderContent()
            }
        }
    }

    private fun renderGate(stateBox: ViewGroup) {
        stateBox.removeAllViews()
        val denied = MusicFlags.permission == MusicFlags.Permission.DENIED ||
            MusicFlags.permission == MusicFlags.Permission.PERMANENT
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(48), dp(28), dp(48))
        }
        val ic = ImageView(this)
        ic.setImageResource(R.drawable.music_library)
        ic.setColorFilter(getColor(R.color.gold_text))
        ic.alpha = 0.9f
        box.addView(ic, LinearLayout.LayoutParams(dp(96), dp(96)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(TextView(this).apply {
            text = getString(if (denied) R.string.music_perm_denied_title else R.string.music_perm_title)
            textSize = 17f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary)); gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(18) })
        box.addView(TextView(this).apply {
            text = getString(if (denied) R.string.music_perm_denied_body else R.string.music_perm_body)
            textSize = 13.5f; setTextColor(getColor(R.color.text_secondary)); gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        val allow = Button(this, null, 0).apply {
            text = getString(if (denied) R.string.music_act_retry else R.string.music_act_allow_access)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_btn_primary)
            setTextColor(getColor(R.color.gold_ink)); textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            minHeight = dp(46)
            setPadding(0, 0, 0, 0)
            includeFontPadding = false
            setOnClickListener { grantAndScan() }
        }
        box.addView(allow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(20) })
        val later = Button(this, null, 0).apply {
            text = getString(if (denied) R.string.music_act_open_device_settings else R.string.music_act_later)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_btn_soft)
            setTextColor(getColor(R.color.text_primary)); textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            minHeight = dp(46)
            setPadding(0, 0, 0, 0)
            includeFontPadding = false
            setOnClickListener {
                if (denied) MusicAccess.openAppSettings(this@MusicHubActivity)
                else {
                    MusicFlags.permission = MusicFlags.Permission.DENIED
                    render()
                }
            }
        }
        box.addView(later, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(8) })
        box.addView(TextView(this).apply {
            text = getString(R.string.music_perm_note_honest)
            textSize = 11.5f; setTextColor(getColor(R.color.text_tertiary)); gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) })
        stateBox.addView(box, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun renderEmpty(stateBox: ViewGroup) {
        stateBox.removeAllViews()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(48), dp(28), dp(48))
        }
        val art = com.novera.app.util.MusicArt(this)
        art.variant = 1
        box.addView(art, LinearLayout.LayoutParams(dp(110), dp(110)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(TextView(this).apply {
            text = getString(R.string.music_empty_title)
            textSize = 16f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.text_primary)); gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })
        box.addView(TextView(this).apply {
            text = getString(R.string.music_empty_body)
            textSize = 13f; setTextColor(getColor(R.color.text_secondary)); gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        val rescan = Button(this, null, 0).apply {
            text = getString(R.string.music_act_scan_again)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_btn_primary)
            setTextColor(getColor(R.color.gold_ink)); textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            minHeight = dp(44)
            setPadding(0, 0, 0, 0)
            includeFontPadding = false
            setOnClickListener { rescan() }
        }
        box.addView(rescan, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(18) })
        val pick = Button(this, null, 0).apply {
            text = getString(R.string.music_set_pick_folder)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_btn_soft)
            setTextColor(getColor(R.color.text_primary)); textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            minHeight = dp(44)
            setPadding(0, 0, 0, 0)
            includeFontPadding = false
            setOnClickListener { Ext.demoToast(this@MusicHubActivity, getString(R.string.music_set_pick_folder_note)) }
        }
        box.addView(pick, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(8) })
        stateBox.addView(box, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** Pembaruan RINGAN kartu hero (r1.7.2): dipanggil listener per-tick dan dari
     *  renderContent(); TIDAK menyentuh daftar/adapter mana pun. */
    private fun renderHero() {
        // Hero Now Playing / lagu terakhir
        val cur = MusicPlayer.current
        val hero = cur ?: MusicMockData.recentOrder.firstOrNull()?.let { MusicMockData.track(it) }
        val heroArt = findViewById<com.novera.app.util.MusicArt>(R.id.heroArt)
        val heroTitle = findViewById<TextView>(R.id.heroTitle)
        val heroArtist = findViewById<TextView>(R.id.heroArtist)
        val heroState = findViewById<TextView>(R.id.heroState)
        val heroToggle = findViewById<ImageButton>(R.id.heroToggle)
        val heroProgress = findViewById<android.widget.ProgressBar>(R.id.heroProgress)
        if (hero == null) {
            heroTitle.text = getString(R.string.music_empty_title)
            heroArtist.text = getString(R.string.music_write_none)
            heroState.text = getString(R.string.music_state_stopped)
            heroToggle.isEnabled = false; heroToggle.alpha = 0.4f
            heroProgress.progress = 0
            heroArt.setCover(null)
        } else {
            heroArt.variant = hero.id.hashCode() % 4
            com.novera.app.util.MusicCover.bind(heroArt, hero)
            heroTitle.text = hero.title
            heroArtist.text = MusicMockData.artist(hero.artistId)?.name
                ?: getString(R.string.music_unknown_artist)
            val activeHere = cur?.id == hero.id
            heroState.text = getString(when {
                activeHere && MusicPlayer.playing -> R.string.music_state_playing
                activeHere -> R.string.music_state_paused
                else -> R.string.music_state_stopped
            })
            heroToggle.isEnabled = true; heroToggle.alpha = 1f
            heroToggle.setImageResource(if (activeHere && MusicPlayer.playing) R.drawable.music_pause else R.drawable.music_play)
            heroToggle.contentDescription = getString(if (activeHere && MusicPlayer.playing) R.string.music_cd_pause else R.string.music_cd_play)
            heroProgress.progress = if (activeHere) MusicPlayer.positionProgress() else 0
        }
    }

    private fun renderContent() {
        renderHero()

        // Recent & added
        val recent = MusicMockData.recentTracks()
        val rvRecent = findViewById<RecyclerView>(R.id.rvHubRecent)
        val tvRecentEmpty = findViewById<TextView>(R.id.tvRecentEmpty)
        if (recent.isEmpty()) {
            rvRecent.visibility = View.GONE
            tvRecentEmpty.visibility = View.VISIBLE
            tvRecentEmpty.text = getString(R.string.music_write_none)
        } else {
            tvRecentEmpty.visibility = View.GONE
            rvRecent.visibility = View.VISIBLE
            rvRecent.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
            rvRecent.adapter = TrackAdapter(recent, small = true, onOpen = { t -> playDemo(t) },
                onMore = { t -> trackMenu(t) })
        }
        val added = MusicMockData.recentlyAdded()
        val rvAdded = findViewById<RecyclerView>(R.id.rvHubAdded)
        rvAdded.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvAdded.adapter = TrackAdapter(added, small = true, onOpen = { t -> playDemo(t) },
            onMore = { t -> trackMenu(t) })

        // Writing card
        renderWritingCard()

        // Library status
        findViewById<TextView>(R.id.tvStatusCounts).text = buildString {
            append("${MusicMockData.tracks.size} ${getString(R.string.music_kind_track).lowercase()} · ")
            append("${MusicMockData.albums.size} ${getString(R.string.music_kind_album).lowercase()} · ")
            append("${MusicMockData.artists.size} ${getString(R.string.music_kind_artist).lowercase()} · ")
            append("${MusicMockData.playlists.size} ${getString(R.string.music_kind_playlist).lowercase()}")
        }
        val permNote = findViewById<TextView>(R.id.tvStatusPerm)
        permNote.visibility =
            if (MusicFlags.permission == MusicFlags.Permission.GRANTED) View.GONE else View.VISIBLE
    }

    private fun renderWritingCard() {
        val name = findViewById<TextView>(R.id.tvWritingName)
        val kind = findViewById<TextView>(R.id.tvWritingKind)
        val art = findViewById<com.novera.app.util.MusicArt>(R.id.writingArt)
        val plId = MusicMockData.lastWritingPlaylistId
        val trId = MusicMockData.lastWritingTrackId
        val pl = plId?.let { MusicMockData.playlist(it) }
        val tr = trId?.let { MusicMockData.track(it) }
        if (pl != null && pl.trackIds.isNotEmpty()) {
            name.text = pl.name
            kind.text = getString(R.string.music_hub_writing_playlist) + " · " + MusicLogic.countLabel(pl.trackIds.size)
            art.variant = pl.id.hashCode() % 4
            com.novera.app.util.MusicCover.bindRepresentative(art, pl.trackIds.mapNotNull { MusicMockData.track(it) })
        } else if (tr != null) {
            name.text = tr.title
            kind.text = getString(R.string.music_hub_writing_track)
            art.variant = tr.id.hashCode() % 4
            com.novera.app.util.MusicCover.bind(art, tr)
        } else {
            name.text = getString(R.string.music_hub_writing_none)
            kind.text = ""
            art.setCover(null)
        }
    }

    private fun trackMenu(t: com.novera.app.data.MusicTrack) {
        MusicSheets.trackActions(this, t,
            onPlay = { playDemo(t) },
            onPlayNext = { MusicPlayer.playNextInQueue(t); Ext.demoToast(this, getString(R.string.music_act_play_next)) },
            onAddQueue = { MusicPlayer.addToQueue(t); Ext.demoToast(this, getString(R.string.music_act_add_queue)) },
            onAddPlaylist = { Ext.go(this, MusicPickerActivity::class.java, "mode" to MusicPickerActivity.MODE_ADD_TO_PLAYLIST, "tid" to t.id) },
            onDetails = { MusicSheets.trackDetails(this, t) },
            onOpenAlbum = { t.albumId?.let { a -> Ext.go(this, MusicAlbumDetailActivity::class.java, "aid" to a) } },
            onOpenArtist = { Ext.go(this, MusicArtistDetailActivity::class.java, "arid" to t.artistId) }
        )
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
