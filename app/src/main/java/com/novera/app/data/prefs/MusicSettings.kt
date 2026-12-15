package com.novera.app.data.prefs

/**
 * Preferensi Music yang saat ini masih in-memory di MusicMockData.
 * Nama field dipetakan 1:1 ke pref* lama; lihat docs/DATA_MODEL.md.
 */
data class MusicSettings(
    val resume: Boolean = true,
    val autoplay: Boolean = false,
    val shuffleDefault: Boolean = false,
    /** 0 = mati, 1 = ulangi semua, 2 = ulangi satu. */
    val repeatMode: Int = 0,
    val rememberQueue: Boolean = true,
    val stopOnExit: Boolean = false,
    val mediaNotification: Boolean = true,
    val lockScreen: Boolean = true,
    val headset: Boolean = true,
    val restoreWriting: Boolean = true,
    val stopMusicOnSessionEnd: Boolean = false,
    val dynamicBar: Boolean = false,
    val writingSessionMinutes: Int = 25,
    val excludedFolders: Set<String> = emptySet(),
    val lastWritingTrackId: String? = null,
    val lastWritingPlaylistId: String? = null,
    val defaultWritingPlaylistId: String? = null
) {
    /** Validasi nilai dari penyimpanan/UI; tidak pernah menyimpan angka atau ID kosong. */
    fun normalized(): MusicSettings {
        val cleanFolders = excludedFolders
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return copy(
            repeatMode = repeatMode.coerceIn(0, 2),
            writingSessionMinutes = writingSessionMinutes.coerceIn(1, 240),
            excludedFolders = cleanFolders,
            lastWritingTrackId = lastWritingTrackId.cleanId(),
            lastWritingPlaylistId = lastWritingPlaylistId.cleanId(),
            defaultWritingPlaylistId = defaultWritingPlaylistId.cleanId()
        )
    }

    private fun String?.cleanId(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
