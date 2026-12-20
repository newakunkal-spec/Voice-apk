package id.asisten.suara.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import id.asisten.suara.data.AppSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

class Speaker(ctx: Context) {
    private val initDone = CompletableDeferred<Boolean>()
    @Volatile var indonesianAvailable = true
        private set
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts.setLanguage(Locale.forLanguageTag("id-ID"))
                indonesianAvailable = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                initDone.complete(true)
            } else {
                initDone.complete(false)
            }
        }
    }

    suspend fun voices(): List<Voice> {
        if (!initDone.await()) return emptyList()
        return tts.voices.orEmpty()
            .filter { it.locale.language == "id" || it.locale.language == "in" }
            .sortedBy { it.name }
    }

    /** Berbicara dan menunggu selesai, agar mikrofon tidak merekam suara asisten sendiri. */
    suspend fun speak(text: String, s: AppSettings) {
        if (!s.ttsEnabled || text.isBlank()) return
        if (!initDone.await()) return
        tts.setSpeechRate(s.speechRate.coerceIn(0.5f, 2f))
        if (s.voiceName.isNotBlank()) {
            tts.voices.orEmpty().firstOrNull { it.name == s.voiceName }?.let { tts.voice = it }
        }
        suspendCancellableCoroutine<Unit> { cont ->
            val id = UUID.randomUUID().toString()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == id && cont.isActive) cont.resume(Unit)
                }
                @Deprecated("Deprecated in Java")
                @Suppress("OVERRIDE_DEPRECATION")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == id && cont.isActive) cont.resume(Unit)
                }
            })
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, s.ttsVolume.coerceIn(0f, 1f))
            }
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, id) != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resume(Unit)
            }
            cont.invokeOnCancellation { tts.stop() }
        }
    }
}
