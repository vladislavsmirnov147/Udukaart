package com.example.udukaart

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.RequestBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CacheTest {

    @Test
    fun missingDateNeedsRefresh() {
        assertTrue(needsRefresh(null))
    }

    @Test
    fun freshDataDoesNotNeedRefresh() {
        assertFalse(needsRefresh(1000L, 2000L))
    }

    @Test
    fun oldDataNeedsRefresh() {
        assertTrue(
            needsRefresh(
                1000L,
                1000L + CACHE_MAX_AGE_MS
            )
        )
    }

    @Test
    fun failedRefreshKeepsOldData() = runTest {
        val database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            UdukaartDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val cityId = 2L

            database.networkDao().insertCity(
                CityEntity(cityId, "Tallinn", 1L)
            )

            database.cityDownloadDao().insertStreets(
                listOf(
                    DownloadedStreet(cityId, "Viru"),
                    DownloadedStreet(cityId, "Pikk")
                )
            )

            tilesOf(DOWNLOAD_BOXES.getValue("Tallinn"))
                .indices.forEach {
                    database.cityDownloadDao().insertTile(
                        DownloadedTile(cityId, it)
                    )
                }

            val api = object : PreviewApi {
                override suspend fun interpreter(
                    query: RequestBody
                ): PreviewResponse {
                    throw IOException("Offline")
                }
            }

            val cache = CacheRepository(database, api)

            cache.refreshIfNeeded(cityId)

            assertEquals(
                2,
                cache.streetCount(cityId).first()
            )

            assertEquals(
                1L,
                cache.city(cityId).first()?.refreshedAtMillis
            )

            assertTrue(
                cache.refreshState(cityId).value is RefreshState.Failed
            )
        } finally {
            database.close()
        }
    }
}