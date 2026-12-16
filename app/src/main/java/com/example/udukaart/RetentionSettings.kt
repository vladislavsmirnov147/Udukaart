package com.example.udukaart

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

@Composable
fun RetentionSettings() {
    val context = LocalContext.current

    val prefs = remember(context) {
        context.getSharedPreferences(
            RETENTION_PREFS,
            Context.MODE_PRIVATE
        )
    }

    var lastSuccess by remember {
        mutableLongStateOf(0L)
    }

    var deleted by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(prefs) {
        while (true) {
            lastSuccess = prefs.getLong(
                RETENTION_LAST_SUCCESS,
                0L
            )

            deleted = prefs.getInt(
                "last_deleted",
                0
            )

            delay(1000)
        }
    }

    Column {
        Text("Andmete säilitamine")

        Text(
            "Toorpunktide säilitusaeg: " +
                    "${RETENTION_MS / 86400000L} päeva"
        )

        Text(
            if (lastSuccess == 0L) {
                "Koristust pole veel tehtud"
            } else {
                "Viimane koristus: " +
                        DateFormat
                            .getDateTimeInstance()
                            .format(Date(lastSuccess))
            }
        )

        Text("Kustutatud punktid: $deleted")

        Text(
            "Avatud meetrid ja külastused säilivad"
        )
    }
}