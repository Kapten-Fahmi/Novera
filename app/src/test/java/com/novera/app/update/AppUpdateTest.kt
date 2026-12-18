package com.novera.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tes JVM logika pembaruan otomatis: pemilihan rilis penuh, pencarian aset APK,
 * parsing tag versi, perbandingan versi, dan format MB.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateTest {

    // ===== latestFullRelease: prarilis & draf diabaikan =====

    @Test
    fun latestFull_releasePenuhDiambil_prarilisDilewati() {
        val body = """
            [
              {"tag_name":"v0.9.5","draft":false,"prerelease":true,
               "assets":[{"name":"novera_splash.mp4","size":1}]},
              {"tag_name":"v0.9.6","draft":false,"prerelease":false,
               "assets":[{"name":"Novera-v0.9.6.apk","size":15765041,
                          "browser_download_url":"https://example.com/Novera-v0.9.6.apk"}]}
            ]
        """.trimIndent()
        val r = AppUpdate.latestFullRelease(body)
        assertEquals("v0.9.6", r?.optString("tag_name"))
    }

    @Test
    fun latestFull_hanyaDrafDanPrarilis_mengembalikanNull() {
        val body = """
            [
              {"tag_name":"v0.9.5","draft":false,"prerelease":true,"assets":[]},
              {"tag_name":"v0.9.7","draft":true,"prerelease":false,"assets":[]}
            ]
        """.trimIndent()
        assertNull(AppUpdate.latestFullRelease(body))
    }

    @Test
    fun latestFull_rilisTerlamaTetapDiambilBilaSatunyaSah() {
        val body = """
            [
              {"tag_name":"v0.9.5","draft":false,"prerelease":true,"assets":[]},
              {"tag_name":"v0.9.1","draft":false,"prerelease":true,"assets":[]}
            ]
        """.trimIndent()
        assertNull(AppUpdate.latestFullRelease(body))
    }

    // ===== firstApkAsset =====

    @Test
    fun firstApk_asetApkDitemukan() {
        val rel = org.json.JSONObject(
            """{"assets":[
                 {"name":"novera_splash.mp4"},
                 {"name":"Novera-v0.9.6.apk","browser_download_url":"https://x/y.apk"}]}"""
        )
        val a = AppUpdate.firstApkAsset(rel)
        assertEquals("Novera-v0.9.6.apk", a?.optString("name"))
    }

    @Test
    fun firstApk_tanpaAsetApk_mengembalikanNull() {
        val rel = org.json.JSONObject("""{"assets":[{"name":"catatan.txt"}]}""")
        assertNull(AppUpdate.firstApkAsset(rel))
        assertNull(AppUpdate.firstApkAsset(org.json.JSONObject("""{"assets":[]}""")))
    }

    // ===== parseTag & isNewer =====

    @Test
    fun parseTag_prefiksVDilepas() {
        assertEquals("0.9.6", AppUpdate.parseTag("v0.9.6"))
        assertEquals("0.9.6", AppUpdate.parseTag("V0.9.6"))
        assertEquals("0.9.6", AppUpdate.parseTag(" 0.9.6 "))
        assertEquals("1.0", AppUpdate.parseTag("1.0"))
    }

    @Test
    fun isNewer_kombinasiVersi() {
        assertTrue(AppUpdate.isNewer("0.9.6", "0.9.5"))
        assertTrue(AppUpdate.isNewer("v1.0", "0.9.9"))
        assertTrue(AppUpdate.isNewer("0.9.10", "0.9.9"))
        assertFalse(AppUpdate.isNewer("1.0.0", "1.0"))  // setara secara semantik
        assertFalse(AppUpdate.isNewer("0.9.5", "0.9.6"))
        assertFalse(AppUpdate.isNewer("0.9.6", "0.9.6"))
        assertFalse(AppUpdate.isNewer("0.8", "0.9"))
    }

    // ===== formatMb =====

    @Test
    fun formatMb_tampilanProgres() {
        assertEquals("45.8 / 89.9 MB", UpdateDownloader.formatMb(48052838L, 94279680L))
        assertEquals("0.0 / 0.0 MB", UpdateDownloader.formatMb(0L, 0L))
    }
}
