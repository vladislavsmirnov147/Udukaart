package com.example.udukaart

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.udukaart.ui.theme.UdukaartTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class BrokenProgressUiState(
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val unfinished: List<Street> = emptyList()
)

class BrokenProgressViewModel(
    repository: StreetRepository
) : ViewModel() {

    init {
        if (BuildConfig.DEBUG) {
            Log.d("BrokenProgressVM", "ViewModel init")
        }
    }

    val uiState: StateFlow<BrokenProgressUiState> =
        repository.streets("Tartu")
            .map { list ->
                BrokenProgressUiState(
                    completedCount = list.count { it.fullyWalked },
                    totalCount = list.size,
                    unfinished = list.filterNot { it.fullyWalked }
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = BrokenProgressUiState()
            )

    companion object {
        fun factory(repository: StreetRepository) =
            viewModelFactory {
                initializer {
                    BrokenProgressViewModel(repository)
                }
            }
    }
}

@Composable
fun BrokenProgressRoute(
    onOpenStreet: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext
            as UdukaartApplication

    val viewModel: BrokenProgressViewModel = viewModel(
        factory = BrokenProgressViewModel.factory(
            app.container.streetRepository
        )
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BrokenProgressScreen(
        state = state,
        onOpenStreet = onOpenStreet,
        modifier = modifier
    )
}

@Composable
fun BrokenProgressScreen(
    state: BrokenProgressUiState,
    onOpenStreet: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = stringResource(
                R.string.street_progress_summary,
                state.completedCount,
                state.totalCount
            ),
            style = MaterialTheme.typography.titleMedium
        )

        LazyColumn {
            items(
                items = state.unfinished,
                key = { it.id }
            ) { street ->
                ListItem(
                    headlineContent = {
                        Text(street.name)
                    },
                    modifier = Modifier.clickable {
                        onOpenStreet(street.id)
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true, locale = "et")
@Composable
private fun ProgressEstonianPreview() {
    UdukaartTheme(dynamicColor = false) {
        BrokenProgressScreen(
            state = BrokenProgressUiState(
                completedCount = 2,
                totalCount = 5,
                unfinished = listOf(
                    Street("Võru tänav", 3L),
                    Street("Küüni tänav", 4L),
                    Street("Narva maantee", 5L)
                )
            ),
            onOpenStreet = {}
        )
    }
}

@Preview(showBackground = true, locale = "en")
@Composable
private fun ProgressEnglishPreview() {
    UdukaartTheme(dynamicColor = false) {
        BrokenProgressScreen(
            state = BrokenProgressUiState(
                completedCount = 2,
                totalCount = 5,
                unfinished = listOf(
                    Street("Võru tänav", 3L),
                    Street("Küüni tänav", 4L),
                    Street("Narva maantee", 5L)
                )
            ),
            onOpenStreet = {}
        )
    }
}