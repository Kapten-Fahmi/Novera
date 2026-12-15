package com.novera.app.util

/**
 * LRU cache dengan anggaran dalam BYTE (bukan jumlah item) — M5.
 *
 * `LruCache<String, Bitmap>(24)` dari M4 membatasi 24 item; bila satu bitmap 8 MP
 * (≈32 MB) memori bisa habis. Cache ini menghitung `sizeOf(value)` (untuk bitmap:
 * `byteCount`) dan membuang entri paling lama sampai total ≤ [maxBytes].
 *
 * Tidak bergantung pada Android sehingga bisa diuji unit murni.
 */
class ByteLruCache<K : Any, V : Any>(
    private val maxBytes: Int,
    private val sizeOf: (V) -> Int
) {
    private val map = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = false
    }
    private var bytes = 0

    init {
        require(maxBytes > 0) { "maxBytes harus > 0" }
    }

    @Synchronized
    fun get(key: K): V? = map[key]

    @Synchronized
    fun put(key: K, value: V): V? {
        val size = sizeOf(value).coerceAtLeast(1)
        if (size > maxBytes) return null // satu nilai lebih besar dari anggaran: jangan simpan
        val old = map.put(key, value)
        if (old != null) bytes -= sizeOf(old)
        bytes += size
        trim()
        return old
    }

    @Synchronized
    fun remove(key: K): V? {
        val old = map.remove(key) ?: return null
        bytes -= sizeOf(old)
        return old
    }

    @Synchronized
    fun clear() {
        map.clear()
        bytes = 0
    }

    /** Buang sebagian (mis. saat onTrimMemory) — pertahankan paling banyak [keepFraction]. */
    @Synchronized
    fun trimTo(fraction: Float) {
        val target = (maxBytes * fraction.coerceIn(0f, 1f)).toInt()
        val it = map.entries.iterator()
        while (bytes > target && it.hasNext()) {
            val e = it.next()
            bytes -= sizeOf(e.value)
            it.remove()
        }
    }

    @Synchronized
    fun sizeBytes(): Int = bytes

    @Synchronized
    fun size(): Int = map.size

    private fun trim() {
        val it = map.entries.iterator()
        while (bytes > maxBytes && it.hasNext()) {
            val e = it.next()
            bytes -= sizeOf(e.value)
            it.remove()
        }
    }
}
