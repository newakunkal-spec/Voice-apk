package id.asisten.suara.ui

import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import id.asisten.suara.data.AppSettings
import java.util.Locale

@Composable
fun SettingsScreen(vm: MainViewModel, s: AppSettings, pad: PaddingValues) {
    val ctx = LocalContext.current
    val perms = rememberPermState()
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(
            start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 24.dp, bottom = pad.calculateBottomPadding() + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Section("Nama asisten") {
            var name by remember(s.assistantName) { mutableStateOf(s.assistantName) }
            var saved by remember(s.assistantName) { mutableStateOf(false) }
            val error = nameError(name)
            OutlinedTextField(
                name, { name = it; saved = false }, Modifier.fillMaxWidth(),
                label = { Text("Nama asisten") },
                singleLine = true,
                isError = error != null,
                supportingText = { Text(error ?: nameHint(name)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            )
            Button(onClick = { vm.setName(name); saved = true }, enabled = error == null && name.trim() != s.assistantName) {
                Text("Ganti nama")
            }
            if (saved) Text("Nama diganti menjadi “${name.trim()}”. Frasa perintah tidak perlu diubah.")
            Text(
                "Nama baru langsung dipakai untuk mengenali ucapan. Teks di notifikasi layanan diperbarui saat layanan dinyalakan ulang.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Section("Respons suara") {
            SwitchRow("Asisten berbicara", s.ttsEnabled) { v -> vm.update { it.copy(ttsEnabled = v) } }
            var rate by remember(s.speechRate) { mutableFloatStateOf(s.speechRate) }
            Text("Kecepatan bicara: ${"%.1f".format(Locale.US, rate)}×")
            Slider(rate, { rate = it }, valueRange = 0.5f..2f, onValueChangeFinished = { vm.update { it.copy(speechRate = rate) } })
            var vol by remember(s.ttsVolume) { mutableFloatStateOf(s.ttsVolume) }
            Text("Volume respons: ${(vol * 100).toInt()}%")
            Slider(vol, { vol = it }, valueRange = 0f..1f, onValueChangeFinished = { vm.update { it.copy(ttsVolume = vol) } })

            val voices by produceState<List<Voice>>(emptyList()) { value = vm.voices() }
            var menu by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { menu = true }) {
                    Text("Suara: " + (s.voiceName.ifBlank { "bawaan perangkat" }))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Bawaan perangkat") }, onClick = { menu = false; vm.update { it.copy(voiceName = "") } })
                    voices.forEach { v ->
                        DropdownMenuItem(text = { Text(v.name) }, onClick = { menu = false; vm.update { it.copy(voiceName = v.name) } })
                    }
                }
            }
            if (voices.isEmpty()) {
                Text(
                    "Tidak ada suara bahasa Indonesia yang ditemukan. Pasang data suara Indonesia di pengaturan Text-to-speech Android.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = { vm.speakSample() }) { Text("Uji suara") }
        }

        HorizontalDivider()

        Section("Pengenalan suara") {
            Text(vm.recognitionProblem(s) ?: "Siap dipakai. Pengenalan suara berjalan di perangkat bila paket offline tersedia.")
            SwitchRow("Izinkan pengenalan online", s.allowOnlineRecognition) { v -> vm.update { it.copy(allowOnlineRecognition = v) } }
            Text(
                "Jika aktif dan pengenal offline tidak ada, potongan suara dapat dikirim ke layanan pengenalan suara perangkat (umumnya Google). Nonaktif secara bawaan.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider()

        Section("Izin") {
            PermRow("Mikrofon", "Diperlukan untuk semua perintah suara.", perms.mic, if (perms.mic) null else "Izinkan") {
                micLauncher.launch(runtimePermissions())
            }
            PermRow("Notifikasi", "Diperlukan untuk notifikasi layanan dan tombol Bicara.", perms.notifications, if (perms.notifications) null else "Izinkan") {
                micLauncher.launch(runtimePermissions())
            }
            PermRow(
                "Tampil di atas aplikasi lain",
                "Opsional. Pada Android 10–14 memungkinkan perintah suara membuka aplikasi dari latar belakang. Android 15 ke atas tidak mengizinkannya; gunakan tombol Bicara di notifikasi.",
                perms.overlay, "Buka pengaturan",
            ) { ctx.startActivity(overlayIntent(ctx)) }
            PermRow(
                "Tanpa pembatasan baterai",
                "Disarankan agar Android tidak menghentikan layanan saat layar mati.",
                perms.batteryUnrestricted, "Buka pengaturan",
            ) { ctx.startActivity(batteryIntent()) }
            OutlinedButton(onClick = { ctx.startActivity(appDetailsIntent(ctx)) }) { Text("Buka info aplikasi") }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun PermRow(title: String, description: String, granted: Boolean, actionLabel: String?, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$title: ${if (granted) "aktif" else "belum aktif"}", fontWeight = FontWeight.Medium)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null) OutlinedButton(onClick = onAction) { Text(actionLabel) }
    }
}
