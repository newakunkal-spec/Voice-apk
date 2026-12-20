package id.asisten.suara.parser

import java.util.Locale

object TextNormalizer {
    private val fillers = setOf("tolong", "dong", "deh", "ya", "sih", "mohon", "please", "kak", "kita")

    private val canonical = mapOf(
        "bukakan" to "buka", "bukain" to "buka", "membuka" to "buka", "bukanya" to "buka",
        "menyalakan" to "nyalakan", "hidupkan" to "nyalakan", "nyalain" to "nyalakan",
        "mematikan" to "matikan", "matiin" to "matikan",
    )

    fun tokens(text: String, dropFillers: Boolean = true): List<String> {
        val raw = text.lowercase(Locale.forLanguageTag("id-ID"))
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .split(' ')
            .filter { it.isNotEmpty() }
        return if (dropFillers) raw.map { canonical[it] ?: it }.filter { it !in fillers } else raw
    }

    fun normalize(text: String, dropFillers: Boolean = true): String =
        tokens(text, dropFillers).joinToString(" ")
}

object Similarity {
    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    fun ratio(a: String, b: String): Double {
        val longest = maxOf(a.length, b.length)
        return if (longest == 0) 1.0 else 1.0 - levenshtein(a, b).toDouble() / longest
    }
}
