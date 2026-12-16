package com.example.udukaart

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase

@Entity(tableName = "cities")
data class CityEntity(
    @PrimaryKey val id: Long,
    val name: String
)

@Entity(
    tableName = "ways",
    foreignKeys = [
        ForeignKey(
            entity = CityEntity::class,
            parentColumns = ["id"],
            childColumns = ["cityId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("cityId")]
)
data class WayEntity(
    @PrimaryKey val osmId: Long,
    val cityId: Long,
    val counted: Boolean = true
)

@Entity(
    tableName = "segments",
    foreignKeys = [
        ForeignKey(
            entity = WayEntity::class,
            parentColumns = ["osmId"],
            childColumns = ["wayId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("wayId")]
)
data class SegmentEntity(
    @PrimaryKey val id: Long,
    val wayId: Long,
    val lengthMeters: Double,
    val district: String? = null
)

@Entity(
    tableName = "opened_spans",
    foreignKeys = [
        ForeignKey(
            entity = SegmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["segmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("segmentId")]
)
data class OpenedSpanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val segmentId: Long,
    val fromM: Double,
    val toM: Double,
    val openedAtMillis: Long
)

data class CoverageRow(
    val openedMeters: Double,
    val totalMeters: Double
) {
    val percent: Double
        get() = if (totalMeters > 0) {
            openedMeters / totalMeters * 100.0
        } else {
            0.0
        }
}

@Dao
interface NetworkDao {
    @Insert
    suspend fun insertCity(city: CityEntity)

    @Insert
    suspend fun insertWay(way: WayEntity)

    @Insert
    suspend fun insertSegment(segment: SegmentEntity)

    @Insert
    suspend fun insertOpenedSpan(span: OpenedSpanEntity)
}

@Database(
    entities = [
        CityEntity::class,
        WayEntity::class,
        SegmentEntity::class,
        OpenedSpanEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class UdukaartDatabase : RoomDatabase() {
    abstract fun networkDao(): NetworkDao
    abstract fun brokenStatsDao(): BrokenStatsDao
}