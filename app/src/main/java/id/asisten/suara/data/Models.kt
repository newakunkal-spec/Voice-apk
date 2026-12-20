package id.asisten.suara.data

import kotlinx.serialization.Serializable

@Serializable
enum class ActionType(val label: String) {
    LAUNCH_APP("Buka aplikasi"),
    OPEN_URL("Buka browser atau halaman web"),
    OPEN_CAMERA("Buka kamera"),
    FLASHLIGHT_ON("Nyalakan senter"),
    FLASHLIGHT_OFF("Matikan senter"),
    FLASHLIGHT_TOGGLE("Senter nyala/mati bergantian"),
    VOLUME_UP("Naikkan volume media"),
    VOLUME_DOWN("Turunkan volume media"),
    VOLUME_SET("Atur volume media (persen)"),
    OPEN_WIFI_SETTINGS("Buka pengaturan Wi-Fi"),
    OPEN_BLUETOOTH_SETTINGS("Buka pengaturan Bluetooth"),
    OPEN_SETTINGS("Buka pengaturan Android"),
}

@Serializable
data class ActionStep(
    val type: ActionType,
    val target: String = "",
    val targetLabel: String = "",
)

@Serializable
data class VoiceCommand(
    val id: String,
    val name: String,
    val phrases: List<String>,
    val steps: List<ActionStep>,
    val response: String = "",
    val enabled: Boolean = true,
    val priority: Int = 0,
)

@Serializable
data class AppSettings(
    val assistantName: String = "",
    val ttsEnabled: Boolean = true,
    val speechRate: Float = 1f,
    val ttsVolume: Float = 1f,
    val voiceName: String = "",
    val allowOnlineRecognition: Boolean = false,
)
