package com.example.udukaart

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE points ADD COLUMN bearing REAL"
        )

        db.execSQL(
            """CREATE INDEX IF NOT EXISTS index_points_timeMillis_bearing
               ON points (timeMillis, bearing)"""
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE segments ADD COLUMN startLat REAL"
        )

        db.execSQL(
            "ALTER TABLE segments ADD COLUMN startLon REAL"
        )

        db.execSQL(
            "ALTER TABLE segments ADD COLUMN endLat REAL"
        )

        db.execSQL(
            "ALTER TABLE segments ADD COLUMN endLon REAL"
        )

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS spatial_index (
                segmentId INTEGER NOT NULL,
                minLat REAL NOT NULL,
                maxLat REAL NOT NULL,
                minLon REAL NOT NULL,
                maxLon REAL NOT NULL,
                PRIMARY KEY(segmentId),
                FOREIGN KEY(segmentId)
                REFERENCES segments(id)
                ON UPDATE NO ACTION
                ON DELETE CASCADE
            )"""
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_spatial_index_minLat ON spatial_index (minLat)"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_spatial_index_maxLat ON spatial_index (maxLat)"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_spatial_index_minLon ON spatial_index (minLon)"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_spatial_index_maxLon ON spatial_index (maxLon)"
        )
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS downloaded_tiles (
                cityId INTEGER NOT NULL,
                tileIndex INTEGER NOT NULL,
                PRIMARY KEY(cityId, tileIndex)
            )"""
        )

        db.execSQL(
            """CREATE TABLE IF NOT EXISTS downloaded_streets (
                cityId INTEGER NOT NULL,
                name TEXT NOT NULL,
                PRIMARY KEY(cityId, name)
            )"""
        )
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE cities ADD COLUMN refreshedAtMillis INTEGER"
        )
    }
}