package com.example.udukaart

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.udukaart.ui.theme.UdukaartTheme
import java.text.DateFormat
import java.util.Date

class VisitReportActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val id = intent.getLongExtra(
            EXTRA_VISIT_ID,
            -1L
        )

        val database =
            (application as UdukaartApplication)
                .container.database

        setContent {
            UdukaartTheme {
                var visit by remember {
                    mutableStateOf<VisitEntity?>(null)
                }

                var loading by remember {
                    mutableStateOf(true)
                }

                LaunchedEffect(id) {
                    try {
                        visit = database.visitDao().visit(id)
                    } finally {
                        loading = false
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "Külastuse aruanne",
                        style = MaterialTheme.typography.headlineSmall
                    )

                    val current = visit

                    when {
                        loading -> Text("Laadimine")

                        current == null ->
                            Text("Külastust ei leitud")

                        else -> {
                            Text("Külastus: ${current.id}")

                            Text(
                                "Avatud meetrid: ${current.openedMeters}"
                            )

                            Text(
                                "Algus: " +
                                        formatVisitTime(
                                            current.startedAtMillis
                                        )
                            )

                            Text(
                                "Lõpp: " +
                                        formatVisitTime(
                                            current.endedAtMillis
                                        )
                            )
                        }
                    }

                    Button(
                        onClick = { finish() }
                    ) {
                        Text("Tagasi")
                    }
                }
            }
        }
    }

    private fun formatVisitTime(
        time: Long?
    ): String =
        time?.let {
            DateFormat.getDateTimeInstance()
                .format(Date(it))
        } ?: "Kestab"
}