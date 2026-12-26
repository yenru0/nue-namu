package yenru0.yrkaier.nue.namu.ui

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF2B6A4D), onPrimary = Color.White,
    primaryContainer = Color(0xFFAFF2CD), onPrimaryContainer = Color(0xFF002113),
    secondary = Color(0xFF4E6356), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8D8), onSecondaryContainer = Color(0xFF0B1F15),
    tertiary = Color(0xFF3C6472), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC0E9FA), onTertiaryContainer = Color(0xFF001F28),
    background = Color(0xFFF5FBF5), onBackground = Color(0xFF171D19),
    surface = Color(0xFFF5FBF5), onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDCE5DC), onSurfaceVariant = Color(0xFF404943),
    outline = Color(0xFF707973), outlineVariant = Color(0xFFC0C9C1),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEFF5EF),
    surfaceContainer = Color(0xFFEAEFE9), surfaceContainerHigh = Color(0xFFE4EAE4), surfaceContainerHighest = Color(0xFFDEE4DE),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF94D5B2), onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF0D5137), onPrimaryContainer = Color(0xFFAFF2CD),
    secondary = Color(0xFFB5CCBC), onSecondary = Color(0xFF213529),
    secondaryContainer = Color(0xFF374B3F), onSecondaryContainer = Color(0xFFD0E8D8),
    tertiary = Color(0xFFA4CDDE), onTertiary = Color(0xFF063543),
    tertiaryContainer = Color(0xFF234C5A), onTertiaryContainer = Color(0xFFC0E9FA),
    background = Color(0xFF0F1511), onBackground = Color(0xFFDEE4DE),
    surface = Color(0xFF0F1511), onSurface = Color(0xFFDEE4DE),
    surfaceVariant = Color(0xFF404943), onSurfaceVariant = Color(0xFFC0C9C1),
    outline = Color(0xFF8A938C), outlineVariant = Color(0xFF404943),
    surfaceContainerLowest = Color(0xFF0A0F0C), surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B211D), surfaceContainerHigh = Color(0xFF262B27), surfaceContainerHighest = Color(0xFF303632),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NueTheme(night: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (night) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        night -> Dark
        else -> Light
    }
    MaterialTheme(colors, AppShapes, content = content)
}
