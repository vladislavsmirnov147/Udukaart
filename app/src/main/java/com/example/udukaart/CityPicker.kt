package com.example.udukaart

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.udukaart.ui.theme.UdukaartTheme
import kotlinx.serialization.Serializable

const val EXTRA_CITY = "com.example.udukaart.EXTRA_CITY"

class CityPickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            UdukaartTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    CityPickerRoute(
                        onCitySelected = { city ->
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(EXTRA_CITY, city)
                            )
                            finish()
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Serializable
object CityPickerDestination

@Composable
fun CityPickerRoute(
    onCitySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    CityPickerScreen(
        cities = listOf("Tallinn", "Tartu", "Pärnu", "Narva"),
        onCitySelected = onCitySelected,
        modifier = modifier
    )
}

@Composable
fun CityPickerScreen(
    cities: List<String>,
    onCitySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val application =
        context.applicationContext as UdukaartApplication

    val repository = remember(application) {
        CityRepository(
            application.container.database,
            buildPreviewApi()
        )
    }

    val models = cities.map { city ->
        viewModel<CityDownloadViewModel>(
            key = "download_$city"
        ) {
            CityDownloadViewModel(repository, city)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(cities, key = { it }) { city ->
            CityDownloadCard(
                city = city,
                model = models[cities.indexOf(city)],
                onCitySelected = onCitySelected
            )
        }
    }
}

@Composable
fun CityDownloadCard(
    city: String,
    model: CityDownloadViewModel,
    onCitySelected: (String) -> Unit
) {
    val state by model.state.collectAsStateWithLifecycle()

    val streetCount by model.streetCount
        .collectAsStateWithLifecycle(initialValue = 0)

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = city,
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                stringResource(
                    R.string.download_streets,
                    streetCount
                )
            )

            when (val current = state) {
                CityDownloadState.Idle -> {
                    Text(
                        stringResource(R.string.download_idle)
                    )

                    Button(onClick = model::download) {
                        Text(
                            stringResource(R.string.download_start)
                        )
                    }
                }

                is CityDownloadState.Loading -> {
                    Text(
                        stringResource(
                            R.string.download_progress,
                            current.saved,
                            current.total
                        )
                    )

                    LinearProgressIndicator(
                        progress = {
                            if (current.total > 0) {
                                current.saved.toFloat() /
                                        current.total
                            } else {
                                0f
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(onClick = model::cancel) {
                        Text(
                            stringResource(R.string.download_cancel)
                        )
                    }
                }

                is CityDownloadState.Failed -> {
                    Text(
                        text = stringResource(current.message),
                        color = MaterialTheme.colorScheme.error
                    )

                    Button(onClick = model::download) {
                        Text(
                            stringResource(R.string.download_retry)
                        )
                    }
                }

                CityDownloadState.Ready -> {
                    Text(
                        stringResource(R.string.download_ready)
                    )
                }
            }

            TextButton(
                onClick = { onCitySelected(city) }
            ) {
                Text(city)
            }
        }
    }
}