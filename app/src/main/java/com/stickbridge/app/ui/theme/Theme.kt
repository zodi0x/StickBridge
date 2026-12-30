package com.stickbridge.app.ui.theme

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
import com.stickbridge.app.domain.model.AppThemeMode

private val TealPrimary = Color(0xFF0E7C6B)
private val TealOnPrimary = Color(0xFFFFFFFF)
private val TealPrimaryContainer = Color(0xFFBDF2E5)
private val TealOnPrimaryContainer = Color(0xFF00211B)

private val IndigoSecondary = Color(0xFF2B6CB0)
private val IndigoContainer = Color(0xFFD6E8FA)

private val LightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = IndigoSecondary,
    onSecondary = Color.White,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = Color(0xFF0B2545),
    surface = Color(0xFFF8FAFA),
    surfaceContainerLow = Color(0xFFF2F6F5),
    surfaceContainer = Color(0xFFECF1F0),
    surfaceContainerHigh = Color(0xFFE5ECEA),
    background = Color(0xFFF8FAFA)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6AD9C2),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005145),
    onPrimaryContainer = Color(0xFFBDF2E5),
    secondary = Color(0xFF9AC5F4),
    onSecondary = Color(0xFF00315B),
    secondaryContainer = Color(0xFF17497A),
    onSecondaryContainer = Color(0xFFD6E8FA),
    surface = Color(0xFF0F1514),
    surfaceContainerLow = Color(0xFF161D1C),
    surfaceContainer = Color(0xFF1B2322),
    surfaceContainerHigh = Color(0xFF242E2C),
    background = Color(0xFF0F1514)
)

@Composable
fun StickBridgeTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColors: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (useDark) DarkColors else LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
