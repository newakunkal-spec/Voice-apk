package id.asisten.suara.wake

import id.asisten.suara.parser.WakeDetection
import id.asisten.suara.parser.WakeWordMatcher
import id.asisten.suara.speech.SpeechEngine
import id.asisten.suara.speech.SttResult
import kotlinx.coroutines.delay

sealed interface WakeResult {
    /** inlineCommand terisi bila perintah diucapkan dalam kalimat yang sama dengan nama asisten. */
    data class Detected(val inlineCommand: String?) : WakeResult
    data class Failed(val message: String) : WakeResult
}

/**
 * Batas antara deteksi wake word dan pengenalan perintah. Engine khusus seperti Porcupine atau
 * openWakeWord dapat menggantikan SttWakeWordEngine dengan mengimplementasikan interface ini
 * dan mengembalikan Detected(null).
 */
interface WakeWordEngine {
    suspend fun awaitWake(wakeWord: String, allowOnline: Boolean): WakeResult
}

/**
 * Wake word berbasis speech-to-text: mengenali ucapan lalu mencari nama asisten di awal kalimat.
 * Nama bebas tanpa pelatihan model, tetapi lebih boros baterai daripada detektor khusus.
 */
class SttWakeWordEngine(private val speech: SpeechEngine) : WakeWordEngine {
    override suspend fun awaitWake(wakeWord: String, allowOnline: Boolean): WakeResult {
        var backoff = 0
        while (true) {
            when (val r = speech.listenOnce(allowOnline)) {
                is SttResult.Heard -> {
                    backoff = 0
                    for (alt in r.alternatives) {
                        val d = WakeWordMatcher.detect(alt, wakeWord)
                        if (d is WakeDetection.WakeOnly) return WakeResult.Detected(null)
                        if (d is WakeDetection.WithCommand) return WakeResult.Detected(d.command)
                    }
                }
                is SttResult.Failed -> when (r.kind) {
                    SttResult.Kind.FATAL -> return WakeResult.Failed(r.message)
                    SttResult.Kind.SILENCE -> backoff = 0
                    SttResult.Kind.TRANSIENT -> backoff = minOf(backoff + 1, 5)
                }
            }
            delay(250L + backoff * 1000L)
        }
    }
}
