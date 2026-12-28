package com.nboard.ime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Rank common words by corpus frequency, then score single-edit typing errors.
 * Buckets bound the work per key. Longer-tail words remain in the regular EN/FR engine.
 */
internal class TinyWordModel(lines: Sequence<String>) {
    private val words = lines.mapNotNull { line ->
        val word = line.substringBefore(' ').lowercase()
        val count = line.substringAfter(' ').toIntOrNull() ?: return@mapNotNull null
        if (word.length in 2..24 && word.all { it.isLetter() || it == '\'' }) word to count else null
    }.take(12_000).toList().sortedByDescending { it.second }.distinctBy { it.first }
    private val buckets = words.groupBy { it.first.first() }

    fun complete(prefix: String): List<String> {
        if (prefix.isEmpty()) return words.take(3).map { it.first }
        return buckets[prefix.first()].orEmpty().asSequence().map { it.first }
            .filter { it.length > prefix.length && it.startsWith(prefix) }.take(3).toList()
    }

    fun correction(input: String): String? {
        if (input.length !in 4..24) return null
        var best: String? = null
        var score = 0L
        var runnerUp = 0L
        for ((word, count) in buckets[input.first()].orEmpty()) {
            if (input == word || word.startsWith(input)) return null
            val weight = editWeight(input, word)
            val candidate = count.toLong() * weight
            if (candidate > score) {
                runnerUp = score
                score = candidate
                best = word
            } else if (candidate > runnerUp) runnerUp = candidate
        }
        return best?.takeIf { score >= 3 * runnerUp }
    }

    private fun editWeight(a: String, b: String): Int {
        if (abs(a.length - b.length) > 1) return 0
        val n = minOf(a.length, b.length)
        var i = 0
        while (i < n && a[i] == b[i]) i++
        if (a.length != b.length) {
            val longer = if (a.length > b.length) a else b
            val shorter = if (a.length > b.length) b else a
            return if (longer.regionMatches(i + 1, shorter, i, n - i)) 2 else 0
        }
        if (i == n) return 0
        if (i + 1 < n && a[i] == b[i + 1] && a[i + 1] == b[i] &&
            a.regionMatches(i + 2, b, i + 2, n - i - 2)) return 5
        return if (a.regionMatches(i + 1, b, i + 1, n - i - 1)) 1 else 0
    }
}

internal fun NboardImeService.reloadWordModel() {
    val pack = PackCatalog.active(this)
    val key = pack?.id ?: keyboardLanguageMode.value
    if (modelKey == key) return
    modelJob?.cancel()
    modelKey = key
    externalLanguage = pack != null
    tinyModel = null
    predictionRenderCache = null
    val mode = keyboardLanguageMode
    modelJob = serviceScope.launch {
        tinyModel = withContext(Dispatchers.IO) {
            try {
                if (pack != null) {
                    pack.file(this@reloadWordModel).useLines { TinyWordModel(it) }
                } else {
                    val languages = when (mode) {
                        KeyboardLanguageMode.ENGLISH -> listOf("english")
                        KeyboardLanguageMode.FRENCH -> listOf("french")
                        else -> listOf("english", "french")
                    }
                    val lines = languages.flatMap { language ->
                        assets.open("dictionaries/${language}_50k.txt").bufferedReader().useLines {
                            it.take(12_000 / languages.size).toList()
                        }
                    }
                    TinyWordModel(lines.asSequence())
                }
            } catch (_: java.io.IOException) {
                null
            }
        }
        predictionRenderCache = null
        if (isAiModeButtonInitialized()) refreshUi()
    }
}
