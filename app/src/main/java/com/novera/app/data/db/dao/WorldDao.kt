package com.novera.app.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.novera.app.data.db.entity.TimelineEventEntity
import com.novera.app.data.db.entity.WorldEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorldDao {

    @Query("SELECT * FROM world_entry WHERE seriesId = :seriesId ORDER BY category ASC, sortOrder ASC, name ASC")
    fun observeEntries(seriesId: String): Flow<List<WorldEntryEntity>>

    @Query("SELECT * FROM world_entry WHERE id = :id")
    suspend fun getEntry(id: String): WorldEntryEntity?

    @Upsert
    suspend fun upsertEntry(entry: WorldEntryEntity)

    @Query("DELETE FROM world_entry WHERE id = :id")
    suspend fun deleteEntry(id: String)

    @Query("SELECT * FROM timeline_event WHERE seriesId = :seriesId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeTimeline(seriesId: String): Flow<List<TimelineEventEntity>>

    @Query("SELECT * FROM timeline_event WHERE id = :id")
    suspend fun getTimelineEvent(id: String): TimelineEventEntity?

    @Upsert
    suspend fun upsertTimelineEvent(event: TimelineEventEntity)

    @Query("DELETE FROM timeline_event WHERE id = :id")
    suspend fun deleteTimelineEvent(id: String)
}
