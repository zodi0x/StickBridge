package com.stickbridge.app.ui.miuix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.BuildConfig
import com.stickbridge.app.domain.model.AppUiStyle
import com.stickbridge.app.domain.model.LogLevel
import com.stickbridge.app.ui.settings.SettingsViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MiuixSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hasToken by viewModel.hasToken.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheBytes.collectAsStateWithLifecycle()
    val tokenStatus by viewModel.tokenStatus.collectAsStateWithLifecycle()
    val isVerifying by viewModel.isVerifying.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current

    var showTokenDialog by remember { mutableStateOf(false) }
    var tokenDraft by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }

    var showPublisherDialog by remember { mutableStateOf(false) }
    var publisherDraft by remember(settings.defaultPublisher) { mutableStateOf(settings.defaultPublisher) }

    var showLogsSheet by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = "Settings",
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
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                SmallTitle(text = "Appearance")
                Card(modifier = Modifier.fillMaxWidth()) {
                    OverlayDropdownPreference(
                        title = "UI Style",
                        summary = "Switch between Material 3 and Miuix",
                        items = AppUiStyle.entries.map { it.label },
                        selectedIndex = AppUiStyle.entries.indexOf(settings.uiStyle).coerceAtLeast(0),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.DisplaySettings,
                                contentDescription = "UI Style",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        onSelectedIndexChange = { idx ->
                            viewModel.setUiStyle(AppUiStyle.entries[idx])
                        }
                    )
                    ArrowPreference(
                        title = "Theme",
                        summary = "${settings.themeMode.label}${if (settings.dynamicColors) " • Monet" else ""}",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Theme",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        onClick = onOpenTheme
                    )
                    ArrowPreference(
                        title = "Default Publisher",
                        summary = settings.defaultPublisher,
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Default Publisher",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        onClick = {
                            publisherDraft = settings.defaultPublisher
                            showPublisherDialog = true
                        }
                    )
                }
            }

            item {
                SmallTitle(text = "Telegram")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "Bot Token",
                        summary = if (hasToken) "Verified and stored securely" else "Required to fetch sticker packs",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.SmartToy,
                                contentDescription = "Bot Token",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        endActions = {
                            MiuixPillBadge(
                                text = if (hasToken) "Verified" else "Not set",
                                containerColor = if (hasToken) colorScheme.primaryContainer else colorScheme.secondaryContainerVariant,
                                contentColor = if (hasToken) colorScheme.onPrimaryContainer else colorScheme.onSecondaryContainerVariant
                            )
                        },
                        onClick = { showTokenDialog = true }
                    )
                }
            }

            item {
                SmallTitle(text = "Storage & Diagnostics")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "Clear Cache",
                        summary = "Downloaded & temporary files (${formatBytes(cacheBytes)})",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear Cache",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        onClick = { showClearCacheDialog = true }
                    )
                    ArrowPreference(
                        title = "Logs & Diagnostics",
                        summary = "${logs.size} event${if (logs.size == 1) "" else "s"} recorded",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = "Logs",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        onClick = { showLogsSheet = true }
                    )
                }
            }

            item {
                SmallTitle(text = "About")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "About StickBridge",
                        summary = "Version ${BuildConfig.VERSION_NAME} • @zodi0x",
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "About",
                                tint = colorScheme.onBackground,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        onClick = onOpenAbout
                    )
                }
            }

            item { Spacer(Modifier.height(28.dp)) }
        }

        // Publisher edit dialog
        OverlayDialog(
            show = showPublisherDialog,
            title = "Default Publisher",
            summary = "Used as the default publisher name for newly imported WhatsApp sticker packs.",
            onDismissRequest = { showPublisherDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = publisherDraft,
                    onValueChange = { publisherDraft = it },
                    label = "Publisher name",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        text = "Cancel",
                        onClick = { showPublisherDialog = false },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        text = "Save",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        enabled = publisherDraft.isNotBlank(),
                        onClick = {
                            viewModel.setDefaultPublisher(publisherDraft)
                            showPublisherDialog = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Bot Token dialog
        OverlayDialog(
            show = showTokenDialog,
            title = "Telegram Bot Token",
            summary = "Stored securely via EncryptedSharedPreferences. Get one from @BotFather.",
            onDismissRequest = { showTokenDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = tokenDraft,
                    onValueChange = { tokenDraft = it },
                    label = if (hasToken) "Replace existing token" else "Paste @BotFather token",
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = colorScheme.onSurfaceVariantActions
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                tokenStatus?.let {
                    Text(
                        text = it,
                        style = MiuixTheme.textStyles.footnote1,
                        color = colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasToken) {
                        TextButton(
                            text = "Remove",
                            onClick = {
                                viewModel.clearToken()
                                tokenDraft = ""
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        TextButton(
                            text = "Close",
                            onClick = { showTokenDialog = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TextButton(
                        text = if (isVerifying) "Verifying..." else "Save & Verify",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        enabled = tokenDraft.isNotBlank() && !isVerifying,
                        onClick = {
                            viewModel.saveAndVerifyToken(tokenDraft)
                            tokenDraft = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Clear cache confirmation dialog
        OverlayDialog(
            show = showClearCacheDialog,
            title = "Clear Cache?",
            summary = "Removes ${formatBytes(cacheBytes)} of cached downloads and previews. Saved sticker packs stay intact.",
            onDismissRequest = { showClearCacheDialog = false }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    text = "Cancel",
                    onClick = { showClearCacheDialog = false },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    text = "Clear",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        viewModel.clearCache()
                        showClearCacheDialog = false
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Diagnostics Logs bottom sheet
        OverlayBottomSheet(
            show = showLogsSheet,
            title = "Logs & Diagnostics",
            endAction = {
                if (logs.isNotEmpty()) {
                    TextButton(
                        text = "Clear",
                        onClick = viewModel::clearLogs
                    )
                }
            },
            onDismissRequest = { showLogsSheet = false }
        ) {
            if (logs.isEmpty()) {
                Text(
                    text = "No logs recorded yet.",
                    style = MiuixTheme.textStyles.body2,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs, key = { it.id }) { entry ->
                        val levelColor = when (entry.level) {
                            LogLevel.ERROR -> colorScheme.error
                            LogLevel.WARN -> colorScheme.primary
                            LogLevel.INFO -> colorScheme.onSurfaceVariantSummary
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = timeFmt.format(Date(entry.timestamp)),
                                    style = MiuixTheme.textStyles.footnote2,
                                    fontFamily = FontFamily.Monospace,
                                    color = colorScheme.onSurfaceVariantSummary
                                )
                                Text(
                                    text = entry.level.name,
                                    style = MiuixTheme.textStyles.footnote2,
                                    fontWeight = FontWeight.Bold,
                                    color = levelColor
                                )
                                Text(
                                    text = "[${entry.tag}]",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colorScheme.onSurfaceSecondary
                                )
                            }
                            Text(
                                text = entry.message,
                                style = MiuixTheme.textStyles.body2,
                                color = colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            HorizontalDivider()
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
