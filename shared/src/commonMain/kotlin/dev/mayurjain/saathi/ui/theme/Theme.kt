package dev.mayurjain.saathi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.mayurjain.saathi.core.data.ThemeMode

object Brand {
    val Violet = Color(0xFF6D28D9)
    val Purple = Color(0xFF9333EA)
    val Pink = Color(0xFFDB2777)
    val gradient = Brush.linearGradient(listOf(Violet, Purple, Pink))
    val horizontal = Brush.horizontalGradient(listOf(Violet, Purple, Pink))
}

private val Light = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE4FF),
    onPrimaryContainer = Color(0xFF2E0A6B),
    secondary = Brand.Pink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE4F0),
    onSecondaryContainer = Color(0xFF5C0B33),
    tertiary = Color(0xFF0F9F8F),
    background = Color(0xFFFBF9FF),
    onBackground = Color(0xFF1C1A23),
    surface = Color(0xFFFBF9FF),
    onSurface = Color(0xFF1C1A23),
    surfaceVariant = Color(0xFFEDE8F5),
    onSurfaceVariant = Color(0xFF5B5568),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2FD),
    surfaceContainer = Color(0xFFF1ECFA),
    surfaceContainerHigh = Color(0xFFEBE5F6),
    surfaceContainerHighest = Color(0xFFE5DEF2),
    outline = Color(0xFF8B8498),
    outlineVariant = Color(0xFFD9D2E5),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFE4E1),
    onErrorContainer = Color(0xFF5F1412),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC4A8FF),
    onPrimary = Color(0xFF2E0A6B),
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFEDE4FF),
    secondary = Color(0xFFF9A8D4),
    onSecondary = Color(0xFF5C0B33),
    secondaryContainer = Color(0xFF7A1846),
    onSecondaryContainer = Color(0xFFFCE4F0),
    tertiary = Color(0xFF5EEAD4),
    background = Color(0xFF121017),
    onBackground = Color(0xFFE8E2F0),
    surface = Color(0xFF121017),
    onSurface = Color(0xFFE8E2F0),
    surfaceVariant = Color(0xFF2A2633),
    onSurfaceVariant = Color(0xFFC9C2D6),
    surfaceContainerLowest = Color(0xFF0D0B12),
    surfaceContainerLow = Color(0xFF1A1721),
    surfaceContainer = Color(0xFF1F1B27),
    surfaceContainerHigh = Color(0xFF29252F),
    surfaceContainerHighest = Color(0xFF34303B),
    outline = Color(0xFF948DA1),
    outlineVariant = Color(0xFF433E4D),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5F1412),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val SaathiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun SaathiTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = SaathiShapes, content = content)
}
