package com.novera.app.util

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack

/**
 * M6: konversi model lagu Novera → `MediaItem` Media3.
 *
 * Urutan sumber yang dipakai (sama dengan pemutar lama):
 * 1. `streamUrl` (lagu internet penuh/preview),
 * 2. `contentUri` (MediaStore — jalur utama lagu perangkat sejak M3),
 * 3. `path` (cadangan; hanya dipakai bila tidak ada dua di atas).
 *
 * Metadata dipakai notifikasi, lock screen, dan Android Auto/headset. Semua field wajib
 * (judul, artis, album) SELALU diisi — tidak ada lagi nama file mentah atau
 * "Artis tidak diketahui" pada notifikasi bila datanya sebenarnya ada.
 *
 * `mediaId` = id stabil trek (`MusicTrack.id`). `MusicPlayer` memakai id ini untuk
 * mencocokkan indeks antrean saat lagu berpindah dari notifikasi/lock screen/headset.
 */
object MusicMediaItems {

    /** Label cadangan bila artis tidak diketahui — sama dengan pemindaian MediaStore. */
    const val UNKNOWN_ARTIST = "Artis tidak diketahui"

    /** Label cadangan album bila metadata album tidak ada. */
    const val UNKNOWN_ALBUM = "Novera"

    fun of(track: MusicTrack): MediaItem? {
        val uri = when {
            !track.streamUrl.isNullOrBlank() -> Uri.parse(track.streamUrl)
            !track.contentUri.isNullOrBlank() -> Uri.parse(track.contentUri)
            !track.path.isNullOrBlank() -> Uri.fromFile(java.io.File(track.path))
            else -> return null
        }
        val meta = metadataOf(track)
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(meta)
            .build()
    }

    /** Metadata notifikasi/lock screen: judul, artis, album, dan sampul (bila ada). */
    fun metadataOf(track: MusicTrack): MediaMetadata {
        val artist = (track.netArtist ?: MusicMockData.artist(track.artistId)?.name)
            .orEmpty()
            .trim()
            .ifBlank { UNKNOWN_ARTIST }
        val album = (track.netAlbum ?: MusicMockData.album(track.albumId)?.name)
            .orEmpty()
            .trim()
            .ifBlank { UNKNOWN_ALBUM }
        return MediaMetadata.Builder()
            .setTitle(track.title.ifBlank { "Tanpa judul" })
            .setArtist(artist)
            .setAlbumTitle(album)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .apply {
                // Sampul internet: JPEG/PNG dari provider (di-cache MusicNet).
                if (!track.netArtUrl.isNullOrBlank()) setArtworkUri(Uri.parse(track.netArtUrl))
            }
            .build()
    }

    /** Hanya lagu yang benar-benar punya sumber audio. */
    fun of(tracks: List<MusicTrack>): List<MediaItem> = tracks.mapNotNull { of(it) }

    /** `mediaId` untuk setiap trek dalam urutan yang sama (kosong = dilewati). */
    fun mediaIdsOf(tracks: List<MusicTrack>): List<String> =
        tracks.filter { of(it) != null }.map { it.id }
}
