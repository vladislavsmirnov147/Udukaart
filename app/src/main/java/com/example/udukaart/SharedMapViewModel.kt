package com.example.udukaart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

sealed interface SharedMapEvent {
    data class PhotoMissing(
        val photoId: Int
    ) : SharedMapEvent
}

class SharedMapViewModel(
    val cityName: String,
    val photoId: Int?
) : ViewModel() {

    private val _events =
        Channel<SharedMapEvent>(Channel.BUFFERED)

    val events: Flow<SharedMapEvent> =
        _events.receiveAsFlow()

    init {
        if (photoId != null && photoId !in 1..3) {
            _events.trySend(
                SharedMapEvent.PhotoMissing(photoId)
            )
        }
    }

    companion object {
        fun factory(
            cityName: String,
            photoId: Int?
        ) = viewModelFactory {
            initializer {
                SharedMapViewModel(
                    cityName = cityName,
                    photoId = photoId
                )
            }
        }
    }
}