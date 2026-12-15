package com.novera.app.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.novera.app.data.db.entity.CrossRefEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CrossRefDao {

    @Query("SELECT * FROM cross_reference WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY sortOrder ASC")
    fun observeByOwner(ownerType: String, ownerId: String): Flow<List<CrossRefEntity>>

    @Upsert
    suspend fun upsert(ref: CrossRefEntity)

    @Query("DELETE FROM cross_reference WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cross_reference WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun deleteByOwner(ownerType: String, ownerId: String)
}
