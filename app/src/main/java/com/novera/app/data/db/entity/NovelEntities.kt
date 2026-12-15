package com.novera.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.novera.app.data.db.NovelDefaults

/**
 * Skema Room v1 untuk data novel.
 *
 * Aturan:
 * - Semua ID produksi = UUID (dibuat repository), bukan "s" + size.
 * - Timestamp = epoch millis (Long), bukan string tanggal berbahasa Indonesia.
 * - Season/Arc opsional pada Chapter; Arc selalu milik Volume, Season boleh null.
 * - Hapus Series/Volume = cascade (dengan konfirmasi UI di milestone CRUD).
 * - Hapus Season/Arc TIDAK menghapus Chapter; FK memakai SET_NULL.
 * - Roster hanya tautan Volume-Character; menghapus roster tidak menghapus Character global.
 */

@Entity(
    tableName = "series",
    indices = [Index("ownerId"), Index("updatedAt")]
)
data class SeriesEntity(
    @PrimaryKey val id: String,
    val ownerId: String = NovelDefaults.LOCAL_OWNER_ID,
    val title: String,
    val description: String = "",
    val status: String = "ide",
    val language: String = "Indonesia",
    val coverPath: String? = null,
    val genresJson: String = "[]",
    val tagsJson: String = "[]",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "volume",
    indices = [Index("seriesId"), Index(value = ["seriesId", "sortOrder"])],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class VolumeEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val number: Int,
    val title: String,
    val synopsis: String = "",
    val status: String = "ide",
    val useSeason: Boolean = false,
    val coverPath: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "season",
    indices = [Index("volumeId")],
    foreignKeys = [
        ForeignKey(
            entity = VolumeEntity::class,
            parentColumns = ["id"],
            childColumns = ["volumeId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SeasonEntity(
    @PrimaryKey val id: String,
    val volumeId: String,
    val number: Int,
    val title: String,
    val summary: String = "",
    val status: String = "ide",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "arc",
    indices = [Index("volumeId"), Index("seasonId")],
    foreignKeys = [
        ForeignKey(
            entity = VolumeEntity::class,
            parentColumns = ["id"],
            childColumns = ["volumeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SeasonEntity::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class ArcEntity(
    @PrimaryKey val id: String,
    val volumeId: String,
    /** Nullable: Arc boleh berada langsung di bawah Volume tanpa Season. */
    val seasonId: String? = null,
    val number: Int,
    val title: String,
    val summary: String = "",
    val goal: String = "",
    val period: String = "",
    val status: String = "ide",
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "chapter",
    indices = [
        Index("volumeId"),
        Index("seasonId"),
        Index("arcId"),
        Index(value = ["volumeId", "kind", "number"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = VolumeEntity::class,
            parentColumns = ["id"],
            childColumns = ["volumeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SeasonEntity::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = ArcEntity::class,
            parentColumns = ["id"],
            childColumns = ["arcId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class ChapterEntity(
    @PrimaryKey val id: String,
    val volumeId: String,
    val seasonId: String? = null,
    val arcId: String? = null,
    /** PROLOG / BAB / EPILOG — disimpan sebagai nama enum untuk migrasi yang stabil. */
    val kind: String,
    val number: Int? = null,
    val title: String,
    val synopsis: String = "",
    val status: String = "ide",
    val wordCount: Int = 0,
    val content: String = "",
    /** Versi format konten; 1 = teks polos. Rich text masa depan menaikkan versi ini. */
    val contentFormatVersion: Int = 1,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "characters",
    indices = [Index("seriesId"), Index(value = ["seriesId", "name"])],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CharacterEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val name: String,
    val alias: String = "",
    val role: String = "",
    val status: String = "aktif",
    val age: Int = 0,
    val origin: String = "",
    val job: String = "",
    val appearance: String = "",
    val personality: String = "",
    val background: String = "",
    val goals: String = "",
    val skills: String = "",
    val notes: String = "",
    val portraitPath: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "character_appearance",
    indices = [Index("characterId"), Index("volumeId")],
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VolumeEntity::class,
            parentColumns = ["id"],
            childColumns = ["volumeId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class CharacterAppearanceEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val volumeId: String? = null,
    val label: String,
    val age: Int = 0,
    val appearance: String = "",
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "volume_roster",
    primaryKeys = ["volumeId", "characterId"],
    indices = [Index("volumeId"), Index("characterId"), Index("appearanceId")],
    foreignKeys = [
        ForeignKey(
            entity = VolumeEntity::class,
            parentColumns = ["id"],
            childColumns = ["volumeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CharacterAppearanceEntity::class,
            parentColumns = ["id"],
            childColumns = ["appearanceId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class VolumeRosterEntity(
    val volumeId: String,
    val characterId: String,
    val roleInVolume: String = "",
    val appearanceId: String? = null,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "world_entry",
    indices = [Index("seriesId"), Index(value = ["seriesId", "category"])],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WorldEntryEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val category: String,
    val name: String,
    val description: String = "",
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "timeline_event",
    indices = [Index("seriesId")],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TimelineEventEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val period: String,
    val name: String,
    val description: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "note",
    indices = [Index("ownerId"), Index("seriesId"), Index("pinned")],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val ownerId: String = NovelDefaults.LOCAL_OWNER_ID,
    val seriesId: String? = null,
    val title: String,
    val body: String = "",
    val pinned: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

/**
 * Relasi generik antar entitas (karakter/lokasi/bab/arc/timeline/note).
 * ownerType/ownerId menunjuk pemilik link; targetType/targetId menunjuk sasaran.
 * Tidak memakai FK karena targetType polimorfik; repository menghapus link yatim.
 */
@Entity(
    tableName = "cross_reference",
    indices = [
        Index(value = ["ownerType", "ownerId"]),
        Index(value = ["targetType", "targetId"])
    ]
)
data class CrossRefEntity(
    @PrimaryKey val id: String,
    val ownerType: String,
    val ownerId: String,
    val targetType: String,
    val targetId: String,
    val label: String = "",
    val createdAt: Long = 0L,
    val sortOrder: Int = 0
)
