package tech.hawkon.manyfaces.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val storageValue: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色"),
    ;

    companion object {
        fun fromStorage(value: String?): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

private val Colors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF585A75),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E4F3),
    onSecondaryContainer = Color(0xFF1A1C33),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEEDCFF),
    onTertiaryContainer = Color(0xFF2E1065),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF171A24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171A24),
    surfaceVariant = Color(0xFFE1E4F0),
    onSurfaceVariant = Color(0xFF4D546A),
    surfaceContainer = Color(0xFFEEF0F8),
    surfaceContainerHigh = Color(0xFFE3E6F2),
    outline = Color(0xFF767E95),
    outlineVariant = Color(0xFFC6CBDA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8BB0FF),
    onPrimary = Color(0xFF0B1220),
    primaryContainer = Color(0xFF26365F),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFA5B4CF),
    onSecondary = Color(0xFF1B263D),
    secondaryContainer = Color(0xFF2C3852),
    onSecondaryContainer = Color(0xFFD9E2FF),
    tertiary = Color(0xFFC4A7FF),
    onTertiary = Color(0xFF36245C),
    tertiaryContainer = Color(0xFF4A3577),
    onTertiaryContainer = Color(0xFFEBDDFF),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0F1115),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF2A3140),
    onSurfaceVariant = Color(0xFF9CA7B8),
    surfaceContainer = Color(0xFF181C24),
    surfaceContainerHigh = Color(0xFF222A37),
    outline = Color(0xFF6E7888),
    outlineVariant = Color(0xFF2A3140),
)

@Composable
fun ManyFacesTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else Colors, content = content)
}
