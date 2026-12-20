package id.asisten.suara.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build

data class InstalledApp(val label: String, val packageName: String)

/** Daftar aplikasi launcher lewat <queries> di manifest, tanpa QUERY_ALL_PACKAGES. */
class AppManager(private val ctx: Context) {

    fun launchableApps(): List<InstalledApp> {
        val pm = ctx.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(query, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") pm.queryIntentActivities(query, 0)
        }
        return infos
            .map { InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != ctx.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun icon(packageName: String): Drawable? =
        runCatching { ctx.packageManager.getApplicationIcon(packageName) }.getOrNull()
}
