package com.example.udukaart

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun IntentsScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val application =
        context.applicationContext as UdukaartApplication

    val streetsFlow = remember(application) {
        application.container.streetRepository.streets("Tartu")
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

        Text("Tartu")
        Text(progressText)

        Button(
            enabled = streets.isNotEmpty(),
            onClick = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Tartu: $progressText"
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