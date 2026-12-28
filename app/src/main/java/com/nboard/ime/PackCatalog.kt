package com.nboard.ime

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class Pack(val id: String, val name: String, val url: String, val digest: String) {
    fun file(context: Context) = File(context.filesDir, "words-$id.txt")

    fun verify(bytes: ByteArray): Boolean =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } == digest
}

/** One row in the layout or language list, wherever it came from. */
internal data class PackEntry(
    val id: String, val title: String, val detail: String,
    val installed: Boolean, val active: Boolean, val pack: Pack? = null
)

private val layoutLabels = mapOf(
    LayoutPackManager.BUILTIN_AZERTY_CLASSIC_ID to ("AZERTY" to "French · Classic"),
    LayoutPackManager.BUILTIN_AZERTY_GBOARD_ID to ("AZERTY" to "French · Gboard"),
    LayoutPackManager.BUILTIN_QWERTY_CLASSIC_ID to ("QWERTY" to "English · Classic"),
    LayoutPackManager.BUILTIN_QWERTY_GBOARD_ID to ("QWERTY" to "English · Gboard"),
    "builtin.es.qwerty" to ("Español" to "Spanish · QWERTY with ñ"),
    "community.arabic.pro" to ("العربية" to "Arabic · Tashkeel"),
    "community.pinyin.qwerty" to ("拼音" to "Chinese · Pinyin QWERTY"),
    "community.german.pro" to ("Deutsch" to "German · QWERTZ"),
    "community.hindi.inscript" to ("हिन्दी" to "Hindi · Inscript"),
    "community.japanese.romaji" to ("日本語" to "Japanese · Romaji QWERTY"),
    "community.russian.qwerty" to ("Русский" to "Russian · Cyrillic")
)

internal fun layoutEntries(installed: List<LayoutPack>, active: String): List<PackEntry> {
    fun entry(id: String, name: String, style: String, local: Boolean, pack: Pack?): PackEntry {
        val (title, detail) = layoutLabels[id] ?: (name to style)
        return PackEntry(id, title, detail, local, id == active, pack)
    }
    val local = installed.map { layout ->
        entry(layout.id, layout.displayName, if (layout.isGboardStyle()) "Imported · Gboard" else "Imported · Classic",
            true, PackCatalog.layouts.find { it.id == layout.id })
    }
    val remote = PackCatalog.layouts.filter { pack -> installed.none { it.id == pack.id } }
        .map { entry(it.id, it.name, "Community", false, it) }
    // Keep downloads in place once installed, so rows don't jump under the finger.
    val order = PackCatalog.layouts.map { it.id }
    val (community, own) = (local + remote).partition { it.id in order }
    return own + community.sortedBy { order.indexOf(it.id) }
}

internal fun languageEntries(installed: Set<String>, active: String): List<PackEntry> =
    listOf(
        KeyboardLanguageMode.FRENCH to ("Français" to "French · Built-in"),
        KeyboardLanguageMode.ENGLISH to ("English" to "Built-in"),
        KeyboardLanguageMode.BOTH to ("Français + English" to "Both languages · Built-in")
    ).map { (mode, text) -> PackEntry(mode.value, text.first, text.second, true, active == mode.value) } +
        PackCatalog.languages.map { pack ->
            val detail = when (pack.id) {
                "ar" -> "Arabic · 787 KB"
                "de" -> "German · 647 KB"
                "es" -> "Spanish · 643 KB"
                "it" -> "Italian · 638 KB"
                "pt" -> "Portuguese · 638 KB"
                else -> "Russian · 999 KB"
            }
            PackEntry(pack.id, pack.name, detail, pack.id in installed, active == pack.id, pack)
        } +
        PackEntry(KeyboardLanguageMode.DISABLED.value, "Off", "No autocorrect", true,
            active == KeyboardLanguageMode.DISABLED.value)

internal object PackCatalog {
    private const val LAYOUTS = "https://raw.githubusercontent.com/MathieuDvv/Nboard/2c400f13ba8dc6d69d82f90f629808a5609ac360/Community%20Layouts"
    private const val WORDS = "https://raw.githubusercontent.com/hermitdave/FrequencyWords/525f9b560de45753a5ea01069454e72e9aa541c6/content/2018"
    val layouts = listOf(
        Pack("community.arabic.pro", "Arabic Pro Tashkeel",
            "$LAYOUTS/arabic-qwerty-gboard.xml",
            "a23acb18da197abeb60da74f43d216cd00adc8604033ae1388d801cc62aeebab"),
        Pack("community.pinyin.qwerty", "Pinyin QWERTY (AI Generated)",
            "$LAYOUTS/chinese-pinyin-gboard.xml",
            "87e8af992119dfafde7f463b88c72a9d6c983ff25f0b8b8e78235e17bbc1b41b"),
        Pack("community.german.pro", "Deutsch Pro",
            "$LAYOUTS/german-qwertz-gboard.xml",
            "a8042696d71797319c7cbe55e2b4413cffc735722daff52d01a440c796ef7615"),
        Pack("community.hindi.inscript", "Hindi Inscript (AI Generated)",
            "$LAYOUTS/hindi-inscript-classic.xml",
            "0c9d774119c7d9e7a29a1811f5cf46cbdf4e709f01342b377b9415b081accd60"),
        Pack("community.japanese.romaji", "Japanese Romaji (AI Generated)",
            "$LAYOUTS/japanese-romaji-gboard.xml",
            "0bf94c6b1da6544ef68bf0c46a06da7fbeb9434c925adbfbd9f81a7e4db5f235"),
        Pack("community.russian.qwerty", "Russian",
            "$LAYOUTS/russian-qwerty-gboard.xml",
            "e0c6f618cede8baae4ae0f628a4331d9d888eb1bfa74e0d86fcb98cc4707d5f0")
    )
    val languages = listOf(
        Pack("ar", "العربية", "$WORDS/ar/ar_50k.txt",
            "bbe98b4b92902b392bdefa2e555a108fdb42a5dd79d261674be5ab666229e19f"),
        Pack("de", "Deutsch", "$WORDS/de/de_50k.txt",
            "d9e50546fd7e8b6fe6542a2b33c51d1331092b2a3916ec09f80d97856068705b"),
        Pack("es", "Español", "$WORDS/es/es_50k.txt",
            "dcff3ad4316192f4dc4ff7d26e637c6ff314ef1ca0f3f720c5649018a71056c0"),
        Pack("it", "Italiano", "$WORDS/it/it_50k.txt",
            "bb96cdcb56d28342c1e909db6b2525448b7767136b7e86a2ccc649a1be66fc19"),
        Pack("pt", "Português", "$WORDS/pt/pt_50k.txt",
            "f97704382f97273ff59488b1885e7ac90d20f81fd92e5fbad3e3ce43633f495c"),
        Pack("ru", "Русский", "$WORDS/ru/ru_50k.txt",
            "6095f507cc167488ec66ada5a85ac50433503a08ad24a07c6eabdf54352c4e7f")
    )

    private val client by lazy {
        OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).followRedirects(false).build()
    }

    private fun key(slot: LanguageProfileSlot) = "words_" + slot.name

    fun active(
        context: Context,
        slot: LanguageProfileSlot = KeyboardModeSettings.loadActiveLanguageProfileSlot(context)
    ): Pack? {
        val id = context.getSharedPreferences(KeyboardModeSettings.PREFS_NAME, 0).getString(key(slot), null)
        return languages.find { it.id == id && it.file(context).isFile }
    }

    fun select(
        context: Context, pack: Pack?,
        slot: LanguageProfileSlot = KeyboardModeSettings.loadActiveLanguageProfileSlot(context)
    ) {
        context.getSharedPreferences(KeyboardModeSettings.PREFS_NAME, 0).edit().putString(key(slot), pack?.id).apply()
    }

    fun install(context: Context, pack: Pack) {
        val request = Request.Builder().url(pack.url).build()
        val bytes = client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val source = checkNotNull(response.body).source()
            check(!source.request(1_048_577))
            source.readByteArray()
        }
        check(pack.verify(bytes))
        if (pack in layouts) {
            LayoutPackManager.installXml(context, bytes.toString(Charsets.UTF_8).trim())
        } else {
            val temp = File.createTempFile("download", ".tmp", context.filesDir)
            try {
                temp.writeBytes(bytes)
                check(temp.renameTo(pack.file(context)))
            } finally {
                temp.delete()
            }
        }
    }
}
