package id.asisten.suara.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF0B6E75), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE7E8), onPrimaryContainer = Color(0xFF05363A),
    secondary = Color(0xFF8A5A00), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2A0), onSecondaryContainer = Color(0xFF3A2500),
    background = Color(0xFFEAF0F2), onBackground = Color(0xFF0F2230),
    surface = Color(0xFFF6F9FA), onSurface = Color(0xFF0F2230),
    surfaceVariant = Color(0xFFDCE5E8), onSurfaceVariant = Color(0xFF3F525C),
    error = Color(0xFFB3261E), outline = Color(0xFF6C8089),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF6FD0D6), onPrimary = Color(0xFF00363A),
    primaryContainer = Color(0xFF0F4F54), onPrimaryContainer = Color(0xFFCFE7E8),
    secondary = Color(0xFFF2B73C), onSecondary = Color(0xFF3A2500),
    secondaryContainer = Color(0xFF5A3F00), onSecondaryContainer = Color(0xFFFFE2A0),
    background = Color(0xFF0D1920), onBackground = Color(0xFFE3EDF0),
    surface = Color(0xFF14232B), onSurface = Color(0xFFE3EDF0),
    surfaceVariant = Color(0xFF26373F), onSurfaceVariant = Color(0xFFB7C7CE),
    error = Color(0xFFF2B8B5), outline = Color(0xFF7F949C),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        shapes = AppShapes,
        content = content,
    )
}
