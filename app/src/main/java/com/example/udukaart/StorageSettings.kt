package com.example.udukaart

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

private const val DEFAULT_CEILING_MB = 500
private const val DEFAULT_WARNING_ENABLED = true

private val CEILING_MB = intPreferencesKey("ceiling_mb")
private val WARNING_ENABLED = booleanPreferencesKey("warning_enabled")

private val Context.storageDataStore by preferencesDataStore(
    name = "storage_settings",
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context,
                "storage_prefs",
                keysToMigrate = setOf("ceiling_mb")
            )
        )
    }
)

data class StoragePreferences(
    val ceilingMb: Int = DEFAULT_CEILING_MB,
    val warningEnabled: Boolean = DEFAULT_WARNING_ENABLED
)

class StorageSettings(context: Context) {

    private val dataStore =
        context.applicationContext.storageDataStore

    val settings: Flow<StoragePreferences> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                StoragePreferences(
                    ceilingMb = preferences[CEILING_MB]
                        ?: DEFAULT_CEILING_MB,
                    warningEnabled = preferences[WARNING_ENABLED]
                        ?: DEFAULT_WARNING_ENABLED
                )
            }

    suspend fun increaseCeiling() {
        dataStore.edit { preferences ->
            val current = preferences[CEILING_MB]
                ?: DEFAULT_CEILING_MB

            preferences[CEILING_MB] = current + 100
        }
    }

    suspend fun setWarningEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[WARNING_ENABLED] = enabled
        }
    }
}

private const val SEGMENT_BYTES = 128L
private const val SPAN_BYTES = 64L
private const val MB_BYTES = 1_000_000L

data class CityStorageUsage(
    val cityId: Long,
    val cityName: String,
    val bytes: Long,
    val openedMeters: Double
)

data class StorageUsage(
    val cities: List<CityStorageUsage> = emptyList()
) {
    val totalBytes: Long
        get() = cities.sumOf { it.bytes }
}

class StorageViewModel(
    private val settings: StorageSettings,
    private val dao: NetworkDao
) : ViewModel() {

    val preferences: StateFlow<StoragePreferences> =
        settings.settings.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            StoragePreferences()
        )

    val usage: StateFlow<StorageUsage> =
        dao.cityStorage()
            .map { rows ->
                StorageUsage(
                    cities = rows.map { row ->
                        CityStorageUsage(
                            cityId = row.cityId,
                            cityName = row.cityName,
                            bytes = row.segmentCount * SEGMENT_BYTES +
                                    row.spanCount * SPAN_BYTES,
                            openedMeters = row.openedMeters
                        )
                    }
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                StorageUsage()
            )

    fun increaseCeiling() {
        viewModelScope.launch {
            settings.increaseCeiling()
        }
    }

    fun setWarningEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setWarningEnabled(enabled)
        }
    }

    fun deleteCity(cityId: Long) {
        viewModelScope.launch {
            dao.deleteCity(cityId)
        }
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                StorageViewModel(
                    container.storageSettings,
                    container.database.networkDao()
                )
            }
        }
    }
}


data class StorageUiState(
    val preferences: StoragePreferences,
    val usage: StorageUsage
) {
    val showWarning: Boolean
        get() = preferences.warningEnabled &&
                usage.totalBytes > preferences.ceilingMb.toLong() * MB_BYTES
}

@Composable
fun StorageSettingsRoute(
    modifier: Modifier = Modifier
) {
    val application = LocalContext.current.applicationContext
            as UdukaartApplication

    val storageViewModel: StorageViewModel = viewModel(
        factory = StorageViewModel.factory(application.container)
    )

    val preferences by storageViewModel.preferences
        .collectAsStateWithLifecycle()

    val usage by storageViewModel.usage
        .collectAsStateWithLifecycle()

    StorageSettingsScreen(
        state = StorageUiState(preferences, usage),
        onIncreaseCeiling = storageViewModel::increaseCeiling,
        onWarningChange = storageViewModel::setWarningEnabled,
        onDeleteCity = storageViewModel::deleteCity,
        modifier = modifier
    )
}

@Composable
fun StorageSettingsScreen(
    state: StorageUiState,
    onIncreaseCeiling: () -> Unit,
    onWarningChange: (Boolean) -> Unit,
    onDeleteCity: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var cityToDelete by remember {
        mutableStateOf<CityStorageUsage?>(null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Salvestusruum",
            style = MaterialTheme.typography.headlineSmall
        )

        Text("Salvestusruumi lagi: ${state.preferences.ceilingMb} MB")

        Text("Kasutatud ruum: ${formatStorageMb(state.usage.totalBytes)} MB")

        Button(onClick = onIncreaseCeiling) {
            Text("Suurenda lage 100 MB võrra")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Näita hoiatust")

            Switch(
                checked = state.preferences.warningEnabled,
                onCheckedChange = onWarningChange
            )
        }

        if (state.showWarning) {
            Text(
                text = "Hoiatus: salvestusruumi lagi on ületatud!",
                color = MaterialTheme.colorScheme.error
            )
        }

        HorizontalDivider()

        Text(
            text = "Linnad",
            style = MaterialTheme.typography.titleLarge
        )

        if (state.usage.cities.isEmpty()) {
            Text("Salvestatud linnu ei ole.")
        }

        state.usage.cities.forEach { city ->
            Text(
                text = city.cityName,
                style = MaterialTheme.typography.titleMedium
            )

            Text("Ruumikulu: ${formatStorageMb(city.bytes)} MB")
            Text("Avatud meetrid: ${city.openedMeters} m")

            Button(
                onClick = { cityToDelete = city },
                enabled = state.usage.cities.size > 1
            ) {
                Text("Kustuta linn")
            }

            HorizontalDivider()
        }
    }

    cityToDelete?.let { city ->
        AlertDialog(
            onDismissRequest = { cityToDelete = null },
            title = { Text("Kustuta ${city.cityName}?") },
            text = {
                Text(
                    "Linna ${city.cityName} kustutamisel " +
                            "kaovad ka selle linna avatud meetrid."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = state.usage.cities.size > 1,
                    onClick = {
                        onDeleteCity(city.cityId)
                        cityToDelete = null
                    }
                ) {
                    Text("Kustuta")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { cityToDelete = null }
                ) {
                    Text("Loobu")
                }
            }
        )
    }
}

private fun formatStorageMb(bytes: Long): String {
    return String.format(
        Locale.getDefault(),
        "%.3f",
        bytes.toDouble() / MB_BYTES
    )
}