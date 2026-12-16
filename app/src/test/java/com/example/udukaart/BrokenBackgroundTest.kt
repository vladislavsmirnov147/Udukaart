package com.example.udukaart

import android.app.Application
import android.app.Notification
import android.content.Context
import androidx.room.Room
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class BrokenBackgroundTest {

    private lateinit var context: Context
    private lateinit var database: UdukaartDatabase

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()

        database = Room.inMemoryDatabaseBuilder(
            context,
            UdukaartDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun cleanup() {
        database.close()
    }

    @Test
    fun visitEndDoesNotDependOnWorkerTime() = runBlocking {
        val lastNew =
            (8L * 60L + 40L) * 60_000L

        val now =
            (11L * 60L + 40L) * 60_000L

        val id = database.visitDao().insert(
            VisitEntity(
                startedAtMillis = lastNew - 60_000L,
                lastNewAtMillis = lastNew,
                openedMeters = 120.0
            )
        )

        val result = closeVisitIfOver(
            database,
            now
        )

        val saved = database.visitDao().visit(id)!!

        assertNotNull(result)

        assertEquals(
            lastNew + VISIT_END_MS,
            saved.endedAtMillis!!
        )

        println("Last new meter: 08:40")
        println("Worker time: 11:40")
        println("Visit end: 09:10")
    }

    @Test
    fun visitDoesNotCloseTooEarly() = runBlocking {
        val lastNew = 1_000_000L

        val id = database.visitDao().insert(
            VisitEntity(
                startedAtMillis = lastNew,
                lastNewAtMillis = lastNew
            )
        )

        val result = closeVisitIfOver(
            database,
            lastNew + VISIT_END_MS - 1
        )

        assertNull(result)

        assertNull(
            database.visitDao()
                .visit(id)!!
                .endedAtMillis
        )
    }

    @Test
    fun visitClosesOnlyOnce() = runBlocking {
        val lastNew = 1_000_000L

        database.visitDao().insert(
            VisitEntity(
                startedAtMillis = lastNew,
                lastNewAtMillis = lastNew
            )
        )

        val now = lastNew + VISIT_END_MS

        assertNotNull(
            closeVisitIfOver(database, now)
        )

        assertNull(
            closeVisitIfOver(database, now)
        )
    }

    @Test
    fun secondWalkReplacesFirstCheck() {
        WorkManagerTestInitHelper
            .initializeTestWorkManager(context)

        val manager =
            WorkManager.getInstance(context)

        val first = scheduleVisitCheck(context)

        manager.getWorkInfoById(first)
            .get(10, TimeUnit.SECONDS)

        val second = scheduleVisitCheck(context)

        val secondInfo =
            manager.getWorkInfoById(second)
                .get(10, TimeUnit.SECONDS)

        val firstInfo =
            manager.getWorkInfoById(first)
                .get(10, TimeUnit.SECONDS)

        assertNotEquals(first, second)

        assertTrue(firstInfo == null || firstInfo.state == WorkInfo.State.CANCELLED)

        assertEquals(
            WorkInfo.State.ENQUEUED,
            secondInfo?.state
        )

        println("First check: ${firstInfo?.state}")
        println("Second check: ${secondInfo?.state}")
    }

    @Test
    fun reportsHaveDifferentPendingIntents() {
        val alerts = VisitAlerts(context)

        val first = alerts.openVisit(101)
        val second = alerts.openVisit(202)

        assertNotEquals(first, second)

        val firstIntent =
            shadowOf(first).savedIntent

        val secondIntent =
            shadowOf(second).savedIntent

        assertEquals(
            101L,
            firstIntent.getLongExtra(
                EXTRA_VISIT_ID,
                -1L
            )
        )

        assertEquals(
            202L,
            secondIntent.getLongExtra(
                EXTRA_VISIT_ID,
                -1L
            )
        )

        println("First report: 101")
        println("Second report: 202")
    }

    @Test
    fun startIsHiddenOnLockScreen() {
        val notification =
            VisitAlerts(context)
                .startNotification()

        assertEquals(
            Notification.VISIBILITY_SECRET,
            notification.visibility
        )
    }

    @Test
    fun reportsHaveGroupAndPrivateSummary() {
        val alerts = VisitAlerts(context)

        val first =
            alerts.reportNotification(101, 100)

        val second =
            alerts.reportNotification(202, 200)

        val summary =
            alerts.summaryNotification()

        assertEquals(
            VISIT_REPORT_GROUP,
            first.group
        )

        assertEquals(
            first.group,
            second.group
        )

        assertEquals(
            first.group,
            summary.group
        )

        assertTrue(
            summary.flags and
                    Notification.FLAG_GROUP_SUMMARY != 0
        )

        assertEquals(
            Notification.VISIBILITY_PRIVATE,
            summary.visibility
        )

        println("Report group: ${first.group}")
        println("Summary is private")
    }

    private class FakeActions(
        var granted: Boolean
    ) : DiscoveryActions {

        val calls = mutableListOf<String>()

        override suspend fun save(
            enabled: Boolean
        ) {
            calls.add("save:$enabled")
        }

        override fun permissionsGranted(): Boolean =
            granted

        override fun subscribe() {
            calls.add("subscribe")
        }

        override fun unsubscribe() {
            calls.add("unsubscribe")
        }

        override fun stopRecording() {
            calls.add("stop")
        }
    }

    @Test
    fun disablingDiscoveryStopsEverything() = runBlocking {
        val actions = FakeActions(true)

        onDiscoverySwitch(false, actions)

        assertEquals(
            listOf(
                "save:false",
                "unsubscribe",
                "stop"
            ),
            actions.calls
        )

        println(actions.calls)
    }

    @Test
    fun enablingWithoutPermissionsDoesNotSubscribe() = runBlocking {
        val actions = FakeActions(false)

        onDiscoverySwitch(true, actions)

        assertEquals(
            listOf(
                "save:true",
                "unsubscribe",
                "stop"
            ),
            actions.calls
        )

        println(actions.calls)
    }

    @Test
    fun enablingWithPermissionsSubscribes() = runBlocking {
        val actions = FakeActions(true)

        onDiscoverySwitch(true, actions)

        assertEquals(
            listOf(
                "save:true",
                "subscribe"
            ),
            actions.calls
        )
    }
}