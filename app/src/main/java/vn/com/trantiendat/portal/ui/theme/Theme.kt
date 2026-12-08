package vn.com.trantiendat.portal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PortalLightColors = lightColorScheme(
    primary = Color(0xFF0F6CBD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F1FB),
    onPrimaryContainer = Color(0xFF115EA3),
    secondary = Color(0xFFF59E0B),
    background = Color(0xFFF4F6F9),
    surface = Color.White,
    onSurface = Color(0xFF1B1F2A),
    onSurfaceVariant = Color(0xFF4F5A6E),
    surfaceVariant = Color(0xFFE3E8EF)
)

@Composable
fun TtdPortalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PortalLightColors,
        content = content
    )
}
