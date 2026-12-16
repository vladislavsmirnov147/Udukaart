package com.example.udukaart

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import java.net.URI

const val MAX_SHARED_PHOTOS = 9

enum class ShareError {
    INVALID_ACTION,
    INVALID_TYPE,
    EMPTY_STREAM,
    TOO_MANY_PHOTOS,
    INVALID_URI
}

sealed interface ShareResult {
    data class Success(
        val addresses: List<String>
    ) : ShareResult

    data class Rejected(
        val error: ShareError
    ) : ShareResult
}

fun parseSharedImages(
    action: String?,
    type: String?,
    addresses: List<String>
): ShareResult {
    if (
        action != "android.intent.action.SEND" &&
        action != "android.intent.action.SEND_MULTIPLE"
    ) {
        return ShareResult.Rejected(
            ShareError.INVALID_ACTION
        )
    }

    if (
        type == null ||
        !type.startsWith("image/") ||
        type.length <= 6
    ) {
        return ShareResult.Rejected(
            ShareError.INVALID_TYPE
        )
    }

    if (addresses.isEmpty()) {
        return ShareResult.Rejected(
            ShareError.EMPTY_STREAM
        )
    }

    if (
        addresses.size > MAX_SHARED_PHOTOS ||
        (action == "android.intent.action.SEND" &&
                addresses.size != 1)
    ) {
        return ShareResult.Rejected(
            ShareError.TOO_MANY_PHOTOS
        )
    }

    for (address in addresses) {
        val uri = try {
            URI(address)
        } catch (e: Exception) {
            return ShareResult.Rejected(
                ShareError.INVALID_URI
            )
        }

        if (
            uri.scheme != "content" ||
            uri.rawAuthority.isNullOrBlank()
        ) {
            return ShareResult.Rejected(
                ShareError.INVALID_URI
            )
        }
    }

    return ShareResult.Success(addresses.toList())
}

fun readSharedImages(intent: Intent?): ShareResult {
    val addresses = try {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                listOfNotNull(
                    IntentCompat.getParcelableExtra(
                        intent,
                        Intent.EXTRA_STREAM,
                        Uri::class.java
                    )?.toString()
                )
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )?.map { it.toString() }.orEmpty()
            }

            else -> emptyList()
        }
    } catch (e: Exception) {
        return ShareResult.Rejected(
            ShareError.INVALID_URI
        )
    }

    return parseSharedImages(
        intent?.action,
        intent?.type,
        addresses
    )
}

fun readSharedText(intent: Intent?): String? {
    if (intent?.action != Intent.ACTION_SEND) {
        return null
    }

    if (intent.type != "text/plain") {
        return null
    }

    return intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        ?.toString()
        ?.takeIf { it.isNotBlank() }
}