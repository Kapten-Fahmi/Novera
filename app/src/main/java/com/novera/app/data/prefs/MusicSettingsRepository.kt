package com.novera.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.musicSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "music_settings")

/**
 * Sumber preferensi Music yang persisten. UI Music BELUM di-wire pada M1;
 * wiring dilakukan di M3-Music agar perubahan data tidak bercampur dengan playback.
 *
 * Semua nilai divalidasi lewat [MusicSettings.normalized] sebelum ditulis.
 */
class MusicSettingsRepository(
    private val dataStore: DataStore<Preferences>
) {

    constructor(context: Context) : this(context.applicationContext.musicSettingsDataStore)

    val settings: Flow<MusicSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toSettings().normalized() }

    suspend fun update(transform: (MusicSettings) -> MusicSettings) {
        dataStore.edit { prefs ->
            prefs.writeSettings(transform(prefs.toSettings()).normalized())
        }
    }

    suspend fun setResume(value: Boolean) = update { it.copy(resume = value) }
    suspend fun setAutoplay(value: Boolean) = update { it.copy(autoplay = value) }
    suspend fun setShuffleDefault(value: Boolean) = update { it.copy(shuffleDefault = value) }
    suspend fun setRepeatMode(value: Int) = update { it.copy(repeatMode = value) }
    suspend fun setRememberQueue(value: Boolean) = update { it.copy(rememberQueue = value) }
    suspend fun setStopOnExit(value: Boolean) = update { it.copy(stopOnExit = value) }
    suspend fun setMediaNotification(value: Boolean) = update { it.copy(mediaNotification = value) }
    suspend fun setLockScreen(value: Boolean) = update { it.copy(lockScreen = value) }
    suspend fun setHeadset(value: Boolean) = update { it.copy(headset = value) }
    suspend fun setRestoreWriting(value: Boolean) = update { it.copy(restoreWriting = value) }
    suspend fun setStopMusicOnSessionEnd(value: Boolean) = update { it.copy(stopMusicOnSessionEnd = value) }
    suspend fun setDynamicBar(value: Boolean) = update { it.copy(dynamicBar = value) }
    suspend fun setWritingSessionMinutes(value: Int) = update { it.copy(writingSessionMinutes = value) }
    suspend fun setExcludedFolders(value: Set<String>) = update { it.copy(excludedFolders = value) }
    suspend fun setLastWritingTrackId(value: String?) = update { it.copy(lastWritingTrackId = value) }
    suspend fun setLastWritingPlaylistId(value: String?) = update { it.copy(lastWritingPlaylistId = value) }
    suspend fun setDefaultWritingPlaylistId(value: String?) = update { it.copy(defaultWritingPlaylistId = value) }

    private fun Preferences.toSettings(): MusicSettings = MusicSettings(
        resume = this[KEY_RESUME] ?: true,
        autoplay = this[KEY_AUTOPLAY] ?: false,
        shuffleDefault = this[KEY_SHUFFLE_DEFAULT] ?: false,
        repeatMode = this[KEY_REPEAT] ?: 0,
        rememberQueue = this[KEY_REMEMBER_QUEUE] ?: true,
        stopOnExit = this[KEY_STOP_ON_EXIT] ?: false,
        mediaNotification = this[KEY_MEDIA_NOTIFICATION] ?: true,
        lockScreen = this[KEY_LOCK_SCREEN] ?: true,
        headset = this[KEY_HEADSET] ?: true,
        restoreWriting = this[KEY_RESTORE_WRITING] ?: true,
        stopMusicOnSessionEnd = this[KEY_STOP_ON_SESSION_END] ?: false,
        dynamicBar = this[KEY_DYNAMIC_BAR] ?: false,
        writingSessionMinutes = this[KEY_WRITING_SESSION_MIN] ?: 25,
        excludedFolders = this[KEY_EXCLUDED_FOLDERS] ?: emptySet(),
        lastWritingTrackId = this[KEY_LAST_WRITING_TRACK],
        lastWritingPlaylistId = this[KEY_LAST_WRITING_PLAYLIST],
        defaultWritingPlaylistId = this[KEY_DEFAULT_WRITING_PLAYLIST]
    )

    private fun androidx.datastore.preferences.core.MutablePreferences.writeSettings(value: MusicSettings) {
        this[KEY_RESUME] = value.resume
        this[KEY_AUTOPLAY] = value.autoplay
        this[KEY_SHUFFLE_DEFAULT] = value.shuffleDefault
        this[KEY_REPEAT] = value.repeatMode
        this[KEY_REMEMBER_QUEUE] = value.rememberQueue
        this[KEY_STOP_ON_EXIT] = value.stopOnExit
        this[KEY_MEDIA_NOTIFICATION] = value.mediaNotification
        this[KEY_LOCK_SCREEN] = value.lockScreen
        this[KEY_HEADSET] = value.headset
        this[KEY_RESTORE_WRITING] = value.restoreWriting
        this[KEY_STOP_ON_SESSION_END] = value.stopMusicOnSessionEnd
        this[KEY_DYNAMIC_BAR] = value.dynamicBar
        this[KEY_WRITING_SESSION_MIN] = value.writingSessionMinutes
        this[KEY_EXCLUDED_FOLDERS] = value.excludedFolders
        value.lastWritingTrackId?.let { this[KEY_LAST_WRITING_TRACK] = it } ?: remove(KEY_LAST_WRITING_TRACK)
        value.lastWritingPlaylistId?.let { this[KEY_LAST_WRITING_PLAYLIST] = it } ?: remove(KEY_LAST_WRITING_PLAYLIST)
        value.defaultWritingPlaylistId?.let { this[KEY_DEFAULT_WRITING_PLAYLIST] = it } ?: remove(KEY_DEFAULT_WRITING_PLAYLIST)
    }

    private companion object {
        val KEY_RESUME = booleanPreferencesKey("pref_resume")
        val KEY_AUTOPLAY = booleanPreferencesKey("pref_autoplay")
        val KEY_SHUFFLE_DEFAULT = booleanPreferencesKey("pref_shuffle_default")
        val KEY_REPEAT = intPreferencesKey("pref_repeat_idx")
        val KEY_REMEMBER_QUEUE = booleanPreferencesKey("pref_remember_queue")
        val KEY_STOP_ON_EXIT = booleanPreferencesKey("pref_stop_on_exit")
        val KEY_MEDIA_NOTIFICATION = booleanPreferencesKey("pref_media_notification")
        val KEY_LOCK_SCREEN = booleanPreferencesKey("pref_lock_screen")
        val KEY_HEADSET = booleanPreferencesKey("pref_headset")
        val KEY_RESTORE_WRITING = booleanPreferencesKey("pref_restore_writing")
        val KEY_STOP_ON_SESSION_END = booleanPreferencesKey("pref_stop_music_on_session_end")
        val KEY_DYNAMIC_BAR = booleanPreferencesKey("pref_dynamic_bar")
        val KEY_WRITING_SESSION_MIN = intPreferencesKey("pref_writing_session_min")
        val KEY_EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val KEY_LAST_WRITING_TRACK = stringPreferencesKey("last_writing_track_id")
        val KEY_LAST_WRITING_PLAYLIST = stringPreferencesKey("last_writing_playlist_id")
        val KEY_DEFAULT_WRITING_PLAYLIST = stringPreferencesKey("default_writing_playlist_id")
    }
}
