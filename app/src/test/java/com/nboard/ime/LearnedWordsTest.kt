package com.nboard.ime

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LearnedWordsTest {
    private fun left(word: String, vararg keys: String): Set<String> {
        val json = JSONObject().apply { keys.forEach { put(it, 1) } }
        return JSONObject(LearnedWords.without(word, json.toString())).keys().asSequence().toSet()
    }

    @Test
    fun forget_removesWordFromPhrasesAndRefusedCorrections() {
        assertEquals(
            setOf("chaton", "le|chaton", "chaton->chatons"),
            left("chat", "chat", "chaton", "le|chat", "le|chat|dort", "le|chaton", "chat->chatte", "chst->chat", "chaton->chatons")
        )
    }

    @Test
    fun forget_keepsHyphenatedWordsApart() {
        assertEquals(setOf("peut-être"), left("peut", "peut-être", "peut|être", "peut"))
        assertEquals(setOf("peut"), left("peut-être", "peut-être", "peut", "peut-être->peut"))
    }

    @Test
    fun forget_survivesBrokenStorage() = assertEquals("{}", LearnedWords.without("a", "not json"))
}
