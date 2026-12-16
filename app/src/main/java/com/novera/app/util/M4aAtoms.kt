package com.novera.app.util

import java.io.File
import java.io.RandomAccessFile

/**
 * Pembaca atom MP4/M4A secara STREAMING (M5) — pengganti `f.readBytes()`.
 *
 * Kenapa: file M4A bisa puluhan MB; `readBytes()` memuat seluruh file ke RAM hanya untuk
 * mencari satu atom `©lyr`. Di sini kita melompat dari atom ke atom dengan
 * `RandomAccessFile.seek`, jadi memori yang dipakai maksimum sebesar payload lirik.
 *
 * Ketahanan input rusak:
 * - ukuran 32-bit `size == 1` dibaca sebagai ukuran 64-bit (extended size);
 * - `size == 0` berarti atom memanjang sampai akhir induk (spesifikasi ISO BMFF);
 * - ukuran < header, ukuran negatif (overflow Long), atau melewati batas induk → berhenti
 *   (tidak ada loop tak berujung / pembacaan di luar file);
 * - payload lirik dibatasi [MAX_PAYLOAD_BYTES] (default 4 MB) dan hanya dibaca bila
 *   ukurannya masuk akal, sehingga atom raksasa tidak mengalokasikan buffer besar.
 *
 * Kedalaman dibatasi 4 (moov → udta/meta → ilst → ©lyr).
 */
object M4aAtoms {

    /** Batas payload lirik yang mau dibaca (4 MB) — lirik teks tidak pernah sebesar ini. */
    const val MAX_PAYLOAD_BYTES: Int = 4 * 1024 * 1024

    private const val MAX_DEPTH = 4

    /** Baca lirik dari atom `©lyr` di dalam file; null bila tidak ada / rusak. */
    fun readLyrics(file: File, maxPayload: Int = MAX_PAYLOAD_BYTES): String? {
        if (!file.exists() || file.length() < 8L) return null
        RandomAccessFile(file, "r").use { raf ->
            return walk(raf, 0L, raf.length(), 0, maxPayload)
        }
    }

    private fun walk(raf: RandomAccessFile, start: Long, end: Long, depth: Int, cap: Int): String? {
        if (depth > MAX_DEPTH || start < 0L || end <= start) return null
        var pos = start
        while (pos + 8L <= end) {
            raf.seek(pos)
            val size32 = readU32(raf) ?: return null
            val type = readType(raf) ?: return null
            var header = 8L
            var size = size32
            if (size32 == 1L) {                       // 64-bit extended size
                if (pos + 16L > end) return null
                size = raf.readLong()
                header = 16L
            } else if (size32 == 0L) {                // sampai akhir induk
                size = end - pos
            }
            if (size < header || size > end - pos) return null   // overflow / rusak
            val boxEnd = pos + size
            when (type) {
                "©lyr" -> return readDataPayload(raf, pos + header, boxEnd, cap)
                "moov", "udta", "ilst" ->
                    walk(raf, pos + header, boxEnd, depth + 1, cap)?.let { return it }
                "meta" -> {
                    // `meta` punya 4 byte versi+flags sebelum anak-anaknya.
                    if (boxEnd - (pos + header) >= 4L)
                        walk(raf, pos + header + 4L, boxEnd, depth + 1, cap)?.let { return it }
                }
            }
            pos = boxEnd
        }
        return null
    }

    /** Isi atom `data` di dalam `©lyr`; 8 byte pertama adalah versi+flags, lalu locale. */
    private fun readDataPayload(raf: RandomAccessFile, start: Long, end: Long, cap: Int): String? {
        var pos = start
        while (pos + 8L <= end) {
            raf.seek(pos)
            val size32 = readU32(raf) ?: return null
            val type = readType(raf) ?: return null
            var header = 8L
            var size = size32
            if (size32 == 1L) {
                if (pos + 16L > end) return null
                size = raf.readLong()
                header = 16L
            } else if (size32 == 0L) {
                size = end - pos
            }
            if (size < header || size > end - pos) return null
            val boxEnd = pos + size
            if (type == "data") {
                val payloadStart = pos + header + 8L
                val payloadLen = boxEnd - payloadStart
                if (payloadLen <= 0L || payloadLen > cap) return null
                val buf = ByteArray(payloadLen.toInt())
                raf.seek(payloadStart)
                raf.readFully(buf)
                return String(buf, Charsets.UTF_8).trim().ifBlank { null }
            }
            pos = boxEnd
        }
        return null
    }

    private fun readU32(raf: RandomAccessFile): Long? {
        val a = raf.read(); val b = raf.read(); val c = raf.read(); val d = raf.read()
        if (d < 0) return null
        return ((a.toLong() and 0xFF) shl 24) or ((b.toLong() and 0xFF) shl 16) or
            ((c.toLong() and 0xFF) shl 8) or (d.toLong() and 0xFF)
    }

    private fun readType(raf: RandomAccessFile): String? {
        val b = ByteArray(4)
        raf.readFully(b)
        return String(b, Charsets.ISO_8859_1)
    }
}
