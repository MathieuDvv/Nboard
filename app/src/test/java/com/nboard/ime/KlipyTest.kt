package com.nboard.ime

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class KlipyTest {
    private val host = "https://static.klipy.com/ii"
    private val body = """
        {"result":true,"data":{"data":[
          {"title":"Party","file":{
            "md":{"gif":{"url":"$host/md.gif"},"webp":{"url":"$host/md.webp"}},
            "sm":{"webp":{"url":"$host/sm.webp"},"png":{"url":"$host/sm.png"},"mp4":{"url":"$host/sm.mp4"}}}},
          {"title":"Elsewhere","file":{"md":{"gif":{"url":"https://example.com/a.gif"}}}},
          {"title":"Not encrypted","file":{"md":{"gif":{"url":"http://static.klipy.com/a.gif"}}}},
          {"title":"No files"}
        ],"current_page":1,"per_page":24,"has_next":true}}
    """

    @Test
    fun parse_keepsOnlyEncryptedKlipyFiles() {
        val page = Klipy.parse(body, MediaKind.GIF)
        assertEquals(listOf("Party"), page.items.map { it.title })
        assertTrue(page.hasNext)
        assertEquals(4, page.items.single().files.size)
    }

    @Test(expected = KlipyException::class)
    fun parse_rejectsFailedResponse() {
        Klipy.parse("""{"result":false,"errors":{"message":["invalid"]}}""", MediaKind.GIF)
    }

    @Test
    fun fileFor_prefersNativeFormatThenWhatTheFieldAccepts() {
        val gif = Klipy.parse(body, MediaKind.GIF).items.single()
        val sticker = Klipy.parse(body, MediaKind.STICKER).items.single()
        assertEquals("$host/md.gif", gif.fileFor { true }?.url.toString())
        assertEquals("$host/md.webp", sticker.fileFor { true }?.url.toString())
        assertEquals("$host/sm.png", sticker.fileFor { it == "image/png" }?.url.toString())
        assertNull(gif.fileFor { false })
    }

    @Test
    fun preview_usesSmallFileAndAvoidsWebpOnOldAndroid() {
        val item = Klipy.parse(body, MediaKind.GIF).items.single()
        assertEquals("$host/sm.webp", item.preview(true)?.url.toString())
        assertEquals("$host/md.gif", item.preview(false)?.url.toString())
    }

    @Test
    fun url_encodesQueryAndFiltersContent() {
        val base = "https://api.klipy.com".toHttpUrl()
        val search = Klipy.url("k/1", MediaKind.STICKER, " joyeux noël & co ", 2, Locale.FRANCE, base)
        assertEquals("/api/v1/k%2F1/stickers/search", search.encodedPath)
        assertEquals("joyeux noël & co", search.queryParameter("q"))
        assertEquals("fr_FR", search.queryParameter("locale"))
        assertEquals("high", search.queryParameter("content_filter"))
        // No identifier is ever sent for the person typing.
        assertNull(search.queryParameter("customer_id"))

        val trending = Klipy.url("key", MediaKind.GIF, " ", 1, Locale("fr"), base)
        assertEquals("/api/v1/key/gifs/trending", trending.encodedPath)
        assertNull(trending.queryParameter("q"))
        assertNull(trending.queryParameter("locale"))
    }

    @Test
    fun errors_explainWhatToDo() {
        assertTrue(mediaErrorText(java.io.IOException()).startsWith("Couldn't reach"))
        assertTrue(mediaErrorText(KlipyException(404)).contains("key"))
        assertTrue(mediaErrorText(KlipyException(429)).startsWith("Too many"))
    }
}
