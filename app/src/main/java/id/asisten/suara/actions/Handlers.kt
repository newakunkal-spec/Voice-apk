package id.asisten.suara.actions

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import id.asisten.suara.data.ActionStep
import id.asisten.suara.data.ActionType

/** Mengembalikan Uri http(s) yang valid, atau null. Skema lain ditolak. */
fun normalizeUrl(raw: String): Uri? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    val withScheme = if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
    val uri = Uri.parse(withScheme)
    return if (uri.host.isNullOrBlank() || !uri.host!!.contains('.')) null else uri
}

class LaunchAppHandler(private val ctx: Context) : ActionHandler {
    override val type = ActionType.LAUNCH_APP
    override fun execute(step: ActionStep): ActionResult {
        val label = step.targetLabel.ifBlank { step.target }
        if (step.target.isBlank()) return ActionResult.fail("Aplikasi tujuan belum dipilih.")
        val intent = ctx.packageManager.getLaunchIntentForPackage(step.target)
            ?: return ActionResult.fail("Aplikasi $label tidak ditemukan.")
        return ActivityLauncher.start(ctx, intent, label)
    }
}

class UrlHandler(private val ctx: Context) : ActionHandler {
    override val type = ActionType.OPEN_URL
    override fun execute(step: ActionStep): ActionResult {
        if (step.target.isBlank()) {
            val browser = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            return ActivityLauncher.start(ctx, browser, "Browser")
        }
        val uri = normalizeUrl(step.target) ?: return ActionResult.fail("Alamat web tidak valid.")
        return ActivityLauncher.start(ctx, Intent(Intent.ACTION_VIEW, uri), uri.host ?: "Halaman web")
    }
}

class CameraHandler(private val ctx: Context) : ActionHandler {
    override val type = ActionType.OPEN_CAMERA
    override fun execute(step: ActionStep) =
        ActivityLauncher.start(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Kamera")
}

class SettingsHandler(
    private val ctx: Context,
    override val type: ActionType,
    private val action: String,
    private val label: String,
) : ActionHandler {
    override fun execute(step: ActionStep) = ActivityLauncher.start(ctx, Intent(action), label)
}

class VolumeHandler(ctx: Context, override val type: ActionType) : ActionHandler {
    private val audio = ctx.getSystemService(AudioManager::class.java)

    override fun execute(step: ActionStep): ActionResult = try {
        when (type) {
            ActionType.VOLUME_UP -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            ActionType.VOLUME_DOWN -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            else -> {
                val pct = step.target.trim().toIntOrNull()?.takeIf { it in 0..100 }
                    ?: return ActionResult.fail("Nilai volume harus 0 sampai 100.")
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * pct / 100f).toInt(), AudioManager.FLAG_SHOW_UI)
            }
        }
        ActionResult.OK
    } catch (e: SecurityException) {
        ActionResult.fail("Android tidak mengizinkan perubahan volume saat ini.")
    }
}

class TorchHandler(override val type: ActionType, private val torch: TorchController) : ActionHandler {
    override fun execute(step: ActionStep) = when (type) {
        ActionType.FLASHLIGHT_ON -> torch.set(true)
        ActionType.FLASHLIGHT_OFF -> torch.set(false)
        else -> torch.toggle()
    }
}

/** Memakai CameraManager.setTorchMode, yang tidak memerlukan izin kamera. Harus dibuat di thread utama. */
class TorchController(ctx: Context) {
    private val cm = ctx.getSystemService(CameraManager::class.java)

    private val cameraId: String? = runCatching {
        cm.cameraIdList.firstOrNull { id ->
            val c = cm.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    }.getOrNull()

    @Volatile private var isOn = false

    init {
        val id = cameraId
        if (id != null) {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == id) isOn = enabled
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    fun set(enable: Boolean): ActionResult {
        val id = cameraId ?: return ActionResult.fail("Perangkat ini tidak punya senter.")
        return try {
            cm.setTorchMode(id, enable)
            ActionResult.OK
        } catch (e: CameraAccessException) {
            ActionResult.fail("Senter sedang dipakai aplikasi lain.")
        } catch (e: IllegalArgumentException) {
            ActionResult.fail("Senter tidak dapat dikendalikan.")
        }
    }

    fun toggle() = set(!isOn)
}
