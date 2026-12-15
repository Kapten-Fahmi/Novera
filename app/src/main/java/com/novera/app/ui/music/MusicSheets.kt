package com.novera.app.ui.music

import android.app.Activity
import android.graphics.Typeface
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.novera.app.R
import com.novera.app.data.MusicAlbum
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicPlaylist
import com.novera.app.data.MusicTrack
import com.novera.app.util.MusicAccess
import com.novera.app.util.MusicLogic
import com.novera.app.util.MusicPlayer
import com.novera.app.util.dp

/**
 * Seluruh bottom sheet Music bertema Novera (bg_sheet + radius token + touch target cukup).
 * Tidak memakai AlertDialog polos untuk halaman penting — sesuai spesifikasi §7.
 */
object MusicSheets {

    private fun show(activity: Activity, layout: Int, bind: (View, BottomSheetDialog) -> Unit) {
        val sheet = BottomSheetDialog(activity)
        val v = LayoutInflater.from(activity).inflate(layout, null)
        sheet.setContentView(v)
        v.findViewById<ImageButton?>(R.id.sheetClose)?.setOnClickListener { sheet.dismiss() }
        bind(v, sheet)
        sheet.show()
    }

    /** Sheet daftar aksi generik (menu overflow layar: Hub/Artis/Folder/Now Playing). */
    fun listSheet(
        activity: Activity, title: String, sub: String?,
        items: List<SheetItem>
    ) {
        val sheet = BottomSheetDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_sheet)
            setPadding(0.dp(activity), 10.dp(activity), 0.dp(activity), 24.dp(activity))
        }
        val grab = View(activity)
        grab.setBackgroundResource(R.drawable.bg_nav_pill)
        box.addView(grab, LinearLayout.LayoutParams(40.dp(activity), 4.dp(activity)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val t = TextView(activity).apply {
            text = title; textSize = 16f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(activity.getColor(R.color.text_primary))
        }
        box.addView(t, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 10.dp(activity); leftMargin = 20.dp(activity)
        })
        if (sub != null) box.addView(TextView(activity).apply {
            text = sub; textSize = 11.5f; setTextColor(activity.getColor(R.color.text_tertiary))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 2.dp(activity); leftMargin = 20.dp(activity)
        })
        items.forEach { it2 ->
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                minimumHeight = 52.dp(activity); setPadding(20.dp(activity), 0.dp(activity), 16.dp(activity), 0.dp(activity))
                setOnClickListener {
                    sheet.dismiss()
                    if (it2.enabled) it2.onClick?.invoke()
                    else com.novera.app.util.Ext.demoToast(activity, activity.getString(R.string.music_coming_soon))
                }
            }
            row.addView(ImageView(activity).apply {
                setImageResource(it2.icon)
                setColorFilter(activity.getColor(if (it2.danger) R.color.error else R.color.gold_text))
                if (!it2.enabled) alpha = 0.4f
            }, LinearLayout.LayoutParams(22.dp(activity), 22.dp(activity)))
            row.addView(TextView(activity).apply {
                text = if (it2.enabled) it2.label else it2.label + " · " + activity.getString(R.string.music_coming_soon)
                textSize = 15f
                setTextColor(activity.getColor(if (it2.danger) R.color.error else R.color.text_primary))
                if (!it2.enabled) alpha = 0.5f
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 14.dp(activity) })
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        sheet.setContentView(box)
        sheet.show()
    }

    // ---------- Track Actions (7 aksi) ----------
    fun trackActions(
        activity: Activity, track: MusicTrack,
        onPlay: () -> Unit, onPlayNext: () -> Unit, onAddQueue: () -> Unit,
        onAddPlaylist: () -> Unit, onDetails: () -> Unit,
        onOpenAlbum: () -> Unit, onOpenArtist: () -> Unit
    ) {
        show(activity, R.layout.sheet_music_track_actions) { v, sheet ->
            v.findViewById<TextView>(R.id.trackActionsTitle).text = track.title
            v.findViewById<TextView>(R.id.trackActionsSub).text =
                (MusicMockData.artist(track.artistId)?.name ?: activity.getString(R.string.music_unknown_artist)) +
                    " · " + MusicLogic.durationLabel(track.durationSec)
            val fav = v.findViewById<LinearLayout>(R.id.rowFavorite)
            fav.findViewById<TextView>(R.id.rowFavoriteLabel).text = activity.getString(
                if (track.favorite) R.string.music_act_favorite_remove else R.string.music_act_favorite_add)
            bindRow(v, R.id.rowPlay) { sheet.dismiss(); onPlay() }
            bindRow(v, R.id.rowPlayNext) { sheet.dismiss(); onPlayNext() }
            bindRow(v, R.id.rowAddQueue) { sheet.dismiss(); onAddQueue() }
            bindRow(v, R.id.rowAddPlaylist) { sheet.dismiss(); onAddPlaylist() }
            bindRow(fav, 0) {
                sheet.dismiss()
                com.novera.app.util.MusicUserStore.setFavorite(track, !track.favorite)
                com.novera.app.util.Ext.demoToast(activity, if (track.favorite)
                    activity.getString(R.string.music_act_favorite_add) else activity.getString(R.string.music_act_favorite_remove))
            }
            if (com.novera.app.util.MusicAvailability.isMissing(track)) {
                // M3/M5: jangan memutar file yang tidak ada; beri alasan, bukan diam.
                v.findViewById<View>(R.id.missingHint)?.visibility = View.VISIBLE
                v.findViewById<View>(R.id.rowPlay)?.alpha = 0.5f
            }
            bindRow(v, R.id.rowDetails) { sheet.dismiss(); onDetails() }
            if (track.albumId == null) v.findViewById<LinearLayout>(R.id.rowOpenAlbum).visibility = View.GONE
            bindRow(v, R.id.rowOpenAlbum) { sheet.dismiss(); onOpenAlbum() }
            bindRow(v, R.id.rowOpenArtist) { sheet.dismiss(); onOpenArtist() }
        }
    }

    // ---------- Album Actions ----------
    fun albumActions(activity: Activity, album: MusicAlbum,
                     onPlay: () -> Unit, onShuffle: () -> Unit, onAddQueue: () -> Unit, onAddPlaylist: () -> Unit) {
        show(activity, R.layout.sheet_music_album_actions) { v, sheet ->
            v.findViewById<TextView>(R.id.sheetTitle).text = album.name
            v.findViewById<TextView>(R.id.sheetSub).text =
                (MusicMockData.artist(album.artistId)?.name ?: "") +
                    " · " + MusicLogic.countLabel(MusicMockData.tracksOfAlbum(album.id).size)
            bindRow(v, R.id.rowAlbumPlay) { sheet.dismiss(); onPlay() }
            bindRow(v, R.id.rowAlbumShuffle) { sheet.dismiss(); onShuffle() }
            bindRow(v, R.id.rowAlbumAddQueue) { sheet.dismiss(); onAddQueue() }
            bindRow(v, R.id.rowAlbumAddPlaylist) { sheet.dismiss(); onAddPlaylist() }
        }
    }

    // ---------- Playlist Actions ----------
    fun playlistActions(activity: Activity, pl: MusicPlaylist,
                        onPlay: () -> Unit, onShuffle: () -> Unit, onEdit: () -> Unit,
                        onToWriting: () -> Unit, onDelete: () -> Unit) {
        show(activity, R.layout.sheet_music_playlist_actions) { v, sheet ->
            v.findViewById<TextView>(R.id.sheetTitle).text = pl.name
            v.findViewById<TextView>(R.id.sheetSub).text =
                MusicLogic.countLabel(pl.trackIds.size) + " · " + pl.updatedLabel
            bindRow(v, R.id.rowPlPlay) { sheet.dismiss(); onPlay() }
            bindRow(v, R.id.rowPlShuffle) { sheet.dismiss(); onShuffle() }
            bindRow(v, R.id.rowPlEdit) { sheet.dismiss(); onEdit() }
            bindRow(v, R.id.rowPlToWriting) { sheet.dismiss(); onToWriting() }
            bindRow(v, R.id.rowPlDelete) { sheet.dismiss(); onDelete() }
        }
    }

    // ---------- Queue Actions ----------
    fun queueActions(activity: Activity, track: MusicTrack,
                     onPlayNow: () -> Unit, onMoveUp: () -> Unit, onMoveDown: () -> Unit, onRemove: () -> Unit) {
        show(activity, R.layout.sheet_music_queue_actions) { v, sheet ->
            v.findViewById<TextView>(R.id.sheetTitle).text = track.title
            v.findViewById<TextView>(R.id.sheetSub).text =
                (MusicMockData.artist(track.artistId)?.name ?: "") + " · " + MusicLogic.durationLabel(track.durationSec)
            bindRow(v, R.id.rowQPlay) { sheet.dismiss(); onPlayNow() }
            bindRow(v, R.id.rowQMoveUp) { sheet.dismiss(); onMoveUp() }
            bindRow(v, R.id.rowQMoveDown) { sheet.dismiss(); onMoveDown() }
            bindRow(v, R.id.rowQRemove) { sheet.dismiss(); onRemove() }
        }
    }

    // ---------- Sort & filter ----------
    fun sortFilterSheet(activity: Activity, sortIdx: Int, filterIdx: Int,
                        onApply: (Int, Int) -> Unit) {
        show(activity, R.layout.sheet_music_sort_filter) { v, sheet ->
            val sorts = listOf(
                activity.getString(R.string.music_sort_name), activity.getString(R.string.music_sort_artist),
                activity.getString(R.string.music_sort_album), activity.getString(R.string.music_sort_duration),
                activity.getString(R.string.music_sort_added), activity.getString(R.string.music_sort_recent))
            var curSort = sortIdx
            val sortRows = v.findViewById<LinearLayout>(R.id.sortRows)
            sorts.forEachIndexed { i, label ->
                val r = TextView(activity).apply {
                    text = if (i == curSort) "●  $label" else "○  $label"
                    textSize = 14.5f
                    setTextColor(activity.getColor(if (i == curSort) R.color.gold_text else R.color.text_primary))
                    minimumHeight = 44.dp(activity)
                    gravity = Gravity.CENTER_VERTICAL
                    setOnClickListener { curSort = i; sheet.dismiss(); onApply(curSort, filterIdx) }
                }
                sortRows.addView(r, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            var curFilter = filterIdx
            val filters = listOf(activity.getString(R.string.music_filter_all),
                activity.getString(R.string.music_filter_fav), activity.getString(R.string.music_filter_new))
            val chips = v.findViewById<LinearLayout>(R.id.filterChips)
            filters.forEachIndexed { i, label ->
                val c = TextView(activity).apply {
                    text = label
                    setPadding(13.dp(activity), 6.dp(activity), 13.dp(activity), 6.dp(activity))
                    gravity = Gravity.CENTER; textSize = 13f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setBackgroundResource(R.drawable.bg_chip)
                    setTextColor(activity.getColor(if (i == curFilter) R.color.gold_text else R.color.text_secondary))
                    setOnClickListener { curFilter = i; sheet.dismiss(); onApply(curSort, curFilter) }
                }
                chips.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 34.dp(activity)).apply { rightMargin = 8.dp(activity) })
            }
        }
    }

    // ---------- Sleep Timer ----------
    fun sleepTimerSheet(activity: Activity) {
        show(activity, R.layout.sheet_music_sleep_timer) { v, sheet ->
            val state = v.findViewById<TextView>(R.id.timerState)
            val countdown = v.findViewById<TextView>(R.id.timerCountdown)
            val pauseBtn = v.findViewById<TextView>(R.id.btnTimerPause)
            val cancelBtn = v.findViewById<TextView>(R.id.btnTimerCancel)
            fun render() {
                val st = MusicPlayer.SleepTimer
                when {
                    !st.active -> {
                        state.text = activity.getString(R.string.music_sleep_inactive)
                        countdown.text = "0:00"
                        pauseBtn.text = activity.getString(R.string.music_act_pause_timer)
                        pauseBtn.isEnabled = false; pauseBtn.alpha = 0.4f
                        cancelBtn.isEnabled = false; cancelBtn.alpha = 0.4f
                    }
                    st.paused -> {
                        state.text = activity.getString(R.string.music_sleep_paused)
                        countdown.text = MusicLogic.clockLabel(st.remainingSec)
                        pauseBtn.text = activity.getString(R.string.music_act_resume_timer)
                        pauseBtn.isEnabled = true; pauseBtn.alpha = 1f
                        cancelBtn.isEnabled = true; cancelBtn.alpha = 1f
                    }
                    st.remainingSec <= 60 -> {
                        state.text = activity.getString(R.string.music_sleep_almost)
                        countdown.text = MusicLogic.clockLabel(st.remainingSec)
                        pauseBtn.text = activity.getString(R.string.music_act_pause_timer)
                        pauseBtn.isEnabled = true; pauseBtn.alpha = 1f
                        cancelBtn.isEnabled = true; cancelBtn.alpha = 1f
                    }
                    else -> {
                        state.text = activity.getString(R.string.music_sleep_running)
                        countdown.text = MusicLogic.clockLabel(st.remainingSec)
                        pauseBtn.text = activity.getString(R.string.music_act_pause_timer)
                        pauseBtn.isEnabled = true; pauseBtn.alpha = 1f
                        cancelBtn.isEnabled = true; cancelBtn.alpha = 1f
                    }
                }
            }
            val l = { render() }
            MusicPlayer.addListener(l)
            render()
            // chips durasi cepat
            val chips = v.findViewById<LinearLayout>(R.id.timerChips)
            MusicLogic.sleepOptions.forEach { m ->
                val c = TextView(activity).apply {
                    text = activity.getString(R.string.music_write_minutes_fmt, m)
                    setPadding(13.dp(activity), 6.dp(activity), 13.dp(activity), 6.dp(activity))
                    gravity = Gravity.CENTER; textSize = 13f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setBackgroundResource(R.drawable.bg_chip)
                    setTextColor(activity.getColor(R.color.text_secondary))
                    setOnClickListener {
                        MusicPlayer.SleepTimer.start(m, false)
                        com.novera.app.util.Ext.demoToast(activity, "Sleep timer $m menit (demo)")
                        render()
                    }
                }
                chips.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 34.dp(activity)).apply { rightMargin = 8.dp(activity) })
            }
            // aksi akhir (pilihan) — dua baris pilihan bertema
            val endBox = v.findViewById<LinearLayout>(R.id.timerEndActions)
            var stopAndEnd = MusicPlayer.SleepTimer.stopAndEndSession
            fun renderEnd() {
                endBox.removeAllViews()
                listOf(false to activity.getString(R.string.music_sleep_action_stop),
                    true to activity.getString(R.string.music_sleep_action_stop_session)).forEach { (val_, label) ->
                    val r = TextView(activity).apply {
                        text = if (stopAndEnd == val_) "●  $label" else "○  $label"
                        textSize = 14f
                        setTextColor(activity.getColor(if (stopAndEnd == val_) R.color.gold_text else R.color.text_primary))
                        minimumHeight = 42.dp(activity)
                        gravity = Gravity.CENTER_VERTICAL
                        setOnClickListener { stopAndEnd = val_; renderEnd() }
                    }
                    endBox.addView(r, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                }
            }
            renderEnd()
            pauseBtn.setOnClickListener {
                val st = MusicPlayer.SleepTimer
                if (!st.active) return@setOnClickListener
                if (st.paused) st.resume() else st.pause()
            }
            v.findViewById<TextView>(R.id.btnTimerAdd).setOnClickListener {
                MusicPlayer.SleepTimer.addMinutes(10); render()
            }
            cancelBtn.setOnClickListener { MusicPlayer.SleepTimer.cancel() }
            v.findViewById<TextView>(R.id.btnTimerCustom).setOnClickListener {
                val et = v.findViewById<EditText>(R.id.etTimerCustom)
                val m = et.text.toString().toIntOrNull()
                if (m != null && m in 1..600) {
                    MusicPlayer.SleepTimer.start(m, stopAndEnd)
                    com.novera.app.util.Ext.demoToast(activity, "Sleep timer $m menit (demo)")
                    render()
                } else {
                    com.novera.app.util.Ext.demoToast(activity, "Masukkan menit 1–600")
                }
            }
            sheet.setOnDismissListener { MusicPlayer.removeListener(l) }
        }
    }

    // ---------- Editor music panel ----------
    fun editorPanel(activity: Activity) {
        show(activity, R.layout.sheet_music_editor_panel) { v, sheet ->
            val art = v.findViewById<com.novera.app.util.MusicArt>(R.id.panelArt)
            val title = v.findViewById<TextView>(R.id.panelTitle)
            val sub = v.findViewById<TextView>(R.id.panelSub)
            val toggle = v.findViewById<ImageButton>(R.id.panelToggle)
            fun render() {
                val cur = MusicPlayer.current
                val sel = cur ?: MusicMockData.lastWritingTrackId?.let { MusicMockData.track(it) }
                if (sel == null) {
                    title.text = activity.getString(R.string.music_write_none)
                    sub.text = ""
                    toggle.isEnabled = false; toggle.alpha = 0.4f
                } else {
                    title.text = sel.title
                    sub.text = (MusicMockData.artist(sel.artistId)?.name ?: "") + " · " +
                        activity.getString(if (MusicPlayer.playing) R.string.music_state_playing else R.string.music_state_paused)
                    art.variant = sel.id.hashCode() % 4
                    com.novera.app.util.MusicCover.bind(art, sel)
                    toggle.setImageResource(if (MusicPlayer.playing && cur?.id == sel.id) R.drawable.music_pause else R.drawable.music_play)
                    toggle.isEnabled = true; toggle.alpha = 1f
                    toggle.contentDescription = activity.getString(if (MusicPlayer.playing) R.string.music_cd_pause else R.string.music_cd_play)
                }
            }
            val l = { render() }
            MusicPlayer.addListener(l)
            render()
            toggle.setOnClickListener {
                val cur = MusicPlayer.current
                if (cur != null) MusicPlayer.toggle()
                else {
                    val sel = MusicMockData.lastWritingTrackId?.let { MusicMockData.track(it) }
                    if (sel != null) playTrackDemo(activity, sel, fromWriting = true)
                }
            }
            bindRow(v, R.id.panelPickTrack) { sheet.dismiss(); MusicPickerActivity.start(activity, MusicPickerActivity.MODE_WRITING_TRACK) }
            bindRow(v, R.id.panelPickPlaylist) { sheet.dismiss(); MusicPickerActivity.start(activity, MusicPickerActivity.MODE_WRITING_PLAYLIST) }
            bindRow(v, R.id.panelSession) { sheet.dismiss(); com.novera.app.util.Ext.go(activity, MusicWritingAmbienceActivity::class.java) }
            bindRow(v, R.id.panelOpenHub) { sheet.dismiss(); com.novera.app.util.Ext.go(activity, MusicHubActivity::class.java) }
            sheet.setOnDismissListener { MusicPlayer.removeListener(l) }
        }
    }

    /** Aksi pemutaran demo yang sama untuk semua layar (dengan dialog format tidak didukung). */
    fun playTrackDemo(activity: Activity, track: MusicTrack, queue: List<MusicTrack>? = null, fromWriting: Boolean = false) {
        if (MusicFlags.demoPlaybackError && MusicFlags.demoContent) {
            com.novera.app.util.Ext.demoToast(activity, activity.getString(R.string.music_playback_error_title))
            MusicPlayer.play(track, queue ?: listOf(track))
            return
        }
        if (track.unsupported) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.music_unsupported_title)
                .setMessage(R.string.music_unsupported_body)
                .setPositiveButton(R.string.music_act_close, null)
                .show()
            return
        }
        val q = queue ?: listOf(track)
        MusicPlayer.play(track, q)
        if (fromWriting) {
            MusicMockData.lastWritingTrackId = track.id
        }
    }

    // ---------- Scan progress (demo) ----------
    fun scanSheet(activity: Activity, onDone: () -> Unit, onFail: (() -> Unit)? = null) {
        show(activity, R.layout.sheet_music_scan) { v, sheet ->
            v.findViewById<TextView>(R.id.btnScanCancel).setOnClickListener {
                MusicAccess.cancelScan()
                sheet.dismiss()
            }
            // Pemindaian NYATA MediaStore (r1.4; sebelumnya timer demo 1,4 detik).
            MusicAccess.scanAsync(activity.applicationContext,
                onDone = { n ->
                    if (!activity.isFinishing) sheet.dismiss()
                    android.widget.Toast.makeText(activity,
                        activity.getString(R.string.music_scan_done) + " · " +
                            MusicLogic.countLabel(n), android.widget.Toast.LENGTH_SHORT).show()
                    onDone()
                },
                onFail = {
                    if (!activity.isFinishing) sheet.dismiss()
                    onFail?.invoke()
                })
        }
    }

    // ---------- Track details ----------
    fun trackDetails(activity: Activity, track: MusicTrack) {
        show(activity, R.layout.sheet_music_track_details) { v, _ ->
            val art = v.findViewById<com.novera.app.util.MusicArt>(R.id.detailArt)
            art.variant = track.id.hashCode() % 4
            com.novera.app.util.MusicCover.bind(art, track)
            v.findViewById<TextView>(R.id.detailTitle).text = track.title
            v.findViewById<TextView>(R.id.detailArtist).text =
                MusicMockData.artist(track.artistId)?.name ?: activity.getString(R.string.music_unknown_artist)
            val rows = v.findViewById<LinearLayout>(R.id.detailRows)
            fun kv(k: String, vv: String) {
                rows.addView(TextView(activity).apply {
                    text = k; textSize = 11f; setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(activity.getColor(R.color.text_tertiary))
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 10.dp(activity)
                })
                rows.addView(TextView(activity).apply {
                    text = vv; textSize = 13.5f; setTextColor(activity.getColor(R.color.text_secondary))
                })
            }
            kv(activity.getString(R.string.music_sort_album), MusicMockData.album(track.albumId)?.name
                ?: activity.getString(R.string.music_no_album))
            kv(activity.getString(R.string.music_title_folders), MusicMockData.folder(track.folderId)?.path ?: "")
            kv(activity.getString(R.string.music_sort_duration), MusicLogic.durationLabel(track.durationSec))
            kv(activity.getString(R.string.music_section_presets), track.tag)
            kv(activity.getString(R.string.music_set_scan_info),
                if (track.missingMeta) activity.getString(R.string.music_meta_state_missing)
                else activity.getString(R.string.music_meta_state_ok))
        }
    }

    // ---------- Permission explanation ----------
    fun permissionSheet(activity: Activity, onAllow: () -> Unit, onLater: () -> Unit) {
        show(activity, R.layout.sheet_music_permission) { v, sheet ->
            v.findViewById<Button>(R.id.btnPermAllow).setOnClickListener { sheet.dismiss(); onAllow() }
            v.findViewById<Button>(R.id.btnPermLater).setOnClickListener { sheet.dismiss(); onLater() }
        }
    }

    // ---------- Efek Audio (r1.7): kecepatan, nada, mode suara, kunci hubungkan ----------
    fun audioFxSheet(activity: Activity) {
        show(activity, R.layout.sheet_music_fx) { v, _ ->
            val speedVal = v.findViewById<TextView>(R.id.fxSpeedVal)
            val pitchVal = v.findViewById<TextView>(R.id.fxPitchVal)
            val sbSpeed = v.findViewById<SeekBar>(R.id.fxSpeedSeek)
            val sbPitch = v.findViewById<SeekBar>(R.id.fxPitchSeek)
            val link = v.findViewById<SwitchCompat>(R.id.fxLink)
            fun speedText(f: Float): String = String.format(java.util.Locale.US, "%.2fx", f)
            fun semiText(s: Int): String =
                (if (s > 0) "+" else "") + s + " " + activity.getString(R.string.music_fx_unit_semi)
            sbSpeed.max = 150
            sbSpeed.progress = ((MusicPlayer.speed * 100f).toInt() - 50).coerceIn(0, 150)
            speedVal.text = speedText(MusicPlayer.speed)
            sbPitch.max = 12
            sbPitch.progress = MusicPlayer.pitchSemi + 6
            pitchVal.text = semiText(MusicPlayer.pitchSemi)
            link.isChecked = MusicPlayer.linkFx
            sbSpeed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val spd = (p + 50) / 100f
                    if (MusicPlayer.linkFx) {
                        val semi = Math.round((spd - 1f) * 6f).toInt().coerceIn(-6, 6)
                        if (semi != MusicPlayer.pitchSemi) {
                            MusicPlayer.setPitchSemi(semi)
                            sbPitch.progress = semi + 6
                            pitchVal.text = semiText(semi)
                        }
                    }
                    MusicPlayer.setSpeed(spd)
                    speedVal.text = speedText(spd)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
            sbPitch.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val semi = p - 6
                    if (MusicPlayer.linkFx) {
                        val spd = (1f + semi / 6f).coerceIn(0.5f, 2f)
                        if (Math.abs(spd - MusicPlayer.speed) > 0.004f) {
                            MusicPlayer.setSpeed(spd)
                            sbSpeed.progress = ((spd * 100f).toInt() - 50).coerceIn(0, 150)
                            speedVal.text = speedText(spd)
                        }
                    }
                    MusicPlayer.setPitchSemi(semi)
                    pitchVal.text = semiText(semi)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
            link.setOnCheckedChangeListener { _, checked -> MusicPlayer.linkFx = checked }
            // chip mode suara (Equalizer nyata untuk lagu perangkat)
            val chips = v.findViewById<LinearLayout>(R.id.fxModeChips)
            val modes = listOf(
                R.string.music_fx_mode_flat, R.string.music_fx_mode_vocal,
                R.string.music_fx_mode_bass, R.string.music_fx_mode_treble)
            fun paintChips() {
                for (j in 0 until chips.childCount) {
                    val c = chips.getChildAt(j) as TextView
                    c.setTextColor(activity.getColor(
                        if (j == MusicPlayer.soundMode) R.color.gold_text else R.color.text_secondary))
                }
            }
            modes.forEachIndexed { i, res ->
                val t = TextView(activity)
                t.text = activity.getString(res)
                t.setPadding(13.dp(activity), 6.dp(activity), 13.dp(activity), 6.dp(activity))
                t.gravity = Gravity.CENTER; t.textSize = 13f
                t.setTypeface(t.typeface, Typeface.BOLD)
                t.setBackgroundResource(R.drawable.bg_chip)
                t.setOnClickListener { MusicPlayer.setSoundMode(i); paintChips() }
                chips.addView(t, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, (34).dp(activity)).apply {
                    rightMargin = 8.dp(activity)
                })
            }
            paintChips()
        }
    }

    private fun bindRow(v: View, rowId: Int, onClick: () -> Unit) {
        val row = if (rowId == 0) v else v.findViewById<View>(rowId)
        row.setOnClickListener { onClick() }
    }

    /** Item sheet generik (dipakai listSheet). */
    data class SheetItem(val icon: Int, val label: String, val onClick: (() -> Unit)?, val danger: Boolean = false, val enabled: Boolean = true)
}
