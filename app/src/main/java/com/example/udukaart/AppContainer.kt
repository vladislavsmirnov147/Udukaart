package com.example.udukaart

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class FakeAlbumRepository : AlbumRepository {

    override fun photos(): Flow<List<PhotoItem>> =
        flowOf(
            listOf(
                PhotoItem(1, "Foto 1"),
                PhotoItem(2, "Foto 2"),
                PhotoItem(3, "Foto 3")
            )
        )
}

class AppContainer(context: Context) {

    val streetRepository: StreetRepository =
        FakeStreetRepository()

    val savedPhotos =
        SavedPhotoRepository(
            context.applicationContext
        )

    val albumRepository: AlbumRepository =
        savedPhotos

    val photoLibrary =
        PhotoLibrary(
            context.applicationContext,
            savedPhotos
        )

    val database: UdukaartDatabase by lazy {
        UdukaartDatabase.create(context.applicationContext)
    }

    val storageSettings: StorageSettings by lazy {
        StorageSettings(context.applicationContext)
    }

    val overpassApi: PreviewApi by lazy {
        PoliteOverpass(buildPreviewApi())
    }

    val cityRepository: CityRepository by lazy {
        CityRepository(database, overpassApi)
    }

    val cacheRepository: CacheRepository by lazy {
        CacheRepository(database, overpassApi)
    }

    suspend fun initializeCities() {
        database.withTransaction {
            val dao = database.networkDao()

            if (dao.cityStorage().first().isNotEmpty()) {
                return@withTransaction
            }

            dao.insertCity(CityEntity(1, "Tartu"))
            dao.insertCity(CityEntity(2, "Tallinn"))
            dao.insertCity(CityEntity(3, "Pärnu"))

            dao.insertWay(WayEntity(1, 1))
            dao.insertWay(WayEntity(2, 2))
            dao.insertWay(WayEntity(3, 3))

            dao.insertSegment(
                SegmentEntity(1, 1, 1000.0)
            )

            dao.insertSegment(
                SegmentEntity(2, 2, 1500.0)
            )

            dao.insertSegment(
                SegmentEntity(3, 3, 800.0)
            )

            dao.insertOpenedSpan(
                OpenedSpanEntity(
                    segmentId = 1,
                    fromM = 0.0,
                    toM = 400.0,
                    openedAtMillis = System.currentTimeMillis()
                )
            )

            dao.insertOpenedSpan(
                OpenedSpanEntity(
                    segmentId = 2,
                    fromM = 0.0,
                    toM = 600.0,
                    openedAtMillis = System.currentTimeMillis()
                )
            )

            dao.insertOpenedSpan(
                OpenedSpanEntity(
                    segmentId = 3,
                    fromM = 0.0,
                    toM = 200.0,
                    openedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }
}

class UdukaartApplication : Application() {

    private val applicationScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val container: AppContainer by lazy {
        AppContainer(this)
    }

    override fun onCreate() {
        super.onCreate()

        Log.i("Startup", "Application onCreate")

        applicationScope.launch {
            container.initializeCities()
            scheduleRetention(this@UdukaartApplication)
        }
    }
}