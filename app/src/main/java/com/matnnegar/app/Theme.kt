package com.matnnegar.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppTheme(val key: String, val label: String) {
    DARK("dark", "تیره"),
    LIGHT("light", "روشن"),
    BLUE_NIGHT("blue_night", "آبی شبانه"),
    SYSTEM("system", "پیش‌فرض سیستم"),
    AUTO("auto", "شب خودکار")
}

private val DarkColors = darkColorScheme(
    background = Color(0xFF10131B),
    surface = Color(0xFF1A1F2B),
    surfaceVariant = Color(0xFF232A38),
    primary = Color(0xFF8AA4FF),
    onPrimary = Color(0xFF001141),
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB5BED3),
    error = Color(0xFFFF6B6B),
    errorContainer = Color(0xFF4A1A1A),
    onErrorContainer = Color(0xFFFFD5D5),
    primaryContainer = Color(0xFF2B3E72),
    onPrimaryContainer = Color(0xFFD9E2FF)
)

private val LightColors = lightColorScheme(
    background = Color(0xFFFAFAFA),
    surface = Color.White,
    surfaceVariant = Color(0xFFF0F0F5),
    primary = Color(0xFF3F5BD9),
    onPrimary = Color.White,
    onBackground = Color(0xFF1A1A1A),
    onSurface = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFF555555),
    error = Color(0xFFD32F2F),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF001055)
)

private val BlueNightColors = darkColorScheme(
    background = Color(0xFF0A1628),
    surface = Color(0xFF13223F),
    surfaceVariant = Color(0xFF1B2E52),
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF003545),
    onBackground = Color(0xFFE3F2FD),
    onSurface = Color(0xFFE3F2FD),
    onSurfaceVariant = Color(0xFFA7C5E8),
    error = Color(0xFFFF6B6B),
    errorContainer = Color(0xFF4A1A1A),
    onErrorContainer = Color(0xFFFFD5D5),
    primaryContainer = Color(0xFF1B4A6B),
    onPrimaryContainer = Color(0xFFCDE5FF)
)

@Composable
fun MatnNegarTheme(themeKey: String, content: @Composable () -> Unit) {
    val theme = AppTheme.values().firstOrNull { it.key == themeKey } ?: AppTheme.DARK
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val isNight = hour >= 22 || hour < 6
    val colors = when (theme) {
        AppTheme.LIGHT -> LightColors
        AppTheme.BLUE_NIGHT -> BlueNightColors
        AppTheme.SYSTEM -> if (isSystemInDarkTheme()) DarkColors else LightColors
        AppTheme.AUTO -> if (isNight) DarkColors else LightColors
        AppTheme.DARK -> DarkColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}