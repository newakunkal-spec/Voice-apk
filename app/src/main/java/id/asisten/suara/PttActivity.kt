package id.asisten.suara

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Activity transparan untuk tombol "Bicara" di notifikasi. Karena activity ini tampil di depan,
 * Android mengizinkan aplikasi tujuan dibuka dari perintah suara.
 */
class PttActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Berikan izin mikrofon di aplikasi lebih dulu.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        Toast.makeText(this, "Silakan ucapkan perintah", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            app.engine.pushToTalk()
            finish()
        }
    }
}
