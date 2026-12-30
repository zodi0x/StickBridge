package com.stickbridge.app.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.domain.model.ConversionProgress
import com.stickbridge.app.domain.model.StickerPack
import com.stickbridge.app.ui.components.EmptyStateCard
import com.stickbridge.app.ui.components.PackTypeBadge
import com.stickbridge.app.ui.components.StatusBadge
import com.stickbridge.app.ui.components.StickerPreview
import com.stickbridge.app.whatsapp.WhatsAppAddResult
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onImportClick: () -> Unit,
    onOpenPack: (String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    val progressMap by viewModel.conversionProgress.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var packToDelete by remember { mutableStateOf<StickerPack?>(null) }
    var activeWhatsAppPackId by remember { mutableStateOf<String?>(null) }
    var whatsAppErrorMessage by remember { mutableStateOf<String?>(null) }

    // Re-verify real WhatsApp whitelist status whenever returning to the app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshWhatsAppStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val whatsAppLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val packId = activeWhatsAppPackId ?: return@rememberLauncherForActivityResult
        when (val parsed = WhatsAppHelper.parseResult(result.resultCode, result.data)) {
            is WhatsAppAddResult.Added -> {
                viewModel.markAddedToWhatsApp(packId, true)
                viewModel.logWhatsAppOutcome("WhatsApp", "Pack '$packId' added/updated in WhatsApp.")
            }
            is WhatsAppAddResult.ValidationError -> {
                viewModel.markAddedToWhatsApp(packId, WhatsAppHelper.isPackAddedAnywhere(context, packId))
                viewModel.logWhatsAppOutcome("WhatsApp", "Rejected '$packId': ${parsed.message}", isError = true)
                whatsAppErrorMessage = parsed.message
            }
            is WhatsAppAddResult.Cancelled -> {
                val stillAdded = WhatsAppHelper.isPackAddedAnywhere(context, packId)
                viewModel.markAddedToWhatsApp(packId, stillAdded)
                viewModel.logWhatsAppOutcome("WhatsApp", "Add cancelled for '$packId'.")
            }
        }
        activeWhatsAppPackId = null
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = "My Packs",
                            fontWeight = FontWeight.Bold
                        )
                        if (packs.isNotEmpty()) {
                            Text(
                                text = "${packs.size} sticker pack${if (packs.size == 1) "" else "s"} ready to manage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onImportClick,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Import") }
            )
        }
    ) { innerPadding ->
        if (packs.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Collections,
                title = "No sticker packs yet",
                subtitle = "Paste a Telegram pack link, share directly from Telegram, or try a sample pack to get started.",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(packs, key = { it.identifier }) { pack ->
                    PackGridCard(
                        pack = pack,
                        progress = progressMap[pack.identifier],
                        onClick = { onOpenPack(pack.identifier) },
                        onDelete = { packToDelete = pack },
                        onQuickAdd = { target ->
                            val intent = WhatsAppHelper.createAddPackIntent(
                                identifier = pack.identifier,
                                packName = pack.name,
                                target = target
                            )
                            if (!WhatsAppHelper.canResolveAddPackIntent(context, intent)) {
                                whatsAppErrorMessage = "${target.displayName} is not installed or cannot receive sticker packs."
                                viewModel.logWhatsAppOutcome("WhatsApp", whatsAppErrorMessage!!, isError = true)
                            } else {
                                activeWhatsAppPackId = pack.identifier
                                viewModel.prepareForWhatsApp {
                                    whatsAppLauncher.launch(intent)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    packToDelete?.let { pack ->
        AlertDialog(
            onDismissRequest = { packToDelete = null },
            title = { Text("Delete pack?") },
            text = { Text("Remove \"${pack.name}\" and its converted local sticker files from StickBridge?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePack(pack.identifier)
                        packToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { packToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    whatsAppErrorMessage?.let { err ->
        AlertDialog(
            onDismissRequest = { whatsAppErrorMessage = null },
            title = { Text("WhatsApp couldn't add pack") },
            text = { Text(err) },
            confirmButton = {
                TextButton(onClick = { whatsAppErrorMessage = null }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun PackGridCard(
    pack: StickerPack,
    progress: ConversionProgress?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onQuickAdd: (WhatsAppTarget) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val previewSticker = remember(pack.stickers) {
        pack.selectedStickers.firstOrNull { it.isConverted }
            ?: pack.selectedStickers.firstOrNull()
            ?: pack.stickers.firstOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (previewSticker != null) {
                    StickerPreview(
                        item = previewSticker,
                        contentDescription = pack.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                } else {
                    Text(
                        text = "🎨",
                        style = MaterialTheme.typography.displaySmall
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Pack options",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit pack") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                onClick()
                            }
                        )
                        if (pack.isReadyForWhatsApp) {
                            DropdownMenuItem(
                                text = { Text("Add to WhatsApp") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Send, null) },
                                onClick = {
                                    menuExpanded = false
                                    onQuickAdd(WhatsAppTarget.WHATSAPP)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to WA Business") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Send, null) },
                                onClick = {
                                    menuExpanded = false
                                    onQuickAdd(WhatsAppTarget.WHATSAPP_BUSINESS)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = pack.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pack.publisher,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PackTypeBadge(isAnimated = pack.isAnimated)
                StatusBadge(label = "${pack.selectedCount}")
            }

            if (progress?.isRunning == true) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            } else if (pack.isAddedToWhatsApp) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "In WhatsApp",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
