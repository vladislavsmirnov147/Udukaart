package com.example.udukaart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface AlbumScreenState {
    data object Loading : AlbumScreenState

    data class Empty(
        val reason: String
    ) : AlbumScreenState

    data class Error(
        val message: String
    ) : AlbumScreenState

    data class Ready(
        val photos: List<PhotoItem>
    ) : AlbumScreenState
}

interface AlbumRepository {
    fun photos(): Flow<List<PhotoItem>>
}

class AlbumViewModel(
    repository: AlbumRepository
) : ViewModel() {

    val uiState: StateFlow<AlbumScreenState> =
        repository.photos()
            .map<List<PhotoItem>, AlbumScreenState> { photos ->
                if (photos.isEmpty()) {
                    AlbumScreenState.Empty(
                        reason = "Ühtegi fotot pole lisatud."
                    )
                } else {
                    AlbumScreenState.Ready(photos)
                }
            }
            .catch { e ->
                emit(AlbumScreenState.Error(e.message.orEmpty()))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = AlbumScreenState.Loading
            )

    private val _message = MutableStateFlow<String?>(null)

    val message: StateFlow<String?> = _message.asStateFlow()

    fun onPhotoSelected() {
        _message.value = "Foto valitud."
    }

    fun onMessageShown() {
        _message.value = null
    }

    companion object {
        fun factory(repository: AlbumRepository) =
            viewModelFactory {
                initializer {
                    AlbumViewModel(repository)
                }
            }
    }
}