package com.example.udukaart

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

const val CHAIN_NAME = "udukaart-work-chain"
const val CHAIN_STEP = "step"
const val CHAIN_PERCENT = "percent"
const val CHAIN_ERROR = "error"

enum class ChainStep(
    val title: String
) {
    DOWNLOAD("Andmete laadimine"),
    PROCESS("Andmete töötlemine"),
    SAVE("Andmete salvestamine")
}

fun chainPlan(): List<ChainStep> =
    listOf(
        ChainStep.DOWNLOAD,
        ChainStep.PROCESS,
        ChainStep.SAVE
    )

fun chainProgress(
    step: ChainStep,
    stepPercent: Int
): Int {
    val plan = chainPlan()
    val index = plan.indexOf(step)

    return (
            (index * 100 +
                    stepPercent.coerceIn(0, 100)) /
                    plan.size
            )
}

enum class ChainState {
    WAITING,
    RUNNING,
    SUCCESS,
    FAILED,
    CANCELLED,
    BLOCKED
}

fun canStartChainStep(
    step: ChainStep,
    states: Map<ChainStep, ChainState>
): Boolean {
    val plan = chainPlan()
    val index = plan.indexOf(step)

    return plan.take(index).all {
        states[it] == ChainState.SUCCESS
    }
}

class ChainWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val stepName =
            inputData.getString(CHAIN_STEP)
                ?: return Result.failure(
                    workDataOf(
                        CHAIN_ERROR to
                                "Töö samm puudub"
                    )
                )

        val step = try {
            ChainStep.valueOf(stepName)
        } catch (e: IllegalArgumentException) {
            return Result.failure(
                workDataOf(
                    CHAIN_ERROR to
                            "Tundmatu töö samm"
                )
            )
        }

        return try {
            for (percent in 0..100 step 5) {
                coroutineContext.ensureActive()

                setProgress(
                    workDataOf(
                        CHAIN_STEP to step.name,
                        CHAIN_PERCENT to
                                chainProgress(
                                    step,
                                    percent
                                )
                    )
                )

                delay(150)
            }

            Result.success(
                workDataOf(
                    CHAIN_STEP to step.name,
                    CHAIN_PERCENT to
                            chainProgress(step, 100)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                workDataOf(
                    CHAIN_STEP to step.name,
                    CHAIN_ERROR to
                            "${step.title} ebaõnnestus"
                )
            )
        }
    }
}

fun startWorkChain(context: Context) {
    val download =
        OneTimeWorkRequestBuilder<ChainWorker>()
            .setInputData(
                workDataOf(
                    CHAIN_STEP to
                            ChainStep.DOWNLOAD.name
                )
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(
                        NetworkType.CONNECTED
                    )
                    .build()
            )
            .addTag(ChainStep.DOWNLOAD.name)
            .build()

    val process =
        OneTimeWorkRequestBuilder<ChainWorker>()
            .setInputData(
                workDataOf(
                    CHAIN_STEP to
                            ChainStep.PROCESS.name
                )
            )
            .addTag(ChainStep.PROCESS.name)
            .build()

    val save =
        OneTimeWorkRequestBuilder<ChainWorker>()
            .setInputData(
                workDataOf(
                    CHAIN_STEP to
                            ChainStep.SAVE.name
                )
            )
            .addTag(ChainStep.SAVE.name)
            .build()

    WorkManager.getInstance(context)
        .beginUniqueWork(
            CHAIN_NAME,
            ExistingWorkPolicy.REPLACE,
            download
        )
        .then(process)
        .then(save)
        .enqueue()
}

fun cancelWorkChain(context: Context) {
    WorkManager.getInstance(context)
        .cancelUniqueWork(CHAIN_NAME)
}