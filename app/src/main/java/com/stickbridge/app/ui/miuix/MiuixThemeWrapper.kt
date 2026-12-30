package com.stickbridge.app.ui.miuix

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import com.stickbridge.app.domain.model.AppSettings
import com.stickbridge.app.domain.model.AppThemeMode
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * Wraps the app in the real [top.yukonga.miuix.kmp.theme.MiuixTheme] driven by [ThemeController],
 * matching KernelSU's Miuix theme integration.
 */
@Composable
fun MiuixThemeWrapper(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val useMonet = settings.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val controller = rememberMiuixController(
        themeMode = settings.themeMode,
        useMonet = useMonet,
        darkTheme = darkTheme
    )

    MiuixTheme(controller = controller) {
        LaunchedEffect(darkTheme) {
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
        content()
    }
}

@Composable
internal fun rememberMiuixController(
    themeMode: AppThemeMode,
    useMonet: Boolean,
    darkTheme: Boolean
): ThemeController {
    val context = LocalContext.current
    val seed = if (useMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        remember(darkTheme, context) {
            (if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
        }
    } else {
        null
    }
    val mode = when {
        useMonet && themeMode == AppThemeMode.SYSTEM -> ColorSchemeMode.MonetSystem
        useMonet && themeMode == AppThemeMode.LIGHT -> ColorSchemeMode.MonetLight
        useMonet && themeMode == AppThemeMode.DARK -> ColorSchemeMode.MonetDark
        themeMode == AppThemeMode.SYSTEM -> ColorSchemeMode.System
        themeMode == AppThemeMode.LIGHT -> ColorSchemeMode.Light
        else -> ColorSchemeMode.Dark
    }
    return remember(mode, seed, darkTheme) {
        ThemeController(
            colorSchemeMode = mode,
            keyColor = seed,
            isDark = darkTheme
        )
    }
}
