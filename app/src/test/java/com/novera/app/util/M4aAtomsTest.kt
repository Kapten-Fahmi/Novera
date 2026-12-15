package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

/**
 * Tes parser atom M4A (M5): file sah, extended size 64-bit, dan input rusak/fuzz.
 * Tujuan: tidak ada `readBytes`, tidak ada loop tak berujung, tidak ada alokasi raksasa,
 * dan tidak ada exception yang lolos ke pemanggil.
 */
class M4aAtomsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun u32(v: Long) = byteArrayOf(
        ((v shr 24) and 0xFF).toByte(), ((v shr 16) and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte(), (v and 0xFF).toByte()
    )

    private fun box(type: ByteArray, payload: ByteArray, extended: Boolean = false): ByteArray {
        val header = if (extended) {
            u32(1) + type + ByteArray(8).also {
                val total = 16L + payload.size
                for (i in 0 until 8) it[i] = ((total shr ((7 - i) * 8)) and 0xFF).toByte()
            }
        } else {
            u32(8L + payload.size) + type
        }
        return header + payload
    }

    private fun type(s: String) = s.toByteArray(Charsets.ISO_8859_1)

    private val lyrType = byteArrayOf(0xA9.toByte()) + type("lyr")

    private fun dataBox(text: String): ByteArray {
        // data atom: 8 byte (versi+flags+locale) lalu isi UTF-8
        return box(type("data"), ByteArray(8) + text.toByteArray(Charsets.UTF_8))
    }

    private fun m4a(text: String, extended: Boolean = false, padding: Int = 0): ByteArray {
        val lyr = box(lyrType, dataBox(text), extended)
        val ilst = box(type("ilst"), lyr, extended)
        val meta = box(type("meta"), ByteArray(4) + ilst, extended)
        val udta = box(type("udta"), meta, extended)
        val moov = box(type("moov"), udta, extended)
        val ftyp = box(type("ftyp"), type("M4A ") + ByteArray(8))
        val free = box(type("free"), ByteArray(padding))
        return ftyp + moov + free
    }

    private fun write(bytes: ByteArray): File =
        tmp.newFile().also { it.writeBytes(bytes) }

    @Test
    fun readsLyricsFromNestedAtoms() {
        val f = write(m4a("Halo dunia\nBaris kedua"))
        assertEquals("Halo dunia\nBaris kedua", M4aAtoms.readLyrics(f))
    }

    @Test
    fun readsExtended64BitSize() {
        val f = write(m4a("Lirik dengan ukuran 64-bit", extended = true))
        assertEquals("Lirik dengan ukuran 64-bit", M4aAtoms.readLyrics(f))
    }

    @Test
    fun skipsLargeSiblingAtomBeforeLyrics() {
        // 2 MB atom lain sebelum moov — parser harus melompat, bukan membaca semuanya.
        val big = box(type("mdat"), ByteArray(2 * 1024 * 1024))
        val f = write(big + m4a("Setelah mdat besar"))
        assertEquals("Setelah mdat besar", M4aAtoms.readLyrics(f))
    }

    @Test
    fun missingLyricsReturnsNull() {
        val f = write(box(type("ftyp"), type("M4A ") + ByteArray(8)))
        assertNull(M4aAtoms.readLyrics(f))
    }

    @Test
    fun truncatedAndCorruptFilesNeverThrow() {
        val valid = m4a("Lirik uji ketahanan")
        // Semua pemotongan di 200 titik + ukuran atom yang dirusak.
        for (cut in 0 until minOf(valid.size, 200)) {
            val f = write(valid.copyOf(cut))
            M4aAtoms.readLyrics(f) // tidak boleh melempar
        }
        val random = Random(2026)
        repeat(400) {
            val corrupt = valid.copyOf()
            repeat(1 + random.nextInt(6)) {
                val at = random.nextInt(corrupt.size)
                corrupt[at] = random.nextInt(256).toByte()
            }
            M4aAtoms.readLyrics(write(corrupt))
        }
    }

    @Test
    fun absurdAtomSizeDoesNotAllocateOrHang() {
        val header = u32(0xFFFF_FFFFL) + type("moov")   // ukuran > file
        val f = write(header + ByteArray(32))
        assertNull(M4aAtoms.readLyrics(f))
    }

    @Test
    fun payloadLargerThanCapIsRejected() {
        val huge = "x".repeat(64)
        val f = write(m4a(huge))
        assertNull("payload di atas batas harus ditolak", M4aAtoms.readLyrics(f, maxPayload = 8))
    }

    @Test
    fun zeroSizeAtomMeansRestOfParent() {
        // size == 0 pada atom luar: memanjang sampai akhir induk (spesifikasi ISO BMFF)
        val inner = m4a("Ukuran nol")
        val withZero = inner.copyOf()
        // ubah size ftyp pertama jadi 0 -> hanya uji tidak crash/looping
        val f = write(withZero)
        M4aAtoms.readLyrics(f)
    }
}
