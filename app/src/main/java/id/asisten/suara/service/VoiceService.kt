package id.asisten.suara.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import id.asisten.suara.MainActivity
import id.asisten.suara.PttActivity
import id.asisten.suara.R
import id.asisten.suara.app
import id.asisten.suara.engine.VoiceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service bertipe microphone. Harus dimulai dari UI yang sedang tampil (batasan Android 14+),
 * tidak dipulihkan otomatis setelah dimatikan sistem, dan tidak dimulai saat boot.
 */
class VoiceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (loop?.isActive == true) return START_NOT_STICKY

        ensureChannels()
        try {
            val n = notification("Menyiapkan pendengar…")
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (e: Exception) {
            app.engine.setError("Android menolak layanan mikrofon: ${e.message ?: "izin atau status aplikasi tidak memenuhi syarat"}.")
            stopSelf()
            return START_NOT_STICKY
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            app.engine.setError("Izin mikrofon belum diberikan.")
            stopSelf()
            return START_NOT_STICKY
        }

        app.serviceRunning.value = true
        loop = scope.launch {
            val name = app.store.settings.first().assistantName.ifBlank { "Asisten" }
            postNotification(notification("$name mendengarkan"))
            app.engine.runWakeLoop()
            val st = app.engine.state.value
            if (st is VoiceState.Error) postNotification(errorNotification(st.message))
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        app.serviceRunning.value = false
        super.onDestroy()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Layanan asisten", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(ERROR_CHANNEL, "Masalah layanan", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun postNotification(n: Notification) = getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)

    private fun mutable(flag: Int) = flag or PendingIntent.FLAG_IMMUTABLE

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), mutable(PendingIntent.FLAG_UPDATE_CURRENT))
        val talk = PendingIntent.getActivity(this, 1, Intent(this, PttActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), mutable(PendingIntent.FLAG_UPDATE_CURRENT))
        val stop = PendingIntent.getService(this, 2, Intent(this, VoiceService::class.java).setAction(ACTION_STOP), mutable(PendingIntent.FLAG_UPDATE_CURRENT))
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle("Asisten suara aktif")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Bicara", talk)
            .addAction(0, "Hentikan", stop)
            .build()
    }

    private fun errorNotification(message: String): Notification =
        NotificationCompat.Builder(this, ERROR_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle("Asisten suara berhenti")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java), mutable(PendingIntent.FLAG_UPDATE_CURRENT)))
            .setAutoCancel(true)
            .build()

    companion object {
        const val ACTION_STOP = "id.asisten.suara.STOP"
        private const val CHANNEL = "service"
        private const val ERROR_CHANNEL = "service_error"
        private const val NOTIF_ID = 1001

        fun start(ctx: android.content.Context) =
            ContextCompat.startForegroundService(ctx, Intent(ctx, VoiceService::class.java))

        fun stop(ctx: android.content.Context) {
            ctx.stopService(Intent(ctx, VoiceService::class.java))
        }
    }
}
