package id.asisten.suara.actions

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import id.asisten.suara.R

/**
 * Android 10+ memblokir startActivity dari latar belakang, termasuk dari foreground service.
 * Jika aplikasi ini sedang tampil, intent dijalankan langsung. Jika tidak, dan izin
 * "tampil di atas aplikasi lain" tersedia (Android 10-14), intent dicoba langsung.
 * Selain itu pengguna mendapat notifikasi yang bisa diketuk untuk membuka tujuan.
 */
object ActivityLauncher {
    private const val CHANNEL = "tap_to_open"

    fun start(ctx: Context, intent: Intent, label: String): ActionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            if (canStartDirectly(ctx)) {
                ctx.startActivity(intent)
                ActionResult.OK
            } else {
                notifyTap(ctx, intent, label)
            }
        } catch (e: ActivityNotFoundException) {
            ActionResult.fail("$label tidak dapat dibuka.")
        } catch (e: SecurityException) {
            ActionResult.fail("$label tidak dapat dibuka karena dibatasi sistem.")
        }
    }

    private fun canStartDirectly(ctx: Context): Boolean {
        val visible = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (visible || Build.VERSION.SDK_INT < 29) return true
        return Build.VERSION.SDK_INT < 35 && Settings.canDrawOverlays(ctx)
    }

    @SuppressLint("MissingPermission")
    private fun notifyTap(ctx: Context, intent: Intent, label: String): ActionResult {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) {
            return ActionResult.fail("Android tidak mengizinkan membuka $label dari latar belakang. Aktifkan izin notifikasi atau buka aplikasi ini lebih dulu.")
        }
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Ketuk untuk membuka", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val pi = PendingIntent.getActivity(
            ctx, label.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle("Buka $label")
            .setContentText("Ketuk untuk melanjutkan.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(label.hashCode(), n)
        return ActionResult(true, "Ketuk notifikasi untuk membuka $label.")
    }
}
