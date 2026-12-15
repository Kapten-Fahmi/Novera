package com.novera.app.util

import android.content.Context
import com.novera.app.data.prefs.MusicSettings
import com.novera.app.data.prefs.MusicSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.runBlocking

/**
 * Jembatan preferensi Music: DataStore (persisten) <-> kode UI/pemutar yang lama.
 *
 * - Saat aplikasi dibuka, [bind] membaca file DataStore sekali (blocking singkat) lalu
 *   mengikuti perubahan berikutnya lewat Flow.
 * - Setiap setter menulis ke DataStore di background dan langsung memperbarui cache,
 *   sehingga toggle tetap terasa instan.
 * - Tidak ada nilai yang hilang setelah force-stop: sumber kebenaran tetap DataStore.
 */
object MusicPrefs {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private var repo: MusicSettingsRepository? = null

    @Volatile
    private var state: MusicSettings = MusicSettings()

    val current: MusicSettings get() = state

    fun bind(context: Context) {
        if (repo != null) return
        val repository = MusicSettingsRepository(context.applicationContext)
        repo = repository
        state = runCatching { runBlocking { repository.settings.first() } }
            .getOrDefault(MusicSettings())
        scope.launch {
            repository.settings.collect { latest -> state = latest }
        }
    }

    /**
     * Hanya untuk tes: pasang sumber DataStore sendiri tanpa kolektor otomatis.
     * Kolektor tidak aktif agar emisi awal (nilai default) tidak menimpa tulisan tes.
     */
    fun bindForTest(repository: MusicSettingsRepository, initial: MusicSettings) {
        repo = repository
        state = initial
    }

    /**
     * Tulis serial: setiap perubahan diterapkan pada nilai TERBARU di DataStore, bukan pada
     * snapshot lama. Tanpa ini dua toggle beruntun bisa saling menimpa (last-writer-wins
     * dengan data usang).
     */
    private fun write(transform: (MusicSettings) -> MusicSettings) {
        // Cache langsung berubah supaya toggle terasa instan (UI membaca `state`).
        state = transform(state).normalized()
        val repository = repo ?: return
        scope.launch {
            writeMutex.withLock {
                runCatching {
                    repository.update { current -> transform(current).normalized() }
                    state = transform(state).normalized()
                }
            }
        }
    }

    val resume: Boolean get() = state.resume
    val autoplay: Boolean get() = state.autoplay
    val shuffleDefault: Boolean get() = state.shuffleDefault
    val repeatMode: Int get() = state.repeatMode
    val rememberQueue: Boolean get() = state.rememberQueue
    val stopOnExit: Boolean get() = state.stopOnExit
    val mediaNotification: Boolean get() = state.mediaNotification
    val lockScreen: Boolean get() = state.lockScreen
    val headset: Boolean get() = state.headset
    val restoreWriting: Boolean get() = state.restoreWriting
    val stopMusicOnSessionEnd: Boolean get() = state.stopMusicOnSessionEnd
    val dynamicBar: Boolean get() = state.dynamicBar
    val writingSessionMinutes: Int get() = state.writingSessionMinutes
    val excludedFolders: List<String> get() = state.excludedFolders.toList()
    val lastWritingTrackId: String? get() = state.lastWritingTrackId
    val lastWritingPlaylistId: String? get() = state.lastWritingPlaylistId
    val defaultWritingPlaylistId: String? get() = state.defaultWritingPlaylistId

    fun setResume(value: Boolean) = write { it.copy(resume = value) }
    fun setAutoplay(value: Boolean) = write { it.copy(autoplay = value) }
    fun setShuffleDefault(value: Boolean) = write { it.copy(shuffleDefault = value) }
    fun setRepeatMode(value: Int) = write { it.copy(repeatMode = value) }
    fun setRememberQueue(value: Boolean) = write { it.copy(rememberQueue = value) }
    fun setStopOnExit(value: Boolean) = write { it.copy(stopOnExit = value) }
    fun setMediaNotification(value: Boolean) = write { it.copy(mediaNotification = value) }
    fun setLockScreen(value: Boolean) = write { it.copy(lockScreen = value) }
    fun setHeadset(value: Boolean) = write { it.copy(headset = value) }
    fun setRestoreWriting(value: Boolean) = write { it.copy(restoreWriting = value) }
    fun setStopMusicOnSessionEnd(value: Boolean) = write { it.copy(stopMusicOnSessionEnd = value) }
    fun setDynamicBar(value: Boolean) = write { it.copy(dynamicBar = value) }
    fun setWritingSessionMinutes(value: Int) = write { it.copy(writingSessionMinutes = value) }

    fun setExcludedFolders(paths: List<String>) =
        write { it.copy(excludedFolders = paths.toSet()) }

    fun addExcludedFolder(path: String) {
        if (path.isBlank()) return
        write { it.copy(excludedFolders = it.excludedFolders + path) }
    }

    fun removeExcludedFolder(path: String) =
        write { it.copy(excludedFolders = it.excludedFolders - path) }

    fun setLastWritingTrack(id: String?) = write { it.copy(lastWritingTrackId = id) }
    fun setLastWritingPlaylist(id: String?) = write { it.copy(lastWritingPlaylistId = id) }
    fun setDefaultWritingPlaylist(id: String?) = write { it.copy(defaultWritingPlaylistId = id) }
}
