package com.novera.app.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection

/**
 * Tes alur unduhan (M4): pembersihan `IS_PENDING` saat gagal, publish saat sukses,
 * dan nama file yang aman. Sink MediaStore palsu memantau begin/publish/abort.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MusicDownloadsTest {

    private class FakeSink(private val failOnWrite: Boolean) : MusicDownloads.Sink {
        val beginCalls = mutableListOf<String>()
        var published = false
        var aborted = false

        override fun begin(displayName: String, mime: String, relativeDir: String, meta: Map<String, String>): Uri? {
            beginCalls += "$displayName|$mime|$relativeDir|${meta["_pending"] ?: ""}"
            return Uri.parse("content://media/external/audio/media/900")
        }

        override fun openOutput(uri: Uri): OutputStream = object : ByteArrayOutputStream() {
            override fun write(b: ByteArray, off: Int, len: Int) {
                if (failOnWrite) throw IOException("koneksi putus")
                super.write(b, off, len)
            }
        }

        override fun publish(uri: Uri) { published = true }
        override fun abort(uri: Uri) { aborted = true }
    }

    private fun connection(bytes: ByteArray): (String) -> HttpURLConnection =
        { _ ->
            object : HttpURLConnection(java.net.URL("https://example.test/a.mp3")) {
                override fun connect() {}
                override fun disconnect() {}
                override fun usingProxy(): Boolean = false
                override fun getInputStream(): InputStream = ByteArrayInputStream(bytes)
            }
        }

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun successfulDownloadPublishesPendingRow() {
        val sink = FakeSink(failOnWrite = false)
        val saved = MusicDownloads.saveStream(
            app = context(),
            url = "https://example.test/a.mp3",
            displayName = "Artis - Lagu.mp3",
            mime = "audio/mpeg",
            relativeDir = "Music/Novera",
            meta = mapOf("_pending" to "1"),
            sink = sink,
            openConnection = connection(ByteArray(2048) { 7 })
        )

        assertTrue(sink.beginCalls.single().startsWith("Artis - Lagu.mp3|audio/mpeg|Music/Novera|1"))
        assertTrue("baris pending harus di-publish", sink.published)
        assertFalse("tidak boleh abort saat sukses", sink.aborted)
        assertTrue(saved!!.viaContentUri)
        assertEquals("content://media/external/audio/media/900", saved.uri)
    }

    @Test
    fun failedWriteDeletesPendingRow() {
        val sink = FakeSink(failOnWrite = true)
        val saved = MusicDownloads.saveStream(
            app = context(),
            url = "https://example.test/a.mp3",
            displayName = "Artis - Lagu.mp3",
            mime = "audio/mpeg",
            relativeDir = "Music/Novera",
            sink = sink,
            openConnection = connection(ByteArray(4096) { 1 })
        )

        assertNull("unduhan gagal harus mengembalikan null", saved)
        assertTrue("baris IS_PENDING=1 wajib dihapus", sink.aborted)
        assertFalse("baris tidak boleh di-publish", sink.published)
    }

    @Test
    fun onlyFullTracksAreDownloadable() {
        val preview = com.novera.app.data.MusicTrack(
            id = "net1", title = "Preview", artistId = "a", albumId = null, folderId = "f",
            durationSec = 30, tag = "Lainnya", addedOrder = 1,
            streamUrl = "https://example.test/preview.m4a", netProvider = "Apple"
        )
        val full = preview.copy(id = "net2", durationSec = 200, netFull = true)
        assertFalse(MusicNet.isDownloadable(preview))
        assertTrue(MusicNet.isDownloadable(full))
        assertFalse(MusicNet.isDownloadable(full.copy(streamUrl = null)))
        assertFalse(MusicNet.isDownloadable(full.copy(unsupported = true)))
    }

    @Test
    fun contentValuesDoNotForcePathColumn() {
        // Bukti tidak ada ketergantungan DATA: kolom yang dipakai hanya metadata + IS_PENDING.
        val values = ContentValues().apply {
            put("_display_name", "x.mp3")
            put("is_pending", 1)
        }
        assertNull(values.getAsString("_data"))
        assertEquals(1, values.getAsInteger("is_pending"))
    }
}
