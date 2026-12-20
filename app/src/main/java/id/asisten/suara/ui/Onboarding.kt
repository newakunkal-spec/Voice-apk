package id.asisten.suara.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

fun nameError(n: String): String? {
    val t = n.trim()
    return when {
        t.isEmpty() -> "Nama tidak boleh kosong."
        t.length > 24 -> "Maksimal 24 karakter."
        t.none { it.isLetter() } -> "Nama harus mengandung huruf."
        else -> null
    }
}

fun nameHint(n: String): String =
    if (n.trim().length in 1..3) "Nama pendek lebih mudah salah dikenali. Nama 2–3 suku kata lebih andal."
    else "Pilih nama yang jarang muncul dalam percakapan sehari-hari."

@Composable
fun Onboarding(vm: MainViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    val error = nameError(name)
    fun submit() {
        tried = true
        if (error == null) vm.setName(name)
    }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Beri nama asisten Anda", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            "Nama ini juga menjadi kata pemanggil. Ucapkan nama sebelum perintah, misalnya “${name.trim().ifEmpty { "Nama Anda" }}, buka WhatsApp”. Anda bisa menggantinya kapan saja di Pengaturan.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Nama asisten") },
            singleLine = true,
            isError = tried && error != null,
            supportingText = { Text(if (tried && error != null) error else nameHint(name)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { submit() }, modifier = Modifier.fillMaxWidth()) { Text("Simpan nama") }
    }
}
