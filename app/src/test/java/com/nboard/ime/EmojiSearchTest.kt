package com.nboard.ime

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class EmojiSearchTest {
    private val index = File("src/main/assets/emoji.tsv").readLines().associate {
        it.substringBefore('\t') to EmojiSearch.normalize(" ${it.substringAfter('\t')} ")
    }

    @Test fun findsFrenchAndEnglishNames() {
        assertTrue("🎉" in EmojiSearch.matches(index, "fête").take(MAX_EMOJI_SEARCH_SUGGESTIONS))
        assertTrue("🎉" in EmojiSearch.matches(index, "FETE").take(MAX_EMOJI_SEARCH_SUGGESTIONS))
        assertTrue("🎉" in EmojiSearch.matches(index, "party").take(MAX_EMOJI_SEARCH_SUGGESTIONS))
        assertTrue("❤" in EmojiSearch.matches(index, "red heart").take(3))
        assertTrue("❤" in EmojiSearch.matches(index, "cœur rouge").take(3))
        assertTrue("❤" in EmojiSearch.matches(index, "coeur rouge").take(3))
    }

    @Test fun handlesEmojiAndUnknownQueries() {
        assertEquals("❤", EmojiSearch.matches(index, "❤️").first())
        assertTrue(EmojiSearch.matches(index, "yczo").isEmpty())
    }
}
