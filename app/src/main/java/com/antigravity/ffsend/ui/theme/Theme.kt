package com.antigravity.ffsend.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF001D3D),
    secondary = Color(0xFF0060DF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0ECFF),
    onSecondaryContainer = Color(0xFF001A41),
    tertiary = Color(0xFF00897B),
    tertiaryContainer = Color(0xFFD3F4EC),
    onTertiaryContainer = Color(0xFF003B33),
    background = Color(0xFFF6F8FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFEBF0F7),
    error = Color(0xFFD32F2F)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DA3FF),
    onPrimary = Color(0xFF002E5C),
    primaryContainer = Color(0xFF004587),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = Color(0xFF7AB8FF),
    onSecondary = Color(0xFF002D69),
    secondaryContainer = Color(0xFF1A2A42),
    onSecondaryContainer = Color(0xFFD6E9FF),
    tertiary = Color(0xFF4DB6AC),
    tertiaryContainer = Color(0xFF004D44),
    onTertiaryContainer = Color(0xFFB2DFDB),
    background = Color(0xFF0E141B),
    surface = Color(0xFF151D26),
    surfaceVariant = Color(0xFF1E2936),
    error = Color(0xFFEF5350)
)

@Composable
fun FFSendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
