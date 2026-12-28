package com.nboard.ime

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AnimatedEmojiTest {
    private val index = AnimatedEmoji.index(
        File("src/main/assets/animated_emoji.tsv").readLines().asSequence(),
        File("src/main/assets/emoji.tsv").readLines().asSequence()
    )

    @Test
    fun everyStickerHasNames() {
        assertTrue(index.size > 600)
        assertEquals(emptyList<String>(), index.filterValues { it.isBlank() }.keys.toList())
    }

    @Test
    fun emptySearchKeepsPopularFirst() {
        assertEquals("\uD83D\uDE00", AnimatedEmoji.find(index, "").first().title)
    }

    @Test
    fun searchWorksInBothLanguagesWithoutAccents() {
        for (query in listOf("birthday", "gateau", "gâteau")) {
            assertTrue(query, AnimatedEmoji.find(index, query).any { it.title == "\uD83C\uDF82" })
        }
        assertTrue(AnimatedEmoji.find(index, "zzzz").isEmpty())
    }

    @Test
    fun addressesKeepJoinersAndUseStillPreviews() {
        val phoenix = AnimatedEmoji.find(index, "phoenix").first()
        val base = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f426_200d_1f525"
        assertEquals("$base/512.webp", phoenix.fileFor { true }?.url.toString())
        assertEquals("$base/512.png", phoenix.fileFor { it == "image/png" }?.url.toString())
        assertEquals("$base/128.png", phoenix.preview(animatedWebp = true)?.url.toString())
    }
}
