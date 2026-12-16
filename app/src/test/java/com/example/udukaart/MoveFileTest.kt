package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator

class MoveFileTest {

    private val now = 1795000000000L

    private val network = MoveNetwork(
        city = "Tallinn",
        segments = listOf(
            MoveSegment(
                id = 100,
                wayId = 4102,
                seq = 0,
                lengthMeters = 86.41
            )
        )
    )

    private val span =
        """<span wayId="4102" seq="0" length="86.41" fromM="0.00" toM="40.00" openedAt="2026-11-13T17:02:11Z"/>"""

    private val point =
        """<point lat="59.437012" lon="24.753612" time="2026-11-13T17:02:11Z"/>"""

    private fun xml(
        body: String = span + point
    ): String {
        return """
            <udukaart-move version="1" city="Tallinn"
            createdAt="2026-11-14T08:00:00Z"
            spanCount="0" pointCount="0">
            $body
            </udukaart-move>
        """.trimIndent()
    }

    private fun read(
        text: String = xml(),
        limit: Int = 100
    ): CheckedMove {
        val bytes = text.toByteArray()

        return readMoveFile(
            bytes.size.toLong(),
            { ByteArrayInputStream(bytes) },
            network,
            now,
            maxRecords = limit
        )
    }

    private fun reason(
        text: String,
        limit: Int = 100
    ): MoveRejection {
        return assertThrows(
            MoveFileException::class.java
        ) {
            read(text, limit)
        }.reason
    }

    @Test
    fun validFileIsAccepted() {
        val result = read()

        assertEquals(1, result.spans.size)
        assertEquals(1, result.points.size)
        assertEquals(100L, result.spans.first().segmentId)

        println("Valid spans: ${result.spans.size}")
        println("Valid points: ${result.points.size}")
    }

    @Test
    fun largeFileIsNotOpened() {
        var opened = false

        val error = assertThrows(
            MoveFileException::class.java
        ) {
            readMoveFile(
                1000,
                {
                    opened = true
                    ByteArrayInputStream(byteArrayOf())
                },
                network,
                now,
                maxBytes = 100
            )
        }

        assertTrue(error.reason is MoveRejection.Size)
        assertFalse(opened)

        println("Oversized file opened: $opened")
    }

    @Test
    fun wrongVersionIsRejected() {
        assertTrue(
            reason(
                xml().replace(
                    "version=\"1\"",
                    "version=\"2\""
                )
            ) is MoveRejection.Version
        )
    }

    @Test
    fun wrongCityIsRejected() {
        assertTrue(
            reason(
                xml().replace("Tallinn", "Tartu")
            ) is MoveRejection.City
        )
    }

    @Test
    fun unknownSegmentIsRejected() {
        assertTrue(
            reason(
                xml().replace("4102", "9999")
            ) is MoveRejection.Segment
        )
    }

    @Test
    fun wrongLengthIsRejected() {
        assertTrue(
            reason(
                xml().replace("86.41", "100.00")
            ) is MoveRejection.Length
        )
    }

    @Test
    fun invalidMetersAreRejected() {
        assertTrue(
            reason(
                xml().replace("40.00", "100.00")
            ) is MoveRejection.Meters
        )
    }

    @Test
    fun invalidTimeIsRejected() {
        assertTrue(
            reason(
                xml().replace(
                    "2026-11-13T17:02:11Z",
                    "2030-11-13T17:02:11Z"
                )
            ) is MoveRejection.Time
        )
    }

    @Test
    fun overlapIsRejected() {
        assertTrue(
            reason(
                xml(span + span)
            ) is MoveRejection.Overlap
        )
    }

    @Test
    fun invalidLatitudeIsRejected() {
        val error = reason(
            xml().replace("59.437012", "100.0")
        )

        assertTrue(error is MoveRejection.Coordinate)
        assertEquals(2, error.record)
        assertEquals("lat", error.field)
    }

    @Test
    fun invalidLongitudeIsRejected() {
        assertTrue(
            reason(
                xml().replace("24.753612", "200.0")
            ) is MoveRejection.Coordinate
        )
    }

    @Test
    fun missingFieldIsRejected() {
        assertTrue(
            reason(
                xml().replace(" seq=\"0\"", "")
            ) is MoveRejection.InvalidField
        )
    }

    @Test
    fun unknownStructureIsRejected() {
        assertTrue(
            reason(
                xml("<unknown/>")
            ) is MoveRejection.Structure
        )
    }

    @Test
    fun deepNestingIsRejected() {
        val nested =
            "<point lat=\"59.4\" lon=\"24.7\" time=\"2026-11-13T17:02:11Z\">" +
                    "<nested>".repeat(1000) +
                    "</nested>".repeat(1000) +
                    "</point>"

        assertTrue(
            reason(xml(nested))
                    is MoveRejection.Structure
        )
    }

    @Test
    fun documentTypeIsRejected() {
        val text =
            """<!DOCTYPE udukaart-move [<!ENTITY x "test">]>""" +
                    xml()

        assertTrue(
            reason(text) is MoveRejection.Structure
        )
    }

    @Test
    fun recordLimitStopsReading() {
        val error = reason(
            xml(point.repeat(100) + "<broken"),
            limit = 3
        )

        assertTrue(error is MoveRejection.Limit)
        assertEquals(4, error.record)

        println("Reading stopped at record: ${error.record}")
    }

    @Test
    fun invalidRecordRejectsWholeFile() {
        val invalid = span.replace("40.00", "100.00")

        val error = reason(
            xml(span + invalid + point)
        )

        assertEquals(2, error.record)

        println("Valid spans if skipped: 1")
        println("Valid points if skipped: 1")
        println("Entire file rejected: true")
    }

    private fun ticket(): MoveCipherTicket {
        val key = KeyGenerator.getInstance("AES")
            .apply {
                init(256)
            }.generateKey()

        val cipher = Cipher.getInstance(
            "AES/GCM/NoPadding"
        )

        cipher.init(Cipher.ENCRYPT_MODE, key)

        return MoveCipherTicket(cipher)
    }

    private class FakeLock(
        var current: MoveLockState
    ) : MoveLock {
        override fun state(): MoveLockState = current

        override fun newCipher(): MoveCipherTicket {
            val key = KeyGenerator.getInstance("AES")
                .apply {
                    init(256)
                }.generateKey()

            val cipher = Cipher.getInstance(
                "AES/GCM/NoPadding"
            )

            cipher.init(Cipher.ENCRYPT_MODE, key)

            return MoveCipherTicket(cipher)
        }
    }

    private class FakeStorage : MoveStorage {
        var writes = 0
        var spans = emptyList<OpenedSpanEntity>()
        var points = emptyList<PointEntity>()
        var archive = byteArrayOf()

        override fun isEmpty(): Boolean = writes == 0

        override fun writeAtomically(
            spans: List<OpenedSpanEntity>,
            points: List<PointEntity>,
            archive: ByteArray
        ) {
            this.spans = spans
            this.points = points
            this.archive = archive
            writes++
        }
    }

    @Test
    fun lockedStatesDoNotWrite() {
        val checked = read()

        for (state in MoveLockState.values()) {
            if (state == MoveLockState.Ready) {
                continue
            }

            val storage = FakeStorage()

            val restore = MoveRestore(
                FakeLock(state),
                storage
            )

            restore.restore(
                checked,
                ticket(),
                MoveDialogResult.Opened
            )

            assertEquals(0, storage.writes)

            println("$state writes: ${storage.writes}")
        }
    }

    @Test
    fun unsuccessfulDialogsDoNotWrite() {
        val checked = read()

        for (result in MoveDialogResult.values()) {
            if (result == MoveDialogResult.Opened) {
                continue
            }

            val storage = FakeStorage()

            val restore = MoveRestore(
                FakeLock(MoveLockState.Ready),
                storage
            )

            restore.restore(
                checked,
                ticket(),
                result
            )

            assertEquals(0, storage.writes)

            println("$result writes: ${storage.writes}")
        }
    }

    @Test
    fun missingCipherDoesNotWrite() {
        val storage = FakeStorage()

        val restore = MoveRestore(
            FakeLock(MoveLockState.Ready),
            storage
        )

        restore.restore(
            read(),
            null,
            MoveDialogResult.Opened
        )

        assertEquals(0, storage.writes)
    }

    @Test
    fun usedCipherDoesNotWrite() {
        val storage = FakeStorage()

        val restore = MoveRestore(
            FakeLock(MoveLockState.Ready),
            storage
        )

        val used = ticket()

        used.consume()

        val result = restore.restore(
            read(),
            used,
            MoveDialogResult.Opened
        )

        assertEquals(
            MoveRestoreResult.UsedCipher,
            result
        )

        assertEquals(0, storage.writes)

        println("Used cipher writes: ${storage.writes}")
    }

    @Test
    fun openedDialogRestoresEverything() {
        val storage = FakeStorage()

        val restore = MoveRestore(
            FakeLock(MoveLockState.Ready),
            storage
        )

        val result = restore.restore(
            read(),
            restore.prepare(),
            MoveDialogResult.Opened
        )

        assertEquals(
            MoveRestoreResult.Restored,
            result
        )

        assertEquals(1, storage.writes)
        assertEquals(1, storage.spans.size)
        assertEquals(1, storage.points.size)
        assertTrue(storage.archive.isNotEmpty())

        println("Restoration transactions: ${storage.writes}")
        println("Restored spans: ${storage.spans.size}")
        println("Restored points: ${storage.points.size}")
        println("Archive bytes: ${storage.archive.size}")
    }
}