package com.novera.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.novera.app.data.db.entity.MusicQueueItemEntity
import com.novera.app.data.repository.MusicQueueSnapshot
import com.novera.app.data.repository.MusicTrackKeys
import com.novera.app.data.repository.MusicTrackSnapshot
import com.novera.app.data.repository.MusicUserDataRepository
import com.novera.app.data.repository.RoomMusicUserDataRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/** Room in-memory test untuk playlist, favorit, recent, dan antrean Music. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicUserDataRepositoryTest {

    private lateinit var db: NoveraDatabase
    private lateinit var repo: MusicUserDataRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NoveraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomMusicUserDataRepository(db, Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun playlist_addOrderReplaceAndCascadeDelete() = runBlocking {
        val playlist = repo.createPlaylist("Fokus Pagi")
        assertEquals(playlist.id, UUID.fromString(playlist.id).toString())

        repo.addTrack(playlist.id, "media:1")
        repo.addTrack(playlist.id, "media:2")
        repo.addTrack(playlist.id, "media:3")
        assertEquals(
            listOf("media:1", "media:2", "media:3"),
            repo.observePlaylistTracks(playlist.id).first().map { it.trackKey }
        )

        repo.replacePlaylistTracks(
            playlist.id,
            listOf("media:2", "media:2", " media:3 ", "", "media:1")
        )
        assertEquals(
            listOf("media:2", "media:3", "media:1"),
            repo.observePlaylistTracks(playlist.id).first().map { it.trackKey }
        )

        repo.deletePlaylist(playlist.id)
        assertNull(db.musicDao().getPlaylist(playlist.id))
        assertTrue(db.musicDao().getPlaylistTracks(playlist.id).isEmpty())
    }

    @Test
    fun favorites_toggleAndPersistSnapshot() = runBlocking {
        val track = MusicTrackSnapshot(
            trackKey = MusicTrackKeys.media("42"),
            title = "Midnight Pages",
            artist = "Aria Nocturne",
            durationSec = 192
        )
        repo.setFavorite(track, true)
        assertTrue(repo.isFavorite(track.trackKey))
        val favorites = repo.favorites.first()
        assertEquals(1, favorites.size)
        assertEquals("Midnight Pages", favorites.first().title)

        repo.setFavorite(track, false)
        assertFalse(repo.isFavorite(track.trackKey))
        assertTrue(repo.favorites.first().isEmpty())
    }

    @Test
    fun recent_ordersByPlayedAtAndCountsPlays() = runBlocking {
        val a = MusicTrackSnapshot(MusicTrackKeys.media("a"), "A")
        val b = MusicTrackSnapshot(MusicTrackKeys.media("b"), "B")
        repo.recordRecent(a, 100L)
        repo.recordRecent(b, 200L)
        repo.recordRecent(a, 300L)

        val recent = repo.observeRecent(10).first()
        assertEquals(listOf("media:a", "media:b"), recent.map { it.trackKey })
        assertEquals(2, recent.first { it.trackKey == "media:a" }.playCount)
    }

    @Test
    fun queue_savesNormalizedSnapshotAndClears() = runBlocking {
        val items = listOf(
            MusicQueueItemEntity(
                position = 99,
                trackKey = "media:1",
                title = "Satu"
            ),
            MusicQueueItemEntity(
                position = 42,
                trackKey = "net:audius:2",
                title = "Dua",
                source = "net",
                streamUrl = "https://example.test/2"
            )
        )
        repo.saveQueue(
            MusicQueueSnapshot(
                currentIndex = 9,
                positionMs = -50L,
                shuffle = true,
                repeatMode = 9,
                items = items
            )
        )

        val saved = repo.observeQueue().first()
        assertNotNull(saved)
        assertEquals(1, saved!!.currentIndex)
        assertEquals(0L, saved.positionMs)
        assertEquals(2, saved.repeatMode)
        assertTrue(saved.shuffle)
        assertEquals(listOf(0, 1), saved.items.map { it.position })
        assertEquals("media:1", saved.items[0].trackKey)

        repo.clearQueue()
        assertNull(repo.observeQueue().first())
    }
}
