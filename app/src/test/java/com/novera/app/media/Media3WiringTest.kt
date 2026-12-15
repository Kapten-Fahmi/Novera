package com.novera.app.media

import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack
import com.novera.app.util.MusicMediaItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tes wiring Media3 (M6): mapping MediaItem + service membuat MediaSession dengan ExoPlayer.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Media3WiringTest {

    private fun track(
        id: String = "ms1",
        contentUri: String? = "content://media/external/audio/media/1",
        path: String? = null,
        stream: String? = null
    ) = MusicTrack(
        id = id, title = "Midnight Pages", artistId = "mar1", albumId = "mal1", folderId = "mf1",
        durationSec = 192, tag = "Ambient", addedOrder = 1,
        contentUri = contentUri, path = path, streamUrl = stream, netArtUrl = null
    )

    @Test
    fun contentUriIsPreferredAndMetadataIsFilled() {
        val item = MusicMediaItems.of(track())
        assertNotNull(item)
        assertEquals("ms1", item!!.mediaId)
        assertEquals("content://media/external/audio/media/1", item.localConfiguration?.uri.toString())
        assertEquals("Midnight Pages", item.mediaMetadata.title.toString())
        assertEquals("Aria Nocturne", item.mediaMetadata.artist.toString())
    }

    @Test
    fun streamUrlWinsOverLocalSource() {
        val item = MusicMediaItems.of(track(stream = "https://example.test/a.mp3"))
        assertEquals("https://example.test/a.mp3", item!!.localConfiguration?.uri.toString())
    }

    @Test
    fun trackWithoutAnySourceIsSkipped() {
        assertNull(MusicMediaItems.of(track(contentUri = null)))
        assertEquals(0, MusicMediaItems.of(listOf(track(contentUri = null))).size)
    }

    @Test
    fun serviceCreatesMediaSessionWithExoPlayer() {
        // Service tidak boleh exported; kontrol lewat MediaController (diuji di perangkat).
        val controller = Robolectric.buildService(NoveraMediaService::class.java)
        val service = controller.create().get()
        val f = NoveraMediaService::class.java.getDeclaredField("session")
        f.isAccessible = true
        val session = f.get(service) as MediaSession?
        assertNotNull("MediaSession harus dibuat saat onCreate", session)
        assertNotNull("ExoPlayer harus terpasang di sesi", session!!.player)
        assertTrue("engine harus ExoPlayer", session.player is androidx.media3.exoplayer.ExoPlayer)
        controller.destroy()
    }

    @Test
    fun demoLibraryTracksMapToMediaItems() {
        MusicMockData.loadDemoData()
        val mapped = MusicMediaItems.of(MusicMockData.tracks)
        // Data demo tidak punya file/URI: tidak ada MediaItem palsu.
        assertEquals(0, mapped.size)
    }
}
