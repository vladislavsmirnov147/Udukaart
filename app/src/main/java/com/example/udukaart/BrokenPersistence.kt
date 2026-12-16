package com.example.udukaart

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class DistrictMeters(
    val district: String?,
    val meters: Double,
    val walkedMeters: Double,
)

data class DayMeters(
    val day: String,
    val openedMeters: Double,
)

@Dao
interface BrokenStatsDao {

    @Query(
        """SELECT s.district AS district,
                  SUM(s.lengthMeters) AS meters,
                  SUM(COALESCE(o.walkedMeters, 0)) AS walkedMeters
           FROM segments s
           JOIN ways w ON w.osmId = s.wayId
           JOIN cities c ON c.id = w.cityId
           LEFT JOIN (
               SELECT segmentId,
                      SUM(toM - fromM) AS walkedMeters
               FROM opened_spans
               GROUP BY segmentId
           ) o ON o.segmentId = s.id
           WHERE c.name = :city AND w.counted = 1
           GROUP BY s.district
           ORDER BY s.district"""
    )
    fun districtsInCity(city: String): Flow<List<DistrictMeters>>

    @Query(
        """SELECT
             (SELECT COALESCE(SUM(o.toM - o.fromM), 0)
                FROM opened_spans o
                JOIN segments s ON s.id = o.segmentId
                JOIN ways w ON w.osmId = s.wayId
                JOIN cities c ON c.id = w.cityId
               WHERE c.name = :city AND w.counted = 1) AS openedMeters,
             (SELECT COALESCE(SUM(s.lengthMeters), 0)
                FROM segments s
                JOIN ways w ON w.osmId = s.wayId
                JOIN cities c ON c.id = w.cityId
               WHERE c.name = :city AND w.counted = 1) AS totalMeters"""
    )
    suspend fun coverageOnce(city: String): CoverageRow

    @Query(
        """SELECT
             (SELECT COALESCE(SUM(o.toM - o.fromM), 0)
                FROM opened_spans o
                JOIN segments s ON s.id = o.segmentId
                JOIN ways w ON w.osmId = s.wayId
                JOIN cities c ON c.id = w.cityId
               WHERE c.name = :city AND w.counted = 1) AS openedMeters,
             (SELECT COALESCE(SUM(s.lengthMeters), 0)
                FROM segments s
                JOIN ways w ON w.osmId = s.wayId
                JOIN cities c ON c.id = w.cityId
               WHERE c.name = :city AND w.counted = 1) AS totalMeters"""
    )
    fun coverage(city: String): Flow<CoverageRow>

    @Query(
        """SELECT strftime('%d.%m.%Y', o.openedAtMillis / 1000, 'unixepoch', 'localtime') AS day,
                  SUM(o.toM - o.fromM) AS openedMeters
           FROM opened_spans o
           JOIN segments s ON s.id = o.segmentId
           JOIN ways w ON w.osmId = s.wayId
           JOIN cities c ON c.id = w.cityId
           WHERE c.name = :city
           GROUP BY day
           ORDER BY MAX(o.openedAtMillis) DESC"""
    )
    fun openedByDay(city: String): Flow<List<DayMeters>>
}

class BrokenStats(private val dao: BrokenStatsDao) {

    fun coveragePercent(city: String): Flow<Double> =
        dao.coverage(city).map { it.percent }
}