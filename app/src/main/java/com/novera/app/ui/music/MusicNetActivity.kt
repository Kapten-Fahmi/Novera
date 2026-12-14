package com.novera.app.ui.music

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.novera.app.R
import com.novera.app.data.MusicTrack
import com.novera.app.util.Ext
import com.novera.app.util.MusicNet
import com.novera.app.util.MusicPlayer

/**
 * MusicNetActivity (r1.8) — layar "Musik Internet": mencari lagu dari internet dengan
 * kuota (preview resmi 30 detik via iTunes Search API) + lirik sinkron komunitas via
 * LRCLIB, dan bisa diunduh ke Music/Novera bila disukai.
 *
 * - Dibuka dari tombol globe di dashboard Home dan quick access "Internet" di Hub.
 * - Saat dibuka: muat daftar LAGU POPULER (chart RSS Apple, fallback preset pencarian).
 * - Pencarian: kotak di atas (tombol Cari / tombol keyboard "search").
 * - Ketuk baris → putar sekarang dengan antrean seluruh daftar (skip/next jalan) lalu
 *   buka Now Playing (lirik sinkron internet, stop, skip — kontrol sama dengan lagu lokal).
 * - Tombol ⬇ per baris → unduh preview ke Music/Novera (masuk perpustakaan lokal).
 * - Tombol ⋮ per baris → sheet detail: Putar sekarang / Putar berikutnya / Unduh /
 *   Lihat Lirik, plus keterangan jujur sumber & batasan preview.
 * - Empty/error state jujur: saran mengetik pencarian / tombol coba lagi (cek kuota).
 */
class MusicNetActivity : AppCompatActivity() {

    private val STATE_LOADING = 0
    private val STATE_LIST = 1
    private val STATE_EMPTY = 2
    private val STATE_ERROR = 3

    private var items: List<MusicTrack> = emptyList()
    private var adapter: NetAdapter? = null
    private var sectionLabel: TextView? = null
    private var searchBox: EditText? = null
    private var stateWrap: LinearLayout? = null
    private var stateIcon: ImageView? = null
    private var stateText: TextView? = null
    private var stateRetry: TextView? = null
    private var progress: ProgressBar? = null
    private var rv: RecyclerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_net)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        sectionLabel = findViewById(R.id.netSection)
        searchBox = findViewById(R.id.netSearch)
        stateWrap = findViewById(R.id.netStateWrap)
        stateIcon = findViewById(R.id.netStateIcon)
        stateText = findViewById(R.id.netStateText)
        stateRetry = findViewById(R.id.netRetry)
        progress = findViewById(R.id.netProgress)
        rv = findViewById(R.id.netRv)
        rv?.layoutManager = LinearLayoutManager(this)
        adapter = NetAdapter()
        rv?.adapter = adapter
        findViewById<View>(R.id.netSearchBtn).setOnClickListener { doSearch() }
        searchBox?.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { doSearch(); true } else false
        }
        stateRetry?.setOnClickListener { loadPopular() }
        loadPopular()
    }

    // ---------- pemuatan ----------

    private fun loadPopular() {
        setState(STATE_LOADING)
        MusicNet.popular { res -> handle(res, popular = true) }
    }

    private fun doSearch() {
        val q = searchBox?.text?.toString()?.trim() ?: ""
        if (q.isEmpty()) return
        setState(STATE_LOADING)
        MusicNet.search(q) { res -> handle(res, popular = false) }
    }

    private fun handle(res: List<MusicTrack>?, popular: Boolean) {
        if (res == null) { setState(STATE_ERROR); return }
        if (res.isEmpty()) { setState(STATE_EMPTY); return }
        items = res
        adapter?.notifyDataSetChanged()
        sectionLabel?.setText(if (popular) R.string.music_net_popular else R.string.music_net_results)
        setState(STATE_LIST)
    }

    private fun setState(state: Int) {
        progress?.visibility = if (state == STATE_LOADING) View.VISIBLE else View.GONE
        rv?.visibility = if (state == STATE_LIST) View.VISIBLE else View.GONE
        stateWrap?.visibility = if (state == STATE_LOADING || state == STATE_LIST) View.GONE else View.VISIBLE
        if (state == STATE_EMPTY) {
            stateIcon?.setImageResource(R.drawable.ic_globe)
            stateText?.setText(R.string.music_net_empty)
            stateRetry?.visibility = View.GONE
        } else if (state == STATE_ERROR) {
            stateIcon?.setImageResource(R.drawable.ic_cloud_off)
            stateText?.setText(R.string.music_net_error)
            stateRetry?.visibility = View.VISIBLE
        }
    }

    // ---------- aksi ----------

    /** Putar sekarang dengan antrean seluruh daftar → Now Playing (lirik/stop/skip lengkap). */
    private fun playNow(t: MusicTrack) {
        MusicPlayer.play(t, items)
        Toast.makeText(this, getString(R.string.music_net_playing, t.title), Toast.LENGTH_SHORT).show()
        Ext.go(this, MusicNowPlayingActivity::class.java)
    }

    private fun startDownload(t: MusicTrack) {
        Toast.makeText(this, getString(R.string.music_net_dl_start, t.title), Toast.LENGTH_SHORT).show()
        MusicNet.download(this, t) { _, msg ->
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    /** Sheet detail lagu internet (permintaan r1.8: "menu detail untuk yang internet"). */
    private fun detailSheet(t: MusicTrack) {
        val d = BottomSheetDialog(this)
        val v = LayoutInflater.from(this).inflate(R.layout.sheet_music_net_detail, null, false)
        MusicNet.art(t, v.findViewById(R.id.sheetNetArt))
        v.findViewById<TextView>(R.id.sheetNetTitle).text = t.title
        v.findViewById<TextView>(R.id.sheetNetSub).text = getString(
            R.string.music_net_detail_sub, t.netArtist ?: "", t.netAlbum ?: "", fmtDur(t.durationSec))
        v.findViewById<View>(R.id.sheetNetPlay).setOnClickListener { d.dismiss(); playNow(t) }
        v.findViewById<View>(R.id.sheetNetNext).setOnClickListener {
            d.dismiss()
            if (MusicPlayer.hasTrack) {
                MusicPlayer.playNextInQueue(t)
                Toast.makeText(this, getString(R.string.music_net_queued, t.title), Toast.LENGTH_SHORT).show()
            } else playNow(t)
        }
        v.findViewById<View>(R.id.sheetNetDownload).setOnClickListener { d.dismiss(); startDownload(t) }
        v.findViewById<View>(R.id.sheetNetLyrics).setOnClickListener {
            d.dismiss()
            if (MusicPlayer.current?.id != t.id) {
                MusicPlayer.play(t, items)
            }
            Ext.go(this, MusicLyricsActivity::class.java)
        }
        d.setContentView(v)
        d.show()
    }

    private fun fmtDur(sec: Int): String =
        (sec / 60).toString() + ":" + String.format("%02d", sec % 60)

    // ---------- adapter daftar ----------

    inner class NetAdapter : RecyclerView.Adapter<NetVH>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NetVH =
            NetVH(LayoutInflater.from(parent.context).inflate(R.layout.item_music_net, parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(h: NetVH, position: Int) {
            val t = items[position]
            MusicNet.art(t, h.art)
            h.title.text = t.title
            h.sub.text = (t.netArtist ?: "") + " · " + (t.netAlbum ?: "")
            h.dur.text = fmtDur(t.durationSec)
            h.row.setOnClickListener { playNow(t) }
            h.dl.setOnClickListener { startDownload(t) }
            h.more.setOnClickListener { detailSheet(t) }
        }
    }

    inner class NetVH(v: View) : RecyclerView.ViewHolder(v) {
        val art: ImageView = v.findViewById(R.id.netArt)
        val title: TextView = v.findViewById(R.id.netTitle)
        val sub: TextView = v.findViewById(R.id.netSub)
        val dur: TextView = v.findViewById(R.id.netDur)
        val dl: ImageButton = v.findViewById(R.id.netDl)
        val more: ImageButton = v.findViewById(R.id.netMore)
        val row: View = v
    }
}
