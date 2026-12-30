package com.stickbridge.app.ui.miuix

import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.domain.model.PackChunker
import com.stickbridge.app.domain.model.StickerFormat
import com.stickbridge.app.domain.model.StickerItem
import com.stickbridge.app.ui.components.StickerPreview
import com.stickbridge.app.ui.editor.PackEditorViewModel
import com.stickbridge.app.whatsapp.WhatsAppAddResult
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun MiuixPackEditorScreen(
    viewModel: PackEditorViewModel,
    onBack: () -> Unit,
    onSplitComplete: () -> Unit
) {
    val pack by viewModel.pack.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val previewProgress by viewModel.previewProgress.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val previewModalFile by viewModel.previewModalFile.collectAsStateWithLifecycle()
    val previewModalLoading by viewModel.previewModalLoading.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current

    var showWhatsAppSheet by remember { mutableStateOf(false) }
    var whatsAppErrorMessage by remember { mutableStateOf<String?>(null) }
    var activePreviewSticker by remember { mutableStateOf<StickerItem?>(null) }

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
        val packId = pack?.identifier ?: return@rememberLauncherForActivityResult
        when (val parsed = WhatsAppHelper.parseResult(result.resultCode, result.data)) {
            is WhatsAppAddResult.Added -> {
                viewModel.markAddedToWhatsApp(true)
                viewModel.logWhatsAppOutcome("WhatsApp", "Pack '$packId' added/updated in WhatsApp.")
                viewModel.showMessage("Sticker pack added to WhatsApp!")
            }
            is WhatsAppAddResult.ValidationError -> {
                val stillAdded = WhatsAppHelper.isPackAddedAnywhere(context, packId)
                viewModel.markAddedToWhatsApp(stillAdded)
                viewModel.logWhatsAppOutcome("WhatsApp", "Validation error for '$packId': ${parsed.message}", isError = true)
                whatsAppErrorMessage = parsed.message
            }
            is WhatsAppAddResult.Cancelled -> {
                val stillAdded = WhatsAppHelper.isPackAddedAnywhere(context, packId)
                viewModel.markAddedToWhatsApp(stillAdded)
                viewModel.logWhatsAppOutcome("WhatsApp", "WhatsApp add cancelled for '$packId'.")
                if (!stillAdded) {
                    viewModel.showMessage("Cancelled — pack was not added to WhatsApp.")
                }
            }
        }
    }

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    fun launchWhatsApp(target: WhatsAppTarget) {
        showWhatsAppSheet = false
        viewModel.prepareForWhatsApp(context) { readyPack ->
            val intent = WhatsAppHelper.createAddPackIntent(
                identifier = readyPack.identifier,
                packName = readyPack.name,
                target = target
            )
            if (!WhatsAppHelper.canResolveAddPackIntent(context, intent)) {
                val msg = "${target.displayName} is not installed on this device or cannot receive sticker packs."
                viewModel.logWhatsAppOutcome("WhatsApp", msg, isError = true)
                whatsAppErrorMessage = msg
            } else {
                viewModel.logWhatsAppOutcome(
                    "WhatsApp",
                    "Launching ${target.displayName} for '${readyPack.identifier}' (v${readyPack.imageDataVersion}, animated=${readyPack.isAnimated})."
                )
                whatsAppLauncher.launch(intent)
            }
        }
    }

    val statusLabel = when {
        previewProgress?.isLoading == true -> "Loading"
        progress?.isRunning == true -> "Converting"
        pack?.isReadyForWhatsApp == true -> "Ready"
        else -> "Draft"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = "Pack Editor",
                expandable = false,
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.persistMetadata()
                            onBack()
                        },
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
                actions = {
                    MiuixPillBadge(
                        text = statusLabel,
                        containerColor = if (pack?.isReadyForWhatsApp == true) colorScheme.primaryContainer else colorScheme.secondaryContainerVariant,
                        contentColor = if (pack?.isReadyForWhatsApp == true) colorScheme.onPrimaryContainer else colorScheme.onSecondaryContainerVariant,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            val currentPack = pack ?: return@Scaffold
            Surface(color = colorScheme.surface) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.startConversion(context) },
                            enabled = progress?.isRunning != true &&
                                previewProgress?.isLoading != true &&
                                currentPack.selectedCount >= PackChunker.MIN_STICKERS_PER_PACK &&
                                !currentPack.needsChunking,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = colorScheme.onSecondaryVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (currentPack.convertedCount > 0) "Re-convert" else "Convert",
                                style = MiuixTheme.textStyles.button,
                                color = colorScheme.onSecondaryVariant
                            )
                        }
                        Button(
                            onClick = { showWhatsAppSheet = true },
                            enabled = currentPack.isReadyForWhatsApp && progress?.isRunning != true,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (currentPack.isAddedToWhatsApp) "Update WA" else "Add to WA",
                                style = MiuixTheme.textStyles.button,
                                color = colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val currentPack = pack
        if (currentPack == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val loadingPreviews = previewProgress
        if (loadingPreviews != null && loadingPreviews.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Loading sticker previews...",
                            style = MiuixTheme.textStyles.headline1,
                            fontWeight = FontWeight.SemiBold
                        )
                        LinearProgressIndicator(progress = { loadingPreviews.fraction })
                        Text(
                            text = "${loadingPreviews.current} / ${loadingPreviews.total} loaded",
                            style = MiuixTheme.textStyles.footnote1,
                            color = colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
            }
            return@Scaffold
        }

        val sortedStickers = remember(currentPack.stickers) {
            currentPack.stickers.sortedBy { it.position }
        }
        val allSelected = sortedStickers.isNotEmpty() && sortedStickers.all { it.isSelected }
        var draggingIndex by remember { mutableIntStateOf(-1) }
        var dragOffsetX by remember { mutableFloatStateOf(0f) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        val cellThresholdPx = with(LocalDensity.current) { 104.dp.toPx() }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(span = { GridItemSpan(3) }) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextField(
                                value = currentPack.name,
                                onValueChange = viewModel::updateName,
                                label = "Pack Name",
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextField(
                                value = currentPack.publisher,
                                onValueChange = viewModel::updatePublisher,
                                label = "Publisher",
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiuixPillBadge(
                                text = if (currentPack.isAnimated) "Animated" else "Static",
                                containerColor = if (currentPack.isAnimated) colorScheme.secondaryContainer else colorScheme.secondaryContainerVariant,
                                contentColor = if (currentPack.isAnimated) colorScheme.onSecondaryContainer else colorScheme.onSecondaryContainerVariant
                            )
                            MiuixPillBadge(text = "${currentPack.selectedCount}/30 selected")
                            if (currentPack.convertedCount > 0) {
                                MiuixPillBadge(
                                    text = if (currentPack.convertedCount == currentPack.selectedCount) "Converted" else "${currentPack.convertedCount} converted",
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (currentPack.needsChunking) {
                val partCount = ceil(
                    currentPack.selectedCount.toDouble() / PackChunker.MAX_STICKERS_PER_PACK
                ).toInt()
                item(span = { GridItemSpan(3) }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.splitPackIntoChunks { info ->
                                    Toast.makeText(context, info, Toast.LENGTH_LONG).show()
                                    onSplitComplete()
                                }
                            },
                        insideMargin = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallSplit,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Auto-Split into $partCount packs (max 30 each)",
                                style = MiuixTheme.textStyles.body2,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Split",
                                style = MiuixTheme.textStyles.button,
                                color = colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (currentPack.selectedCount < PackChunker.MIN_STICKERS_PER_PACK) {
                item(span = { GridItemSpan(3) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(12.dp)
                    ) {
                        Text(
                            text = "Select at least 3 stickers for WhatsApp (currently ${currentPack.selectedCount}).",
                            style = MiuixTheme.textStyles.body2,
                            color = colorScheme.error
                        )
                    }
                }
            }

            progress?.let { prog ->
                item(span = { GridItemSpan(3) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (prog.isRunning) {
                                        "Converting ${prog.current}/${prog.total}..."
                                    } else {
                                        "Conversion finished (${prog.total - prog.failedCount}/${prog.total})"
                                    },
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${(prog.fraction * 100).roundToInt()}%",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colorScheme.onSurfaceVariantSummary
                                )
                            }
                            LinearProgressIndicator(progress = { prog.fraction })
                            if (prog.currentStickerLabel.isNotBlank()) {
                                Text(
                                    text = prog.currentStickerLabel,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colorScheme.onSurfaceVariantSummary
                                )
                            }
                            prog.lastError?.let { err ->
                                Text(
                                    text = err,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tap tile to toggle • Hold to drag",
                        style = MiuixTheme.textStyles.footnote1,
                        color = colorScheme.onSurfaceVariantSummary
                    )
                    Text(
                        text = if (allSelected) "Deselect All" else "Select All",
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.setAllSelected(!allSelected) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            itemsIndexed(
                items = sortedStickers,
                key = { _, item -> item.id }
            ) { index, item ->
                val isDragging = draggingIndex == index
                MiuixStickerTile(
                    item = item,
                    index = index,
                    isDragging = isDragging,
                    modifier = Modifier
                        .zIndex(if (isDragging) 10f else 0f)
                        .offset {
                            if (isDragging) IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt())
                            else IntOffset.Zero
                        }
                        .pointerInput(item.id, sortedStickers.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingIndex = index
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                },
                                onDragEnd = {
                                    draggingIndex = -1
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingIndex = -1
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                    dragOffsetY += dragAmount.y
                                    val colShift = (dragOffsetX / cellThresholdPx).roundToInt()
                                    val rowShift = (dragOffsetY / cellThresholdPx).roundToInt()
                                    val target = (draggingIndex + colShift + rowShift * 3)
                                        .coerceIn(0, sortedStickers.lastIndex)
                                    if (target != draggingIndex && draggingIndex >= 0) {
                                        viewModel.moveSticker(draggingIndex, target)
                                        draggingIndex = target
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                    }
                                }
                            )
                        },
                    onToggleSelect = { viewModel.toggleSelect(item.id) },
                    onRemove = { viewModel.removeSticker(item.id) },
                    onPreviewAnimated = {
                        activePreviewSticker = item
                        viewModel.openLivePreview(item)
                    }
                )
            }
        }

        // WhatsApp target picker bottom sheet
        OverlayBottomSheet(
            show = showWhatsAppSheet && pack != null,
            title = if (pack?.isAddedToWhatsApp == true) "Update in WhatsApp" else "Add to WhatsApp",
            onDismissRequest = { showWhatsAppSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Choose which WhatsApp app should receive \"${pack?.name.orEmpty()}\".",
                    style = MiuixTheme.textStyles.body2,
                    color = colorScheme.onSurfaceVariantSummary
                )
                TextButton(
                    text = "WhatsApp",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP) },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    text = "WhatsApp Business",
                    onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP_BUSINESS) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Live animated preview dialog
        OverlayDialog(
            show = activePreviewSticker != null,
            title = "Animated Preview ${activePreviewSticker?.emojis?.firstOrNull().orEmpty()}",
            onDismissRequest = {
                activePreviewSticker = null
                viewModel.closeLivePreview()
            }
        ) {
            val previewItem = activePreviewSticker
            if (previewItem != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .squircleClip(16.dp)
                            .background(colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            previewModalLoading -> CircularProgressIndicator()
                            previewModalFile != null && previewItem.format == StickerFormat.WEBM -> {
                                val file = previewModalFile!!
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            setVideoURI(Uri.fromFile(file))
                                            setOnPreparedListener { mp ->
                                                mp.isLooping = true
                                                mp.setVolume(0f, 0f)
                                                start()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> StickerPreview(
                                item = previewItem,
                                contentDescription = "Animated preview",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )
                        }
                    }
                    TextButton(
                        text = "Close",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        onClick = {
                            activePreviewSticker = null
                            viewModel.closeLivePreview()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
private fun MiuixStickerTile(
    item: StickerItem,
    index: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    onToggleSelect: () -> Unit,
    onRemove: () -> Unit,
    onPreviewAnimated: () -> Unit
) {
    val colorScheme = MiuixTheme.colorScheme
    val borderColor = when {
        isDragging -> colorScheme.primary
        !item.conversionError.isNullOrBlank() -> colorScheme.error
        item.isSelected -> colorScheme.primary.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val borderWidth = if (isDragging || !item.conversionError.isNullOrBlank()) 2.dp else if (item.isSelected) 1.5.dp else 0.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .alpha(if (item.isSelected) 1f else 0.5f)
            .squircleClip(16.dp)
            .background(colorScheme.surfaceContainer)
            .squircleBorder(borderWidth, borderColor, 16.dp)
            .clickable(onClick = onToggleSelect)
    ) {
        StickerPreview(
            item = item,
            contentDescription = "Sticker ${index + 1}",
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        )

        // Top-left circular selection badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    if (item.isSelected) colorScheme.primary
                    else colorScheme.secondaryContainerVariant.copy(alpha = 0.85f)
                )
                .border(
                    width = if (item.isSelected) 0.dp else 1.dp,
                    color = if (item.isSelected) Color.Transparent else colorScheme.outline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (item.isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Top-right remove button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(colorScheme.surface.copy(alpha = 0.9f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove sticker",
                tint = colorScheme.onSurfaceVariantActions,
                modifier = Modifier.size(13.dp)
            )
        }

        // Bottom-left small emoji + error indicator (no big center emoji)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.emojis.firstOrNull() ?: "😊",
                style = MiuixTheme.textStyles.footnote2
            )
            if (!item.conversionError.isNullOrBlank()) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = item.conversionError,
                    tint = colorScheme.error,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // Bottom-right ▶ ANIM pill
        if (item.isAnimated) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colorScheme.secondaryContainer.copy(alpha = 0.94f))
                    .clickable(onClick = onPreviewAnimated)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Preview animation",
                    tint = colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "ANIM",
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
