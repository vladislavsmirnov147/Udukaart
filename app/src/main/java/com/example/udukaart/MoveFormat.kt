package com.example.udukaart

import java.util.Locale
import java.time.Instant

const val MOVE_FORMAT = "udukaart-move"
const val MOVE_VERSION = 1

data class MovedSpan(
    val wayId: Long,
    val seq: Int,
    val lengthMeters: Double,
    val fromM: Double,
    val toM: Double,
    val openedAtMillis: Long
)

fun writeMoveFile(
    out: Appendable,
    city: String,
    createdAtMillis: Long,
    spans: List<MovedSpan>,
    track: List<TrackPoint>
) {
    out.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    out.append("<").append(MOVE_FORMAT)
    out.append(" version=\"").append(MOVE_VERSION.toString())
    out.append("\" city=\"").append(moveEscapeXml(city))
    out.append("\" createdAt=\"").append(moveIsoUtc(createdAtMillis))
    out.append("\" spanCount=\"").append(spans.size.toString())
    out.append("\" pointCount=\"").append(track.size.toString()).append("\">\n")

    for (span in spans) {
        out.append("  <span wayId=\"").append(span.wayId.toString())
        out.append("\" seq=\"").append(span.seq.toString())
        out.append("\" length=\"").append(formatMeters(span.lengthMeters))
        out.append("\" fromM=\"").append(formatMeters(span.fromM))
        out.append("\" toM=\"").append(formatMeters(span.toM))
        out.append("\" openedAt=\"")
            .append(moveIsoUtc(span.openedAtMillis))
            .append("\"/>\n")
    }

    for (point in track) {
        out.append("  <point lat=\"")
            .append(moveCoordinate(point.latitude))
        out.append("\" lon=\"")
            .append(moveCoordinate(point.longitude))
        out.append("\" time=\"")
            .append(moveIsoUtc(point.timeMillis))
            .append("\"/>\n")
    }

    out.append("</").append(MOVE_FORMAT).append(">\n")
}

private fun formatMeters(meters: Double): String =
    String.format(Locale.US, "%.2f", meters)

private fun moveCoordinate(value: Double): String =
    String.format(Locale.US, "%.6f", value)

private fun moveIsoUtc(value: Long): String =
    Instant.ofEpochMilli(value).toString()

private fun moveEscapeXml(value: String): String =
    value.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")