package com.example.udukaart

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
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
                    CityPickerScreen(
                        cities = listOf(
                            "Tartu",
                            "Tallinn",
                            "Pärnu",
                            "Narva"
                        ),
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
    LazyColumn(
        modifier = modifier.fillMaxSize()
    ) {
        items(
            items = cities,
            key = { it }
        ) { city ->
            ListItem(
                headlineContent = {
                    Text(city)
                },
                modifier = Modifier.clickable {
                    onCitySelected(city)
                }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CityPickerPreview() {
    UdukaartTheme(dynamicColor = false) {
        CityPickerScreen(
            cities = listOf("Tallinn", "Tartu", "Pärnu", "Narva"),
            onCitySelected = {}
        )
    }
}