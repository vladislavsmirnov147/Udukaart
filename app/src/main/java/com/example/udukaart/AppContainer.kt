package com.example.udukaart

import android.app.Application
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeAlbumRepository : AlbumRepository {

    override fun photos(): Flow<List<PhotoItem>> {
        return flowOf(
            listOf(
                PhotoItem(1, "Foto 1"),
                PhotoItem(2, "Foto 2"),
                PhotoItem(3, "Foto 3")
            )
        )
    }
}

class AppContainer {
    val streetRepository: StreetRepository = FakeStreetRepository()
    val albumRepository: AlbumRepository = FakeAlbumRepository()
}

class UdukaartApplication : Application() {

    val container: AppContainer by lazy {
        AppContainer()
    }

    override fun onCreate() {
        super.onCreate()
        Log.i("Startup", "Application onCreate")
    }
}