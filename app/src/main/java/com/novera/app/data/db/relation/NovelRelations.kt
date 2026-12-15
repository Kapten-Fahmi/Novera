package com.novera.app.data.db.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.novera.app.data.db.entity.ArcEntity
import com.novera.app.data.db.entity.ChapterEntity
import com.novera.app.data.db.entity.CharacterAppearanceEntity
import com.novera.app.data.db.entity.CharacterEntity
import com.novera.app.data.db.entity.SeasonEntity
import com.novera.app.data.db.entity.SeriesEntity
import com.novera.app.data.db.entity.VolumeEntity

/** Series + seluruh Volume. Dipakai layar Series Overview (M3+). */
data class SeriesWithVolumes(
    @Embedded val series: SeriesEntity,
    @Relation(parentColumn = "id", entityColumn = "seriesId")
    val volumes: List<VolumeEntity>
)

/** Satu Volume + Season, Arc, dan Chapter. Urutan final diatur repository/UI. */
data class VolumeWithStructure(
    @Embedded val volume: VolumeEntity,
    @Relation(parentColumn = "id", entityColumn = "volumeId")
    val seasons: List<SeasonEntity>,
    @Relation(parentColumn = "id", entityColumn = "volumeId")
    val arcs: List<ArcEntity>,
    @Relation(parentColumn = "id", entityColumn = "volumeId")
    val chapters: List<ChapterEntity>
)

/** Character global + seluruh appearance/version-nya. */
data class CharacterWithAppearances(
    @Embedded val character: CharacterEntity,
    @Relation(parentColumn = "id", entityColumn = "characterId")
    val appearances: List<CharacterAppearanceEntity>
)

/** Hasil JOIN roster per Volume; Character tetap entitas global. */
data class RosterRow(
    val volumeId: String,
    val characterId: String,
    val roleInVolume: String,
    val appearanceId: String?,
    val name: String,
    val alias: String,
    val status: String,
    val portraitPath: String?,
    val sortOrder: Int
)
