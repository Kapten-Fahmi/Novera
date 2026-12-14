package com.novera.app.util

import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import com.novera.app.data.MusicTrack

/**
 * MusicLyrics (r1.6) — lirik dari FILE ASLI (bukan internet, tanpa izin baru).
 *
 * Sumber, berurutan:
 *  1) file .lrc berdampingan (nama sama, folder sama);
 *  2) tag USLT ID3v2 di MP3 (umumnya berisi teks LRC berstempel waktu);
 *  3) komentar vorbis LYRICS / UNSYNCEDLYRICS di FLAC;
 *  4) atom ©lyr di M4A/MP4.
 * Teks dengan stempel [mm:ss.xx] → lirik SINKRON (Line.timeMs); teks polos → lirik biasa.
 * Offset LRC [offset:+n] mengikuti konvensi umum (menggeser stempel waktu).
 */
object MusicLyrics {

    data class Line(val timeMs: Long, val text: String)
    data class Doc(val synced: Boolean, val lines: List<Line>, val source: String)

    private val main = Handler(Looper.getMainLooper())
    private val exec = Executors.newSingleThreadExecutor()
    private val cache = HashMap<String, Doc?>()
    private val lock = Any()

    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    private val metaTag = Regex("^\\[(TI|AR|AL|BY|OFFSET):(.*)\\]$")
    // r1.7.3: Enhanced LRC / A2 — stamp per kata <mm:ss.xxx> DAN penanda bagian
    // ("v1:", "Chorus:") hidup DI DALAM teks baris; sebelumnya bocor ke pil dinamis
    // dan layar Lirik sehingga lirik "dibaca" penuh angka menit.
    private val wordTag = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")
    // stamp yang LANGSUNG diikuti stamp lain (run duplikat converter) — diruntuhkan
    // ke satu stamp agar heuristik pemisah kata membaca konteks yang benar.
    private val stampRun = Regex(wordTag.pattern + "(?=" + wordTag.pattern + ")")
    private val sectionTag = Regex(
        "(?i)^\\s*(?:v\\d{1,2}|verse|chorus|bridge|intro|outro|hook)\\d{0,2}\\s*:\\s*")
    private val doubleSpaces = Regex(" {2,}")

    /** Sorot baris sedikit lebih awal — lirik tidak terasa telat dari suara (revisi r1.7). */
    private const val PRE_ROLL_MS = 250L

    /** Muat lirik track (async, sekali baca per track — cache proses). cb di thread utama.
     *  r1.8: lagu internet (streamUrl) memakai LRCLIB via MusicNet — lirik sinkron sama. */
    fun load(track: MusicTrack?, cb: (Doc?) -> Unit) {
        if (track == null) { cb(null); return }
        if (track.streamUrl != null) { MusicNet.lyrics(track, cb); return }
        if (track.path.isNullOrBlank()) { cb(null); return }
        val has = synchronized(lock) { cache.containsKey(track.id) }
        if (has) {
            val d = synchronized(lock) { cache[track.id] }
            main.post { cb(d) }
            return
        }
        exec.execute {
            val d = try { readFor(track) } catch (t: Throwable) { null }
            synchronized(lock) { cache[track.id] = d }
            main.post { cb(d) }
        }
    }

    fun clearCache() { synchronized(lock) { cache.clear() } }

    /** Index baris aktif untuk posisi (−1 bila belum masuk baris apa pun / tidak sinkron).
     *  Pre-roll 250 ms: baris berikutnya sudah disorot menjelang waktunya. */
    fun currentLine(doc: Doc?, posMs: Long): Int {
        val d = doc ?: return -1
        if (!d.synced) return -1
        var idx = -1
        for (i in d.lines.indices) {
            if (d.lines[i].timeMs <= posMs + PRE_ROLL_MS) idx = i else break
        }
        return idx
    }

    fun parse(raw: String): Doc {
        val text = raw.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n')
        if (!timeTag.containsMatchIn(text)) {
            val plain = text.split('\n').map { cleanBody(it.trim()) }.filter { it.isNotEmpty() }
            return Doc(false, plain.map { Line(-1L, it) }, "teks")
        }
        var offsetMs = 0L
        val out = ArrayList<Line>()
        for (ln in text.split('\n')) {
            val line = ln.trim()
            if (line.isEmpty()) continue
            val meta = metaTag.find(line.uppercase())
            if (meta != null) {
                if (meta.groupValues[1].equals("offset", true)) {
                    offsetMs = meta.groupValues[2].trim().toIntOrNull()?.toLong() ?: 0L
                }
                continue
            }
            val tags = timeTag.findAll(line).toList()
            if (tags.isEmpty()) continue
            val body = cleanBody(line.substring(tags.last().range.last + 1))
            if (body.isEmpty()) continue
            for (tg in tags) {
                val mm = tg.groupValues[1].toLong()
                val ss = tg.groupValues[2].toLong()
                val frac = tg.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100L
                    2 -> frac.toLong() * 10L
                    else -> frac.take(3).toLong()
                }
                out.add(Line(mm * 60000L + ss * 1000L + ms - offsetMs, body))
            }
        }
        out.sortBy { it.timeMs }
        return if (out.isEmpty()) Doc(false, emptyList(), "teks") else Doc(true, out, "LRC")
    }

    /** Bersihkan teks satu baris lirik dari Enhanced LRC (A2):
     *  1) penanda bagian di awal baris (v1:/Verse:/Chorus:/Bridge:/Intro:/Outro/Hook:)
     *     diganti spasi;
     *  2) stamp per kata <mm:ss.xxx> dihapus — converter menjaga spasi antar kata di
     *     sumber, dan stamp yang MENEMPEL di antara huruf adalah suku kata karaoke
     *     ("lit<00:07.5>tle" = "little") sehingga default-nya digabung tanpa spasi;
     *  3) kecuali ketika kiri berakhir vokal/y dan kanan mulai konsonan — itu dua kata
     *     yang tertempel converter ("baby<st>boy" → "baby boy").
     *  Lagu tanpa angka tampil tanpa angka; judul juga tidak terpengaruh. */
    private fun cleanBody(s: String): String {
        val afterTags = stampRun.replace(sectionTag.replace(s, " "), "")
        val sb = StringBuilder()
        var i = 0
        for (m in wordTag.findAll(afterTags)) {
            sb.append(afterTags.substring(i, m.range.first))
            val left = if (m.range.first > 0) afterTags[m.range.first - 1] else ' '
            val right = if (m.range.last + 1 < afterTags.length) afterTags[m.range.last + 1] else ' '
            val splitsWords = left in "aeiouyAEIOUY" && right.isLetter() && right !in "aeiouyAEIOUY"
            if (splitsWords) sb.append(' ')
            i = m.range.last + 1
        }
        sb.append(afterTags.substring(i))
        return doubleSpaces.replace(sb.toString(), " ").trim()
    }

    private fun readFor(t: MusicTrack): Doc? {
        val path = t.path ?: return null
        val f = File(path)
        if (!f.exists()) return null
        val side = File(f.parentFile, f.nameWithoutExtension + ".lrc")
        if (side.exists() && side.length() > 0L) {
            val txt = readSidecarText(side)
            if (!txt.isNullOrBlank()) return parse(txt)
        }
        return when (f.extension.lowercase()) {
            "mp3" -> readId3Uslt(f)?.let { parse(it) }
            "flac" -> readFlacLyrics(f)?.let { parse(it) }
            "m4a", "mp4", "m4b" -> readM4aLyrics(f)?.let { parse(it) }
            else -> null
        }
    }

    private fun readSidecarText(f: File): String? {
        if (!f.exists() || f.length() <= 0L) return null
        val n = minOf(f.length(), 4L * 1024L * 1024L).toInt()
        val buf = java.io.ByteArrayOutputStream()
        var read = 0
        f.inputStream().use { s ->
            val chunk = ByteArray(minOf(n, 65536))
            while (read < n) {
                val r = s.read(chunk, 0, minOf(chunk.size, n - read))
                if (r <= 0) break
                buf.write(chunk, 0, r)
                read += r
            }
        }
        val all = buf.toByteArray()
        val utf8 = String(all, Charsets.UTF_8)
        return if (utf8.contains('\uFFFD')) String(all, Charsets.ISO_8859_1) else utf8
    }

    // ---------- MP3: ID3v2.3 / v2.4 frame USLT ----------
    private fun readId3Uslt(f: File): String? {
        val head = readHead(f, 10) ?: return null
        if (!(head[0].toInt() == 0x49 && head[1].toInt() == 0x44 && head[2].toInt() == 0x33)) return null // "ID3"
        val ver = head[3].toInt() and 0xFF
        if (ver < 3) return null
        val flags = head[5].toInt() and 0xFF
        val tagSize = syncsafe(head, 6)
        val want = minOf(10L + tagSize, 8L * 1024L * 1024L).toInt()
        val buf = readHead(f, want.toLong()) ?: return null
        if (buf.size < 10) return null
        var body = buf.copyOfRange(10, buf.size)
        if (flags and 0x80 != 0) body = deUnsync(body)
        var i = 0
        if (flags and 0x40 != 0 && body.size >= 4) { // extended header
            val eh = if (ver >= 4) syncsafe(body, 0) else be32(body, 0)
            i += if (ver >= 4) eh else eh + 4
            if (i < 0 || i > body.size) return null
        }
        val texts = ArrayList<String>()
        while (i + 10 <= body.size) {
            val id = String(body, i, 4, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break
            val fsize = if (ver >= 4) syncsafe(body, i + 4) else be32(body, i + 4)
            val ff = ((body[i + 8].toInt() and 0xFF) shl 8) or (body[i + 9].toInt() and 0xFF)
            if (fsize <= 0 || i + 10 + fsize > body.size) break
            var data = body.copyOfRange(i + 10, i + 10 + fsize)
            if (ver >= 4 && ff and 0x02 != 0) data = deUnsync(data)
            if (ver >= 4 && ff and 0x01 != 0 && data.size >= 4) data = data.copyOfRange(4, data.size)
            if (id == "USLT" && data.isNotEmpty()) {
                val enc = data[0].toInt() and 0xFF
                val termLen = if (enc == 1 || enc == 2) 2 else 1
                var p = 4
                while (p + termLen <= data.size) {
                    var isTerm = true
                    for (k in 0 until termLen) if (data[p + k].toInt() != 0) isTerm = false
                    if (isTerm) { p += termLen; break }
                    p += termLen
                }
                if (p < data.size) {
                    val txt = decodeText(data.copyOfRange(p, data.size), enc)
                    if (txt.isNotBlank()) texts.add(txt)
                }
            }
            i += 10 + fsize
        }
        return texts.firstOrNull { timeTag.containsMatchIn(it) } ?: texts.firstOrNull()
    }

    private fun decodeText(b: ByteArray, enc: Int): String {
        val cs = when (enc) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return String(b, cs).replace("\u0000", "").trim()
    }

    // ---------- FLAC: blok metadata VORBIS_COMMENT ----------
    private fun readFlacLyrics(f: File): String? {
        val head = readHead(f, minOf(6L * 1024L * 1024L, f.length())) ?: return null
        if (head.size < 8) return null
        if (!(head[0].toInt() == 0x66 && head[1].toInt() == 0x4C && head[2].toInt() == 0x61 && head[3].toInt() == 0x43)) return null // "fLaC"
        var i = 4
        while (i + 4 <= head.size) {
            val b = head[i].toInt() and 0xFF
            val last = b and 0x80 != 0
            val type = b and 0x7F
            val sz = ((head[i + 1].toInt() and 0xFF) shl 16) or ((head[i + 2].toInt() and 0xFF) shl 8) or (head[i + 3].toInt() and 0xFF)
            if (type == 4 && i + 4 + sz <= head.size) return parseVorbisComment(head, i + 4, sz)
            i += 4 + sz
            if (last) break
        }
        return null
    }

    private fun parseVorbisComment(buf: ByteArray, off: Int, len: Int): String? {
        var p = off
        val end = off + len
        if (p + 4 > end) return null
        val vendor = (buf[p].toInt() and 0xFF) or ((buf[p + 1].toInt() and 0xFF) shl 8) or
            ((buf[p + 2].toInt() and 0xFF) shl 16) or ((buf[p + 3].toInt() and 0xFF) shl 24)
        p += 4
        if (vendor < 0 || p + vendor > end) return null
        p += vendor
        if (p + 4 > end) return null
        val n = (buf[p].toInt() and 0xFF) or ((buf[p + 1].toInt() and 0xFF) shl 8) or
            ((buf[p + 2].toInt() and 0xFF) shl 16) or ((buf[p + 3].toInt() and 0xFF) shl 24)
        p += 4
        var k = 0
        while (k < n) {
            if (p + 4 > end) break
            val l = (buf[p].toInt() and 0xFF) or ((buf[p + 1].toInt() and 0xFF) shl 8) or
                ((buf[p + 2].toInt() and 0xFF) shl 16) or ((buf[p + 3].toInt() and 0xFF) shl 24)
            p += 4
            if (l < 0 || p + l > end) break
            val s = String(buf, p, l, Charsets.UTF_8)
            p += l
            val eq = s.indexOf('=')
            if (eq > 0) {
                val key = s.substring(0, eq).trim().uppercase()
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "UNSYNCED LYRICS") {
                    val v = s.substring(eq + 1)
                    if (v.isNotBlank()) return v
                }
            }
            k += 1
        }
        return null
    }

    // ---------- M4A/MP4: atom moov/udta/meta/ilst/©lyr/data ----------
    private fun readM4aLyrics(f: File): String? {
        if (f.length() > 80L * 1024L * 1024L) return null
        val all = f.readBytes()
        return walkM4a(all, 0, all.size, 0)
    }

    /** depth 0..3: moov -> udta -> meta/ilst -> ©lyr. */
    private fun walkM4a(buf: ByteArray, start: Int, end: Int, depth: Int): String? {
        if (depth > 4) return null
        var i = start
        while (i + 8 <= end) {
            val sz = be32(buf, i).toLong() and 0xFFFFFFFFL
            if (sz < 8L) break
            val typ = String(buf, i + 4, 4, Charsets.ISO_8859_1)
            val next = i + sz.toInt()
            if (next > end || next <= i) break
            if (typ == "\u00A9lyr") {
                val payload = findM4aData(buf, i + 8, next)
                if (payload != null) return String(buf, payload.first, payload.second, Charsets.UTF_8).trim()
            } else if (typ == "moov" || typ == "udta" || typ == "ilst" || typ == "meta") {
                val childStart = i + 8 + (if (typ == "meta") 4 else 0)
                walkM4a(buf, childStart, next, depth + 1)?.let { return it }
            }
            i = next
        }
        return null
    }

    private fun findM4aData(buf: ByteArray, start: Int, end: Int): Pair<Int, Int>? {
        var i = start
        while (i + 8 <= end) {
            val sz = be32(buf, i).toLong() and 0xFFFFFFFFL
            if (sz < 8L) break
            val typ = String(buf, i + 4, 4, Charsets.ISO_8859_1)
            val next = i + sz.toInt()
            if (next > end || next <= i) break
            if (typ == "data" && sz >= 16L) return Pair(i + 16, sz.toInt() - 16)
            i = next
        }
        return null
    }

    // ---------- util ----------
    private fun readHead(f: File, capL: Long): ByteArray? {
        if (!f.exists() || f.length() < 10L) return null
        val cap = minOf(capL, f.length()).toInt()
        val buf = ByteArray(cap)
        var read = 0
        f.inputStream().use { s ->
            while (read < cap) {
                val r = s.read(buf, read, cap - read)
                if (r <= 0) break
                read += r
            }
        }
        return if (read == cap) buf else buf.copyOf(read)
    }

    private fun syncsafe(b: ByteArray, off: Int): Int {
        return ((b[off].toInt() and 0x7F) shl 21) or ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or (b[off + 3].toInt() and 0x7F)
    }

    private fun be32(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) shl 24 or ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)
    }

    private fun deUnsync(b: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < b.size) {
            out.write(b[i].toInt())
            if ((b[i].toInt() and 0xFF) == 0xFF && i + 1 < b.size && (b[i + 1].toInt() and 0xFF) == 0x00) i += 1
            i += 1
        }
        return out.toByteArray()
    }
}
