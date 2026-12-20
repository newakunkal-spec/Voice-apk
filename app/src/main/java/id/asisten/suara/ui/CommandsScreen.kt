package id.asisten.suara.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.asisten.suara.data.ActionStep
import id.asisten.suara.data.ActionType
import id.asisten.suara.data.VoiceCommand

fun ActionStep.summary(): String = when (type) {
    ActionType.LAUNCH_APP -> "Buka ${targetLabel.ifBlank { target }}"
    ActionType.OPEN_URL -> if (target.isBlank()) "Buka browser" else "Buka $target"
    ActionType.VOLUME_SET -> "Volume media $target%"
    else -> type.label
}

@Composable
fun CommandsScreen(vm: MainViewModel, pad: PaddingValues, onNew: () -> Unit, onEdit: (VoiceCommand) -> Unit) {
    val commands by vm.commands.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<VoiceCommand?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 24.dp, bottom = pad.calculateBottomPadding() + 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Perintah", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Button(onClick = onNew) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Perintah baru", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (commands.isEmpty()) {
            item {
                Text(
                    "Belum ada perintah. Buat yang pertama, misalnya frasa “buka WhatsApp” yang membuka aplikasi WhatsApp.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(commands, key = { it.id }) { c ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Switch(checked = c.enabled, onCheckedChange = { vm.setEnabled(c, it) })
                    }
                    Text(
                        c.phrases.joinToString(" • ") { "“$it”" },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        c.steps.joinToString(", lalu ") { it.summary() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        TextButton(onClick = { vm.test(c) }) { Text("Uji") }
                        TextButton(onClick = { onEdit(c) }) { Text("Ubah") }
                        TextButton(onClick = { deleting = c }) { Text("Hapus") }
                    }
                }
            }
        }
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus perintah?") },
            text = { Text("Perintah “${c.name}” akan dihapus permanen.") },
            confirmButton = { TextButton(onClick = { vm.delete(c); deleting = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Batal") } },
        )
    }
}
