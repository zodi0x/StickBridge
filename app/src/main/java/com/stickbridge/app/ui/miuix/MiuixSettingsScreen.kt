package com.stickbridge.app.ui.miuix

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.domain.model.AppUiStyle
import com.stickbridge.app.domain.model.LogEntry
import com.stickbridge.app.domain.model.LogLevel
import com.stickbridge.app.ui.settings.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Matches the KernelSU Miuix Settings layout: grouped flat rounded cards, hairline dividers,
 * UI Style dropdown row (Miuix / Material 3), Theme visual screen link, Bot Token, Cache, Logs, and About.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    var uiStyleMenuExpanded by remember { mutableStateOf(false) }
    var showTokenDialog by remember { mutableStateOf(false) }
    var showPublisherDialog by remember { mutableStateOf(false) }
    var showLogsSheet by remember { mutableStateOf(false) }

    var tokenDraft by remember { mutableStateOf("") }
    var publisherDraft by remember(settings.defaultPublisher) { mutableStateOf(settings.defaultPublisher) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiuixTopBar(title = "Settings", onBack = onBack)

            // UI Style & Theme card matching KernelSU screenshot 1
            MiuixCard {
                androidx.compose.foundation.layout.Box {
                    MiuixPreferenceRow(
                        title = "UI Style",
                        subtitle = "Choose the interface style.",
                        icon = Icons.Rounded.DisplaySettings,
                        valueText = settings.uiStyle.label,
                        isDropdown = true,
                        onClick = { uiStyleMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = uiStyleMenuExpanded,
                        onDismissRequest = { uiStyleMenuExpanded = false }
                    ) {
                        AppUiStyle.entries.forEach { style ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = style.label,
                                        fontWeight = if (style == settings.uiStyle) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (style == settings.uiStyle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    uiStyleMenuExpanded = false
                                    viewModel.setUiStyle(style)
                                }
                            )
                        }
                    }
                }
                MiuixDivider()
                MiuixPreferenceRow(
                    title = "Theme",
                    subtitle = "Choose the app theme mode.",
                    icon = Icons.Rounded.Palette,
                    valueText = settings.themeMode.label,
                    showArrow = true,
                    onClick = onOpenTheme
                )
            }

            // Defaults & Telegram Bot API card
            MiuixCard {
                MiuixPreferenceRow(
                    title = "Telegram Bot Token",
                    subtitle = tokenStatus ?: if (hasToken) "Connected securely on device." else "Required for importing packs & Bot Inbox.",
                    icon = Icons.Rounded.Key,
                    valueText = if (hasToken) "Verified" else "Not set",
                    showArrow = true,
                    onClick = { showTokenDialog = true }
                )
                MiuixDivider()
                MiuixPreferenceRow(
                    title = "Default Publisher",
                    subtitle = "Pre-filled when creating new packs.",
                    icon = Icons.Rounded.Person,
                    valueText = settings.defaultPublisher,
                    showArrow = true,
                    onClick = { showPublisherDialog = true }
                )
            }

            // Storage & Diagnostics card
            MiuixCard {
                MiuixPreferenceRow(
                    title = "Clear Cache",
                    subtitle = "Temporary downloads and thumbnails (${formatMiuixBytes(cacheBytes)}).",
                    icon = Icons.Rounded.CleaningServices,
                    onClick = viewModel::clearCache
                )
                MiuixDivider()
                MiuixPreferenceRow(
                    title = "Diagnostics Logs",
                    subtitle = "${logs.size} recent event(s) recorded.",
                    icon = Icons.Rounded.Terminal,
                    showArrow = true,
                    onClick = { showLogsSheet = true }
                )
            }

            // About card
            MiuixCard {
                MiuixPreferenceRow(
                    title = "About",
                    subtitle = "Version info, developer, and source code.",
                    icon = Icons.Rounded.Info,
                    showArrow = true,
                    onClick = onOpenAbout
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showTokenDialog) {
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("Telegram Bot Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste your free token from @BotFather. It is stored securely with EncryptedSharedPreferences.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        placeholder = { Text("123456:ABC-DEF...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveAndVerifyToken(tokenDraft)
                        tokenDraft = ""
                        showTokenDialog = false
                    },
                    enabled = tokenDraft.isNotBlank()
                ) {
                    Text("Save & Verify")
                }
            },
            dismissButton = {
                Row {
                    if (hasToken) {
                        TextButton(onClick = {
                            viewModel.clearToken()
                            showTokenDialog = false
                        }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showTokenDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showPublisherDialog) {
        AlertDialog(
            onDismissRequest = { showPublisherDialog = false },
            title = { Text("Default Publisher") },
            text = {
                OutlinedTextField(
                    value = publisherDraft,
                    onValueChange = { publisherDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDefaultPublisher(publisherDraft)
                    showPublisherDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublisherDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLogsSheet) {
        ModalBottomSheet(onDismissRequest = { showLogsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Diagnostics Logs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium
                    )
                    TextButton(onClick = viewModel::clearLogs) { Text("Clear") }
                }
                Spacer(Modifier.height(8.dp))
                if (logs.isEmpty()) {
                    Text(
                        text = "No logs recorded yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs, key = { it.id }) { entry -> MiuixLogRow(entry) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixLogRow(entry: LogEntry) {
    val timeText = remember(entry.timestamp) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestamp))
    }
    val bg = when (entry.level) {
        LogLevel.ERROR -> MaterialTheme.colorScheme.errorContainer
        LogLevel.WARN -> MaterialTheme.colorScheme.primaryContainer
        LogLevel.INFO -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "$timeText  [${entry.level}]  ${entry.tag}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

private fun formatMiuixBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    return String.format(Locale.getDefault(), "%.1f MB", kb / 1024.0)
}
