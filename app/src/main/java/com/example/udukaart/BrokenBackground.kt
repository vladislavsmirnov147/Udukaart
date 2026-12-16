package com.example.udukaart

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.UUID
import java.util.concurrent.TimeUnit

const val VISIT_CHECK_WORK = "udukaart-visit-check"
const val EXTRA_VISIT_ID = "com.example.udukaart.VISIT_ID"
const val VISIT_REPORT_GROUP = "udukaart-visits"

private const val VISIT_CHANNEL = "visit-notices"
private const val VISIT_START_ID = 2101
private const val VISIT_SUMMARY_ID = 2102

suspend fun closeVisitIfOver(
    database: UdukaartDatabase,
    nowMillis: Long
): Pair<Long, Double>? =
    database.withTransaction {
        val dao = database.visitDao()

        val open = dao.open()
            ?: return@withTransaction null

        if (!isVisitOver(open, nowMillis)) {
            return@withTransaction null
        }

        dao.end(
            open.id,
            open.lastNewAtMillis + VISIT_END_MS
        )

        open.id to open.openedMeters
    }

fun scheduleVisitCheck(context: Context): UUID {
    val request =
        OneTimeWorkRequestBuilder<VisitCheckWorker>()
            .setInitialDelay(
                VISIT_END_MS,
                TimeUnit.MILLISECONDS
            )
            .build()

    WorkManager.getInstance(context)
        .enqueueUniqueWork(
            VISIT_CHECK_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        ).result.get()

    return request.id
}

class VisitCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app =
            applicationContext as UdukaartApplication

        val closed = closeVisitIfOver(
            app.container.database,
            System.currentTimeMillis()
        ) ?: return Result.success()

        VisitAlerts(applicationContext)
            .showReport(
                closed.first,
                closed.second.toInt()
            )

        return Result.success()
    }
}

class VisitAlerts(
    private val context: Context
) {
    private val manager =
        NotificationManagerCompat.from(context)

    init {
        context.getSystemService(
            NotificationManager::class.java
        ).createNotificationChannel(
            NotificationChannel(
                VISIT_CHANNEL,
                "Külastused",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                lockscreenVisibility =
                    Notification.VISIBILITY_PRIVATE
            }
        )
    }

    fun openVisit(visitId: Long): PendingIntent {
        val intent = Intent(
            context,
            VisitReportActivity::class.java
        )
            .setAction(Intent.ACTION_VIEW)
            .setData(
                Uri.parse(
                    "udukaart://visit/$visitId"
                )
            )
            .addFlags(
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            .putExtra(
                EXTRA_VISIT_ID,
                visitId
            )

        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or
                    PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun builder(
        title: String,
        text: String
    ): NotificationCompat.Builder =
        NotificationCompat.Builder(
            context,
            VISIT_CHANNEL
        )
            .setSmallIcon(
                android.R.drawable.ic_menu_compass
            )
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setVisibility(
                NotificationCompat.VISIBILITY_PRIVATE
            )

    fun startNotification(): Notification =
        builder(
            "Külastus algas",
            "Avastad uut ala"
        )
            .setVisibility(
                NotificationCompat.VISIBILITY_SECRET
            )
            .build()

    fun reportNotification(
        visitId: Long,
        meters: Int
    ): Notification =
        builder(
            "Külastuse aruanne",
            "Avatud $meters meetrit"
        )
            .setContentIntent(openVisit(visitId))
            .setGroup(VISIT_REPORT_GROUP)
            .build()

    fun summaryNotification(): Notification =
        builder(
            "Külastused",
            "Külastuste aruanded"
        )
            .setGroup(VISIT_REPORT_GROUP)
            .setGroupSummary(true)
            .build()

    @SuppressLint("MissingPermission")
    fun showStart() {
        if (manager.areNotificationsEnabled()) {
            manager.notify(
                VISIT_START_ID,
                startNotification()
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun showReport(
        visitId: Long,
        meters: Int
    ) {
        if (!manager.areNotificationsEnabled()) {
            return
        }

        manager.cancel(VISIT_START_ID)

        manager.notify(
            "visit-$visitId",
            2200,
            reportNotification(
                visitId,
                meters
            )
        )

        manager.notify(
            VISIT_SUMMARY_ID,
            summaryNotification()
        )
    }
}

interface DiscoveryActions {
    suspend fun save(enabled: Boolean)
    fun permissionsGranted(): Boolean
    fun subscribe()
    fun unsubscribe()
    fun stopRecording()
}

suspend fun onDiscoverySwitch(
    on: Boolean,
    actions: DiscoveryActions
) {
    actions.save(on)

    if (on && actions.permissionsGranted()) {
        actions.subscribe()
    } else {
        actions.unsubscribe()
        actions.stopRecording()
    }
}