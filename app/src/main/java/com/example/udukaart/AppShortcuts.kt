package com.example.udukaart

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri

data class ShortcutTarget(
    val id: String,
    val label: String,
    val link: String
)

fun shortcutTargets(
    city: String? = null,
    district: String? = null
): List<ShortcutTarget> =
    listOf(
        ShortcutTarget(
            "album",
            "Album",
            "udukaart://album"
        ),
        ShortcutTarget(
            "map",
            "Kaart",
            "udukaart://kaart"
        ),
        ShortcutTarget(
            "district",
            district ?: "Linnaosa",
            if (
                !city.isNullOrBlank() &&
                !district.isNullOrBlank()
            ) {
                buildDistrictLink(city, district)
            } else {
                "udukaart://linnaosa"
            }
        )
    )

fun updateAppShortcuts(
    context: Context,
    city: String? = null,
    district: String? = null
): Boolean {
    val manager = context.getSystemService(
        ShortcutManager::class.java
    ) ?: return false

    val shortcuts = shortcutTargets(
        city,
        district
    ).map { target ->
        ShortcutInfo.Builder(
            context,
            target.id
        )
            .setShortLabel(target.label)
            .setIcon(
                Icon.createWithResource(
                    context,
                    R.mipmap.ic_launcher
                )
            )
            .setIntent(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(target.link),
                    context,
                    MainActivity::class.java
                )
            )
            .build()
    }

    return manager.setDynamicShortcuts(
        shortcuts
    )
}