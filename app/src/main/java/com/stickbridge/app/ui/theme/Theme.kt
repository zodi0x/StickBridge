package com.stickbridge.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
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
import com.stickbridge.app.domain.model.AppThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7C6B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDF2E5),
    onPrimaryContainer = Color(0xFF00211B),
    secondary = Color(0xFF2B6CB0),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E8FA),
    onSecondaryContainer = Color(0xFF0B2545),
    surface = Color(0xFFF8FAFA),
    onSurface = Color(0xFF171D1C),
    onSurfaceVariant = Color(0xFF424E4C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F6F5),
    surfaceContainer = Color(0xFFECF1F0),
    surfaceContainerHigh = Color(0xFFE5ECEA),
    surfaceContainerHighest = Color(0xFFDCE5E3),
    outline = Color(0xFF6E7A78),
    outlineVariant = Color(0xFFC4D0CD),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF8FAFA),
    onBackground = Color(0xFF171D1C)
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
    onSurface = Color(0xFFE0E6E4),
    onSurfaceVariant = Color(0xFFA8B5B2),
    surfaceContainerLowest = Color(0xFF0B100F),
    surfaceContainerLow = Color(0xFF161D1C),
    surfaceContainer = Color(0xFF1B2322),
    surfaceContainerHigh = Color(0xFF242E2C),
    surfaceContainerHighest = Color(0xFF2C3836),
    outline = Color(0xFF72807D),
    outlineVariant = Color(0xFF2C3836),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1514),
    onBackground = Color(0xFFE0E6E4)
)

private val StickBridgeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StickBridgeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    dynamicColors: Boolean = false,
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
        shapes = StickBridgeShapes,
        content = content
    )
}
