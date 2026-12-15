package com.novera.app.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSettingsTest {

    @Test fun defaults_matchPrototypeBehavior() {
        val settings = MusicSettings()
        assertTrue(settings.resume)
        assertEquals(false, settings.autoplay)
        assertEquals(false, settings.shuffleDefault)
        assertEquals(0, settings.repeatMode)
        assertTrue(settings.rememberQueue)
        assertEquals(false, settings.stopOnExit)
        assertTrue(settings.mediaNotification)
        assertTrue(settings.lockScreen)
        assertTrue(settings.headset)
        assertTrue(settings.restoreWriting)
        assertEquals(false, settings.stopMusicOnSessionEnd)
        assertEquals(false, settings.dynamicBar)
        assertEquals(25, settings.writingSessionMinutes)
        assertTrue(settings.excludedFolders.isEmpty())
    }

    @Test fun normalized_clampsRepeatModeAndSessionMinutes() {
        assertEquals(0, MusicSettings(repeatMode = -8).normalized().repeatMode)
        assertEquals(2, MusicSettings(repeatMode = 99).normalized().repeatMode)
        assertEquals(1, MusicSettings(repeatMode = 1).normalized().repeatMode)

        assertEquals(1, MusicSettings(writingSessionMinutes = 0).normalized().writingSessionMinutes)
        assertEquals(240, MusicSettings(writingSessionMinutes = 9_999).normalized().writingSessionMinutes)
        assertEquals(30, MusicSettings(writingSessionMinutes = 30).normalized().writingSessionMinutes)
    }

    @Test fun normalized_cleansExcludedFoldersAndIds() {
        val settings = MusicSettings(
            excludedFolders = setOf(" Music/Private ", "", "   ", "Download"),
            lastWritingTrackId = "  ",
            lastWritingPlaylistId = " mpl1 ",
            defaultWritingPlaylistId = null
        ).normalized()

        assertEquals(setOf("Music/Private", "Download"), settings.excludedFolders)
        assertNull(settings.lastWritingTrackId)
        assertEquals("mpl1", settings.lastWritingPlaylistId)
        assertNull(settings.defaultWritingPlaylistId)
    }
}
