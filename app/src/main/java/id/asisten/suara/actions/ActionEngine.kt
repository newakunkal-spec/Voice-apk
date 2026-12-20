package id.asisten.suara.actions

import android.content.Context
import android.provider.Settings
import id.asisten.suara.data.ActionStep
import id.asisten.suara.data.ActionType

data class ActionResult(val ok: Boolean, val message: String? = null) {
    companion object {
        val OK = ActionResult(true)
        fun fail(message: String) = ActionResult(false, message)
    }
}

interface ActionHandler {
    val type: ActionType
    fun execute(step: ActionStep): ActionResult
}

/** Menjalankan langkah-langkah command secara berurutan; berhenti pada langkah pertama yang gagal. */
class ActionEngine(ctx: Context) {
    private val torch = TorchController(ctx)

    private val handlers: Map<ActionType, ActionHandler> = listOf(
        LaunchAppHandler(ctx),
        UrlHandler(ctx),
        CameraHandler(ctx),
        TorchHandler(ActionType.FLASHLIGHT_ON, torch),
        TorchHandler(ActionType.FLASHLIGHT_OFF, torch),
        TorchHandler(ActionType.FLASHLIGHT_TOGGLE, torch),
        VolumeHandler(ctx, ActionType.VOLUME_UP),
        VolumeHandler(ctx, ActionType.VOLUME_DOWN),
        VolumeHandler(ctx, ActionType.VOLUME_SET),
        SettingsHandler(ctx, ActionType.OPEN_WIFI_SETTINGS, Settings.ACTION_WIFI_SETTINGS, "Pengaturan Wi-Fi"),
        SettingsHandler(ctx, ActionType.OPEN_BLUETOOTH_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS, "Pengaturan Bluetooth"),
        SettingsHandler(ctx, ActionType.OPEN_SETTINGS, Settings.ACTION_SETTINGS, "Pengaturan"),
    ).associateBy { it.type }

    fun run(steps: List<ActionStep>): ActionResult {
        var note: String? = null
        for (step in steps) {
            val handler = handlers[step.type] ?: return ActionResult.fail("Aksi ${step.type.label} belum didukung.")
            val r = handler.execute(step)
            if (!r.ok) return r
            note = r.message ?: note
        }
        return ActionResult(true, note)
    }
}
