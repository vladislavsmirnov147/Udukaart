package com.example.udukaart

import java.io.InputStream
import java.time.Instant
import javax.crypto.Cipher
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import kotlin.math.abs

sealed class MoveRejection(
    val record: Int,
    val field: String
) {
    class Size : MoveRejection(0, "size")

    class Structure(record: Int) :
        MoveRejection(record, "structure")

    class Limit(record: Int) :
        MoveRejection(record, "count")

    class Version :
        MoveRejection(0, "version")

    class City :
        MoveRejection(0, "city")

    class Segment(record: Int) :
        MoveRejection(record, "segment")

    class Length(record: Int) :
        MoveRejection(record, "length")

    class Meters(record: Int, field: String) :
        MoveRejection(record, field)

    class Time(record: Int, field: String) :
        MoveRejection(record, field)

    class Overlap(record: Int) :
        MoveRejection(record, "overlap")

    class Coordinate(record: Int, field: String) :
        MoveRejection(record, field)

    class InvalidField(record: Int, field: String) :
        MoveRejection(record, field)
}

class MoveFileException(
    val reason: MoveRejection
) : SAXException(
    "Kirje ${reason.record}: ${reason.field}"
)

data class MoveSegment(
    val id: Long,
    val wayId: Long,
    val seq: Int,
    val lengthMeters: Double
)

data class MoveNetwork(
    val city: String,
    val segments: List<MoveSegment>
)

data class CheckedMove(
    val city: String,
    val createdAtMillis: Long,
    val spans: List<OpenedSpanEntity>,
    val points: List<PointEntity>
)

private fun reject(reason: MoveRejection): Nothing {
    throw MoveFileException(reason)
}

private fun secureMoveParser(): SAXParserFactory {
    return SAXParserFactory.newInstance().apply {
        isNamespaceAware = true

        setFeature(
            "http://apache.org/xml/features/disallow-doctype-decl",
            true
        )

        setFeature(
            "http://xml.org/sax/features/external-general-entities",
            false
        )

        setFeature(
            "http://xml.org/sax/features/external-parameter-entities",
            false
        )
    }
}

fun readMoveFile(
    sizeBytes: Long,
    open: () -> InputStream,
    network: MoveNetwork,
    nowMillis: Long,
    maxBytes: Long = 20L * 1024 * 1024,
    maxRecords: Int = 100_000
): CheckedMove {
    if (sizeBytes < 0 || sizeBytes > maxBytes) {
        reject(MoveRejection.Size())
    }

    val segments = network.segments.associateBy {
        it.wayId to it.seq
    }

    val spans = mutableListOf<OpenedSpanEntity>()
    val points = mutableListOf<PointEntity>()

    val intervals =
        mutableMapOf<Long, MutableList<Pair<Double, Double>>>()

    var depth = 0
    var record = 0
    var createdAt = 0L
    var rootSeen = false

    val handler = object : DefaultHandler() {

        private fun required(
            attrs: Attributes,
            field: String
        ): String {
            return attrs.getValue(field)
                ?: reject(
                    MoveRejection.InvalidField(record, field)
                )
        }

        private fun number(
            attrs: Attributes,
            field: String
        ): Double {
            val value = required(attrs, field).toDoubleOrNull()

            if (value == null || !value.isFinite()) {
                reject(
                    MoveRejection.InvalidField(record, field)
                )
            }

            return value
        }

        private fun time(
            attrs: Attributes,
            field: String,
            upper: Long
        ): Long {
            val value = try {
                Instant.parse(required(attrs, field))
                    .toEpochMilli()
            } catch (e: Exception) {
                reject(MoveRejection.Time(record, field))
            }

            if (value <= 0 || value > upper) {
                reject(MoveRejection.Time(record, field))
            }

            return value
        }

        private fun checkAttributes(
            attrs: Attributes,
            allowed: Set<String>
        ) {
            for (i in 0 until attrs.length) {
                if (
                    attrs.getURI(i).isNotEmpty() ||
                    attrs.getQName(i) !in allowed
                ) {
                    reject(
                        MoveRejection.InvalidField(
                            record,
                            attrs.getQName(i)
                        )
                    )
                }
            }
        }

        override fun startElement(
            uri: String,
            localName: String,
            qName: String,
            attrs: Attributes
        ) {
            depth++

            if (uri.isNotEmpty() || depth > 2) {
                reject(MoveRejection.Structure(record))
            }

            if (depth == 1) {
                if (rootSeen || qName != MOVE_FORMAT) {
                    reject(MoveRejection.Structure(record))
                }

                rootSeen = true

                checkAttributes(
                    attrs,
                    setOf(
                        "version", "city", "createdAt",
                        "spanCount", "pointCount"
                    )
                )

                if (
                    attrs.getValue("version") !=
                    MOVE_VERSION.toString()
                ) {
                    reject(MoveRejection.Version())
                }

                if (attrs.getValue("city") != network.city) {
                    reject(MoveRejection.City())
                }

                createdAt = time(
                    attrs,
                    "createdAt",
                    nowMillis
                )

                return
            }

            record++

            if (record > maxRecords) {
                reject(MoveRejection.Limit(record))
            }

            when (qName) {
                "span" -> {
                    checkAttributes(
                        attrs,
                        setOf(
                            "wayId", "seq", "length",
                            "fromM", "toM", "openedAt"
                        )
                    )

                    val wayId = required(attrs, "wayId")
                        .toLongOrNull()
                        ?: reject(
                            MoveRejection.Segment(record)
                        )

                    val seq = required(attrs, "seq")
                        .toIntOrNull()
                        ?: reject(
                            MoveRejection.Segment(record)
                        )

                    val segment = segments[wayId to seq]
                        ?: reject(
                            MoveRejection.Segment(record)
                        )

                    val length = number(attrs, "length")

                    if (
                        length <= 0 ||
                        abs(length - segment.lengthMeters) > 0.01
                    ) {
                        reject(MoveRejection.Length(record))
                    }

                    val from = number(attrs, "fromM")
                    val to = number(attrs, "toM")

                    if (from < 0 || from >= to) {
                        reject(
                            MoveRejection.Meters(record, "fromM")
                        )
                    }

                    if (to > segment.lengthMeters) {
                        reject(
                            MoveRejection.Meters(record, "toM")
                        )
                    }

                    val openedAt = time(
                        attrs,
                        "openedAt",
                        createdAt
                    )

                    val previous = intervals.getOrPut(
                        segment.id
                    ) {
                        mutableListOf()
                    }

                    if (previous.any {
                            from < it.second && to > it.first
                        }) {
                        reject(MoveRejection.Overlap(record))
                    }

                    previous.add(from to to)

                    spans.add(
                        OpenedSpanEntity(
                            segmentId = segment.id,
                            fromM = from,
                            toM = to,
                            openedAtMillis = openedAt
                        )
                    )
                }

                "point" -> {
                    checkAttributes(
                        attrs,
                        setOf("lat", "lon", "time")
                    )

                    val lat = number(attrs, "lat")
                    val lon = number(attrs, "lon")

                    if (lat !in -90.0..90.0) {
                        reject(
                            MoveRejection.Coordinate(record, "lat")
                        )
                    }

                    if (lon !in -180.0..180.0) {
                        reject(
                            MoveRejection.Coordinate(record, "lon")
                        )
                    }

                    points.add(
                        PointEntity(
                            latitude = lat,
                            longitude = lon,
                            timeMillis = time(
                                attrs,
                                "time",
                                createdAt
                            )
                        )
                    )
                }

                else -> reject(
                    MoveRejection.Structure(record)
                )
            }
        }

        override fun endElement(
            uri: String,
            localName: String,
            qName: String
        ) {
            depth--
        }

        override fun characters(
            ch: CharArray,
            start: Int,
            length: Int
        ) {
            if (
                (start until start + length).any {
                    !ch[it].isWhitespace()
                }
            ) {
                reject(MoveRejection.Structure(record))
            }
        }
    }

    try {
        open().use { input ->
            secureMoveParser()
                .newSAXParser()
                .parse(input, handler)
        }
    } catch (e: MoveFileException) {
        throw e
    } catch (e: Exception) {
        reject(MoveRejection.Structure(record))
    }

    if (!rootSeen || depth != 0) {
        reject(MoveRejection.Structure(record))
    }

    return CheckedMove(
        network.city,
        createdAt,
        spans.toList(),
        points.toList()
    )
}

enum class MoveLockState {
    Ready,
    Unsupported,
    TemporarilyDown,
    NotEnrolled,
    ReenrollmentRequired
}

enum class MoveDialogResult {
    Opened,
    Cancelled,
    Failed,
    Error
}

class MoveReenrollmentRequired : Exception()

class MoveCipherTicket(
    val cipher: Cipher
) {
    private var used = false

    @Synchronized
    fun consume(): Cipher? {
        if (used) {
            return null
        }

        used = true
        return cipher
    }
}

interface MoveLock {
    fun state(): MoveLockState

    fun newCipher(): MoveCipherTicket
}

interface MoveStorage {
    fun isEmpty(): Boolean

    fun writeAtomically(
        spans: List<OpenedSpanEntity>,
        points: List<PointEntity>,
        archive: ByteArray
    )
}

enum class MoveRestoreResult {
    Restored,
    Locked,
    Cancelled,
    Failed,
    UsedCipher,
    ReenrollmentRequired,
    NotEmpty
}

class MoveRestore(
    private val lock: MoveLock,
    private val storage: MoveStorage
) {
    fun prepare(): MoveCipherTicket? {
        if (lock.state() != MoveLockState.Ready) {
            return null
        }

        return lock.newCipher()
    }

    fun restore(
        checked: CheckedMove,
        ticket: MoveCipherTicket?,
        result: MoveDialogResult
    ): MoveRestoreResult {
        val state = lock.state()

        if (state == MoveLockState.ReenrollmentRequired) {
            return MoveRestoreResult.ReenrollmentRequired
        }

        if (state != MoveLockState.Ready) {
            return MoveRestoreResult.Locked
        }

        if (result == MoveDialogResult.Cancelled) {
            return MoveRestoreResult.Cancelled
        }

        if (result != MoveDialogResult.Opened) {
            return MoveRestoreResult.Failed
        }

        if (ticket == null) {
            return MoveRestoreResult.Locked
        }

        if (!storage.isEmpty()) {
            return MoveRestoreResult.NotEmpty
        }

        val cipher = ticket.consume()
            ?: return MoveRestoreResult.UsedCipher

        return try {
            val plain = checked.points.joinToString("\n") {
                "${it.latitude},${it.longitude},${it.timeMillis}"
            }.toByteArray()

            val archive = try {
                val encrypted = cipher.doFinal(plain)
                val iv = cipher.iv

                byteArrayOf(iv.size.toByte()) +
                        iv + encrypted
            } finally {
                plain.fill(0)
            }

            storage.writeAtomically(
                checked.spans,
                checked.points,
                archive
            )

            MoveRestoreResult.Restored
        } catch (e: MoveReenrollmentRequired) {
            MoveRestoreResult.ReenrollmentRequired
        } catch (e: Exception) {
            MoveRestoreResult.Failed
        }
    }
}