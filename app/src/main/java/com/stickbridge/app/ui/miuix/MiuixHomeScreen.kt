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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.stickbridge.app.ui.components.StickerPreview
import com.stickbridge.app.ui.home.HomeViewModel
import com.stickbridge.app.whatsapp.WhatsAppAddResult
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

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
    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme

    var packToDelete by remember { mutableStateOf<StickerPack?>(null) }
    var packForActions by remember { mutableStateOf<StickerPack?>(null) }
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

    fun launchWhatsApp(pack: StickerPack, target: WhatsAppTarget) {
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = "StickBridge",
                subtitle = if (packs.isEmpty()) {
                    "Telegram to WhatsApp stickers"
                } else {
                    val readyCount = packs.count { it.isReadyForWhatsApp }
                    if (readyCount > 0) "$readyCount ready for WhatsApp"
                    else "${packs.size} pack${if (packs.size == 1) "" else "s"} saved"
                },
                actions = {
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = colorScheme.onBackground
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onImportClick) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Import Sticker Pack",
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (packs.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "No sticker packs yet",
                                style = MiuixTheme.textStyles.headline1,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap + to paste a Telegram sticker pack link, use your bot inbox, or try a sample pack.",
                                style = MiuixTheme.textStyles.body2,
                                color = colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                }
            } else {
                items(packs, key = { it.identifier }) { pack ->
                    MiuixPackGridCard(
                        pack = pack,
                        progress = progressMap[pack.identifier],
                        onClick = { onOpenPack(pack.identifier) },
                        onMoreClick = { packForActions = pack }
                    )
                }
            }
        }

        // Pack actions bottom sheet
        OverlayBottomSheet(
            show = packForActions != null,
            title = packForActions?.name ?: "",
            onDismissRequest = { packForActions = null }
        ) {
            val selectedPack = packForActions
            if (selectedPack != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        text = "Edit Pack",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        onClick = {
                            packForActions = null
                            onOpenPack(selectedPack.identifier)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (selectedPack.isReadyForWhatsApp) {
                        TextButton(
                            text = if (selectedPack.isAddedToWhatsApp) "Update in WhatsApp" else "Add to WhatsApp",
                            onClick = {
                                packForActions = null
                                launchWhatsApp(selectedPack, WhatsAppTarget.WHATSAPP)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(
                            text = "Add to WhatsApp Business",
                            onClick = {
                                packForActions = null
                                launchWhatsApp(selectedPack, WhatsAppTarget.WHATSAPP_BUSINESS)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TextButton(
                        text = "Delete Pack",
                        onClick = {
                            packForActions = null
                            packToDelete = selectedPack
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Delete confirmation dialog
        OverlayDialog(
            show = packToDelete != null,
            title = "Delete pack?",
            summary = packToDelete?.let { "Remove \"${it.name}\" and its converted local sticker files from StickBridge?" },
            onDismissRequest = { packToDelete = null }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    text = "Cancel",
                    onClick = { packToDelete = null },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    text = "Delete",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        packToDelete?.let { viewModel.deletePack(it.identifier) }
                        packToDelete = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // WhatsApp validation error dialog
        OverlayDialog(
            show = whatsAppErrorMessage != null,
            title = "WhatsApp couldn't add pack",
            summary = whatsAppErrorMessage,
            onDismissRequest = { whatsAppErrorMessage = null }
        ) {
            TextButton(
                text = "OK",
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { whatsAppErrorMessage = null },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MiuixPackGridCard(
    pack: StickerPack,
    progress: ConversionProgress?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val colorScheme = MiuixTheme.colorScheme
    val previewSticker = remember(pack.stickers) {
        pack.selectedStickers.firstOrNull { it.isConverted }
            ?: pack.selectedStickers.firstOrNull()
            ?: pack.stickers.firstOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        insideMargin = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .squircleClip(14.dp)
                .background(colorScheme.secondaryContainerVariant.copy(alpha = 0.55f)),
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
                    imageVector = Icons.Rounded.Collections,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(32.dp)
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
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pack.publisher,
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Pack options",
                    tint = colorScheme.onSurfaceVariantActions,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiuixPillBadge(
                text = if (pack.isAnimated) "Animated" else "Static",
                containerColor = if (pack.isAnimated) colorScheme.secondaryContainer else colorScheme.secondaryContainerVariant,
                contentColor = if (pack.isAnimated) colorScheme.onSecondaryContainer else colorScheme.onSecondaryContainerVariant
            )
            MiuixPillBadge(text = "${pack.selectedCount}")
        }

        if (progress?.isRunning == true) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { progress.fraction })
        } else if (pack.isAddedToWhatsApp) {
            Spacer(Modifier.height(6.dp))
            MiuixPillBadge(
                text = "In WhatsApp",
                containerColor = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer
            )
        }
    }
}
