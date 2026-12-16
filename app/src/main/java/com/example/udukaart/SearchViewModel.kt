package com.example.udukaart

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

sealed interface SearchUiState {
    val query: String

    data class Empty(
        override val query: String = ""
    ) : SearchUiState

    data class Found(
        override val query: String,
        val streets: List<Street>
    ) : SearchUiState
}

class SearchViewModel(
    repository: StreetRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    val query: StateFlow<String> =
        savedState.getStateFlow(KEY_QUERY, "")

    val uiState: StateFlow<SearchUiState> =
        combine(query, repository.streets(CITY)) { text, streets ->
            val results = streets.filter {
                it.name.contains(text.trim(), ignoreCase = true)
            }

            val state: SearchUiState =
                if (text.isBlank() || results.isEmpty()) {
                    SearchUiState.Empty(text)
                } else {
                    SearchUiState.Found(text, results)
                }

            state
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SearchUiState.Empty(query.value)
        )

    fun onQueryChange(text: String) {
        savedState[KEY_QUERY] = text
    }

    fun onClearQuery() {
        savedState[KEY_QUERY] = ""
    }

    companion object {
        private const val KEY_QUERY = "query"
        private const val CITY = "Tartu"

        fun factory(repository: StreetRepository) =
            viewModelFactory {
                initializer {
                    SearchViewModel(
                        repository = repository,
                        savedState = createSavedStateHandle()
                    )
                }
            }
    }
}