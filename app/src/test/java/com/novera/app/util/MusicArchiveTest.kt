package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Tes untuk provider Internet Archive (v0.9.11): query, durasi, normalisasi format,
 * pemilihan berkas per tier kualitas, URL unduh, sanitasi, dan parsing metadata.
 * Dijalankan dengan Robolectric (org.json nyata + Looper) — pola sama dengan
 * MusicDownloadsTest; fungsi murninya juga lolos di JVM polos.
 */
@RunWith(RobolectricTestRunner::class)
class MusicArchiveTest {

    private fun f(name: String, format: String, len: Int? = null) =
        MusicArchive.IaFile(name, format, len)

    // ---------- query ----------
    @Test fun buildQuery_withAndWithoutArtist() {
        assertEquals("title:(\"Kak dela\") AND creator:(\"Shluzov\") AND mediatype:audio",
            MusicArchive.buildQuery("Kak dela", "Shluzov"))
        assertEquals("title:(\"Kak dela\") AND mediatype:audio",
            MusicArchive.buildQuery("Kak dela", null))
        assertEquals("title:(\"Kak dela\") AND mediatype:audio",
            MusicArchive.buildQuery("Kak dela", "   "))
        // tanda kutip dibuang agar query tidak bisa dipalsukan
        assertEquals("title:(\"ab\") AND mediatype:audio",
            MusicArchive.buildQuery("a\"b", null))
    }

    // ---------- durasi ----------
    @Test fun parseLength_secondsAndColonForms() {
        assertEquals(213, MusicArchive.parseLength("213.49"))
        assertEquals(213, MusicArchive.parseLength("213"))
        assertEquals(213, MusicArchive.parseLength("3:33"))
        assertEquals(3723, MusicArchive.parseLength("1:02:03"))
        assertNull(MusicArchive.parseLength(null))
        assertNull(MusicArchive.parseLength(""))
        assertNull(MusicArchive.parseLength("bukan angka"))
    }

    // ---------- format ----------
    @Test fun normalizeFormat_mapsIaFormatsToTiers() {
        assertEquals("flac_hires", MusicArchive.normalizeFormat("24bit Flac", "x.flac"))
        assertEquals("flac_hires", MusicArchive.normalizeFormat("Flac Hi-Res", "x.flac"))
        assertEquals("flac_lossless", MusicArchive.normalizeFormat("Flac", "song.flac"))
        assertEquals("mp3", MusicArchive.normalizeFormat("VBR MP3", "song.mp3"))
        assertEquals("mp3", MusicArchive.normalizeFormat("unknown", "song.mp3"))  // ekstensi menolong
        assertEquals("ogg", MusicArchive.normalizeFormat("Ogg Vorbis", "song.ogg"))
        assertNull(MusicArchive.normalizeFormat("JPEG", "cover.jpg"))
        assertNull(MusicArchive.normalizeFormat("Text", "info.txt"))
    }

    @Test fun formatLabel_humanNames() {
        assertEquals("FLAC Hi-Res 24-bit", MusicArchive.formatLabel("24bit Flac"))
        assertEquals("FLAC Lossless", MusicArchive.formatLabel("Flac"))
        assertEquals("MP3", MusicArchive.formatLabel("VBR MP3"))
        assertEquals("Ogg Vorbis", MusicArchive.formatLabel("Ogg Vorbis"))
    }

    // ---------- pemilihan berkas per tier ----------
    @Test fun pickFile_exactTierPreferred_thenFallbackChain() {
        val hires = f("a_24bit.flac", "24bit Flac", 200)
        val lossless = f("a.flac", "Flac", 200)
        val mp3 = f("a.mp3", "VBR MP3", 200)
        val files = listOf(hires, lossless, mp3)
        assertEquals(hires, MusicArchive.pickFile(files, "flac_hires"))
        assertEquals(lossless, MusicArchive.pickFile(files, "flac_lossless"))
        assertEquals(mp3, MusicArchive.pickFile(files, "mp3_vbr"))
        // tier minta Hi-Res tapi hanya MP3 tersedia → fallback turun, bukan gagal
        assertEquals(mp3, MusicArchive.pickFile(listOf(mp3), "flac_hires"))
        // tier MP3 tapi hanya FLAC → naik ke lossless (kualitas terdekat yang ada)
        assertEquals(lossless, MusicArchive.pickFile(listOf(hires, lossless), "mp3_vbr"))
        assertNull(MusicArchive.pickFile(listOf(f("c.jpg", "JPEG")), "mp3_vbr"))
    }

    @Test fun pickFile_ignoresDurationUnknownFormats() {
        val ogg = f("a.ogg", "Ogg Vorbis", 200)
        val mp3 = f("a.mp3", "VBR MP3", 200)
        assertEquals(mp3, MusicArchive.pickFile(listOf(ogg, mp3), "mp3_vbr"))
        assertEquals(ogg, MusicArchive.pickFile(listOf(ogg), "mp3_vbr"))  // jalan terakhir
    }

    // ---------- URL ----------
    @Test fun encodePathSegment_spacesNotPlus() {
        assertEquals("My%20Song", MusicArchive.encodePathSegment("My Song"))
        assertEquals("Live%20%281970%29", MusicArchive.encodePathSegment("Live (1970)"))
        assertFalse(MusicArchive.encodePathSegment("a b").contains("+"))
        assertEquals("https://archive.org/download/gd73/gd73%20song.flac",
            MusicArchive.fileUrl("gd73", "gd73 song.flac"))
    }

    // ---------- sanitasi nama berkas ----------
    @Test fun sanitize_stripsIllegalChars_andCapsLength() {
        assertEquals("A_B_C - C", MusicArchive.sanitize("A/B\\C - C"))
        assertEquals("Artis - Judul", MusicArchive.sanitize("  Artis   - Judul "))
        val long = MusicArchive.sanitize("x".repeat(120))
        assertEquals(80, long.length)
    }

    // ---------- kecocokan durasi ----------
    @Test fun durationClose_tolerantOnlyWhenReliable() {
        // durasi sumber pendek (preview 30 dtk) → jangan paksa cocok
        assertTrue(MusicArchive.durationClose(30, 245))
        assertTrue(MusicArchive.durationClose(200, 210))
        assertTrue(MusicArchive.durationClose(200, null))
        assertFalse(MusicArchive.durationClose(200, 60))   // jauh lebih pendek
        assertFalse(MusicArchive.durationClose(200, 400))  // jauh lebih panjang
    }

    // ---------- parsing metadata item ----------
    @Test fun parseItemFiles_keepsAudioOnly() {
        val json = org.json.JSONObject(
            """{"metadata":{"title":"Live Set","creator":"Netlabel Band"},
                "files":[
                  {"name":"disc1/a.flac","format":"Flac","length":"245.5"},
                  {"name":"disc1/a.mp3","format":"VBR MP3","length":"245.50"},
                  {"name":"cover.jpg","format":"JPEG"},
                  {"name":"meta.xml","format":"Metadata"}
                ]}"""
        )
        val item = MusicArchiveTestBridge.parse(json)
        assertTrue(item != null)
        item!!
        assertEquals("Live Set", item.title)
        assertEquals("Netlabel Band", item.creator)
        assertEquals(2, item.files.size)
        assertEquals("https://archive.org/services/img/testid", item.artUrl)
        assertEquals(245, item.bestDurationSec)
        assertTrue(MusicArchive.durationClose(240, item.bestDurationSec))
    }

    @Test fun parseItemFiles_titleCanComeAsArray() {
        val json = org.json.JSONObject(
            """{"metadata":{"title":["Judul Pertama","Judul Kedua"],"creator":["Artis A"]},
                "files":[{"name":"a.mp3","format":"VBR MP3","length":"180"}]}"""
        )
        val item = MusicArchiveTestBridge.parse(json)
        assertEquals("Judul Pertama", item!!.title)
        assertEquals("Artis A", item.creator)
    }
}

/** Jembatan ke fungsi privat parseItemFiles — refleksi ke singleton (satu titik saja). */
private object MusicArchiveTestBridge {
    fun parse(json: org.json.JSONObject): MusicArchive.IaItem? {
        val inst = MusicArchive::class.java.getDeclaredField("INSTANCE").get(null)
        val m = MusicArchive::class.java.getDeclaredMethod(
            "parseItemFiles", String::class.java, org.json.JSONObject::class.java)
        m.isAccessible = true
        return m.invoke(inst, "testid", json) as MusicArchive.IaItem?
    }
}
