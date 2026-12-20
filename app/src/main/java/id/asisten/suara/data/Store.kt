package id.asisten.suara.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "asisten_suara")

/** Penyimpanan lokal permanen untuk pengaturan dan command. Tidak ada rekaman suara yang disimpan. */
class Store(private val ctx: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val commandsSerializer = ListSerializer(VoiceCommand.serializer())
    private val kSettings = stringPreferencesKey("settings")
    private val kCommands = stringPreferencesKey("commands")

    val settings: Flow<AppSettings> = ctx.dataStore.data.map { decodeSettings(it) }
    val commands: Flow<List<VoiceCommand>> = ctx.dataStore.data.map { decodeCommands(it) }

    suspend fun updateSettings(change: (AppSettings) -> AppSettings) {
        ctx.dataStore.edit { p ->
            p[kSettings] = json.encodeToString(AppSettings.serializer(), change(decodeSettings(p)))
        }
    }

    suspend fun updateCommands(change: (List<VoiceCommand>) -> List<VoiceCommand>) {
        ctx.dataStore.edit { p ->
            p[kCommands] = json.encodeToString(commandsSerializer, change(decodeCommands(p)))
        }
    }

    private fun decodeSettings(p: Preferences): AppSettings =
        p[kSettings]?.let { runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull() }
            ?: AppSettings()

    private fun decodeCommands(p: Preferences): List<VoiceCommand> =
        p[kCommands]?.let { runCatching { json.decodeFromString(commandsSerializer, it) }.getOrNull() }
            ?: emptyList()
}
