package app.reelmonster

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF6737A0), onPrimary = Color.White,
    primaryContainer = Color(0xFFF0E3FF), onPrimaryContainer = Color(0xFF32184F),
    secondary = Color(0xFF87476D), secondaryContainer = Color(0xFFFFDDED),
    onSecondaryContainer = Color(0xFF512344),
    background = Color(0xFFFCF8FE), onBackground = Color(0xFF281A36),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF281A36),
    surfaceVariant = Color(0xFFF3EBF7), onSurfaceVariant = Color(0xFF665771),
    outlineVariant = Color(0xFFEADFF0)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFDAB7FF), onPrimary = Color(0xFF371753),
    primaryContainer = Color(0xFF43265E), onPrimaryContainer = Color(0xFFF3DEFF),
    secondary = Color(0xFFF0AFCF), secondaryContainer = Color(0xFF532A46),
    onSecondaryContainer = Color(0xFFFFD9EA),
    background = Color(0xFF181020), onBackground = Color(0xFFF8EAFF),
    surface = Color(0xFF23192C), onSurface = Color(0xFFF8EAFF),
    surfaceVariant = Color(0xFF302338), onSurfaceVariant = Color(0xFFD3C3DB),
    outlineVariant = Color(0xFF49394F)
)

@Composable
fun ReelTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
