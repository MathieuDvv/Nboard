package com.nboard.ime

import com.nboard.ime.LanguageProfileSlot.*
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageProfileSlotTest {
    @Test
    fun existingInstalls_keepBothProfiles() {
        assertEquals(listOf(A, B), LanguageProfileSlot.parse(null))
        assertEquals(listOf(A, B), LanguageProfileSlot.parse("c"))
        assertEquals(listOf(A, B), LanguageProfileSlot.parse("nope,,"))
    }

    @Test
    fun parse_keepsOrderAndIgnoresUnknownSlots() {
        assertEquals(listOf(A, C, F), LanguageProfileSlot.parse("f,a,z,c"))
    }

    @Test
    fun languageKey_visitsEveryProfile() {
        val slots = listOf(A, C, F)
        assertEquals(C, LanguageProfileSlot.next(slots, A))
        assertEquals(F, LanguageProfileSlot.next(slots, C))
        assertEquals(A, LanguageProfileSlot.next(slots, F))
        assertEquals(A, LanguageProfileSlot.next(slots, B))
    }
}
