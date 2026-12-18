package com.example.furnexa.ui.theme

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

private val LightColorScheme = lightColorScheme(
    primary = FurnexaPrimary,
    onPrimary = Color.White,
    primaryContainer = FurnexaSecondary,
    onPrimaryContainer = FurnexaPrimary,
    secondary = FurnexaAccent,
    onSecondary = Color.White,
    secondaryContainer = FurnexaSecondary,
    onSecondaryContainer = FurnexaPrimary,
    background = FurnexaBackground,
    onBackground = FurnexaTextPrimary,
    surface = FurnexaSurface,
    onSurface = FurnexaTextPrimary,
    surfaceVariant = Color(0xFFEDE8E1),
    onSurfaceVariant = FurnexaTextSecondary,
    outline = Color(0xFFD3CBC0)
)

private val DarkColorScheme = darkColorScheme(
    primary = FurnexaSecondary,
    onPrimary = FurnexaPrimary,
    primaryContainer = FurnexaPrimary,
    onPrimaryContainer = FurnexaSecondary,
    secondary = FurnexaAccent,
    onSecondary = Color.White,
    background = Color(0xFF1C1917),
    onBackground = Color(0xFFF7F5F0),
    surface = Color(0xFF292524),
    onSurface = Color(0xFFF7F5F0),
    surfaceVariant = Color(0xFF44403C),
    onSurfaceVariant = Color(0xFFD6D3D1),
    outline = Color(0xFF57534E)
)

@Composable
fun FurnexaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
