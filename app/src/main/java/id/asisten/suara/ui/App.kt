package id.asisten.suara.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.asisten.suara.data.AppSettings
import id.asisten.suara.data.VoiceCommand
import id.asisten.suara.engine.VoiceState
import java.text.DateFormat
import java.util.Date

enum class Tab { HOME, COMMANDS, SETTINGS }

private class EditorTarget(val command: VoiceCommand?)

@Composable
fun AppRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var editor by remember { mutableStateOf<EditorTarget?>(null) }

    when {
        s == null -> Box(Modifier.fillMaxSize())
        s.assistantName.isBlank() -> Onboarding(vm)
        editor != null -> EditorScreen(vm, s, editor!!.command) { editor = null }
        else -> Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(tab == Tab.HOME, { tab = Tab.HOME }, { Icon(Icons.Default.Home, null) }, label = { Text("Beranda") })
                    NavigationBarItem(tab == Tab.COMMANDS, { tab = Tab.COMMANDS }, { Icon(Icons.Default.Edit, null) }, label = { Text("Perintah") })
                    NavigationBarItem(tab == Tab.SETTINGS, { tab = Tab.SETTINGS }, { Icon(Icons.Default.Settings, null) }, label = { Text("Pengaturan") })
                }
            },
        ) { pad ->
            when (tab) {
                Tab.HOME -> HomeScreen(vm, s, pad) { tab = Tab.SETTINGS }
                Tab.COMMANDS -> CommandsScreen(vm, pad, onNew = { editor = EditorTarget(null) }, onEdit = { editor = EditorTarget(it) })
                Tab.SETTINGS -> SettingsScreen(vm, s, pad)
            }
        }
    }
}

private fun VoiceState.describe(name: String): String = when (this) {
    VoiceState.Idle -> "Siap"
    VoiceState.ListeningForName -> "Mendengarkan “$name”…"
    VoiceState.ListeningForCommand -> "Silakan ucapkan perintah…"
    VoiceState.Working -> "Memproses…"
    VoiceState.Speaking -> "Berbicara…"
    is VoiceState.Error -> message
}

@Composable
fun HomeScreen(vm: MainViewModel, s: AppSettings, pad: PaddingValues, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val running by vm.serviceRunning.collectAsStateWithLifecycle()
    val log by vm.log.collectAsStateWithLifecycle()
    val perms = rememberPermState()
    var notice by remember { mutableStateOf<String?>(null) }

    val talkPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[android.Manifest.permission.RECORD_AUDIO] == true) vm.pushToTalk()
        else notice = "Izin mikrofon diperlukan untuk perintah suara."
    }
    val servicePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[android.Manifest.permission.RECORD_AUDIO] == true) vm.startService()
        else notice = "Izin mikrofon diperlukan agar layanan latar belakang bisa mendengarkan."
    }

    fun preflight(): Boolean {
        val problem = vm.recognitionProblem(s)
        notice = problem
        return problem == null
    }

    val busy = state is VoiceState.ListeningForCommand || state is VoiceState.Working || state is VoiceState.Speaking

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 24.dp, bottom = pad.calculateBottomPadding() + 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(s.assistantName, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(
                    if (running) "Layanan latar belakang aktif" else "Layanan latar belakang mati",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
          Column {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Surface(
                    onClick = {
                        if (!preflight()) return@Surface
                        if (perms.mic) vm.pushToTalk() else talkPermission.launch(runtimePermissions())
                    },
                    enabled = !busy,
                    shape = CircleShape,
                    color = if (busy) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                    contentColor = if (busy) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(160.dp).semantics { contentDescription = "Tekan untuk mengucapkan perintah" },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (busy) "Sedang aktif" else "Bicara", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Text(
                state.describe(s.assistantName),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                color = if (state is VoiceState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            )
            if (state is VoiceState.Error) TextButton(onClick = { vm.dismissError() }) { Text("Tutup pesan") }
          }
        }
        notice?.let { msg ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(msg, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = openSettings) { Text("Buka Pengaturan") }
                            TextButton(onClick = { notice = null }) { Text("Tutup") }
                        }
                    }
                }
            }
        }
        item {
          Column {
            if (running) {
                OutlinedButton(onClick = { vm.stopService() }, modifier = Modifier.fillMaxWidth()) { Text("Matikan layanan latar belakang") }
            } else {
                Button(
                    onClick = {
                        if (!preflight()) return@Button
                        if (perms.mic) vm.startService() else servicePermission.launch(runtimePermissions())
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Aktifkan layanan latar belakang") }
            }
            Text(
                "Layanan mendengarkan nama “${s.assistantName}” selama notifikasi aktif. Mikrofon dipakai selama layanan menyala.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
          }
        }
        item { Text("Riwayat sesi ini", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        if (log.isEmpty()) {
            item {
                Text(
                    "Belum ada perintah. Tekan Bicara dan ucapkan perintah yang sudah dibuat di tab Perintah.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(log) { e ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    if (e.heard.isNotBlank()) Text("Terdengar: ${e.heard}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        (if (e.ok) "Berhasil: " else "Gagal: ") + e.result,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(e.time)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
