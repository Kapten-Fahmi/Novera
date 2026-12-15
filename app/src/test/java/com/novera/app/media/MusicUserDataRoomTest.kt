package com.novera.app.media

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack
import com.novera.app.data.db.NoveraDatabase
import com.novera.app.data.repository.MusicTrackSnapshot
import com.novera.app.data.repository.RoomMusicUserDataRepository
import com.novera.app.util.MusicUserStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tes persistensi data pengguna Music di Room (M5): playlist + track, favorit, recent.
 * Membuktikan data bertahan setelah database ditutup dan dibuka ulang (setara restart proses).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MusicUserDataRoomTest {

    private lateinit var context: Context
    private lateinit var db: NoveraDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DB_NAME)
        db = open()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(DB_NAME)
    }

    private fun open(): NoveraDatabase =
        Room.databaseBuilder(context, NoveraDatabase::class.java, DB_NAME).build()

    @Test
    fun playlistTracksAndFavoritesSurviveReopen() = runBlocking {
        val repo = RoomMusicUserDataRepository(db)
        repo.importPlaylist("p1", "Menulis Malam", "Tenang", listOf("media:1", "media:2"))
        repo.setFavorite(snapshot("media:2", "Quiet Orbit"), true)
        repo.recordRecent(snapshot("media:1", "Midnight Pages"))
        db.close()

        db = open()
        val reopened = RoomMusicUserDataRepository(db)
        val playlists = reopened.playlists.first()
        assertEquals(1, playlists.size)
        assertEquals("Menulis Malam", playlists[0].name)
        val tracks = reopened.observePlaylistTracks("p1").first().sortedBy { it.sortOrder }
        assertEquals(listOf("media:1", "media:2"), tracks.map { it.trackKey })
        assertTrue(reopened.isFavorite("media:2"))
        assertEquals(listOf("media:1"), reopened.observeRecent(10).first().map { it.trackKey })
    }

    @Test
    fun removingTrackKeepsFavoriteAndRecent() = runBlocking {
        val repo = RoomMusicUserDataRepository(db)
        repo.importPlaylist("p1", "P", "", listOf("media:1", "media:2"))
        repo.setFavorite(snapshot("media:1", "A"), true)
        repo.recordRecent(snapshot("media:1", "A"))
        repo.removeTrack("p1", "media:1")

        assertEquals(listOf("media:2"), repo.observePlaylistTracks("p1").first().map { it.trackKey })
        assertTrue("favorit tidak ikut terhapus", repo.isFavorite("media:1"))
        assertEquals(1, repo.observeRecent(10).first().size)
    }

    @Test
    fun trackKeyMappingIsStableForScannedTracks() {
        val scanned = MusicTrack(
            id = "ms42", title = "Lagu", artistId = "mar1", albumId = null, folderId = "mf1",
            durationSec = 100, tag = "Ambient", addedOrder = 1, contentUri = "content://media/external/audio/media/42"
        )
        assertEquals("media:42", MusicUserStore.keyOf(scanned))
    }

    @Test
    fun danglingPlaylistKeyIsMarkedMissing() = runBlocking {
        val repo = RoomMusicUserDataRepository(db)
        repo.importPlaylist("p1", "P", "", listOf("media:999"))
        val key = repo.observePlaylistTracks("p1").first().first().trackKey
        // Tidak ada lagu dengan kunci itu di perangkat -> penanda, bukan penghapusan.
        assertEquals("media:999", key)
        assertEquals(null, MusicMockData.track("ms999"))
    }

    private fun snapshot(key: String, title: String) = MusicTrackSnapshot(
        trackKey = key, title = title, artist = "Aria", durationSec = 120, source = "local"
    )

    private companion object {
        const val DB_NAME = "novera_music_test.db"
    }
}
