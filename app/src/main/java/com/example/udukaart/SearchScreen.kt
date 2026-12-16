package com.example.udukaart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.udukaart.ui.theme.UdukaartTheme

@Composable
fun SearchRouteContent(
    modifier: Modifier = Modifier
) {
    val application =
        LocalContext.current.applicationContext as UdukaartApplication

    val viewModel: SearchViewModel = viewModel(
        factory = SearchViewModel.factory(
            application.container.streetRepository
        )
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SearchScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onClearQuery = viewModel::onClearQuery,
        modifier = modifier
    )
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Tänavate otsing",
            style = MaterialTheme.typography.headlineSmall
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Otsi tänavat") },
            singleLine = true,
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    TextButton(onClick = onClearQuery) {
                        Text("Tühjenda")
                    }
                }
            }
        )

        when (state) {
            is SearchUiState.Empty -> {
                Text(
                    text = if (state.query.isBlank()) {
                        "Sisesta tänava nimi."
                    } else {
                        "Tänavaid ei leitud."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            is SearchUiState.Found -> {
                LazyColumn(
                    modifier = Modifier.weight(1f)
                ) {
                    items(
                        items = state.streets,
                        key = { it.id }
                    ) { street ->
                        ListItem(
                            headlineContent = {
                                Text(street.name)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchEmptyPreview() {
    UdukaartTheme {
        SearchScreen(
            state = SearchUiState.Empty(),
            onQueryChange = {},
            onClearQuery = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchNoResultsPreview() {
    UdukaartTheme {
        SearchScreen(
            state = SearchUiState.Empty("XYZ"),
            onQueryChange = {},
            onClearQuery = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchFoundPreview() {
    UdukaartTheme {
        SearchScreen(
            state = SearchUiState.Found(
                query = "tänav",
                streets = listOf(
                    Street("Riia tänav", 1L),
                    Street("Võru tänav", 3L),
                    Street("Rüütli tänav", 4L)
                )
            ),
            onQueryChange = {},
            onClearQuery = {}
        )
    }
}