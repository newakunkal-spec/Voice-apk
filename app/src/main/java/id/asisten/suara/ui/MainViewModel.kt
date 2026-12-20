package id.asisten.suara.ui

import android.app.Application
import android.speech.tts.Voice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.asisten.suara.AssistantApp
import id.asisten.suara.data.AppSettings
import id.asisten.suara.data.VoiceCommand
import id.asisten.suara.parser.CommandMatcher
import id.asisten.suara.service.VoiceService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val a = application as AssistantApp

    /** null selama pengaturan masih dimuat, agar layar awal tidak berkedip. */
    val settings: StateFlow<AppSettings?> = a.store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val commands: StateFlow<List<VoiceCommand>> =
        a.store.commands.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val state = a.engine.state
    val log = a.engine.log
    val serviceRunning = a.serviceRunning
    val apps = a.apps

    fun setName(name: String) = update { it.copy(assistantName = name.trim()) }

    fun update(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { a.store.updateSettings(change) }
    }

    /** Mengembalikan pesan konflik, atau null jika tersimpan. */
    suspend fun saveCommand(c: VoiceCommand): String? {
        val s = a.store.settings.first()
        val others = a.store.commands.first()
        CommandMatcher(s.assistantName).findConflict(c, others)?.let { return it }
        a.store.updateCommands { list ->
            if (list.any { it.id == c.id }) list.map { if (it.id == c.id) c else it } else list + c
        }
        return null
    }

    fun setEnabled(c: VoiceCommand, enabled: Boolean) {
        viewModelScope.launch {
            val s = a.store.settings.first()
            val candidate = c.copy(enabled = enabled)
            val conflict = if (enabled) CommandMatcher(s.assistantName).findConflict(candidate, a.store.commands.first()) else null
            if (conflict != null) {
                a.engine.setError("Tidak bisa diaktifkan. $conflict")
            } else {
                a.store.updateCommands { list -> list.map { if (it.id == c.id) candidate else it } }
            }
        }
    }

    fun delete(c: VoiceCommand) {
        viewModelScope.launch { a.store.updateCommands { list -> list.filterNot { it.id == c.id } } }
    }

    fun pushToTalk() { viewModelScope.launch { a.engine.pushToTalk() } }
    fun test(c: VoiceCommand) { viewModelScope.launch { a.engine.testCommand(c) } }
    fun speakSample() { viewModelScope.launch { a.engine.speakSample() } }
    fun dismissError() = a.engine.clearError()

    fun recognitionProblem(s: AppSettings): String? = a.engine.recognitionProblem(s)

    suspend fun voices(): List<Voice> = a.speaker.voices()
    val indonesianVoiceAvailable get() = a.speaker.indonesianAvailable

    fun startService() = VoiceService.start(getApplication())
    fun stopService() = VoiceService.stop(getApplication())
}
