package com.example.udukaart

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    application = android.app.Application::class
)
class BrokenSecurityTest {

    private data class CloudDocument(
        val uid: String,
        val collection: String,
        val id: String,
        val fields: Map<String, Any>
    )

    private class MemoryCloud : BackupCloud {

        val documents =
            mutableListOf<CloudDocument>()

        var writes = 0

        var pauseFirstWrite = false

        val firstWriteStarted =
            CompletableDeferred<Unit>()

        val releaseFirstWrite =
            CompletableDeferred<Unit>()

        override suspend fun put(
            uid: String,
            collection: String,
            id: String,
            fields: Map<String, Any>
        ) {
            writes++

            if (pauseFirstWrite && writes == 1) {
                firstWriteStarted.complete(Unit)
                releaseFirstWrite.await()
            }

            documents.removeAll {
                it.uid == uid &&
                        it.collection == collection &&
                        it.id == id
            }

            documents.add(
                CloudDocument(
                    uid,
                    collection,
                    id,
                    fields.toMap()
                )
            )
        }

        override suspend fun deleteAll(
            uid: String
        ) {
            documents.removeAll {
                it.uid == uid
            }
        }
    }

    private class MemoryConsent(
        private var value: Boolean?
    ) : BackupConsent {

        override suspend fun answer(): Boolean? =
            value

        override suspend fun setAnswer(
            allowed: Boolean
        ) {
            value = allowed
        }
    }

    private class MemoryHistory : LocalHistory {

        var pointReads = 0

        val spans = listOf(
            BackupSpan(
                4102L,
                0,
                0.0,
                40.0,
                1794589331000L
            ),
            BackupSpan(
                4103L,
                1,
                10.0,
                30.0,
                1794589391000L
            )
        )

        val track = listOf(
            TrackPoint(
                latitude = 59.437012,
                longitude = 24.753612,
                accuracyMeters = 5f,
                timeMillis = 1794589331000L
            )
        )

        override suspend fun openedSpans():
                List<BackupSpan> = spans

        override suspend fun points():
                List<TrackPoint> {
            pointReads++
            return track
        }
    }

    @Before
    fun clearLogs() {
        ShadowLog.clear()
    }

    @Test
    fun unansweredConsentDoesNotUpload() =
        runBlocking {
            val cloud = MemoryCloud()
            val consent = MemoryConsent(null)

            val backup = CloudBackup(
                cloud,
                consent,
                MemoryHistory()
            ) { "user1" }

            val result = backup.backUpAll()

            assertEquals(0, result.spanCount)
            assertEquals(0, cloud.writes)
            assertTrue(cloud.documents.isEmpty())

            Unit
        }

    @Test
    fun onlyOpenedSpansAreUploaded() =
        runBlocking {
            val cloud = MemoryCloud()
            val history = MemoryHistory()

            val backup = CloudBackup(
                cloud,
                MemoryConsent(true),
                history
            ) { "user1" }

            val result = backup.backUpAll()

            assertEquals(2, result.spanCount)
            assertEquals(2, cloud.documents.size)
            assertEquals(0, history.pointReads)

            val allowedFields = setOf(
                "wayId",
                "seq",
                "fromM",
                "toM",
                "openedAtMillis"
            )

            for (document in cloud.documents) {
                assertEquals(
                    BACKUP_SPANS,
                    document.collection
                )

                assertEquals(
                    allowedFields,
                    document.fields.keys
                )
            }

            Unit
        }

    @Test
    fun turningOffStopsPendingBackup() =
        runBlocking {
            val cloud = MemoryCloud()

            cloud.pauseFirstWrite = true

            val consent = MemoryConsent(true)

            val backup = CloudBackup(
                cloud,
                consent,
                MemoryHistory()
            ) { "user1" }

            val uploading = async {
                backup.backUpAll()
            }

            cloud.firstWriteStarted.await()

            val disabling = async {
                backup.turnOff()
            }

            yield()

            assertEquals(
                false,
                consent.answer()
            )

            cloud.releaseFirstWrite.complete(Unit)

            uploading.await()
            disabling.await()

            assertEquals(1, cloud.writes)

            assertTrue(
                cloud.documents.isEmpty()
            )

            Unit
        }

    @Test
    fun logsDoNotContainPrivateData() =
        runBlocking {
            val cloud = MemoryCloud()

            val backup = CloudBackup(
                cloud,
                MemoryConsent(true),
                MemoryHistory()
            ) { "user1" }

            backup.backUpAll()

            val logs = ShadowLog.getLogs()
                .joinToString("\n") {
                    it.msg
                }

            val forbidden = listOf(
                "59.437012",
                "24.753612",
                "1794589331000",
                "1794589391000",
                "4102",
                "4103",
                "BackupSpan",
                "openedAtMillis",
                "fromM",
                "toM"
            )

            for (value in forbidden) {
                assertFalse(
                    "Private value in log: $value",
                    logs.contains(value)
                )
            }

            Unit
        }

    @Test
    fun turningOffDeletesCloudCopy() =
        runBlocking {
            val cloud = MemoryCloud()
            val consent = MemoryConsent(true)

            val backup = CloudBackup(
                cloud,
                consent,
                MemoryHistory()
            ) { "user1" }

            backup.backUpAll()

            assertEquals(
                2,
                cloud.documents.size
            )

            backup.turnOff()

            assertEquals(
                false,
                consent.answer()
            )

            assertTrue(
                cloud.documents.isEmpty()
            )

            Unit
        }

    @Test
    fun noAccountDoesNotUpload() =
        runBlocking {
            val cloud = MemoryCloud()

            val backup = CloudBackup(
                cloud,
                MemoryConsent(true),
                MemoryHistory()
            ) { null }

            backup.backUpAll()

            assertEquals(0, cloud.writes)

            Unit
        }

    @Test
    fun explicitConsentEnablesBackup() =
        runBlocking {
            val cloud = MemoryCloud()

            val backup = CloudBackup(
                cloud,
                MemoryConsent(null),
                MemoryHistory()
            ) { "user1" }

            backup.backUpAll()

            assertTrue(
                cloud.documents.isEmpty()
            )

            backup.turnOn()
            backup.backUpAll()

            assertEquals(
                2,
                cloud.documents.size
            )

            Unit
        }
}