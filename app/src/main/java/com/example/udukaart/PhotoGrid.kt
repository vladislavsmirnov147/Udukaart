package com.example.udukaart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.udukaart.ui.theme.UdukaartTheme

sealed interface PhotoGridState {
    object Loading : PhotoGridState

    object Empty : PhotoGridState

    data class Filled(
        val photos: List<PhotoItem>
    ) : PhotoGridState
}

@Composable
fun PhotoGrid(
    state: PhotoGridState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(8.dp)
) {
    when (state) {
        PhotoGridState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        PhotoGridState.Empty -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.photo_grid_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
        }

        is PhotoGridState.Filled -> {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(
                    minSize = 140.dp
                ),
                modifier = modifier.fillMaxSize(),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = state.photos,
                    key = { it.id }
                ) { photo ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = photo.label,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 320,
    heightDp = 360
)
@Composable
private fun PhotoGridLoadingPreview() {
    UdukaartTheme(dynamicColor = false) {
        PhotoGrid(state = PhotoGridState.Loading)
    }
}

@Preview(
    showBackground = true,
    widthDp = 320,
    heightDp = 360
)
@Composable
private fun PhotoGridEmptyPreview() {
    UdukaartTheme(dynamicColor = false) {
        PhotoGrid(state = PhotoGridState.Empty)
    }
}

@Preview(
    name = "Kitsas",
    showBackground = true,
    widthDp = 320,
    heightDp = 360
)
@Preview(
    name = "Lai",
    showBackground = true,
    widthDp = 600,
    heightDp = 360
)
@Composable
private fun PhotoGridFilledPreview() {
    UdukaartTheme(dynamicColor = false) {
        PhotoGrid(
            state = PhotoGridState.Filled(
                photos = listOf(
                    PhotoItem(1, "Foto 1"),
                    PhotoItem(2, "Foto 2"),
                    PhotoItem(3, "Foto 3"),
                    PhotoItem(4, "Foto 4")
                )
            )
        )
    }
}