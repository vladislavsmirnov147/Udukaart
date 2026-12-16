package com.example.udukaart

import android.content.Intent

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