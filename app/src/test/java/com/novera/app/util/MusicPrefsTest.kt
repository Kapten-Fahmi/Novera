package com.novera.app.util

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.novera.app.data.MusicMockData
import com.novera.app.data.prefs.MusicSettings
import com.novera.app.data.prefs.MusicSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Tes wiring Music Settings (M3): toggle UI menyentuh `MusicMockData.pref*`,
 * nilainya masuk DataStore, dan terbaca lagi setelah sumber dibuka ulang.
 */
class MusicPrefsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun repository(file: File): MusicSettingsRepository =
        MusicSettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file })

    @Test
    fun uiToggleIsPersistedAndReadBack() = runBlocking {
        val file = File(tmp.root, "music.preferences_pb")
        val repo = repository(file)
        MusicPrefs.bindForTest(repo, MusicSettings())

        assertFalse(MusicMockData.prefAutoplay)
        MusicMockData.prefAutoplay = true
        MusicMockData.prefRepeatIdx = 2
        MusicMockData.addExcludedFolder("Music/Ambience")

        assertTrue("cache langsung berubah", MusicMockData.prefAutoplay)

        // Tulis ke DataStore berjalan async: tunggu sampai semua nilai terlihat.
        var stored = repo.settings.first()
        repeat(60) {
            stored = repo.settings.first()
            if (stored.autoplay && stored.repeatMode == 2 &&
                stored.excludedFolders.contains("Music/Ambience")
            ) return@repeat
            delay(50)
        }
        assertTrue("nilai harus sampai ke DataStore", stored.autoplay)
        assertEquals(2, stored.repeatMode)
        assertTrue(stored.excludedFolders.contains("Music/Ambience"))
        assertTrue("file DataStore terisi", file.length() > 0)
    }

    @Test
    fun writingSessionMinutesComesFromDataStore() = runBlocking {
        val repo = repository(File(tmp.root, "music2.preferences_pb"))
        MusicPrefs.bindForTest(repo, MusicSettings(writingSessionMinutes = 45))

        assertEquals(45, MusicMockData.prefWritingSessionMin)
        assertEquals(45, MusicPrefs.current.writingSessionMinutes)
    }

    @Test
    fun defaultsMatchProductDecision() {
        MusicPrefs.bindForTest(MusicSettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "music3.preferences_pb") }
        ), MusicSettings())

        assertTrue(MusicMockData.prefResume)
        assertFalse(MusicMockData.prefAutoplay)
        assertTrue(MusicMockData.prefRememberQueue)
        assertFalse(MusicMockData.prefStopOnExit)
        assertEquals(25, MusicMockData.prefWritingSessionMin)
    }
}
