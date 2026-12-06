package com.example.luma

import com.example.luma.data.local.auth.splitDisplayName
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.sortWithFavoritesFirst
import org.junit.Assert.assertEquals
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
}
