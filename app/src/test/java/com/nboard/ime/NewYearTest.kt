package com.nboard.ime

import android.text.InputType
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class NewYearTest {
    @Test fun protectsEveryPasswordVariation() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            assertTrue(isPasswordInputType(InputType.TYPE_CLASS_TEXT or variation or InputType.TYPE_TEXT_FLAG_MULTI_LINE))
        }
        assertTrue(isPasswordInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertFalse(isPasswordInputType(InputType.TYPE_CLASS_NUMBER))
        assertFalse(isPasswordInputType(InputType.TYPE_CLASS_TEXT))
    }

    @Test fun frequencyAndTypos() {
        val model = TinyWordModel(sequenceOf("bonjour 100", "bon 10", "bonne 25", "hello 99", "help 20"))
        assertEquals(listOf("bonjour", "bonne", "bon"), model.complete("bo"))
        assertEquals("hello", model.correction("hlelo"))
        assertEquals("bonjour", model.correction("bonjur"))
        assertEquals("bonjour", model.correction("bonjoour"))
        assertNull(model.correction("bonjour"))
        assertNull(model.correction("bonj"))
        assertNull(model.correction("zzz"))
        assertNull(TinyWordModel(sequenceOf("made 100", "mode 80")).correction("mide"))
    }

    @Test fun bundledLanguages() {
        for ((language, word) in listOf("english" to "hello", "french" to "bonjour")) {
            val model = File("src/main/assets/dictionaries/${language}_50k.txt").useLines { TinyWordModel(it) }
            assertTrue(word in model.complete(word.dropLast(1)))
        }
    }

    @Test fun catalogMatchesPublishedLayouts() {
        for (pack in PackCatalog.layouts) {
            val file = File("../Community Layouts", pack.url.substringAfterLast('/'))
            val xml = file.readText().replace("\r\n", "\n")
            // Git may normalize line endings on checkout. Verify the exact published bytes.
            val crlf = xml.replace("\n", "\r\n")
            assertTrue(pack.name, pack.verify(xml.toByteArray()) || pack.verify(crlf.toByteArray()))
            assertFalse(pack.verify((xml + "x").toByteArray()))
            assertEquals(pack.id, LayoutPackManager.parseLayoutPackXmlForTest(xml.trim()).id)
        }
    }

    @Test fun noTextSelectorsAsBackgroundsOnPie() {
        File("src/main/res/layout").listFiles()!!.forEach {
            assertFalse(it.name, it.readText().contains("android:background=\"?android:attr/textColor"))
        }
    }
}
