package com.stickbridge.app.ui.miuix

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.domain.model.AppThemeMode
import com.stickbridge.app.ui.settings.SettingsViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Miuix Theme screen modeled after KernelSU's ColorPaletteScreenMiuix, using visual Light/Dark
 * squircle preview cards and real miuix SwitchPreference toggles.
 */
@Composable
fun MiuixThemeScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = settings.themeMode == AppThemeMode.DARK ||
        (settings.themeMode == AppThemeMode.SYSTEM && systemDark)
    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val useMonet = settings.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val lightPreviewColors = if (useMonet) {
        rememberMiuixController(AppThemeMode.LIGHT, useMonet = true, darkTheme = false).currentColors()
    } else null
    val darkPreviewColors = if (useMonet) {
        rememberMiuixController(AppThemeMode.DARK, useMonet = true, darkTheme = true).currentColors()
    } else null

    Scaffold(
        topBar = {
            TopAppBar(
                title = "Theme",
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 12.dp)
                    ) {
                        Icon(
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer {
                                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                                },
                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            contentDescription = "Back",
                            tint = colorScheme.onBackground
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 12.dp),
            contentPadding = innerPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeModePreviewCard(
                        title = "Light",
                        dark = false,
                        colors = lightPreviewColors,
                        selected = !isDark,
                        onClick = { viewModel.setThemeMode(AppThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeModePreviewCard(
                        title = "Dark",
                        dark = true,
                        colors = darkPreviewColors,
                        selected = isDark,
                        onClick = { viewModel.setThemeMode(AppThemeMode.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Column {
                    SmallTitle(text = "Color Mode")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = "Follow system",
                            summary = "Automatically match system light or dark theme",
                            checked = settings.themeMode == AppThemeMode.SYSTEM,
                            onCheckedChange = { follow ->
                                viewModel.setThemeMode(
                                    if (follow) AppThemeMode.SYSTEM
                                    else if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
                                )
                            }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SwitchPreference(
                                title = "Monet dynamic colors",
                                summary = "Generate Miuix palette from your wallpaper",
                                checked = settings.dynamicColors,
                                onCheckedChange = viewModel::setDynamicColors
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ThemeModePreviewCard(
    title: String,
    dark: Boolean,
    colors: Colors?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MiuixTheme.colorScheme.primary
    Card(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = null,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick
        ),
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(bottom = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent)
    ) {
        ThemeModeIllustration(
            dark = dark,
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(3.dp, if (selected) accent else Color.Transparent, 26.dp)
                .padding(6.dp)
        )
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            color = if (selected) accent else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    colors: Colors?,
    modifier: Modifier = Modifier
) {
    val gradient = remember { Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA))) }
    val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.25f)
    val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0xFF285ABC).copy(alpha = 0.6f)
    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .squircleClip(20.dp)
    ) {
        if (colors == null) drawRect(brush = gradient) else drawRect(color = colors.background)
        val unitX = size.width / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        repeat(2) { panel ->
            val top = 148f + 208f * panel
            val containerColor = if (panel == 0) colors?.secondaryContainerVariant else colors?.surfaceContainer
            val contentColor = if (panel == 0) colors?.onSecondaryContainerVariant else colors?.onSurfaceContainer
            drawRoundRect(
                color = containerColor ?: panelColor,
                topLeft = Offset(48f * unitX, top * unitY),
                size = Size(584f * unitX, 176f * unitY),
                cornerRadius = CornerRadius(44f * cornerUnit)
            )
            repeat(2) { line ->
                drawRoundRect(
                    color = contentColor ?: lineColor,
                    topLeft = Offset(112f * unitX, (top + 52f + 48f * line) * unitY),
                    size = Size((if (line == 0) 460f else 312f) * unitX, 24f * unitY),
                    cornerRadius = CornerRadius(12f * cornerUnit)
                )
            }
        }
    }
}
