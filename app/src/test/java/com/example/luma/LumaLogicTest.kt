package com.example.luma

import androidx.compose.material3.lightColorScheme
import com.example.luma.data.local.ColorBlindnessMode
import com.example.luma.data.local.auth.splitDisplayName
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.detectRemovedLinks
import com.example.luma.data.local.guardian.sortWithFavoritesFirst
import com.example.luma.ui.guardians.extractInitials
import com.example.luma.ui.theme.deuteranopiaPrimaryLight
import com.example.luma.ui.theme.protanopiaPrimaryLight
import com.example.luma.ui.theme.resolveColorScheme
import com.example.luma.ui.theme.tritanopiaPrimaryLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LumaLogicTest {

    @Test
    fun sortWithFavoritesFirst_pinsFavoritesAndSortsAlphabetically() {
        val items = listOf(
            Guardian(fullName = "charlie", id = "u1", linkId = "1", isFavorite = false),
            Guardian(fullName = "Zoe", id = "u2", linkId = "2", isFavorite = true),
            Guardian(fullName = "Alice", id = "u3", linkId = "3", isFavorite = false),
            Guardian(fullName = "bob", id = "u4", linkId = "4", isFavorite = true)
        )

        val sorted = sortWithFavoritesFirst(items, { it.isFavorite }, { it.fullName })

        assertEquals(listOf("4", "2", "3", "1"), sorted.map { it.linkId })
    }

    @Test
    fun splitDisplayName_handlesFullSingleMultiAndBlankNames() {
        assertEquals("Alice" to "Martin", splitDisplayName("Alice Martin"))
        assertEquals("Alice" to "", splitDisplayName("Alice"))
        assertEquals("Jean" to "Pierre Dupont", splitDisplayName("  Jean   Pierre Dupont  "))
        assertEquals("" to "", splitDisplayName(null))
        assertEquals("" to "", splitDisplayName("   "))
    }

    @Test
    fun colorBlindnessMode_fromLabelResolvesKnownAndUnknownValues() {
        assertEquals(ColorBlindnessMode.None, ColorBlindnessMode.fromLabel(null))
        assertEquals(ColorBlindnessMode.None, ColorBlindnessMode.fromLabel("Unknown"))
        assertEquals(ColorBlindnessMode.Protanopia, ColorBlindnessMode.fromLabel("Protanopia"))
        assertEquals(ColorBlindnessMode.Deuteranopia, ColorBlindnessMode.fromLabel("Deuteranopia"))
        assertEquals(ColorBlindnessMode.Tritanopia, ColorBlindnessMode.fromLabel("Tritanopia"))
    }

    @Test
    fun resolveColorScheme_overridesDynamicSchemeWhenDaltonismActive() {
        val dynamic = lightColorScheme()

        val protanopia = resolveColorScheme(ColorBlindnessMode.Protanopia, darkTheme = false, dynamicScheme = dynamic)
        val deuteranopia = resolveColorScheme(ColorBlindnessMode.Deuteranopia, darkTheme = false, dynamicScheme = dynamic)
        val tritanopia = resolveColorScheme(ColorBlindnessMode.Tritanopia, darkTheme = false, dynamicScheme = dynamic)
        val normal = resolveColorScheme(ColorBlindnessMode.None, darkTheme = false, dynamicScheme = dynamic)

        assertEquals(protanopiaPrimaryLight, protanopia.primary)
        assertEquals(deuteranopiaPrimaryLight, deuteranopia.primary)
        assertEquals(tritanopiaPrimaryLight, tritanopia.primary)
        assertEquals(dynamic.primary, normal.primary)
        assertNotEquals(protanopia.error, deuteranopia.error)
    }

    @Test
    fun extractInitials_handlesFullSingleAndBlankNames() {
        assertEquals("AM", extractInitials("Alice Martin"))
        assertEquals("A", extractInitials("alice"))
        assertEquals("JP", extractInitials("  Jean   Pierre Dupont "))
        assertEquals("?", extractInitials("   "))
    }

    @Test
    fun detectRemovedLinks_notifiesOnlyWhenRemovedByOtherUser() {
        val previous = mapOf(
            "link_remote" to "Alice Martin",
            "link_local" to "Bob Dupont",
            "link_kept" to "Charlie Bernard"
        )
        val current = mapOf(
            "link_kept" to "Charlie Bernard",
            "link_new" to "Diane Moreau"
        )

        val removed = detectRemovedLinks(
            previous = previous,
            current = current,
            locallyRemovedLinkIds = setOf("link_local")
        )

        assertEquals(listOf("link_remote" to "Alice Martin"), removed)
    }
}
