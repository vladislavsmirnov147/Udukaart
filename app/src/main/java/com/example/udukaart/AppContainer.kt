package com.example.udukaart

import android.app.Application

class AppContainer {
    val streetRepository: StreetRepository = FakeStreetRepository()
}

class UdukaartApplication : Application() {
    val container: AppContainer by lazy {
        AppContainer()
    }
}