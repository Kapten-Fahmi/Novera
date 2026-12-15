package com.novera.app.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.novera.app.data.db.entity.CharacterAppearanceEntity
import com.novera.app.data.db.entity.CharacterEntity
import com.novera.app.data.db.entity.VolumeRosterEntity
import com.novera.app.data.db.relation.CharacterWithAppearances
import com.novera.app.data.db.relation.RosterRow
import kotlinx.coroutines.flow.Flow

@Dao
interface CharacterDao {

    // ------------------------------------------------------------ Characters
    @Query("SELECT * FROM characters WHERE seriesId = :seriesId ORDER BY sortOrder ASC, name ASC")
    fun observeCharacters(seriesId: String): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters WHERE id = :id")
    fun observeCharacter(id: String): Flow<CharacterEntity?>

    @Transaction
    @Query("SELECT * FROM characters WHERE id = :id")
    fun observeWithAppearances(id: String): Flow<CharacterWithAppearances?>

    @Query("SELECT * FROM characters WHERE id = :id")
    suspend fun getCharacter(id: String): CharacterEntity?

    @Query("SELECT COUNT(*) FROM characters WHERE seriesId = :seriesId")
    suspend fun countInSeries(seriesId: String): Int

    @Upsert
    suspend fun upsertCharacter(character: CharacterEntity)

    @Query("DELETE FROM characters WHERE id = :id")
    suspend fun deleteCharacter(id: String)

    // ------------------------------------------------------------ Appearance
    @Query("SELECT * FROM character_appearance WHERE characterId = :characterId ORDER BY sortOrder ASC, label ASC")
    fun observeAppearances(characterId: String): Flow<List<CharacterAppearanceEntity>>

    @Query("SELECT * FROM character_appearance WHERE id = :id")
    suspend fun getAppearance(id: String): CharacterAppearanceEntity?

    @Upsert
    suspend fun upsertAppearance(appearance: CharacterAppearanceEntity)

    @Query("DELETE FROM character_appearance WHERE id = :id")
    suspend fun deleteAppearance(id: String)

    // ----------------------------------------------------------------- Roster
    @Upsert
    suspend fun upsertRoster(roster: VolumeRosterEntity)

    @Query("DELETE FROM volume_roster WHERE volumeId = :volumeId AND characterId = :characterId")
    suspend fun deleteRoster(volumeId: String, characterId: String)

    @Query("SELECT * FROM volume_roster WHERE volumeId = :volumeId AND characterId = :characterId")
    suspend fun getRoster(volumeId: String, characterId: String): VolumeRosterEntity?

    @Query("SELECT COUNT(*) FROM volume_roster WHERE volumeId = :volumeId")
    suspend fun countRoster(volumeId: String): Int

    /**
     * JOIN roster + Character global untuk satu Volume. Karakter dari volume lain tidak ikut.
     */
    @Query(
        """
        SELECT r.volumeId AS volumeId,
               r.characterId AS characterId,
               r.roleInVolume AS roleInVolume,
               r.appearanceId AS appearanceId,
               c.name AS name,
               c.alias AS alias,
               c.status AS status,
               c.portraitPath AS portraitPath,
               r.sortOrder AS sortOrder
        FROM volume_roster r
        INNER JOIN characters c ON c.id = r.characterId
        WHERE r.volumeId = :volumeId
        ORDER BY r.sortOrder ASC, c.name ASC
        """
    )
    fun observeRoster(volumeId: String): Flow<List<RosterRow>>
}
