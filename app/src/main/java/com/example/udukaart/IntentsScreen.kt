package com.example.udukaart

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

@Composable
fun IntentsScreen(
    modifier: Modifier = Modifier,
    onOpenMap: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val application = context.applicationContext as UdukaartApplication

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
    val totalMeters = streets.sumOf { it.meters }
    val walkedMeters = streets.sumOf { it.walkedMeters }

    val percent = if (totalMeters > 0) {
        (walkedMeters / totalMeters * 100).roundToInt()
    } else {
        0
    }

    val progressText = stringResource(
        R.string.street_progress_summary,
        completed,
        streets.size
    )

    val padding = dimensionResource(R.dimen.city_card_padding)
    val spacing = dimensionResource(R.dimen.city_card_spacing)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Text(
            text = stringResource(R.string.intents_title),
            style = MaterialTheme.typography.headlineSmall
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing)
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

        CityCard(
            cityName = selectedCity,
            percent = percent,
            walkedMeters = walkedMeters.roundToInt(),
            onShare = {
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
                        context.getString(R.string.city_card_share)
                    )
                )
            },
            onOpenMap = {
                onOpenMap(selectedCity)
            }
        )
    }
}