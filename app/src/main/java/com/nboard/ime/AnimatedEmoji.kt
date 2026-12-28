package com.nboard.ime

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Google's animated Noto emoji, used as the default stickers. The list ships with the app, so
 * searching stays on the phone. Only the images come from Google Fonts, without a key.
 */
internal object AnimatedEmoji {
    private val HOST = "https://fonts.gstatic.com/s/e/notoemoji/latest/".toHttpUrl()

    /** Sticker to searchable names, most popular first. */
    fun index(stickers: Sequence<String>, names: Sequence<String>): Map<String, String> {
        val labels = names.associate { it.substringBefore('\t') to it.substringAfter('\t') }
        return stickers.filter { it.isNotBlank() }.associate { line ->
            val emoji = line.substringBefore('\t').split('_')
                .joinToString("") { String(Character.toChars(it.toInt(16))) }
            emoji to EmojiSearch.normalize(" ${labels[EmojiSearch.key(emoji)].orEmpty()} ${line.substringAfter('\t')} ")
        }
    }

    fun find(index: Map<String, String>, query: String): List<MediaItem> {
        return (if (query.isBlank()) index.keys else EmojiSearch.matches(index, query)).map(::item)
    }

    private fun item(emoji: String): MediaItem {
        val code = emoji.codePoints().toArray().joinToString("_") { it.toString(16) }
        fun file(name: String, mime: String) = MediaFile(url(code, name), mime)
        return MediaItem(emoji, MediaKind.ANIMATED_EMOJI, mapOf(
            ("md" to "webp") to file("512.webp", "image/webp"),
            ("md" to "gif") to file("512.gif", "image/gif"),
            ("md" to "png") to file("512.png", "image/png"),
            // Animations are around 360 KB each, so the grid shows small stills.
            ("sm" to "png") to file("128.png", "image/png")
        ))
    }

    private fun url(code: String, name: String): HttpUrl {
        return HOST.newBuilder().addPathSegment(code).addPathSegment(name).build()
    }
}
