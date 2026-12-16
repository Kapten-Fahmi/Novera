package com.novera.app.util

import android.content.Intent

/**
 * Validasi extras `Intent` (audit keamanan pra-rilis).
 *
 * Semua Activity Novera `exported="false"`, tetapi extras tetap bisa datang dari
 * `PendingIntent`, notifikasi, atau proses lain di perangkat yang sama (ADB, deep link
 * masa depan). Karena itu nilai dibaca lewat helper ini:
 *
 * - [safeIdOrNull] hanya menerima id pendek (≤ 64 karakter) berisi huruf, angka, `_ . : -`.
 * - [safeId] memberi nilai cadangan bila id tidak sah/kosong.
 * - [safeText] menerima teks pendek tanpa karakter kontrol (untuk tab/mode/kategori).
 *
 * Hasilnya: extras aneh tidak bisa membuat `NullPointerException` di layar, dan tidak bisa
 * dijadikan nama file/URI (path traversal) karena pemisah path tidak pernah lolos.
 */

private const val MAX_ID_LENGTH = 64
private const val MAX_TEXT_LENGTH = 160
private const val ID_EXTRA_CHARS = "_.:-"

/** Id stabil dari extras, atau null bila kosong/tidak sah. */
fun Intent.safeIdOrNull(key: String): String? {
    val raw = getStringExtra(key) ?: return null
    val value = raw.trim()
    if (value.isEmpty() || value.length > MAX_ID_LENGTH) return null
    for (c in value) {
        if (!c.isLetterOrDigit() && ID_EXTRA_CHARS.indexOf(c) < 0) return null
    }
    return value
}

/** Id stabil dari extras; [fallback] dipakai bila nilainya kosong/tidak sah. */
fun Intent.safeId(key: String, fallback: String): String = this.safeIdOrNull(key) ?: fallback

/** Teks pendek dari extras (tab/mode/kategori); [fallback] bila kosong/tidak sah. */
fun Intent.safeText(key: String, fallback: String): String {
    val raw = getStringExtra(key) ?: return fallback
    val value = raw.trim()
    if (value.isEmpty() || value.length > MAX_TEXT_LENGTH) return fallback
    for (c in value) {
        if (c.code < 0x20 || c.code == 0x7F) return fallback
    }
    return value
}
