package com.example.udukaart

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.Serializable

@Serializable
data class SharedMapRoute(
    val cityName: String,
    val photoId: Int? = null
)

@Composable
fun SharedMapContent(
    route: SharedMapRoute,
    onCityPickerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val application = context.applicationContext
            as UdukaartApplication

    val viewModel: SharedMapViewModel = viewModel(
        factory = SharedMapViewModel.factory(
            cityName = route.cityName,
            photoId = route.photoId
        )
    )

    val snackbarHostState = remember {
        SnackbarHostState()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SharedMapEvent.PhotoMissing -> {
                    snackbarHostState.showSnackbar(
                        context.getString(
                            R.string.shared_photo_missing,
                            event.photoId
                        )
                    )
                }
            }
        }
    }

    val repository = application.container.streetRepository

    val streetsFlow = remember(repository, route.cityName) {
        repository.streets(route.cityName)
    }

    val streets by streetsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    var selectedPhotoId by rememberSaveable(
        route.cityName,
        route.photoId
    ) {
        mutableStateOf(
            route.photoId?.takeIf { it in 1..3 }?.toString()
        )
    }

    var albumOpen by rememberSaveable(
        route.cityName,
        route.photoId
    ) {
        mutableStateOf(selectedPhotoId != null)
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = {
            SnackbarHost(snackbarHostState)
        }
    ) { innerPadding ->
        MapScreen(
            selectedPhotoId = selectedPhotoId,
            albumOpen = albumOpen,
            onPhotoClick = { id ->
                selectedPhotoId = if (selectedPhotoId == id) {
                    null
                } else {
                    id
                }
            },
            onAlbumClick = {
                albumOpen = !albumOpen
            },
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            cityName = route.cityName,
            onCityPickerClick = onCityPickerClick,
            streets = streets
        )
    }
}