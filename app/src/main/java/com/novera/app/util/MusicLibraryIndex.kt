package com.novera.app.util

import com.novera.app.data.MusicArtist
import com.novera.app.data.MusicFolder
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack

/**
 * Memasukkan lagu hasil unduhan ke koleksi aktif TANPA menunggu pindai manual (M4).
 *
 * Identitas memakai `_ID` MediaStore dari URI (`content://media/external/audio/media/<id>`),
 * sehingga kunci stabil `media:<id>` sama dengan hasil pindai berikutnya → tidak ada duplikat.
 */
object MusicLibraryIndex {

    /** Ambil `_ID` MediaStore dari Content URI; null bila bukan URI MediaStore. */
    fun mediaIdFromUri(uri: String?): String? {
        if (uri.isNullOrBlank() || !uri.startsWith("content://")) return null
        return uri.substringAfterLast('/').toLongOrNull()?.toString()
    }

    /** True bila URI ini sudah ada di koleksi aktif. */
    fun contains(uri: String?): Boolean =
        !uri.isNullOrBlank() && MusicMockData.tracks.any { it.contentUri == uri }

    /**
     * Tambahkan lagu unduhan ke koleksi aktif. Mengembalikan track baru,
     * atau track yang sudah ada bila URI sama (tidak menduplikasi saat rescan).
     */
    fun addDownloaded(
        uri: String,
        title: String,
        artistName: String,
        albumName: String?,
        durationSec: Int,
        folderLabel: String = "Novera"
    ): MusicTrack? {
        if (uri.isBlank()) return null
        MusicMockData.tracks.firstOrNull { it.contentUri == uri }?.let { return it }
        val mediaId = mediaIdFromUri(uri)
        val id = if (mediaId != null) "ms$mediaId" else "ms" + uri.hashCode().toLong().let { Math.abs(it) }
        if (MusicMockData.tracks.any { it.id == id }) return MusicMockData.tracks.first { it.id == id }

        val artistKey = "mar_" + artistName.lowercase().hashCode()
        if (MusicMockData.artists.none { it.id == artistKey }) {
            MusicMockData.artists += MusicArtist(artistKey, artistName)
        }
        val albumKey = albumName?.takeIf { it.isNotBlank() }?.let { "mal_" + it.lowercase().hashCode() }
        if (albumKey != null && MusicMockData.albums.none { it.id == albumKey }) {
            MusicMockData.albums += com.novera.app.data.MusicAlbum(albumKey, albumName, artistKey, "")
        }
        val folderKey = "mf_download"
        if (MusicMockData.folders.none { it.id == folderKey }) {
            MusicMockData.folders += MusicFolder(folderKey, folderLabel, "Music/$folderLabel")
        }

        val track = MusicTrack(
            id = id,
            title = title,
            artistId = artistKey,
            albumId = albumKey,
            folderId = folderKey,
            durationSec = durationSec,
            tag = "Lainnya",
            addedOrder = (MusicMockData.tracks.maxOfOrNull { it.addedOrder } ?: 0) + 1,
            contentUri = uri
        )
        MusicMockData.tracks.add(0, track)
        return track
    }
}
