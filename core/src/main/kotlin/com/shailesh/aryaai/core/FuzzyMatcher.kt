package com.shailesh.aryaai.core

import kotlin.math.min

/**
 * Normalizes noisy speech-to-text strings (Hindi/Hinglish/English) and scores similarity
 * using token matching + Levenshtein edit distance so misheard app names still resolve accurately.
 */
object FuzzyMatcher {

    private val commonAliases = mapOf(
        "watsp" to "whatsapp",
        "whatsap" to "whatsapp",
        "watsap" to "whatsapp",
        "whats app" to "whatsapp",
        "insta" to "instagram",
        "instgram" to "instagram",
        "yt" to "youtube",
        "you tube" to "youtube",
        "u tube" to "youtube",
        "gmap" to "maps",
        "gmaps" to "maps",
        "google map" to "maps",
        "google maps" to "maps",
        "map" to "maps",
        "kalkulator" to "calculator",
        "calc" to "calculator",
        "teligram" to "telegram",
        "tele gram" to "telegram",
        "snap" to "snapchat",
        "flpkart" to "flipkart",
        "amzon" to "amazon",
        "fb" to "facebook",
        "face book" to "facebook",
        "playstore" to "play store",
        "filemanager" to "file manager",
        "setting" to "settings",
        "cam" to "camera",
        "gallary" to "gallery",
        "galary" to "gallery",
        "spotify" to "spotify",
        "krom" to "chrome",
        "crome" to "chrome"
    )

    fun normalize(input: String): String {
        val raw = input.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return commonAliases[raw] ?: raw
    }

    fun compact(input: String): String = normalize(input).replace(" ", "")

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
            }
            val tmp = prev; prev = curr; curr = tmp
        }
        return prev[b.length]
    }

    /** Returns similarity score in 0.0..1.0 between query and candidate label. */
    fun score(query: String, candidate: String): Double {
        val qNorm = normalize(query)
        val cNorm = normalize(candidate)
        if (qNorm.isEmpty() || cNorm.isEmpty()) return 0.0
        if (qNorm == cNorm) return 1.0

        val qComp = qNorm.replace(" ", "")
        val cComp = cNorm.replace(" ", "")
        if (qComp == cComp) return 0.98
        if (cNorm.contains(qNorm) || cComp.contains(qComp)) return 0.90
        if (qNorm.contains(cNorm) && cNorm.length >= 3) return 0.85

        // Token overlap
        val qTokens = qNorm.split(" ").filter { it.length >= 2 }.toSet()
        val cTokens = cNorm.split(" ").filter { it.length >= 2 }.toSet()
        if (qTokens.isNotEmpty() && cTokens.isNotEmpty()) {
            val common = qTokens.intersect(cTokens).size
            if (common > 0) {
                return 0.72 + 0.18 * (common.toDouble() / maxOf(qTokens.size, cTokens.size))
            }
        }

        // Edit distance similarity
        val dist = levenshtein(qComp, cComp)
        val maxLen = maxOf(qComp.length, cComp.length)
        return (1.0 - dist.toDouble() / maxLen).coerceIn(0.0, 1.0)
    }

    fun <T> bestMatch(query: String, items: List<T>, labelOf: (T) -> String, threshold: Double = 0.56): T? {
        var best: T? = null
        var bestScore = threshold
        for (item in items) {
            val s = score(query, labelOf(item))
            if (s > bestScore) {
                bestScore = s
                best = item
            }
        }
        return best
    }
}
