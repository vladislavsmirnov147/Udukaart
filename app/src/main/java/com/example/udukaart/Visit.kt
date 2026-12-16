package com.example.udukaart

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

const val VISIT_END_MS = 30L * 60L * 1000L

@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val startedAtMillis: Long,
    val lastNewAtMillis: Long,
    val endedAtMillis: Long? = null,
    val openedMeters: Double = 0.0
)

@Dao
interface VisitDao {

    @Insert
    suspend fun insert(visit: VisitEntity): Long

    @Query(
        """SELECT * FROM visits
           WHERE endedAtMillis IS NULL
           ORDER BY id DESC LIMIT 1"""
    )
    suspend fun open(): VisitEntity?

    @Query("SELECT * FROM visits WHERE id = :id")
    suspend fun visit(id: Long): VisitEntity?

    @Query(
        """UPDATE visits
           SET endedAtMillis = :time
           WHERE id = :id"""
    )
    suspend fun end(id: Long, time: Long)

    @Query(
        """UPDATE visits
           SET lastNewAtMillis = :time,
               openedMeters = openedMeters + :meters
           WHERE id = :id"""
    )
    suspend fun addMeters(
        id: Long,
        time: Long,
        meters: Double
    )
}

fun isVisitOver(
    visit: VisitEntity,
    nowMillis: Long
): Boolean =
    visit.endedAtMillis == null &&
            nowMillis >= visit.lastNewAtMillis + VISIT_END_MS

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS visits (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                startedAtMillis INTEGER NOT NULL,
                lastNewAtMillis INTEGER NOT NULL,
                endedAtMillis INTEGER,
                openedMeters REAL NOT NULL
            )"""
        )
    }
}