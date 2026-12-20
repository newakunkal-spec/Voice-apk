package id.asisten.suara.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import id.asisten.suara.actions.normalizeUrl
import id.asisten.suara.apps.AppManager
import id.asisten.suara.apps.InstalledApp
import id.asisten.suara.data.ActionStep
import id.asisten.suara.data.ActionType
import id.asisten.suara.data.AppSettings
import id.asisten.suara.data.VoiceCommand
import id.asisten.suara.parser.CommandMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun EditorScreen(vm: MainViewModel, s: AppSettings, existing: VoiceCommand?, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var phrases by rememberSaveable { mutableStateOf(existing?.phrases?.joinToString("\n") ?: "") }
    var response by rememberSaveable { mutableStateOf(existing?.response ?: "") }
    var priority by rememberSaveable { mutableStateOf((existing?.priority ?: 0).toString()) }
    var enabled by rememberSaveable { mutableStateOf(existing?.enabled ?: true) }
    val steps = remember {
        mutableStateListOf<ActionStep>().apply { addAll(existing?.steps ?: listOf(ActionStep(ActionType.LAUNCH_APP))) }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var pickingFor by remember { mutableStateOf<Int?>(null) }

    BackHandler(onBack = onClose)

    fun save() {
        scope.launch {
            val matcher = CommandMatcher(s.assistantName)
            val keys = phrases.lines().map { matcher.phraseKey(it) }.filter { it.isNotEmpty() }.distinct()
            val prio = priority.trim().toIntOrNull()
            val problem = when {
                name.isBlank() -> "Beri nama pada perintah."
                keys.isEmpty() -> "Tulis minimal satu frasa pemicu."
                steps.isEmpty() -> "Tambahkan minimal satu aksi."
                prio == null -> "Prioritas harus berupa angka."
                steps.any { it.type == ActionType.LAUNCH_APP && it.target.isBlank() } -> "Pilih aplikasi untuk aksi “Buka aplikasi”."
                steps.any { it.type == ActionType.VOLUME_SET && (it.target.trim().toIntOrNull() ?: -1) !in 0..100 } -> "Volume harus angka 0 sampai 100."
                steps.any { it.type == ActionType.OPEN_URL && it.target.isNotBlank() && normalizeUrl(it.target) == null } -> "Alamat web tidak valid."
                else -> null
            }
            if (problem != null) { error = problem; return@launch }
            val cmd = VoiceCommand(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                phrases = keys,
                steps = steps.toList(),
                response = response.trim(),
                enabled = enabled,
                priority = prio ?: 0,
            )
            val conflict = vm.saveCommand(cmd)
            if (conflict != null) error = conflict else onClose()
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") }
            Text(if (existing == null) "Perintah baru" else "Ubah perintah", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nama perintah") }, singleLine = true)

            OutlinedTextField(
                phrases, { phrases = it }, Modifier.fillMaxWidth(),
                label = { Text("Frasa pemicu, satu per baris") },
                supportingText = { Text("Tulis tanpa nama asisten. Contoh: buka WhatsApp / tolong bukakan WhatsApp / ayo chat. Frasa disimpan tanpa tanda baca dan kata pengisi seperti “tolong”.") },
                minLines = 3,
            )

            Text("Aksi (dijalankan berurutan)", style = MaterialTheme.typography.titleMedium)
            steps.forEachIndexed { i, step ->
                StepRow(
                    step = step,
                    onChange = { steps[i] = it },
                    onRemove = { steps.removeAt(i) },
                    onPickApp = { pickingFor = i },
                )
            }
            OutlinedButton(onClick = { steps.add(ActionStep(ActionType.OPEN_CAMERA)) }) { Text("Tambah aksi") }

            OutlinedTextField(
                response, { response = it }, Modifier.fillMaxWidth(),
                label = { Text("Respons suara (opsional)") },
                supportingText = { Text("Contoh: Baik, membuka WhatsApp. Tulis {nama} untuk menyebut nama asisten.") },
            )
            OutlinedTextField(
                priority, { priority = it }, Modifier.fillMaxWidth(),
                label = { Text("Prioritas") },
                supportingText = { Text("Dipakai saat dua perintah sama cocoknya. Angka lebih besar menang.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Perintah aktif")
                Switch(enabled, { enabled = it })
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("Simpan perintah") }
            Spacer(Modifier.height(24.dp))
        }
    }

    pickingFor?.let { idx ->
        AppPickerDialog(
            apps = vm.apps,
            onPick = { app ->
                steps[idx] = steps[idx].copy(target = app.packageName, targetLabel = app.label)
                if (response.isBlank()) response = "Baik, membuka ${app.label}."
                pickingFor = null
            },
            onDismiss = { pickingFor = null },
        )
    }
}

@Composable
private fun StepRow(step: ActionStep, onChange: (ActionStep) -> Unit, onRemove: () -> Unit, onPickApp: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { menu = true }) { Text(step.type.label) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        ActionType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = { menu = false; onChange(ActionStep(t)) },
                            )
                        }
                    }
                }
                IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, contentDescription = "Hapus aksi") }
            }
            when (step.type) {
                ActionType.LAUNCH_APP -> OutlinedButton(onClick = onPickApp) {
                    Text(if (step.target.isBlank()) "Pilih aplikasi" else step.targetLabel.ifBlank { step.target })
                }
                ActionType.OPEN_URL -> OutlinedTextField(
                    step.target, { onChange(step.copy(target = it)) }, Modifier.fillMaxWidth(),
                    label = { Text("Alamat web (kosongkan untuk membuka browser)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                ActionType.VOLUME_SET -> OutlinedTextField(
                    step.target, { onChange(step.copy(target = it)) }, Modifier.fillMaxWidth(),
                    label = { Text("Volume, 0 sampai 100") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                else -> {}
            }
        }
    }
}

@Composable
private fun AppIcon(apps: AppManager, packageName: String) {
    val bmp by produceState<ImageBitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) { apps.icon(packageName)?.toBitmap(96, 96)?.asImageBitmap() }
    }
    Box(Modifier.size(40.dp)) {
        bmp?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun AppPickerDialog(apps: AppManager, onPick: (InstalledApp) -> Unit, onDismiss: () -> Unit) {
    val list by produceState<List<InstalledApp>?>(null) {
        value = withContext(Dispatchers.IO) { apps.launchableApps() }
    }
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih aplikasi") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Cari aplikasi") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                val l = list
                if (l == null) {
                    CircularProgressIndicator()
                } else {
                    val filtered = l.filter { it.label.contains(query.trim(), ignoreCase = true) }
                    if (filtered.isEmpty()) {
                        Text("Tidak ada aplikasi yang cocok.")
                    } else {
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(filtered, key = { it.packageName }) { app ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { onPick(app) }.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AppIcon(apps, app.packageName)
                                    Text(app.label)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
