package com.stickbridge.app.ui.miuix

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.domain.model.ConversionProgress
import com.stickbridge.app.domain.model.StickerPack
import com.stickbridge.app.ui.components.StickerPreview
import com.stickbridge.app.ui.home.HomeViewModel
import com.stickbridge.app.whatsapp.WhatsAppAddResult
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget

@Composable
fun MiuixHomeScreen(
    viewModel: HomeViewModel,
    onImportClick: () -> Unit,
    onOpenPack: (String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    val progressMap by viewModel.conversionProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var packToDelete by remember { mutableStateOf<StickerPack?>(null) }
    var activeWhatsAppPackId by remember { mutableStateOf<String?>(null) }
    var whatsAppErrorMessage by remember { mutableStateOf<String?>(null) }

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
            }
        }
        activeWhatsAppPackId = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(2) }) {
                    MiuixTopBar(title = "My Packs")
                }

                if (packs.isEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        MiuixCard(modifier = Modifier.padding(horizontal = 2.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Collections,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "No sticker packs yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Tap Import below to add a Telegram sticker pack or try a sample pack.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(packs, key = { it.identifier }) { pack ->
                        MiuixPackCard(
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
                                    whatsAppErrorMessage = "${target.displayName} is not installed."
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

            // Floating frosted capsule bottom bar matching KernelSU Miuix screenshot
            MiuixFloatingNavBar(
                items = listOf(
                    MiuixNavItem("Packs", Icons.Rounded.Home, selected = true, onClick = {}),
                    MiuixNavItem("Import", Icons.Rounded.AddCircle, selected = false, onClick = onImportClick),
                    MiuixNavItem("Settings", Icons.Rounded.Settings, selected = false, onClick = onSettingsClick)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    }

    packToDelete?.let { pack ->
        AlertDialog(
            onDismissRequest = { packToDelete = null },
            title = { Text("Delete pack?") },
            text = { Text("Remove \"${pack.name}\" and its local files from StickBridge?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePack(pack.identifier)
                    packToDelete = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { packToDelete = null }) { Text("Cancel") }
            }
        )
    }

    whatsAppErrorMessage?.let { err ->
        AlertDialog(
            onDismissRequest = { whatsAppErrorMessage = null },
            title = { Text("WhatsApp couldn't add pack") },
            text = { Text(err) },
            confirmButton = {
                TextButton(onClick = { whatsAppErrorMessage = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun MiuixPackCard(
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

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                if (previewSticker != null) {
                    StickerPreview(
                        item = previewSticker,
                        contentDescription = pack.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.Collections,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pack.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pack.selectedCount} • ${if (pack.isAnimated) "Animated" else "Static"}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "More",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = { menuExpanded = false; onClick() }
                        )
                        if (pack.isReadyForWhatsApp) {
                            DropdownMenuItem(
                                text = { Text("Add to WhatsApp") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Send, null) },
                                onClick = { menuExpanded = false; onQuickAdd(WhatsAppTarget.WHATSAPP) }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to WA Business") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Send, null) },
                                onClick = { menuExpanded = false; onQuickAdd(WhatsAppTarget.WHATSAPP_BUSINESS) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            if (progress?.isRunning == true) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            } else if (pack.isAddedToWhatsApp) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "In WhatsApp",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
