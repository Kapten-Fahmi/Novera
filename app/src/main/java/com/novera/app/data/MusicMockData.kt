package com.novera.app.data

/**
 * MOCK DATA NOVERA MUSIC — satu sumber untuk seluruh layar Music (Hub, Songs, Album, Artist,
 * Folder, Playlist, Now Playing, Queue, Search, Writing Ambience).
 *
 * Semua judul/artis di bawah adalah CONTOH ORISINAL untuk prototype UI — bukan katalog
 * streaming dan bukan file berhak cipta. Pada tahap engineering (Claude) data ini diganti
 * hasil pemindaian MediaStore; struktur model sengaja dibuat dekat dengan MediaStore.Audio.
 *
 * Playback belum nyata: state ada di util.MusicPlayer (prototype, tanpa service/audio engine).
 */
data class MusicTrack(
    val id: String,
    val title: String,
    val artistId: String,
    val albumId: String?,           // null = tidak ada metadata album
    val folderId: String,
    val durationSec: Int,
    val tag: String,                // preset Writing Ambience: Instrumental/Piano/Ambient/Nature/Rain/Focus
    val addedOrder: Int,            // keadaan demo "baru ditambahkan"
    var favorite: Boolean = false,
    val missingMeta: Boolean = false, // judul berasal dari nama file, artis tidak diketahui
    val unsupported: Boolean = false, // format tidak didapat diputar (keadaan demo)
    val path: String? = null,          // r1.5: lokasi file asli (MediaStore DATA, cadangan saja)
    val contentUri: String? = null,    // M3: content://media/external/audio/media/<id> — jalur utama playback lokal
    val streamUrl: String? = null,     // r1.8: URL streaming internet (preview iTunes); null = lagu lokal
    val netArtUrl: String? = null,     // r1.8: URL artwork internet (300x300, cache MusicNet)
    val netArtist: String? = null,     // r1.8: nama artis internet (di luar MusicMockData.artists)
    val netAlbum: String? = null,      // r1.8: nama album internet
    val netProvider: String? = null,   // r1.9: sumber lagu internet ("Apple"/"Deezer"/"Audius")
    val netFull: Boolean = false,      // r1.9: true = streaming/unduhan lagu PENUH (Audius, legal)
    val netOriginId: String? = null    // r1.10: id Audius asal lagu penuh — segarkan URL CDN saat diputar/unduh
)

data class MusicAlbum(val id: String, val name: String, val artistId: String, val year: String)
data class MusicArtist(val id: String, val name: String)
data class MusicFolder(val id: String, val name: String, val path: String)
data class MusicPlaylist(val id: String, var name: String, var desc: String, val updatedLabel: String, val trackIds: MutableList<String>)

/** Keadaan prototype Music — pengganti permission/scan sungguhan sampai tahap engineering. */
object MusicFlags {
    enum class Permission { NOT_REQUESTED, GRANTED, DENIED, PERMANENT }
    enum class Scan { IDLE, RUNNING, DONE, FAILED }

    var permission: Permission = Permission.NOT_REQUESTED
    var scan: Scan = Scan.IDLE
    // Benar bila perpustakaan saat ini adalah konten DEMO eksplisit (bukan MediaStore).
    var demoContent = false
    // Saklar keadaan demo (Music Settings -> Keadaan demo)
    var demoFailScan = false
    var demoPlaybackError = false
    var demoUnsupported = false
    var demoOfflineStorage = false
}

object MusicMockData {

    val artists = mutableListOf<MusicArtist>()
    val albums = mutableListOf<MusicAlbum>()
    val folders = mutableListOf<MusicFolder>()
    val tracks = mutableListOf<MusicTrack>()
    val playlists = mutableListOf<MusicPlaylist>()

    // Urutan terakhir diputar (paling atas = terbaru). Tidak ada angka palsu bila kosong.
    val recentOrder = mutableListOf<String>()

    // Konteks Writing Ambience terakhir (persisten lewat DataStore)
    var lastWritingTrackId: String?
        get() = com.novera.app.util.MusicPrefs.lastWritingTrackId
        set(value) = com.novera.app.util.MusicPrefs.setLastWritingTrack(value)

    var lastWritingPlaylistId: String?
        get() = com.novera.app.util.MusicPrefs.lastWritingPlaylistId
        set(value) = com.novera.app.util.MusicPrefs.setLastWritingPlaylist(value)

    var defaultWritingPlaylistId: String?
        get() = com.novera.app.util.MusicPrefs.defaultWritingPlaylistId
        set(value) = com.novera.app.util.MusicPrefs.setDefaultWritingPlaylist(value)

    init { loadDemoData() }

    /** Muat seluruh konten demo (tanpa Android) — demo awal & tombol "Muat Data Demo". */
    fun loadDemoData() {
        artists.clear()
        artists.addAll(listOf(
            MusicArtist("mar1", "Aria Nocturne"),
            MusicArtist("mar2", "Novera Sample Artist"),
            MusicArtist("mar0", "Artis tidak diketahui")
        ))
        albums.clear()
        albums.addAll(listOf(
            MusicAlbum("mal1", "Midnight Pages (EP)", "mar1", "2026"),
            MusicAlbum("mal2", "Writing Hours, Vol. 1", "mar2", "2026"),
            MusicAlbum("mal3", "Ink and Ember — Single", "mar2", "2026")
        ))
        folders.clear()
        folders.addAll(listOf(
            MusicFolder("mf1", "Ambience", "Music/Ambience"),
            MusicFolder("mf2", "Writing", "Music/Writing"),
            MusicFolder("mf3", "Download", "Download")
        ))
        tracks.clear()
        tracks.addAll(listOf(
            MusicTrack("mt1", "Midnight Pages", "mar1", "mal1", "mf1", 192, "Ambient", 3, favorite = true),
            MusicTrack("mt5", "Paper Lanterns", "mar1", "mal1", "mf1", 167, "Focus", 5),
            MusicTrack("mt8", "Gentle Static", "mar1", "mal1", "mf1", 258, "Ambient", 8),
            MusicTrack("mt2", "Quiet Orbit", "mar2", "mal2", "mf2", 178, "Instrumental", 4, favorite = true),
            MusicTrack("mt3", "Rain on the Window", "mar2", "mal2", "mf2", 245, "Rain", 6),
            MusicTrack("mt4", "First Light", "mar2", "mal2", "mf2", 210, "Piano", 2),
            MusicTrack("mt9", "Café at Wintertime", "mar2", "mal2", "mf2", 224, "Focus", 7),
            MusicTrack("mt10", "Nightfall Typing", "mar2", "mal2", "mf2", 156, "Ambient", 9, unsupported = true),
            MusicTrack("mt6", "Ink and Ember", "mar2", "mal3", "mf3", 202, "Instrumental", 10),
            MusicTrack("mt7", "audio_2026_rec", "mar0", null, "mf3", 118, "Instrumental", 11, missingMeta = true)
        ))
        playlists.clear()
        playlists.addAll(listOf(
            MusicPlaylist("mpl1", "Menulis Malam", "Tenang untuk sesi menulis malam.", "6 Des 2026",
                mutableListOf("mt1", "mt3", "mt8")),
            MusicPlaylist("mpl2", "Fokus Pagi", "", "4 Des 2026",
                mutableListOf("mt2", "mt4", "mt9")),
            MusicPlaylist("mpl3", "Tanpa Judul", "", "Hari ini",
                mutableListOf())
        ))
        recentOrder.clear()
        recentOrder.addAll(listOf("mt3", "mt1", "mt9"))
        lastWritingTrackId = "mt1"
        lastWritingPlaylistId = "mpl1"
        defaultWritingPlaylistId = "mpl1"
    }

    // ---------- Preferensi Music Settings (M3: persisten lewat DataStore) ----------
    // Semua properti di bawah adalah tampilan dari `MusicPrefs` (MusicSettingsRepository).
    // Menulis properti = menulis DataStore; nilai bertahan setelah force-stop/restart.
    var prefResume: Boolean
        get() = com.novera.app.util.MusicPrefs.resume
        set(value) = com.novera.app.util.MusicPrefs.setResume(value)

    var prefAutoplay: Boolean
        get() = com.novera.app.util.MusicPrefs.autoplay
        set(value) = com.novera.app.util.MusicPrefs.setAutoplay(value)

    var prefShuffleDefault: Boolean
        get() = com.novera.app.util.MusicPrefs.shuffleDefault
        set(value) = com.novera.app.util.MusicPrefs.setShuffleDefault(value)

    var prefRepeatIdx: Int
        get() = com.novera.app.util.MusicPrefs.repeatMode
        set(value) = com.novera.app.util.MusicPrefs.setRepeatMode(value)

    var prefRememberQueue: Boolean
        get() = com.novera.app.util.MusicPrefs.rememberQueue
        set(value) = com.novera.app.util.MusicPrefs.setRememberQueue(value)

    var prefStopOnExit: Boolean
        get() = com.novera.app.util.MusicPrefs.stopOnExit
        set(value) = com.novera.app.util.MusicPrefs.setStopOnExit(value)

    var prefMediaNotification: Boolean
        get() = com.novera.app.util.MusicPrefs.mediaNotification
        set(value) = com.novera.app.util.MusicPrefs.setMediaNotification(value)

    var prefLockScreen: Boolean
        get() = com.novera.app.util.MusicPrefs.lockScreen
        set(value) = com.novera.app.util.MusicPrefs.setLockScreen(value)

    var prefHeadset: Boolean
        get() = com.novera.app.util.MusicPrefs.headset
        set(value) = com.novera.app.util.MusicPrefs.setHeadset(value)

    var prefRestoreWriting: Boolean
        get() = com.novera.app.util.MusicPrefs.restoreWriting
        set(value) = com.novera.app.util.MusicPrefs.setRestoreWriting(value)

    var prefStopMusicOnSessionEnd: Boolean
        get() = com.novera.app.util.MusicPrefs.stopMusicOnSessionEnd
        set(value) = com.novera.app.util.MusicPrefs.setStopMusicOnSessionEnd(value)

    // Bar dinamis & lirik berjalan (overlay atas-tengah) — r1.6
    var prefDynamicBar: Boolean
        get() = com.novera.app.util.MusicPrefs.dynamicBar
        set(value) = com.novera.app.util.MusicPrefs.setDynamicBar(value)

    var prefWritingSessionMin: Int
        get() = com.novera.app.util.MusicPrefs.writingSessionMinutes
        set(value) = com.novera.app.util.MusicPrefs.setWritingSessionMinutes(value)

    val excludedFolders: List<String> get() = com.novera.app.util.MusicPrefs.excludedFolders

    fun addExcludedFolder(path: String) = com.novera.app.util.MusicPrefs.addExcludedFolder(path)

    // ---------- helpers ----------
    fun track(id: String): MusicTrack? = tracks.find { it.id == id }
    fun artist(id: String): MusicArtist? = artists.find { it.id == id }
    fun album(id: String?): MusicAlbum? = id?.let { a -> albums.find { it.id == a } }
    fun folder(id: String): MusicFolder? = folders.find { it.id == id }
    fun playlist(id: String): MusicPlaylist? = playlists.find { it.id == id }

    fun tracksOfAlbum(aid: String) = tracks.filter { it.albumId == aid }
    fun tracksOfArtist(arid: String) = tracks.filter { it.artistId == arid }
    fun tracksOfFolder(fid: String) = tracks.filter { it.folderId == fid }
    fun tracksOfPlaylist(pid: String): List<MusicTrack> =
        (playlist(pid)?.trackIds ?: mutableListOf()).mapNotNull { track(it) }

    fun albumsOfArtist(arid: String) = albums.filter { it.artistId == arid }

    fun recentTracks(): List<MusicTrack> = recentOrder.mapNotNull { track(it) }
    fun recentlyAdded(): List<MusicTrack> = tracks.sortedByDescending { it.addedOrder }.take(3)

    fun favoriteTracks(): List<MusicTrack> = tracks.filter { it.favorite }

    /** Kandidat "Tambahkan ke Playlist": seluruh lagu yang belum ada di playlist tsb. */
    fun pickableForPlaylist(pid: String): List<MusicTrack> {
        val inside = playlist(pid)?.trackIds?.toSet() ?: emptySet()
        return tracks.filter { it.id !in inside }
    }

    /** Tag/preset unik untuk Writing Ambience (urutan tetap). */
    fun presets(): List<String> {
        val fixed = listOf("Instrumental", "Piano", "Ambient", "Nature", "Rain", "Focus")
        val seen = tracks.map { it.tag }.filter { it !in fixed }
        return fixed.filter { f -> tracks.any { it.tag == f } } + seen
    }

    fun tracksWithPreset(p: String) = tracks.filter { it.tag == p }

    fun nextTrackId(): String = "mt" + (tracks.size + 1)
    fun nextPlaylistId(): String = "mpl" + (playlists.size + 1)

    fun resetForTests() {
        // Dipakai unit test MusicLogic bila perlu memanipulasi daftar tanpa saling ganggu.
    }
}
