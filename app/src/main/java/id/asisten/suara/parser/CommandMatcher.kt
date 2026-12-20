package id.asisten.suara.parser

import id.asisten.suara.data.VoiceCommand

data class MatchResult(val command: VoiceCommand, val phrase: String, val score: Double, val phraseLength: Int)

class CommandMatcher(private val wakeWord: String) {

    /** Bentuk baku sebuah frasa: huruf kecil, tanpa tanda baca, tanpa kata pengisi, tanpa nama asisten. */
    fun phraseKey(phrase: String): String =
        when (val d = WakeWordMatcher.detect(phrase, wakeWord)) {
            is WakeDetection.WithCommand -> d.command
            else -> TextNormalizer.normalize(phrase)
        }

    fun match(utterance: String, commands: List<VoiceCommand>): MatchResult? {
        val u = phraseKey(utterance)
        if (u.isEmpty()) return null
        var best: MatchResult? = null
        for (c in commands) {
            if (!c.enabled) continue
            for (raw in c.phrases) {
                val p = phraseKey(raw)
                val s = score(u, p)
                if (s < THRESHOLD) continue
                val cand = MatchResult(c, raw, s, p.split(' ').size)
                if (best == null || isBetter(cand, best)) best = cand
            }
        }
        return best
    }

    /** Mengembalikan pesan konflik jika frasa command yang diaktifkan sudah dipakai command aktif lain. */
    fun findConflict(candidate: VoiceCommand, others: List<VoiceCommand>): String? {
        if (!candidate.enabled) return null
        val keys = candidate.phrases.map { phraseKey(it) }.filter { it.isNotEmpty() }.toSet()
        for (o in others) {
            if (o.id == candidate.id || !o.enabled) continue
            for (p in o.phrases) {
                if (phraseKey(p) in keys) return "Frasa \"$p\" sudah dipakai perintah \"${o.name}\"."
            }
        }
        return null
    }

    private fun isBetter(a: MatchResult, b: MatchResult): Boolean {
        val diff = a.score - b.score
        return when {
            diff > 1e-9 -> true
            diff < -1e-9 -> false
            a.command.priority != b.command.priority -> a.command.priority > b.command.priority
            else -> a.phraseLength > b.phraseLength
        }
    }

    private fun score(u: String, p: String): Double {
        if (p.isEmpty()) return 0.0
        if (u == p) return 1.0
        if (" $u ".contains(" $p ")) {
            val coverage = p.split(' ').size.toDouble() / u.split(' ').size
            if (coverage >= 0.6) return 0.85 + 0.1 * coverage
        }
        val r = Similarity.ratio(u, p)
        return if (r >= 0.8) r * 0.9 else 0.0
    }

    companion object {
        const val THRESHOLD = 0.8
    }
}
