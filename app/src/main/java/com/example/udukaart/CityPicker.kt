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
import kotlinx.coroutines.delay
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

    val database = application.container.database

    val api = remember(application) {
        application.container.overpassApi
    }

    val repository = remember(database, api) {
        CityRepository(database, api)
    }

    val cache = remember(database, api) {
        CacheRepository(database, api)
    }

    val models = cities.map { city ->
        viewModel<CityDownloadViewModel>(
            key = "download_$city"
        ) {
            CityDownloadViewModel(repository, city)
        }
    }

    LaunchedEffect(cache) {
        cache.refreshAll()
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
                cache = cache,
                onCitySelected = onCitySelected
            )
        }
    }
}

@Composable
fun CityDownloadCard(
    city: String,
    model: CityDownloadViewModel,
    cache: CacheRepository,
    onCitySelected: (String) -> Unit
) {
    val cityId = DOWNLOAD_CITY_IDS.getValue(city)

    val state by model.state.collectAsStateWithLifecycle()

    val streetCount by model.streetCount
        .collectAsStateWithLifecycle(initialValue = 0)

    val cityData by remember(cache, cityId) {
        cache.city(cityId)
    }.collectAsStateWithLifecycle(initialValue = null)

    val streets by remember(cache, cityId) {
        cache.streets(cityId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val refreshState by cache.refreshState(cityId)
        .collectAsStateWithLifecycle()

    var now by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L)
        }
    }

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

            val refreshedAt = cityData?.refreshedAtMillis

            if (refreshedAt != null) {
                val minutes =
                    ((now - refreshedAt) / 60_000L)
                        .coerceAtLeast(0L)

                Text(
                    stringResource(
                        R.string.cache_age,
                        minutes
                    )
                )
            } else {
                Text(
                    stringResource(R.string.cache_no_date)
                )
            }

            when (val refresh = refreshState) {
                RefreshState.Idle -> Unit

                RefreshState.Refreshing -> {
                    Text(
                        stringResource(R.string.cache_refreshing)
                    )

                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                RefreshState.Ready -> {
                    Text(
                        stringResource(R.string.cache_ready)
                    )
                }

                is RefreshState.Failed -> {
                    Text(
                        stringResource(R.string.cache_failed),
                        color = MaterialTheme.colorScheme.error
                    )

                    Text(stringResource(refresh.message))
                }
            }

            when (val current = state) {
                CityDownloadState.Idle -> {
                    if (refreshedAt == null &&
                        refreshState != RefreshState.Refreshing
                    ) {
                        Button(onClick = model::download) {
                            Text(
                                stringResource(R.string.download_start)
                            )
                        }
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
                                current.saved.toFloat() / current.total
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

            streets.take(5).forEach { street ->
                Text(street.name)
            }

            TextButton(
                onClick = { onCitySelected(city) }
            ) {
                Text(city)
            }
        }
    }
}