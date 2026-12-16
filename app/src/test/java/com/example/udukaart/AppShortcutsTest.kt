package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class AppShortcutsTest {

    @Test
    fun threeShortcutsAreCreated() {
        val shortcuts = shortcutTargets()

        assertEquals(3, shortcuts.size)

        assertEquals(
            listOf("album", "map", "district"),
            shortcuts.map { it.id }
        )

        println("Shortcuts: ${shortcuts.size}")
    }

    @Test
    fun shortcutIdsAreUnique() {
        val shortcuts = shortcutTargets()

        assertEquals(
            shortcuts.size,
            shortcuts.map { it.id }.toSet().size
        )
    }

    @Test
    fun albumShortcutHasCorrectLink() {
        assertEquals(
            "udukaart://album",
            shortcutTargets().first().link
        )
    }

    @Test
    fun mapShortcutHasCorrectLink() {
        assertEquals(
            "udukaart://kaart",
            shortcutTargets()[1].link
        )
    }

    @Test
    fun districtShortcutUpdates() {
        val before = shortcutTargets(
            "Tallinn",
            "Kesklinn"
        )

        val after = shortcutTargets(
            "Tallinn",
            "Lasnamäe"
        )

        assertEquals(
            before[2].id,
            after[2].id
        )

        assertNotEquals(
            before[2].link,
            after[2].link
        )

        assertEquals(
            "Lasnamäe",
            after[2].label
        )

        println("Before: ${before[2].link}")
        println("After: ${after[2].link}")
    }

    @Test
    fun otherShortcutsRemainUnchanged() {
        val before = shortcutTargets(
            "Tallinn",
            "Kesklinn"
        )

        val after = shortcutTargets(
            "Tallinn",
            "Lasnamäe"
        )

        assertEquals(
            before.take(2),
            after.take(2)
        )
    }

    @Test
    fun districtShortcutUsesValidDeepLink() {
        val shortcut = shortcutTargets(
            "Tallinn",
            "Lasnamäe"
        )[2]

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.District(
                    "Tallinn",
                    "Lasnamäe"
                )
            ),
            parseDeepLink(shortcut.link) { _, _ ->
                true
            }
        )
    }
}