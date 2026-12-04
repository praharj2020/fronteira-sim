package pt.fronteira.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.fronteira.app.monitor.ZoneState

private val Ink = Color(0xFF15212B)
private val Muted = Color(0xFF5E6E7D)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A75),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F1EC),
    onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF4F5BD5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E7FF),
    onSecondaryContainer = Color(0xFF111A6B),
    tertiary = Color(0xFFB26B00),
    tertiaryContainer = Color(0xFFFFF0D6),
    onTertiaryContainer = Color(0xFF3D2400),
    background = Color(0xFFF5F7FA),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFC),
    surfaceContainer = Color(0xFFF2F5F8),
    surfaceContainerHigh = Color(0xFFECF0F4),
    outline = Color(0xFFCBD5DF),
    outlineVariant = Color(0xFFE5EAF0),
    error = Color(0xFFD64545),
)

private val AppTypography = Typography(
    displayMedium = TextStyle(fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

/** Cores de cada estado (texto forte + fundo suave). */
data class StateColors(val accent: Color, val container: Color, val label: String)

fun stateColors(state: ZoneState?, enabled: Boolean): StateColors = when {
    !enabled -> StateColors(Color(0xFF6B7785), Color(0xFFEEF1F4), "Vigilância desligada")
    state == ZoneState.SAFE -> StateColors(Color(0xFF138A5E), Color(0xFFE2F5EC), "Tranquilo")
    state == ZoneState.APPROACHING -> StateColors(Color(0xFFB26B00), Color(0xFFFFF0D6), "Perto da fronteira")
    state == ZoneState.OUTSIDE -> StateColors(Color(0xFFC93C3C), Color(0xFFFDE7E7), "Fora da zona de roaming")
    else -> StateColors(Color(0xFF6B7785), Color(0xFFEEF1F4), "A localizar…")
}

@Composable
fun FronteiraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, typography = AppTypography, shapes = AppShapes, content = content)
}
