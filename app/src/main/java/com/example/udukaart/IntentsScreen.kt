package com.example.udukaart

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun IntentsScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val application =
        context.applicationContext as UdukaartApplication

    var selectedCity by rememberSaveable {
        mutableStateOf("Tartu")
    }

    val cityPickerLauncher = rememberLauncherForActivityResult(
        contract = PickCity()
    ) { city ->
        if (city != null) {
            selectedCity = city
        }
    }

    val streetsFlow = remember(application, selectedCity) {
        application.container.streetRepository.streets(selectedCity)
    }

    val streets by streetsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    val completed = streets.count { it.fullyWalked }

    val progressText = context.getString(
        R.string.street_progress_summary,
        completed,
        streets.size
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Kavatsused",
            style = MaterialTheme.typography.headlineSmall
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.city_label)
            )

            Button(
                onClick = {
                    cityPickerLauncher.launch(selectedCity)
                }
            ) {
                Text(selectedCity)
            }
        }

        Text(progressText)

        Button(
            enabled = streets.isNotEmpty(),
            onClick = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "$selectedCity: $progressText"
                    )
                }

                context.startActivity(
                    Intent.createChooser(
                        shareIntent,
                        "Jaga edenemist"
                    )
                )
            }
        ) {
            Text("Jaga edenemist")
        }
    }
}