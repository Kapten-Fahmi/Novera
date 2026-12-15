package com.novera.app.ui.music

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.novera.app.R
import com.novera.app.data.MusicAlbum
import com.novera.app.data.MusicArtist
import com.novera.app.data.MusicFolder
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicPlaylist
import com.novera.app.data.MusicTrack
import com.novera.app.util.Ext
import com.novera.app.util.MusicLogic
import com.novera.app.util.MusicPlayer

/** Semua adapter modul Music. Aturan handoff §11: callback berisi id (String); VH kelas proper;
 *  trailing-lambda hanya untuk parameter TERAKHIR (di sini semua callback diberi argumen bernama). */

class TrackAdapter(
    private val items: List<MusicTrack>,
    private val small: Boolean = false,
    private val showFolderMeta: Boolean = false,
    private val onOpen: (MusicTrack) -> Unit,
    private val onMore: ((MusicTrack) -> Unit)? = null,
    private val onLongPress: ((MusicTrack) -> Unit)? = null
) : RecyclerView.Adapter<TrackAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val art: com.novera.app.util.MusicArt = v.findViewById(R.id.trackArt)
        val title: TextView = v.findViewById(R.id.trackTitle)
        val meta: TextView = v.findViewById(R.id.trackMeta)
        val dur: TextView = v.findViewById(R.id.trackDur)
        val fav: ImageView = v.findViewById(R.id.trackFav)
        val unsupported: TextView = v.findViewById(R.id.trackUnsupported)
        val more: ImageButton? = v.findViewById(R.id.trackMore)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(
            if (small) R.layout.item_music_track_small else R.layout.item_music_track, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val t = items[pos]
        val ctx = h.itemView.context
        h.art.variant = t.id.hashCode() % 4
        com.novera.app.util.MusicCover.bind(h.art, t)
        h.title.text = t.title
        val artist = MusicMockData.artist(t.artistId)?.name ?: ctx.getString(R.string.music_unknown_artist)
        val album = MusicMockData.album(t.albumId)?.name
        val folder = MusicMockData.folder(t.folderId)?.path
        val missing = com.novera.app.util.MusicAvailability.isMissing(t)
        h.meta.text = when {
            missing -> listOf(artist, ctx.getString(R.string.music_file_missing)).joinToString(" · ")
            showFolderMeta -> listOf(artist, folder).filterNotNull().joinToString(" · ")
            album != null -> "$artist · $album"
            else -> artist
        }
        // M3/M5: file hilang ditandai jelas, baris tidak dihapus dari playlist/favorit/riwayat.
        h.itemView.alpha = if (missing) 0.55f else 1f
        h.dur.text = if (missing) "" else MusicLogic.durationLabel(t.durationSec)
        h.dur.text = MusicLogic.durationLabel(t.durationSec)
        h.fav.visibility = if (t.favorite) View.VISIBLE else View.GONE
        h.unsupported.visibility = if (t.unsupported) View.VISIBLE else View.GONE
        h.itemView.setOnClickListener { onOpen(t) }
        val longPress = onLongPress
        h.itemView.setOnLongClickListener {
            longPress?.invoke(t); true
        }
        val more = onMore
        h.more?.setOnClickListener { v -> more?.invoke(t) }
        if (more == null) h.more?.visibility = View.GONE else h.more?.visibility = View.VISIBLE
    }
}

class AlbumAdapter(
    private val items: List<MusicAlbum>,
    private val onOpen: (MusicAlbum) -> Unit
) : RecyclerView.Adapter<AlbumAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val art: com.novera.app.util.MusicArt = v.findViewById(R.id.albumArt)
        val name: TextView = v.findViewById(R.id.albumName)
        val meta: TextView = v.findViewById(R.id.albumMeta)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_music_album, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val a = items[pos]
        h.art.variant = a.id.hashCode() % 4
        com.novera.app.util.MusicCover.bindRepresentative(h.art, MusicMockData.tracksOfAlbum(a.id))
        h.name.text = a.name
        val n = MusicMockData.tracksOfAlbum(a.id).size
        h.meta.text = (MusicMockData.artist(a.artistId)?.name ?: "") +
            (if (n > 0) " · ${MusicLogic.countLabel(n)}" else "")
        h.itemView.setOnClickListener { onOpen(a) }
    }
}

class ArtistAdapter(
    private val items: List<MusicArtist>,
    private val onOpen: (MusicArtist) -> Unit
) : RecyclerView.Adapter<ArtistAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val art: com.novera.app.util.MusicArt = v.findViewById(R.id.artistArt)
        val name: TextView = v.findViewById(R.id.artistName)
        val meta: TextView = v.findViewById(R.id.artistMeta)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_music_artist, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val a = items[pos]
        h.art.variant = a.id.hashCode() % 4
        com.novera.app.util.MusicCover.bindRepresentative(h.art, MusicMockData.tracksOfArtist(a.id))
        h.name.text = a.name
        val nT = MusicMockData.tracksOfArtist(a.id).size
        val nA = MusicMockData.albumsOfArtist(a.id).size
        h.meta.text = ctxString(h, R.string.music_artist_songs_albums, nT, nA)
        h.itemView.setOnClickListener { onOpen(a) }
    }

    private fun ctxString(h: VH, res: Int, a: Int, b: Int): String =
        h.itemView.context.getString(res, a, b)
}

class FolderAdapter(
    private val items: List<MusicFolder>,
    private val onOpen: (MusicFolder) -> Unit
) : RecyclerView.Adapter<FolderAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val name: TextView = v.findViewById(R.id.folderName)
        val path: TextView = v.findViewById(R.id.folderPath)
        val count: TextView = v.findViewById(R.id.folderCount)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_music_folder, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val f = items[pos]
        h.name.text = f.name
        h.path.text = f.path
        h.count.text = MusicLogic.countLabel(MusicMockData.tracksOfFolder(f.id).size)
        h.itemView.setOnClickListener { onOpen(f) }
    }
}

class PlaylistAdapter(
    private val items: List<MusicPlaylist>,
    private val showMore: Boolean = true,
    private val onOpen: (MusicPlaylist) -> Unit,
    private val onMore: ((MusicPlaylist) -> Unit)? = null
) : RecyclerView.Adapter<PlaylistAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val art: com.novera.app.util.MusicArt = v.findViewById(R.id.plArt)
        val name: TextView = v.findViewById(R.id.plName)
        val meta: TextView = v.findViewById(R.id.plMeta)
        val more: ImageButton? = v.findViewById(R.id.plMore)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_music_playlist, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val pl = items[pos]
        h.art.variant = pl.id.hashCode() % 4
        com.novera.app.util.MusicCover.bind(h.art, pl.trackIds.firstOrNull()?.let { MusicMockData.track(it) })
        h.name.text = pl.name
        h.meta.text = MusicLogic.countLabel(pl.trackIds.size) + " · " + pl.updatedLabel
        h.itemView.setOnClickListener { onOpen(pl) }
        val more = onMore
        h.more?.setOnClickListener { v -> more?.invoke(pl) }
        if (showMore && more != null) h.more?.visibility = View.VISIBLE else h.more?.visibility = View.GONE
    }
}

class QueueAdapter(
    private val items: List<MusicTrack>,
    private val currentId: String?,
    private val onOpen: (MusicTrack) -> Unit,
    private val onMore: (MusicTrack) -> Unit
) : RecyclerView.Adapter<QueueAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val art: com.novera.app.util.MusicArt = v.findViewById(R.id.qArt)
        val title: TextView = v.findViewById(R.id.qTitle)
        val meta: TextView = v.findViewById(R.id.qMeta)
        val dur: TextView = v.findViewById(R.id.qDur)
        val more: ImageButton = v.findViewById(R.id.qMore)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_music_queue, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val t = items[pos]
        val ctx = h.itemView.context
        h.art.variant = t.id.hashCode() % 4
        com.novera.app.util.MusicCover.bind(h.art, t)
        h.title.text = t.title
        val artist = MusicMockData.artist(t.artistId)?.name ?: ctx.getString(R.string.music_unknown_artist)
        h.meta.text = artist
        h.dur.text = MusicLogic.durationLabel(t.durationSec)
        h.title.setTextColor(ctx.getColor(
            if (t.id == currentId) R.color.gold_text else R.color.text_primary))
        h.itemView.setOnClickListener { onOpen(t) }
        h.more.setOnClickListener { onMore(t) }
    }
}

class MusicSearchAdapter(
    private val items: List<MusicLogic.SearchResult>,
    private val onOpen: (MusicLogic.SearchResult) -> Unit
) : RecyclerView.Adapter<MusicSearchAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.srIcon)
        val title: TextView = v.findViewById(R.id.srTitle)
        val sub: TextView = v.findViewById(R.id.srSub)
        val kind: TextView = v.findViewById(R.id.srKind)
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_music_search_result, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val r = items[pos]
        val ctx = h.itemView.context
        val (iconRes, kindLabel) = when (r.kind) {
            MusicLogic.ResultKind.TRACK -> R.drawable.music_note to ctx.getString(R.string.music_kind_track)
            MusicLogic.ResultKind.ALBUM -> R.drawable.music_album to ctx.getString(R.string.music_kind_album)
            MusicLogic.ResultKind.ARTIST -> R.drawable.music_artist to ctx.getString(R.string.music_kind_artist)
            MusicLogic.ResultKind.PLAYLIST -> R.drawable.music_playlist to ctx.getString(R.string.music_kind_playlist)
            MusicLogic.ResultKind.FOLDER -> R.drawable.music_folder to ctx.getString(R.string.music_kind_folder)
        }
        h.icon.setImageResource(iconRes)
        h.title.text = r.title
        h.sub.text = r.sub
        h.kind.text = kindLabel
        h.itemView.setOnClickListener { onOpen(r) }
    }
}
