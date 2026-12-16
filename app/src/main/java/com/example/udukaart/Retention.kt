package com.example.udukaart

import android.content.Context
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

const val RETENTION_MS = 30L * 24 * 60 * 60 * 1000

const val RETENTION_WORK = "udukaart-retention"
const val RETENTION_CATCH_UP = "udukaart-retention-catch-up"
const val RETENTION_PREFS = "retention_settings"
const val RETENTION_LAST_SUCCESS = "last_success"

fun retentionExpired(
    pointTime: Long,
    now: Long
): Boolean {
    return pointTime <= now - RETENTION_MS
}

fun retentionContains(
    point: PointEntity,
    bounds: BoundingBox
): Boolean {
    return point.latitude in
            bounds.minLat..bounds.maxLat &&
            point.longitude in
            bounds.minLon..bounds.maxLon
}

fun retentionIds(
    points: List<PointEntity>,
    downloadedBounds: List<BoundingBox>,
    processedIds: Set<Long>,
    now: Long
): List<Long> {
    return points.filter { point ->
        retentionExpired(
            point.timeMillis,
            now
        ) &&
                point.id in processedIds &&
                downloadedBounds.any {
                    retentionContains(point, it)
                }
    }.map {
        it.id
    }.distinct()
}

fun retentionDue(
    lastSuccess: Long?,
    now: Long
): Boolean {
    return lastSuccess == null ||
            retentionExpired(lastSuccess, now)
}

suspend fun retentionDownloadedBounds(
    database: UdukaartDatabase
): List<BoundingBox> {
    val dao = database.cityDownloadDao()

    val result = mutableListOf<BoundingBox>()

    for ((name, cityId) in DOWNLOAD_CITY_IDS) {
        val bounds =
            DOWNLOAD_BOXES[name] ?: continue

        val tiles = tilesOf(bounds)

        val saved =
            dao.savedTiles(cityId).toSet()

        if (
            tiles.isNotEmpty() &&
            tiles.indices.all { it in saved }
        ) {
            result.add(bounds)
        }
    }

    return result
}

suspend fun cleanExpiredPoints(
    database: UdukaartDatabase,
    cipher: SecretCipher,
    now: Long,
    processedIds: Set<Long>
): Int {
    return database.withTransaction {
        val dao = database.encryptedPointDao()

        val bounds =
            retentionDownloadedBounds(database)

        val encryption = PointEncryption(cipher)

        val points = dao.retentionCandidates(
            now - RETENTION_MS
        ).filter {
            it.id in processedIds
        }.map {
            encryption.decrypt(it)
        }

        val ids = retentionIds(
            points,
            bounds,
            processedIds,
            now
        )

        var deleted = 0

        for (batch in ids.chunked(500)) {
            deleted += dao.deleteRetentionPoints(
                batch
            )
        }

        deleted
    }
}

class RetentionWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext
                    as UdukaartApplication

            val prefs = applicationContext
                .getSharedPreferences(
                    RETENTION_PREFS,
                    Context.MODE_PRIVATE
                )

            val deleted = cleanExpiredPoints(
                database = app.container.database,
                cipher = AesSecretCipher(pointsKey()),
                now = System.currentTimeMillis(),
                processedIds = emptySet()
            )

            val saved = prefs.edit()
                .putLong(
                    RETENTION_LAST_SUCCESS,
                    System.currentTimeMillis()
                )
                .putInt(
                    "last_deleted",
                    deleted
                )
                .commit()

            if (saved) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

fun scheduleRetention(context: Context) {
    val manager =
        WorkManager.getInstance(context)

    val periodic =
        PeriodicWorkRequestBuilder<RetentionWorker>(
            7,
            TimeUnit.DAYS
        ).build()

    manager.enqueueUniquePeriodicWork(
        RETENTION_WORK,
        ExistingPeriodicWorkPolicy.KEEP,
        periodic
    )

    val prefs = context.getSharedPreferences(
        RETENTION_PREFS,
        Context.MODE_PRIVATE
    )

    val lastSuccess = if (
        prefs.contains(RETENTION_LAST_SUCCESS)
    ) {
        prefs.getLong(
            RETENTION_LAST_SUCCESS,
            0L
        )
    } else {
        null
    }

    if (
        retentionDue(
            lastSuccess,
            System.currentTimeMillis()
        )
    ) {
        manager.enqueueUniqueWork(
            RETENTION_CATCH_UP,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RetentionWorker>()
                .build()
        )
    }
}