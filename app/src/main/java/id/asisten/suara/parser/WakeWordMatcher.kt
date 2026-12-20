package id.asisten.suara.parser

sealed interface WakeDetection {
    data object None : WakeDetection
    data object WakeOnly : WakeDetection
    data class WithCommand(val command: String) : WakeDetection
}

/**
 * Mencari nama asisten di awal ucapan. Pengenal suara sering salah eja nama kustom,
 * jadi kecocokan dibuat toleran terhadap beberapa huruf dan spasi yang terpecah ("nex us").
 */
object WakeWordMatcher {
    private val greetings = setOf("hei", "hai", "halo", "hey", "hello", "oke", "ok", "okay")

    fun detect(utterance: String, wakeWord: String): WakeDetection {
        val wake = TextNormalizer.normalize(wakeWord, dropFillers = false).replace(" ", "")
        if (wake.isEmpty()) return WakeDetection.None
        val tokens = TextNormalizer.tokens(utterance, dropFillers = false)

        var start = 0
        while (start < tokens.size && tokens[start] in greetings && tokens[start] != wake) start++

        var bestK = 0
        var bestSim = 0.0
        for (k in 1..3) {
            if (start + k > tokens.size) break
            val sim = Similarity.ratio(tokens.subList(start, start + k).joinToString(""), wake)
            if (sim > bestSim) { bestSim = sim; bestK = k }
        }
        val threshold = when {
            wake.length <= 3 -> 1.0
            wake.length == 4 -> 0.75
            else -> 0.72
        }
        if (bestK == 0 || bestSim < threshold) return WakeDetection.None

        val rest = TextNormalizer.normalize(tokens.drop(start + bestK).joinToString(" "))
        return if (rest.isEmpty()) WakeDetection.WakeOnly else WakeDetection.WithCommand(rest)
    }
}
