package com.novera.app.media

import androidx.test.core.app.ApplicationProvider
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack
import com.novera.app.util.MusicMediaItems
import com.novera.app.util.MusicSyncLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tes sinkronisasi notifikasi ↔ UI (bug perangkat yang dilaporkan):
 * saat lagu dipindah dari Notifikasi Media / Lock Screen / headset, `MusicPlayer` harus
 * mengikuti lagu aktif di `MediaController`.
 *
 * Yang diuji di sini:
 * 1. `mediaId` setiap `MediaItem` = id stabil trek, urutannya sama dengan antrean.
 * 2. Metadata (`title`, `artist`, `albumTitle`, `artworkUri`) terisi — bukan nama file mentah.
 * 3. Transisi "dari luar" menghasilkan indeks yang benar lewat `mediaId`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MusicNotificationSyncTest {

    private fun localTrack(id: String, title: String, albumId: String? = "mal1") = MusicTrack(
        id = id,
        title = title,
        artistId = "mar1",
        albumId = albumId,
        folderId = "mf1",
        durationSec = 180,
        tag = "Ambient",
        addedOrder = 1,
        contentUri = "content://media/external/audio/media/${id.removePrefix("ms")}"
    )

    private val queue = listOf(
        localTrack("ms1", "Midnight Pages"),
        localTrack("ms2", "Paper Lanterns"),
        localTrack("ms3", "Gentle Static")
    )

    @Test
    fun mediaItemIdsMatchQueueKeysInOrder() {
        MusicMockData.loadDemoData()
        val items = MusicMediaItems.of(queue)
        assertEquals(queue.size, items.size)
        assertEquals(queue.map { it.id }, items.map { it.mediaId })
        assertEquals(queue.map { it.id }, MusicMediaItems.mediaIdsOf(queue))
    }

    @Test
    fun metadataCarriesTitleArtistAndAlbum() {
        MusicMockData.loadDemoData()
        val meta = MusicMediaItems.of(queue[0])!!.mediaMetadata
        assertEquals("Midnight Pages", meta.title.toString())
        assertEquals("Aria Nocturne", meta.artist.toString())
        assertEquals("Midnight Pages (EP)", meta.albumTitle.toString())
    }

    @Test
    fun internetTrackCarriesArtworkUri() {
        MusicMockData.loadDemoData()
        val net = localTrack("net:1", "Stream Song").copy(
            contentUri = null,
            streamUrl = "https://example.test/a.mp3",
            netArtist = "Internet Artist",
            netAlbum = "Internet Album",
            netArtUrl = "https://example.test/art.jpg"
        )
        val item = MusicMediaItems.of(net)!!
        assertEquals("net:1", item.mediaId)
        assertEquals("Internet Artist", item.mediaMetadata.artist.toString())
        assertEquals("Internet Album", item.mediaMetadata.albumTitle.toString())
        assertEquals("https://example.test/art.jpg", item.mediaMetadata.artworkUri.toString())
    }

    @Test
    fun missingMetadataFallsBackToReadableLabels() {
        MusicMockData.loadDemoData()
        val bare = localTrack("ms9", "audio_2026_rec").copy(artistId = "mar0", albumId = null)
        val meta = MusicMediaItems.metadataOf(bare)
        assertEquals("Artis tidak diketahui", meta.artist.toString())
        assertEquals(MusicMediaItems.UNKNOWN_ALBUM, meta.albumTitle.toString())
        assertNull("tanpa sampul internet", meta.artworkUri)
    }

    @Test
    fun externalTransitionFromNotificationResolvesCorrectIndex() {
        MusicMockData.loadDemoData()
        val ids = MusicMediaItems.of(queue).map { it.mediaId }
        // ExoPlayer memutar item ke-3 karena tombol Next di notifikasi ditekan.
        val r = MusicSyncLogic.resolve(
            queueIds = ids,
            currentIndex = 0,
            activeMediaId = ids[2],
            sessionIsPlaying = false,
            playWhenReady = true
        )
        assertEquals(2, r.index)
        assertEquals(0, r.positionSec)
        assertTrue(r.trackChanged)
        assertEquals("Gentle Static", queue[r.index].title)
    }
}
