package com.novera.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

/** DataStore Preferences test (JVM/Robolectric): nilai bertahan di file dan divalidasi. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicSettingsRepositoryTest {

    private lateinit var scope: CoroutineScope
    private lateinit var file: File
    private lateinit var store: DataStore<Preferences>
    private lateinit var repo: MusicSettingsRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        file = File(context.cacheDir, "music_settings_test_${UUID.randomUUID()}.preferences_pb")
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        repo = MusicSettingsRepository(store)
    }

    @After
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    @Test
    fun defaults_areStableOnFreshStore() = runBlocking {
        val settings = repo.settings.first()
        assertTrue(settings.resume)
        assertFalse(settings.autoplay)
        assertEquals(0, settings.repeatMode)
        assertEquals(25, settings.writingSessionMinutes)
        assertTrue(settings.excludedFolders.isEmpty())
    }

    @Test
    fun valuesPersistToFileAndAreReadByNewRepositoryInstance() = runBlocking {
        repo.setDynamicBar(true)
        repo.setRepeatMode(2)
        repo.setWritingSessionMinutes(45)
        repo.setExcludedFolders(setOf(" Music/Private ", "Download"))
        repo.setLastWritingTrackId("media:7")

        val firstRead = repo.settings.first()
        assertEquals(true, firstRead.dynamicBar)
        assertEquals(2, firstRead.repeatMode)
        assertEquals(45, firstRead.writingSessionMinutes)
        assertEquals(setOf("Music/Private", "Download"), firstRead.excludedFolders)
        assertEquals("media:7", firstRead.lastWritingTrackId)

        // Instance repository baru, file DataStore yang sama: membuktikan sumbernya persisten.
        val secondRead = MusicSettingsRepository(store).settings.first()
        assertEquals(firstRead, secondRead)
        assertTrue(file.exists())
        assertTrue(file.length() > 0)
    }

    @Test
    fun invalidValuesAreClampedBeforeWrite() = runBlocking {
        repo.setRepeatMode(-99)
        repo.setWritingSessionMinutes(0)
        repo.setExcludedFolders(setOf("  ", ""))

        val settings = repo.settings.first()
        assertEquals(0, settings.repeatMode)
        assertEquals(1, settings.writingSessionMinutes)
        assertTrue(settings.excludedFolders.isEmpty())

        repo.setRepeatMode(99)
        repo.setWritingSessionMinutes(9_999)
        assertEquals(2, repo.settings.first().repeatMode)
        assertEquals(240, repo.settings.first().writingSessionMinutes)
    }
}
