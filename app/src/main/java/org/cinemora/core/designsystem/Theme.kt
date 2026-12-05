package org.cinemora.core.designsystem
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Red = Color(0xFFE50914)

private val Dark = darkColorScheme(
    primary = Red, onPrimary = Color.White,
    primaryContainer = Color(0xFF5A0A0F), onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFB8B8C2), onSecondary = Color(0xFF0E0E10),
    background = Color(0xFF0E0E10), onBackground = Color(0xFFF2F2F4),
    surface = Color(0xFF0E0E10), onSurface = Color(0xFFF2F2F4),
    surfaceVariant = Color(0xFF1F1F25), onSurfaceVariant = Color(0xFFB3B3BC),
    surfaceContainerLowest = Color(0xFF09090B), surfaceContainerLow = Color(0xFF141418),
    surfaceContainer = Color(0xFF18181D), surfaceContainerHigh = Color(0xFF1F1F25), surfaceContainerHighest = Color(0xFF26262D),
    outline = Color(0xFF3A3A44), outlineVariant = Color(0xFF2A2A32)
)
private val Light = lightColorScheme(
    primary = Red, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6), onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF5C5C66), onSecondary = Color.White,
    background = Color(0xFFFAFAFA), onBackground = Color(0xFF121214),
    surface = Color(0xFFFAFAFA), onSurface = Color(0xFF121214),
    surfaceVariant = Color(0xFFE9E9EE), onSurfaceVariant = Color(0xFF5C5C66),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F5F7),
    surfaceContainer = Color(0xFFF0F0F3), surfaceContainerHigh = Color(0xFFEAEAEE), surfaceContainerHighest = Color(0xFFE4E4E9),
    outline = Color(0xFFC7C7D0), outlineVariant = Color(0xFFDEDEE5)
)

private val base = Typography()
private val CinemoraTypography = base.copy(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold)
)

private val CinemoraShapes = Shapes(
    small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp)
)

/** Follows the system light/dark setting. */
@Composable
fun CinemoraTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = CinemoraTypography, shapes = CinemoraShapes, content = content)
