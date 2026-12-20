package id.asisten.suara.engine

import id.asisten.suara.actions.ActionEngine
import id.asisten.suara.actions.ActionResult
import id.asisten.suara.data.AppSettings
import id.asisten.suara.data.Store
import id.asisten.suara.data.VoiceCommand
import id.asisten.suara.parser.CommandMatcher
import id.asisten.suara.parser.WakeDetection
import id.asisten.suara.parser.WakeWordMatcher
import id.asisten.suara.speech.SpeechEngine
import id.asisten.suara.speech.SttResult
import id.asisten.suara.tts.Speaker
import id.asisten.suara.wake.WakeResult
import id.asisten.suara.wake.WakeWordEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface VoiceState {
    data object Idle : VoiceState
    data object ListeningForName : VoiceState
    data object ListeningForCommand : VoiceState
    data object Working : VoiceState
    data object Speaking : VoiceState
    data class Error(val message: String) : VoiceState
}

/** Riwayat singkat di memori saja; tidak ditulis ke disk dan tidak menyimpan audio. */
data class LogEntry(val heard: String, val result: String, val ok: Boolean, val time: Long = System.currentTimeMillis())

class VoiceEngine(
    private val store: Store,
    private val speech: SpeechEngine,
    private val speaker: Speaker,
    private val wake: WakeWordEngine,
    private val actions: ActionEngine,
) {
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val state: StateFlow<VoiceState> = _state.asStateFlow()
    private val _log = MutableStateFlow<List<LogEntry>>(emptyList())
    val log: StateFlow<List<LogEntry>> = _log.asStateFlow()

    private val mic = Mutex()
    @Volatile private var currentWake: Job? = null

    fun setError(message: String) { _state.value = VoiceState.Error(message) }
    fun clearError() { if (_state.value is VoiceState.Error) _state.value = VoiceState.Idle }
    fun recognitionProblem(s: AppSettings): String? = speech.problem(s.allowOnlineRecognition)

    /** Mendengarkan nama asisten terus-menerus. Kembali hanya jika ada kesalahan yang tidak bisa dipulihkan. */
    suspend fun runWakeLoop(): Unit = coroutineScope {
        clearError()
        try {
            while (isActive) {
                val s = store.settings.first()
                if (s.assistantName.isBlank()) {
                    setError("Nama asisten belum diatur.")
                    return@coroutineScope
                }
                val keepGoing = mic.withLock {
                    _state.value = VoiceState.ListeningForName
                    val job = async { wake.awaitWake(s.assistantName, s.allowOnlineRecognition) }
                    currentWake = job
                    val result = try {
                        job.await()
                    } catch (e: CancellationException) {
                        if (!isActive) throw e
                        null
                    } finally {
                        currentWake = null
                    }
                    when (result) {
                        null -> true
                        is WakeResult.Failed -> { setError(result.message); false }
                        is WakeResult.Detected -> { afterWake(result.inlineCommand, s); true }
                    }
                }
                if (!keepGoing) return@coroutineScope
            }
        } finally {
            if (_state.value !is VoiceState.Error) _state.value = VoiceState.Idle
        }
    }

    /** Tombol bicara: tidak memerlukan nama asisten, tetapi nama di awal kalimat tetap diterima. */
    suspend fun pushToTalk() {
        val s = store.settings.first()
        if (s.assistantName.isBlank()) return
        currentWake?.cancel()
        mic.withLock {
            _state.value = VoiceState.ListeningForCommand
            when (val r = speech.listenOnce(s.allowOnlineRecognition)) {
                is SttResult.Heard -> {
                    val cleaned = r.alternatives.map { a ->
                        (WakeWordMatcher.detect(a, s.assistantName) as? WakeDetection.WithCommand)?.command ?: a
                    }
                    execute(cleaned, s)
                }
                is SttResult.Failed -> finish(s, "", r.message, false)
            }
            _state.value = VoiceState.Idle
        }
    }

    suspend fun testCommand(c: VoiceCommand) {
        val s = store.settings.first()
        val r = actions.run(c.steps)
        finish(s, "Uji: ${c.name}", resultMessage(c, r, s), r.ok)
        _state.value = VoiceState.Idle
    }

    suspend fun speakSample() {
        val s = store.settings.first()
        _state.value = VoiceState.Speaking
        speaker.speak("${s.assistantName} siap. Ada yang bisa saya bantu?", s)
        _state.value = VoiceState.Idle
    }

    private suspend fun afterWake(inline: String?, s: AppSettings) {
        var heard: List<String>? = inline?.takeIf { it.isNotBlank() }?.let { listOf(it) }
        if (heard == null) {
            _state.value = VoiceState.Speaking
            speaker.speak("${s.assistantName} di sini. Ada yang bisa saya bantu?", s)
            _state.value = VoiceState.ListeningForCommand
            when (val r = speech.listenOnce(s.allowOnlineRecognition)) {
                is SttResult.Heard -> heard = r.alternatives
                is SttResult.Failed -> {
                    finish(s, "", r.message, false)
                    return
                }
            }
        }
        execute(heard ?: return, s)
    }

    private suspend fun execute(heard: List<String>, s: AppSettings) {
        _state.value = VoiceState.Working
        val commands = store.commands.first()
        val matcher = CommandMatcher(s.assistantName)
        val best = heard.mapNotNull { matcher.match(it, commands) }.maxByOrNull { it.score }
        val shown = heard.firstOrNull().orEmpty()
        if (best == null) {
            finish(s, shown, "Perintah belum terdaftar.", false)
            return
        }
        val r = actions.run(best.command.steps)
        finish(s, shown, resultMessage(best.command, r, s), r.ok)
    }

    private fun resultMessage(c: VoiceCommand, r: ActionResult, s: AppSettings): String {
        val msg = when {
            !r.ok -> r.message ?: "Perintah gagal dijalankan."
            r.message != null -> r.message
            c.response.isNotBlank() -> c.response
            else -> "Perintah berhasil dijalankan."
        }
        return msg.replace("{nama}", s.assistantName, ignoreCase = true)
    }

    private suspend fun finish(s: AppSettings, heard: String, spoken: String, ok: Boolean) {
        _log.update { (listOf(LogEntry(heard, spoken, ok)) + it).take(20) }
        _state.value = VoiceState.Speaking
        speaker.speak(spoken, s)
    }
}
