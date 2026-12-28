package com.nboard.ime

import android.content.ClipDescription
import android.content.Context
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

internal enum class MediaKind(val path: String, val label: String, private val formats: List<String>) {
    GIF("gifs", "GIFs", listOf("gif", "webp", "jpg")),
    STICKER("stickers", "stickers", listOf("webp", "gif", "png")),
    ANIMATED_EMOJI("", "stickers", listOf("webp", "gif", "png"));

    /** Best file first. Medium is sharp enough in a chat and far lighter than HD. */
    val ranking: List<Pair<String, String>>
        get() = formats.flatMap { format -> listOf("md", "hd", "sm", "xs").map { size -> size to format } }
}

internal data class MediaFile(val url: HttpUrl, val mime: String)

internal data class MediaItem(val title: String, val kind: MediaKind, val files: Map<Pair<String, String>, MediaFile>) {
    /** The best file the text field accepts, or null when it takes no such image. */
    fun fileFor(accepts: (String) -> Boolean): MediaFile? {
        return kind.ranking.firstNotNullOfOrNull { rank -> files[rank]?.takeIf { accepts(it.mime) } }
    }

    fun preview(animatedWebp: Boolean): MediaFile? {
        if (kind == MediaKind.ANIMATED_EMOJI) return files["sm" to "png"]
        val formats = if (animatedWebp) listOf("webp", "gif") else listOf("gif")
        return formats.flatMap { format -> listOf("sm", "xs", "md", "hd").map { it to format } }
            .firstNotNullOfOrNull { files[it] } ?: files.values.firstOrNull()
    }
}

internal data class MediaPage(val items: List<MediaItem>, val hasNext: Boolean)

internal class KlipyException(val code: Int) : IOException("KLIPY request failed ($code)")

/** GIFs and optional stickers. Nothing is requested until the user opens KLIPY content. */
internal object Klipy {
    private val HOST = "https://api.klipy.com".toHttpUrl()
    private const val PAGE_SIZE = 24
    private const val MAX_LIST_BYTES = 2_000_000L
    private const val MAX_CACHE_BYTES = 24_000_000L
    private const val MAX_IMAGE_BYTES = 16_000_000L
    private val MIMES = mapOf(
        "gif" to "image/gif", "webp" to "image/webp", "png" to "image/png", "jpg" to "image/jpeg"
    )

    private val client by lazy {
        OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).followRedirects(false).build()
    }

    // Google's emoji may be cached. KLIPY's rules don't allow it, so its client has no cache.
    @Volatile private var cachingClient: OkHttpClient? = null

    fun cacheAnimatedEmoji(directory: File) {
        if (cachingClient == null) {
            cachingClient = client.newBuilder().cache(Cache(directory, MAX_CACHE_BYTES)).build()
        }
    }

    fun key(context: Context): String {
        return KeyboardModeSettings.loadKlipyApiKey(context).ifBlank { BuildConfig.KLIPY_API_KEY }
    }

    fun url(
        key: String, kind: MediaKind, query: String, page: Int,
        locale: Locale = Locale.getDefault(), host: HttpUrl = HOST
    ): HttpUrl {
        val builder = host.newBuilder()
            .addPathSegments("api/v1").addPathSegment(key).addPathSegment(kind.path)
            .addPathSegment(if (query.isBlank()) "trending" else "search")
            .addQueryParameter("page", page.toString())
            .addQueryParameter("per_page", PAGE_SIZE.toString())
            .addQueryParameter("content_filter", "high")
        if (query.isNotBlank()) builder.addQueryParameter("q", query.trim())
        if (locale.language.length == 2 && locale.country.length == 2) {
            builder.addQueryParameter("locale", locale.language + "_" + locale.country)
        }
        return builder.build()
    }

    suspend fun load(key: String, kind: MediaKind, query: String, page: Int): MediaPage {
        return parse(fetch(client, url(key, kind, query, page), MAX_LIST_BYTES).decodeToString(), kind)
    }

    suspend fun image(file: MediaFile, kind: MediaKind): ByteArray {
        val from = if (kind == MediaKind.ANIMATED_EMOJI) cachingClient ?: client else client
        return fetch(from, file.url, MAX_IMAGE_BYTES)
    }

    fun parse(raw: String, kind: MediaKind): MediaPage {
        val root = JSONObject(raw)
        if (!root.optBoolean("result")) throw KlipyException(200)
        val data = root.getJSONObject("data")
        val rows = data.getJSONArray("data")
        val items = (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val sizes = row.optJSONObject("file") ?: return@mapNotNull null
            val files = LinkedHashMap<Pair<String, String>, MediaFile>()
            for (size in sizes.keys()) {
                val formats = sizes.optJSONObject(size) ?: continue
                for ((format, mime) in MIMES) {
                    val url = formats.optJSONObject(format)?.optString("url")?.toHttpUrlOrNull() ?: continue
                    if (url.isHttps && (url.host == "klipy.com" || url.host.endsWith(".klipy.com"))) {
                        files[size to format] = MediaFile(url, mime)
                    }
                }
            }
            if (files.isEmpty()) null else MediaItem(row.optString("title"), kind, files)
        }
        return MediaPage(items, data.optBoolean("has_next"))
    }

    fun accepts(allowed: Array<String>): (String) -> Boolean {
        return { mime -> allowed.any { ClipDescription.compareMimeTypes(mime, it) } }
    }

    private suspend fun fetch(from: OkHttpClient, url: HttpUrl, limit: Long): ByteArray = suspendCancellableCoroutine { waiter ->
        val call = from.newCall(Request.Builder().url(url).build())
        waiter.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = waiter.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                waiter.resumeWith(runCatching {
                    response.use {
                        if (!it.isSuccessful) throw KlipyException(it.code)
                        val source = checkNotNull(it.body).source()
                        if (source.request(limit + 1)) throw IOException("Response is too large")
                        source.readByteArray()
                    }
                })
            }
        })
    }
}
