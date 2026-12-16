package com.example.udukaart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.udukaart.ui.theme.UdukaartTheme

data class Street(
    val name: String,
    val id: Long = 0L,
    val fullyWalked: Boolean = false,
    val meters: Double = 1000.0,
    val walkedMeters: Double = if (fullyWalked) meters else 0.0
)

data class PhotoItem(val id: Int, val label: String)

@Composable
fun CityCard(
    city: String,
    percent: Double,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Text(
            text = city,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "%.1f%%".format(percent),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreetScreen(
    streets: List<Street>,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text("Udukaart") })
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding
        ) {
            items(streets) { street ->
                ListItem(
                    headlineContent = { Text(street.name) }
                )
            }
        }
    }
}

@Composable
fun PhotoList(
    photos: List<PhotoItem>,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier) {
        items(
            items = photos,
            key = { it.id }
        ) { photo ->
            ListItem(
                headlineContent = { Text(photo.label) }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CityCardLightPreview() {
    UdukaartTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        CityCard("Tallinn", 45.0)
    }
}

@Preview(showBackground = true)
@Composable
private fun CityCardDarkPreview() {
    UdukaartTheme(
        darkTheme = true,
        dynamicColor = false
    ) {
        CityCard("Tallinn", 45.0)
    }
}

@Preview(
    showBackground = true,
    widthDp = 360,
    heightDp = 640
)
@Composable
private fun StreetScreenPreview() {
    UdukaartTheme(dynamicColor = false) {
        StreetScreen(
            List(20) { Street("Tänav ${it + 1}") }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PhotoListPreview() {
    UdukaartTheme(dynamicColor = false) {
        PhotoList(
            listOf(
                PhotoItem(1, "Foto 1"),
                PhotoItem(2, "Foto 2"),
                PhotoItem(3, "Foto 3")
            )
        )
    }
}