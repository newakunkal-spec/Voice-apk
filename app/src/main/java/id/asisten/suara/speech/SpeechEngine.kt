package id.asisten.suara.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

sealed interface SttResult {
    data class Heard(val alternatives: List<String>) : SttResult
    data class Failed(val kind: Kind, val message: String) : SttResult
    enum class Kind { SILENCE, TRANSIENT, FATAL }
}

/**
 * Speech-to-text memakai android.speech.SpeechRecognizer.
 * Di Android 13+ pengenal on-device dipakai bila tersedia (suara tidak meninggalkan perangkat).
 * Pengenal online hanya dipakai jika pengguna mengizinkannya di Pengaturan.
 */
// SpeechRecognizer.ERROR_SERVER_DISABLED (API 31) tidak terbaca oleh compiler; nilainya 14.
private const val ERROR_SERVER_DISABLED = 14

class SpeechEngine(private val ctx: Context) {

    /** Null jika pengenalan suara dapat dipakai dengan pengaturan saat ini, selain itu pesan penjelasan. */
    fun problem(allowOnline: Boolean): String? {
        if (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) return null
        if (allowOnline) {
            return if (SpeechRecognizer.isRecognitionAvailable(ctx)) null
            else "Layanan pengenalan suara tidak tersedia di perangkat ini."
        }
        return if (Build.VERSION.SDK_INT >= 33) {
            "Pengenalan suara offline belum tersedia. Unduh paket bahasa Indonesia offline di pengaturan suara Google, atau izinkan pengenalan online di Pengaturan."
        } else {
            "Android di bawah 13 tidak bisa menjamin pengenalan offline. Izinkan pengenalan online di Pengaturan untuk memakai suara."
        }
    }

    private fun create(allowOnline: Boolean): SpeechRecognizer? = when {
        Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx) ->
            SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        allowOnline && SpeechRecognizer.isRecognitionAvailable(ctx) -> SpeechRecognizer.createSpeechRecognizer(ctx)
        else -> null
    }

    suspend fun listenOnce(allowOnline: Boolean): SttResult = withContext(Dispatchers.Main) {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return@withContext SttResult.Failed(SttResult.Kind.FATAL, "Izin mikrofon belum diberikan.")
        }
        val recognizer = create(allowOnline)
            ?: return@withContext SttResult.Failed(
                SttResult.Kind.FATAL,
                problem(allowOnline) ?: "Pengenalan suara tidak tersedia."
            )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        }
        try {
            suspendCancellableCoroutine<SttResult> { cont ->
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onError(error: Int) {
                        if (cont.isActive) cont.resume(mapError(error))
                    }
                    override fun onResults(results: Bundle?) {
                        val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
                        if (cont.isActive) {
                            cont.resume(
                                if (list.isEmpty()) SttResult.Failed(SttResult.Kind.SILENCE, "Tidak ada ucapan terdeteksi.")
                                else SttResult.Heard(list)
                            )
                        }
                    }
                })
                recognizer.startListening(intent)
            }
        } finally {
            recognizer.destroy()
        }
    }

    private fun mapError(code: Int): SttResult.Failed = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            SttResult.Failed(SttResult.Kind.SILENCE, "Tidak ada ucapan terdeteksi.")
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            SttResult.Failed(SttResult.Kind.FATAL, "Izin mikrofon belum diberikan.")
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
            SttResult.Failed(SttResult.Kind.FATAL, "Tidak ada koneksi internet untuk pengenalan suara online. Gunakan pengenalan offline.")
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            SttResult.Failed(SttResult.Kind.FATAL, "Paket bahasa Indonesia belum terpasang untuk pengenalan suara.")
        ERROR_SERVER_DISABLED ->
            SttResult.Failed(SttResult.Kind.FATAL, "Layanan pengenalan suara dinonaktifkan di perangkat ini.")
        else -> SttResult.Failed(SttResult.Kind.TRANSIENT, "Pengenalan suara terganggu (kode $code).")
    }
}
