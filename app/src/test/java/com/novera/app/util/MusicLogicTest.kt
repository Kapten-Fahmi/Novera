package com.novera.app.util

import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicMockData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes JVM murni untuk logika Music (dijalankan CI bersama ExtTest & LibraryLogicTest). */
class MusicLogicTest {

    private fun t(id: String, title: String, artist: String = "mar1", album: String? = "mal1",
                  dur: Int = 100, fav: Boolean = false, added: Int = 1) =
        com.novera.app.data.MusicTrack(id, title, artist, album, "mf1", dur, "Ambient", added, fav)

    // ---------- durasi ----------
    @Test fun durationLabel_formatsMinutesSeconds() {
        assertEquals("0:00", MusicLogic.durationLabel(0))
        assertEquals("1:05", MusicLogic.durationLabel(65))
        assertEquals("12:00", MusicLogic.durationLabel(720))
        assertEquals("0:00", MusicLogic.durationLabel(-7)) // tidak ada waktu negatif
    }

    @Test fun timerLabel_usesMinutesAndSeconds() {
        assertEquals("45 dtk", MusicLogic.timerLabel(45))
        assertEquals("3 mnt 20 dtk", MusicLogic.timerLabel(200))
    }

    // ---------- keadaan hub ----------
    @Test fun hubState_prioritizesPermissionGate() {
        assertEquals(MusicLogic.HubState.PERMISSION_GATE,
            MusicLogic.hubState(MusicFlags.Permission.NOT_REQUESTED, MusicFlags.Scan.IDLE, 10, false))
        assertEquals(MusicLogic.HubState.PERMISSION_GATE,
            MusicLogic.hubState(MusicFlags.Permission.DENIED, MusicFlags.Scan.DONE, 10, false))
    }

    @Test fun hubState_priorityOrder() {
        assertEquals(MusicLogic.HubState.SCAN_FAILED,
            MusicLogic.hubState(MusicFlags.Permission.GRANTED, MusicFlags.Scan.DONE, 10, true))
        assertEquals(MusicLogic.HubState.SCANNING,
            MusicLogic.hubState(MusicFlags.Permission.GRANTED, MusicFlags.Scan.RUNNING, 0, false))
        assertEquals(MusicLogic.HubState.EMPTY_LIBRARY,
            MusicLogic.hubState(MusicFlags.Permission.GRANTED, MusicFlags.Scan.DONE, 0, false))
        assertEquals(MusicLogic.HubState.CONTENT,
            MusicLogic.hubState(MusicFlags.Permission.GRANTED, MusicFlags.Scan.DONE, 5, false))
    }

    // ---------- filter & sort ----------
    @Test fun applyFilter_favorite_and_new() {
        val list = listOf(t("a", "Beta"), t("b", "Alfa", fav = true), t("c", "Gamma", added = 9),
            t("d", "Delta", added = 8))
        assertEquals(listOf("b"), MusicLogic.applyFilter(list, MusicLogic.FILTER_FAVORITE).map { it.id })
        assertEquals(listOf("c", "d"), MusicLogic.applyFilter(list, MusicLogic.FILTER_NEW).map { it.id })
        assertEquals(4, MusicLogic.applyFilter(list, MusicLogic.FILTER_ALL).size)
    }

    @Test fun applySort_byName_andDuration_isStableAndCorrect() {
        val list = listOf(t("a", "delta", dur = 300), t("b", "alfa", dur = 100), t("c", "beta", dur = 200))
        assertEquals(listOf("b", "c", "a"), MusicLogic.applySort(list, MusicLogic.SORT_NAME,
            { MusicMockData.album(it.albumId)?.name ?: "" }, { "" }, { 0 }).map { it.id })
        assertEquals(listOf("b", "c", "a"), MusicLogic.applySort(list, MusicLogic.SORT_DURATION,
            { "" }, { "" }, { 0 }).map { it.id })
    }

    // ---------- preset ----------
    @Test fun applyPreset_filtersByTag() {
        val list = listOf(t("a", "Satu"), t("b", "Dua"))
        val piano = com.novera.app.data.MusicTrack("c", "Tiga", "mar1", "mal1", "mf1", 100, "Piano", 1)
        val mixed = list + piano
        assertEquals(listOf("c"), MusicLogic.applyPreset(mixed, "Piano").map { it.id })
        assertEquals(3, MusicLogic.applyPreset(mixed, "Semua").size)
        assertEquals(3, MusicLogic.applyPreset(mixed, null).size)
    }

    // ---------- pencarian ----------
    @Test fun search_findsAcrossKinds_andRespectsFilter() {
        val res = MusicLogic.search("midnight", MusicMockData.tracks, MusicMockData.albums,
            MusicMockData.artists, MusicMockData.playlists, MusicMockData.folders)
        assertTrue(res.any { it.kind == MusicLogic.ResultKind.TRACK && it.id == "mt1" })
        assertTrue(res.any { it.kind == MusicLogic.ResultKind.ALBUM && it.id == "mal1" })
        val onlyTracks = MusicLogic.search("midnight", MusicMockData.tracks, MusicMockData.albums,
            MusicMockData.artists, MusicMockData.playlists, MusicMockData.folders,
            MusicLogic.ResultKind.TRACK)
        assertTrue(onlyTracks.all { it.kind == MusicLogic.ResultKind.TRACK })
    }

    @Test fun search_emptyQuery_returnsEmpty() {
        assertTrue(MusicLogic.search("  ", MusicMockData.tracks, MusicMockData.albums,
            MusicMockData.artists, MusicMockData.playlists, MusicMockData.folders).isEmpty())
    }

    // ---------- antrean ----------
    @Test fun queueOperations_moveAndRemove() {
        val ids = listOf("a", "b", "c", "d")
        assertEquals(listOf("a", "c", "b", "d"), MusicLogic.queueMoveUp(ids, "c"))
        // moveDown satu posisi: [a,b,c,d] -> moveDown("c") = [a,b,d,c]
        assertEquals(listOf("a", "b", "d", "c"), MusicLogic.queueMoveDown(ids, "c"))
        assertEquals(listOf("a", "c", "d"), MusicLogic.queueRemove(ids, "b"))
        // batas aman
        assertEquals(ids, MusicLogic.queueMoveUp(ids, "a"))
        assertEquals(ids, MusicLogic.queueMoveDown(ids, "d"))
    }

    // ---------- fallback metadata ----------
    @Test fun titleFromFile_stripsExtension() {
        assertEquals("audio_2026_rec", MusicLogic.titleFromFile("audio_2026_rec.mp3"))
        assertEquals("lagu tanpa ekstensi", MusicLogic.titleFromFile("lagu tanpa ekstensi"))
    }

    @Test fun countLabel_isHonest() {
        assertEquals("", MusicLogic.countLabel(0))
        assertEquals("1 lagu", MusicLogic.countLabel(1))
        assertEquals("3 lagu", MusicLogic.countLabel(3))
    }
}
