package com.example.udukaart

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.udukaart.ui.theme.UdukaartTheme

@Composable
fun AlbumScreenRoute(
    onOpenPhoto: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val application =
        LocalContext.current.applicationContext
                as UdukaartApplication

    val viewModel: AlbumViewModel = viewModel(
        factory = AlbumViewModel.factory(
            application.container.albumRepository
        )
    )

    val state by viewModel.uiState
        .collectAsStateWithLifecycle()

    val message by viewModel.message
        .collectAsStateWithLifecycle()

    val snackbarHostState = remember {
        SnackbarHostState()
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = {
            SnackbarHost(snackbarHostState)
        }
    ) { innerPadding ->
        AlbumScreen(
            state = state,
            onPhotoClick = { photoId ->
                onOpenPhoto(photoId)
            },
            onPhotoSelected =
                viewModel::onPhotoSelected,
            modifier =
                Modifier.padding(innerPadding)
        )
    }
}

@Composable
fun AlbumScreen(
    state: AlbumScreenState,
    onPhotoClick: (Int) -> Unit,
    onPhotoSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Album",
            style =
                MaterialTheme.typography.headlineSmall
        )

        Button(
            onClick = {
                context.startActivity(
                    Intent(
                        context,
                        CollageActivity::class.java
                    )
                )
            }
        ) {
            Text("Loo fotokollaaž")
        }

        when (state) {
            AlbumScreenState.Loading -> {
                CircularProgressIndicator()
                Text("Fotode laadimine...")
            }

            is AlbumScreenState.Empty -> {
                Text(state.reason)
            }

            is AlbumScreenState.Error -> {
                Text(
                    text = "Viga: ${state.message}",
                    color =
                        MaterialTheme.colorScheme.error
                )
            }

            is AlbumScreenState.Ready -> {
                LazyColumn(
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = state.photos,
                        key = { it.id }
                    ) { photo ->
                        Button(
                            onClick = {
                                onPhotoClick(photo.id)
                            }
                        ) {
                            Text(photo.label)
                        }
                    }

                    item {
                        Button(
                            onClick = onPhotoSelected
                        ) {
                            Text("Vali foto")
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AlbumLoadingPreview() {
    UdukaartTheme {
        AlbumScreen(
            state = AlbumScreenState.Loading,
            onPhotoClick = {},
            onPhotoSelected = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AlbumEmptyPreview() {
    UdukaartTheme {
        AlbumScreen(
            state = AlbumScreenState.Empty(
                reason = "Ühtegi fotot pole lisatud."
            ),
            onPhotoClick = {},
            onPhotoSelected = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AlbumErrorPreview() {
    UdukaartTheme {
        AlbumScreen(
            state = AlbumScreenState.Error(
                message =
                    "Fotode laadimine ebaõnnestus."
            ),
            onPhotoClick = {},
            onPhotoSelected = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AlbumReadyPreview() {
    UdukaartTheme {
        AlbumScreen(
            state = AlbumScreenState.Ready(
                photos = listOf(
                    PhotoItem(1, "Foto 1"),
                    PhotoItem(2, "Foto 2"),
                    PhotoItem(3, "Foto 3")
                )
            ),
            onPhotoClick = {},
            onPhotoSelected = {}
        )
    }
}