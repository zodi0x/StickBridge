package com.stickbridge.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import com.stickbridge.app.domain.model.AppThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF0A6E5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB2E8D9),
    onPrimaryContainer = Color(0xFF032620),
    secondary = Color(0xFF245FA0),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE0F5),
    onSecondaryContainer = Color(0xFF0B2545),
    surface = Color(0xFFE8EEEC),
    onSurface = Color(0xFF151C1B),
    onSurfaceVariant = Color(0xFF43504D),
    surfaceContainerLowest = Color(0xFFFAFBFB),
    surfaceContainerLow = Color(0xFFF4F7F6),
    surfaceContainer = Color(0xFFE0E7E5),
    surfaceContainerHigh = Color(0xFFD6DFDC),
    surfaceContainerHighest = Color(0xFFCBD5D2),
    outline = Color(0xFF5B6B67),
    outlineVariant = Color(0xFFB5C2BE),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9D2CE),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFE8EEEC),
    onBackground = Color(0xFF151C1B)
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
    oledMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val useDynamic = dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val baseScheme = if (useDynamic) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (useDark) DarkColors else LightColors
    }

    val colorScheme = when {
        useDark && oledMode -> baseScheme.toOledDarkScheme()
        useDark && useDynamic -> baseScheme.toNonOledDarkScheme()
        else -> baseScheme
    }

    LaunchedEffect(useDark) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !useDark
            isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = StickBridgeShapes,
        content = content
    )
}

/**
 * Applies true pure black (#000000) OLED surfaces while keeping Monet or brand accent colors intact.
 */
private fun ColorScheme.toOledDarkScheme(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1B1B1B),
    surfaceContainerHighest = Color(0xFF242424),
    surfaceVariant = Color(0xFF181818)
)

/**
 * Ensures Monet dark mode stays on an elevated dark charcoal surface rather than dropping to pure
 * black OLED on OEM/Pixel ROMs. Only lifts surfaces when OLED mode is explicitly off.
 */
private fun ColorScheme.toNonOledDarkScheme(): ColorScheme {
    val tint = primary
    val baseBg = lerp(Color(0xFF141716), tint, 0.04f)
    return copy(
        background = if (background.luminance() < 0.015f) baseBg else background,
        surface = if (surface.luminance() < 0.015f) baseBg else surface,
        surfaceContainerLowest = if (surfaceContainerLowest.luminance() < 0.01f) {
            lerp(Color(0xFF101312), tint, 0.03f)
        } else {
            surfaceContainerLowest
        },
        surfaceContainerLow = if (surfaceContainerLow.luminance() < 0.02f) {
            lerp(Color(0xFF1B1F1E), tint, 0.05f)
        } else {
            surfaceContainerLow
        },
        surfaceContainer = if (surfaceContainer.luminance() < 0.028f) {
            lerp(Color(0xFF202524), tint, 0.06f)
        } else {
            surfaceContainer
        },
        surfaceContainerHigh = if (surfaceContainerHigh.luminance() < 0.038f) {
            lerp(Color(0xFF2A302E), tint, 0.06f)
        } else {
            surfaceContainerHigh
        },
        surfaceContainerHighest = if (surfaceContainerHighest.luminance() < 0.048f) {
            lerp(Color(0xFF333A38), tint, 0.07f)
        } else {
            surfaceContainerHighest
        }
    )
}
