package com.example.udukaart

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE points ADD COLUMN bearing REAL"
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_points_timeMillis_bearing " +
                    "ON points (timeMillis, bearing)"
        )
    }
}