package com.example.udukaart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import androidx.work.WorkManager

@Composable
fun WorkChainScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val manager = remember(context) {
        WorkManager.getInstance(context)
    }

    val flow = remember(manager) {
        manager.getWorkInfosForUniqueWorkFlow(
            CHAIN_NAME
        )
    }

    val works by flow.collectAsState(
        initial = emptyList()
    )

    val running = works.firstOrNull {
        it.state == WorkInfo.State.RUNNING
    }

    val waiting = works.firstOrNull {
        it.state == WorkInfo.State.ENQUEUED
    }

    val failed = works.firstOrNull {
        it.state == WorkInfo.State.FAILED
    }

    val cancelled = works.any {
        it.state == WorkInfo.State.CANCELLED
    }

    val completed =
        works.isNotEmpty() &&
                works.all {
                    it.state ==
                            WorkInfo.State.SUCCEEDED
                }

    val active = works.any {
        !it.state.isFinished
    }

    val current = running ?: waiting

    val currentStep = ChainStep.entries
        .firstOrNull {
            current?.tags?.contains(
                it.name
            ) == true
        }

    val completedProgress = works
        .filter {
            it.state == WorkInfo.State.SUCCEEDED
        }
        .maxOfOrNull {
            it.outputData.getInt(
                CHAIN_PERCENT,
                0
            )
        } ?: 0

    val progress = if (completed) {
        100
    } else {
        maxOf(
            completedProgress,
            running?.progress?.getInt(
                CHAIN_PERCENT,
                0
            ) ?: 0
        )
    }

    val message = when {
        failed != null ->
            failed.outputData.getString(
                CHAIN_ERROR
            ) ?: "Töö ebaõnnestus"

        completed ->
            "Kõik tööd lõpetatud"

        cancelled && !active ->
            "Töö katkestatud"

        running != null ->
            currentStep?.title ?: "Töö käib"

        waiting != null ->
            "Ootab: ${currentStep?.title.orEmpty()}"

        else ->
            "Töö pole alanud"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Taustatööde ahel",
            style =
                MaterialTheme.typography.titleLarge
        )

        Text(message)

        Text("$progress%")

        LinearProgressIndicator(
            progress = {
                progress / 100f
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            horizontalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {
            Button(
                enabled = !active,
                onClick = {
                    startWorkChain(context)
                }
            ) {
                Text("Alusta")
            }

            Button(
                enabled = active,
                onClick = {
                    cancelWorkChain(context)
                }
            ) {
                Text("Katkesta")
            }
        }
    }
}