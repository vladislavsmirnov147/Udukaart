package com.example.udukaart

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        UdukaartDatabase::class.java
    )

    @Test
    fun migrationPreservesOldPointWithNullBearing() {
        val databaseName = "migration-test.db"

        helper.createDatabase(databaseName, 1).apply {
            execSQL(
                """INSERT INTO points
                   (id, latitude, longitude, timeMillis)
                   VALUES (1, 59.437, 24.7536, 1000)"""
            )
            close()
        }

        val database = helper.runMigrationsAndValidate(
            databaseName,
            2,
            true,
            MIGRATION_1_2
        )

        database.query(
            """SELECT id, latitude, longitude,
                      timeMillis, bearing
               FROM points"""
        ).use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())

            assertEquals(1L, cursor.getLong(0))
            assertEquals(59.437, cursor.getDouble(1), 0.000001)
            assertEquals(24.7536, cursor.getDouble(2), 0.000001)
            assertEquals(1000L, cursor.getLong(3))
            assertTrue(cursor.isNull(4))
        }

        database.close()
    }
}