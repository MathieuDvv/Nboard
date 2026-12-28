package com.nboard.ime

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PackListTest {
    private val builtin = LayoutPackManager.defaultPack()

    @Test fun layoutsShareOneList() {
        val german = File("../Community Layouts/german-qwertz-gboard.xml").readText().trim()
        val before = layoutEntries(listOf(builtin), builtin.id)
        val after = layoutEntries(
            listOf(builtin, LayoutPackManager.parseLayoutPackXmlForTest(german)), "community.german.pro")
        assertEquals(listOf(builtin.id) + PackCatalog.layouts.map { it.id }, before.map { it.id })
        assertEquals(before.map { it.id }, after.map { it.id })
        assertEquals(listOf(builtin.id), before.filter { it.installed }.map { it.id })
        assertEquals("community.german.pro", after.single { it.active }.id)
        assertTrue(after.single { it.active }.installed)
    }

    @Test fun importedLayoutsKeepTheirName() {
        val own = builtin.copy(id = "my.layout", displayName = "Mine", source = LayoutPackSource.IMPORTED)
        val entry = layoutEntries(listOf(own), own.id).first()
        assertEquals("Mine", entry.title)
        assertNull(entry.pack)
    }

    @Test fun languagesShareOneList() {
        val entries = languageEntries(setOf("it"), "it")
        assertEquals("it", entries.single { it.active }.id)
        assertEquals(KeyboardLanguageMode.entries.map { it.value }.toSet(),
            entries.filter { it.pack == null }.map { it.id }.toSet())
        assertEquals(PackCatalog.languages.map { it.id }.toSet() - "it",
            entries.filterNot { it.installed }.map { it.id }.toSet())
    }
}
