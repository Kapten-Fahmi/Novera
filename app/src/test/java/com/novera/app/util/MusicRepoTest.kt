package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes JVM murni untuk katalog Repo Sumber (v0.9.11) — tanpa Context:
 * katalog, filter chip, status default, dan opsi kualitas per sumber.
 */
class MusicRepoTest {

    private val catalog = MusicRepo.catalog()

    // ---------- katalog ----------
    @Test fun catalog_uniqueIds_andCompleteMetadata() {
        val ids = catalog.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        catalog.forEach {
            assertTrue(it.name.isNotBlank())
            assertTrue(it.version.startsWith("v"))
            assertTrue(it.desc.length >= 20)
            assertTrue(it.icon != 0)
        }
    }

    @Test fun catalog_fourRealSources_eightComingSoon() {
        val real = catalog.filter { !it.soon }
        assertEquals(listOf(MusicRepo.SRC_AUDIUS, MusicRepo.SRC_ARCHIVE,
            MusicRepo.SRC_APPLE, MusicRepo.SRC_DEEZER).sorted(),
            real.map { it.id }.sorted())
        assertEquals(12, catalog.size)
        assertEquals(8, catalog.count { it.soon })
        // entri "Segera" tidak pernah diklaim bisa mengunduh
        catalog.filter { it.soon }.forEach { assertTrue(MusicRepo.qualityOptionsFor(it.id).isEmpty()) }
    }

    // ---------- status default ----------
    @Test fun defaultInstalled_excludesSoon_includesAllReal() {
        val def = MusicRepo.defaultInstalled(catalog)
        assertEquals(setOf(MusicRepo.SRC_AUDIUS, MusicRepo.SRC_ARCHIVE,
            MusicRepo.SRC_APPLE, MusicRepo.SRC_DEEZER), def)
        // menyimpan id "soon" di prefs tetap tidak sah (disaring di installedIds)
        val polluted = def + "spotify" + "qobuz"
        assertTrue(polluted.intersect(catalog.filter { it.soon }.map { it.id }.toSet()).isNotEmpty())
        // validasi tersedia lewat logika yang sama: simpan-saring
        val valid = polluted.intersect(catalog.filter { !it.soon }.map { it.id }.toSet())
        assertEquals(def, valid)
    }

    // ---------- chip filter ----------
    @Test fun filterByChip_splitsMetadataAndDownload() {
        assertEquals(12, MusicRepo.filterByChip(catalog, 0).size)
        val meta = MusicRepo.filterByChip(catalog, 1)
        val dl = MusicRepo.filterByChip(catalog, 2)
        assertEquals(MusicRepo.KIND_METADATA, meta.first().kind)
        assertTrue(meta.all { it.kind == MusicRepo.KIND_METADATA })
        assertTrue(dl.all { it.kind == MusicRepo.KIND_DOWNLOAD })
        assertEquals(catalog.size, meta.size + dl.size)
    }

    // ---------- kualitas per sumber ----------
    @Test fun qualityOptions_audiusMp320_archiveThreeTiers_previewSourcesEmpty() {
        val aud = MusicRepo.qualityOptionsFor(MusicRepo.SRC_AUDIUS)
        assertEquals(1, aud.size)
        assertEquals("mp3_320", aud[0].id)
        val ia = MusicRepo.qualityOptionsFor(MusicRepo.SRC_ARCHIVE)
        assertEquals(listOf("flac_hires", "flac_lossless", "mp3_vbr"), ia.map { it.id })
        assertTrue(ia[0].label.contains("FLAC"))
        assertTrue(MusicRepo.qualityOptionsFor(MusicRepo.SRC_APPLE).isEmpty())
        assertTrue(MusicRepo.qualityOptionsFor(MusicRepo.SRC_DEEZER).isEmpty())
        assertTrue(MusicRepo.qualityOptionsFor("sumber tak dikenal").isEmpty())
    }

    @Test fun downloadSources_areInstalledDownloadCapable_only() {
        // turunan murni: sumber unduhan = terinstal + punya kualitas (dipakai sheet)
        val real = catalog.filter { !it.soon }
        val capab = real.filter { MusicRepo.qualityOptionsFor(it.id).isNotEmpty() }
        assertEquals(2, capab.size)
        assertTrue(capab.all { it.kind == MusicRepo.KIND_DOWNLOAD })
    }
}
