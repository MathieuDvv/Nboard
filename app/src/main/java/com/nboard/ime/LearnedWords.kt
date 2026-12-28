package com.nboard.ime

import android.content.Context
import org.json.JSONObject

/** What the keyboard remembers from typing. Stored only on this device. */
internal object LearnedWords {
    private val STORES = listOf(
        KEY_LEARNED_WORD_COUNTS_JSON,
        KEY_LEARNED_BIGRAM_COUNTS_JSON,
        KEY_LEARNED_TRIGRAM_COUNTS_JSON,
        KEY_AUTOCORRECT_REJECTED_JSON
    )

    /** Raised after an edit so a running keyboard drops its own copy instead of saving it back. */
    @Volatile
    var revision = 0
        private set

    private fun prefs(context: Context) = context.getSharedPreferences(KeyboardModeSettings.PREFS_NAME, 0)

    /** Most used first, then alphabetical. */
    fun load(context: Context): List<String> {
        val json = runCatching {
            JSONObject(prefs(context).getString(KEY_LEARNED_WORD_COUNTS_JSON, null) ?: "{}")
        }.getOrDefault(JSONObject())
        return json.keys().asSequence().toList().sortedWith(compareBy({ -json.optInt(it) }, { it }))
    }

    fun forget(context: Context, word: String) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        for (store in STORES) prefs.getString(store, null)?.let { editor.putString(store, without(word, it)) }
        revision++
        editor.apply()
    }

    fun clear(context: Context) {
        val editor = prefs(context).edit()
        STORES.forEach(editor::remove)
        revision++
        editor.apply()
    }

    /** Removes every entry that mentions the word, including phrases and refused corrections. */
    fun without(word: String, raw: String): String {
        val json = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        json.keys().asSequence().toList()
            .filter { word in it.split("|", "->") }
            .forEach(json::remove)
        return json.toString()
    }
}
