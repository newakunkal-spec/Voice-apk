package id.asisten.suara

import android.app.Application
import android.content.Context
import id.asisten.suara.actions.ActionEngine
import id.asisten.suara.apps.AppManager
import id.asisten.suara.data.Store
import id.asisten.suara.engine.VoiceEngine
import id.asisten.suara.speech.SpeechEngine
import id.asisten.suara.tts.Speaker
import id.asisten.suara.wake.SttWakeWordEngine
import kotlinx.coroutines.flow.MutableStateFlow

/** Service locator sederhana; service dan UI berjalan di proses yang sama dan berbagi engine ini. */
class AssistantApp : Application() {
    val store by lazy { Store(this) }
    val apps by lazy { AppManager(this) }
    val speech by lazy { SpeechEngine(this) }
    val speaker by lazy { Speaker(this) }
    val engine by lazy { VoiceEngine(store, speech, speaker, SttWakeWordEngine(speech), ActionEngine(this)) }
    val serviceRunning = MutableStateFlow(false)
}

val Context.app: AssistantApp get() = applicationContext as AssistantApp
