package com.nboard.ime

import java.text.Normalizer

internal object EmojiSearch {
    private val marks = Regex("\\p{M}+")
    fun key(emoji: String) = emoji.replace("\uFE0F", "")
    fun normalize(text: String) = Normalizer.normalize(text.lowercase().replace("œ", "oe"), Normalizer.Form.NFD)
        .replace(marks, "")

    fun matches(index: Map<String, String>, query: String): List<String> {
        val words = normalize(query.trim()).split(' ').filter(String::isNotEmpty)
        return index.keys.filter { emoji ->
            val names = index.getValue(emoji)
            words.all { it in names || it == key(emoji) }
        }.sortedBy { emoji ->
            val names = index.getValue(emoji)
            when {
                words.firstOrNull() == key(emoji) -> 0
                words.all { " $it " in names } -> 1
                words.all { " $it" in names } -> 2
                else -> 3
            }
        }
    }
}
