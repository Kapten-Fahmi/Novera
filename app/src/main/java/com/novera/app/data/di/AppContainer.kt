package com.novera.app.data.di

import android.content.Context
import com.novera.app.data.db.NoveraDatabase
import com.novera.app.data.prefs.MusicSettingsRepository
import com.novera.app.data.repository.MusicUserDataRepository
import com.novera.app.data.repository.NovelRepository
import com.novera.app.data.repository.RoomMusicUserDataRepository
import com.novera.app.data.repository.RoomNovelRepository

/**
 * Manual dependency container. Semua properti `by lazy` supaya startup tidak membuka
 * database/DataStore di main thread dan UI lama tidak berubah.
 */
class AppContainer private constructor(context: Context) {

    private val appContext = context.applicationContext

    val database: NoveraDatabase by lazy { NoveraDatabase.get(appContext) }
    val novelRepository: NovelRepository by lazy { RoomNovelRepository(database) }
    val musicUserDataRepository: MusicUserDataRepository by lazy { RoomMusicUserDataRepository(database) }
    val musicSettingsRepository: MusicSettingsRepository by lazy { MusicSettingsRepository(appContext) }

    companion object {
        fun create(context: Context): AppContainer = AppContainer(context)
    }
}
