package com.example.udukaart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.udukaart.ui.theme.UdukaartTheme

@Composable
fun MapRoute(
    modifier: Modifier = Modifier,
    cityName: String = "Tartu",
    onCityPickerClick: () -> Unit = {}
) {
    val state = rememberMapControlsState()

    MapScreen(
        selectedPhotoId = state.selectedPhotoId,
        albumOpen = state.albumOpen,
        onPhotoClick = state::selectPhoto,
        onAlbumClick = state::toggleAlbum,
        modifier = modifier,
        cityName = cityName,
        onCityPickerClick = onCityPickerClick
    )
}

@Composable
fun MapScreen(
    selectedPhotoId: String?,
    albumOpen: Boolean,
    onPhotoClick: (String) -> Unit,
    onAlbumClick: () -> Unit,
    modifier: Modifier = Modifier,
    cityName: String = "Tartu",
    onCityPickerClick: () -> Unit = {},
    streets: List<Street> = emptyList()
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Udukaart",
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            text = cityName,
            style = MaterialTheme.typography.titleLarge
        )

        Button(onClick = onCityPickerClick) {
            Text("Vali linn")
        }

        if (streets.isNotEmpty()) {
            Text(
                text = "Tänavad",
                style = MaterialTheme.typography.titleMedium
            )

            streets.forEach { street ->
                Text(
                    text = street.name,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Button(onClick = onAlbumClick) {
            Text(
                if (albumOpen) "Sulge album"
                else "Ava album"
            )
        }

        if (albumOpen) {
            listOf("1", "2", "3").forEach { id ->
                OutlinedButton(
                    onClick = { onPhotoClick(id) }
                ) {
                    Text(
                        if (selectedPhotoId == id)
                            "Foto $id – valitud"
                        else
                            "Foto $id"
                    )
                }
            }
        }

        Text(
            text = selectedPhotoId?.let {
                "Valitud foto: $it"
            } ?: "Fotot pole valitud"
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MapRoutePreview() {
    UdukaartTheme {
        MapRoute()
    }
}

@Preview(showBackground = true)
@Composable
private fun MapScreenSelectedPreview() {
    UdukaartTheme {
        MapScreen(
            selectedPhotoId = "1",
            albumOpen = true,
            onPhotoClick = {},
            onAlbumClick = {},
            cityName = "Tartu"
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MapScreenCityPreview() {
    UdukaartTheme {
        MapScreen(
            selectedPhotoId = null,
            albumOpen = false,
            onPhotoClick = {},
            onAlbumClick = {},
            cityName = "Tallinn"
        )
    }
}