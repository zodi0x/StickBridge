package com.stickbridge.app.ui.editor

import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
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
import com.stickbridge.app.ui.components.CircleIconButton
import com.stickbridge.app.ui.components.ConversionProgressCard
import com.stickbridge.app.ui.components.PackTypeBadge
import com.stickbridge.app.ui.components.ShimmerBox
import com.stickbridge.app.ui.components.StatusBadge
import com.stickbridge.app.ui.components.StickerPreview
import com.stickbridge.app.ui.theme.LocalMotionPrefs
import com.stickbridge.app.ui.theme.StickBridgeMotion
import com.stickbridge.app.whatsapp.WhatsAppAddResult
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackEditorScreen(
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
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val motion = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current

    var showWhatsAppSheet by remember { mutableStateOf(false) }
    var whatsAppErrorMessage by remember { mutableStateOf<String?>(null) }
    var activePreviewSticker by remember { mutableStateOf<StickerItem?>(null) }

    // Keep "In WhatsApp" status accurate whenever returning from WhatsApp
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshWhatsAppStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Must use StartActivityForResult so WhatsApp receives a valid callingPackage and returns RESULT_OK or validation_error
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
                viewModel.logWhatsAppOutcome(
                    "WhatsApp",
                    "Validation error for '$packId': ${parsed.message}",
                    isError = true
                )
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
            snackbarHostState.showSnackbar(it)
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val currentPack = pack ?: return@Scaffold
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (motion.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.startConversion(context)
                        },
                        enabled = progress?.isRunning != true &&
                            previewProgress?.isLoading != true &&
                            currentPack.selectedCount >= PackChunker.MIN_STICKERS_PER_PACK &&
                            !currentPack.needsChunking,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (currentPack.convertedCount > 0) "Re-convert" else "Convert",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = {
                            if (motion.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showWhatsAppSheet = true
                        },
                        enabled = currentPack.isReadyForWhatsApp && progress?.isRunning != true,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (currentPack.isAddedToWhatsApp) "Update WA" else "Add to WA",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val currentPack = pack
        if (currentPack == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(56.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(56.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(240.dp))
            }
            return@Scaffold
        }

        // Dedicated loading screen while initial sticker previews/thumbnails download
        val loadingPreviews = previewProgress
        if (loadingPreviews != null && loadingPreviews.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                EditorHeader(
                    statusLabel = "Loading",
                    isReady = false,
                    onBack = onBack
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            Text(
                                text = "Loading sticker previews...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { loadingPreviews.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                text = "${loadingPreviews.current} / ${loadingPreviews.total} loaded",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            return@Scaffold
        }

        val sortedStickers = remember(currentPack.stickers) {
            currentPack.stickers.sortedBy { it.position }
        }
        val allSelected = sortedStickers.isNotEmpty() && sortedStickers.all { it.isSelected }

        val gridState = rememberLazyGridState()
        val density = LocalDensity.current
        val currentSortedStickers by rememberUpdatedState(sortedStickers)
        val currentMotion by rememberUpdatedState(motion)
        val slotBounds = remember { mutableMapOf<String, Rect>() }

        var gridHeightPx by remember { mutableFloatStateOf(0f) }
        var draggingStickerId by remember { mutableStateOf<String?>(null) }
        var hoverTargetStickerId by remember { mutableStateOf<String?>(null) }
        var settlingStickerId by remember { mutableStateOf<String?>(null) }
        var draggingInitialRect by remember { mutableStateOf(Rect.Zero) }
        var dragTotalDelta by remember { mutableStateOf(Offset.Zero) }
        var currentPointerY by remember { mutableFloatStateOf(0f) }

        val edgeZonePx = with(density) { 104.dp.toPx() }
        val maxScrollSpeedPxPerSec = with(density) { 760.dp.toPx() }
        val swapInsetPx = with(density) { 6.dp.toPx() }

        fun trySwapUnderDraggedCenter(activeId: String) {
            val draggedCenter = draggingInitialRect.center + dragTotalDelta
            val targetId = slotBounds.entries.firstOrNull { (_, rect) ->
                val inner = if (rect.width > swapInsetPx * 2f && rect.height > swapInsetPx * 2f) {
                    rect.deflate(swapInsetPx)
                } else {
                    rect
                }
                inner.contains(draggedCenter)
            }?.key
            hoverTargetStickerId = targetId ?: activeId

            if (targetId != null && targetId != activeId) {
                val list = currentSortedStickers
                val fromIndex = list.indexOfFirst { it.id == activeId }
                val toIndex = list.indexOfFirst { it.id == targetId }
                if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                    if (currentMotion.hapticFeedback) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    viewModel.moveSticker(fromIndex, toIndex)
                }
            }
        }

        // Smooth frame-synced auto-scroll when dragging near the top or bottom edge of the grid
        LaunchedEffect(draggingStickerId) {
            val activeId = draggingStickerId ?: return@LaunchedEffect
            var prevNanos = 0L
            while (draggingStickerId == activeId) {
                val scrollDelta = withFrameNanos { frameNanos ->
                    if (prevNanos == 0L) {
                        prevNanos = frameNanos
                        return@withFrameNanos 0f
                    }
                    val dtSec = ((frameNanos - prevNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    prevNanos = frameNanos
                    if (gridHeightPx <= 0f || edgeZonePx <= 0f) return@withFrameNanos 0f

                    val speedFactor = when {
                        currentPointerY > gridHeightPx - edgeZonePx && gridState.canScrollForward -> {
                            ((currentPointerY - (gridHeightPx - edgeZonePx)) / edgeZonePx)
                                .coerceIn(0f, 1.35f)
                        }
                        currentPointerY < edgeZonePx && gridState.canScrollBackward -> {
                            -((edgeZonePx - currentPointerY) / edgeZonePx)
                                .coerceIn(0f, 1.35f)
                        }
                        else -> 0f
                    }
                    speedFactor * maxScrollSpeedPxPerSec * dtSec
                }

                if (scrollDelta != 0f) {
                    val consumed = gridState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        trySwapUnderDraggedCenter(activeId)
                    }
                }
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                if (draggingStickerId != null) {
                    viewModel.finishDragReorder()
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .onSizeChanged { gridHeightPx = it.height.toFloat() }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            val hitEntry = slotBounds.entries.firstOrNull { (_, rect) ->
                                rect.contains(startOffset)
                            } ?: return@detectDragGesturesAfterLongPress

                            if (currentMotion.hapticFeedback) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            viewModel.beginDragReorder()
                            draggingStickerId = hitEntry.key
                            hoverTargetStickerId = hitEntry.key
                            draggingInitialRect = hitEntry.value
                            dragTotalDelta = Offset.Zero
                            currentPointerY = startOffset.y
                        },
                        onDragEnd = {
                            val droppedId = draggingStickerId
                            draggingStickerId = null
                            hoverTargetStickerId = null
                            dragTotalDelta = Offset.Zero
                            if (droppedId != null) {
                                viewModel.finishDragReorder()
                                settlingStickerId = droppedId
                            }
                        },
                        onDragCancel = {
                            val wasDragging = draggingStickerId != null
                            draggingStickerId = null
                            hoverTargetStickerId = null
                            dragTotalDelta = Offset.Zero
                            if (wasDragging) {
                                viewModel.finishDragReorder()
                            }
                        },
                        onDrag = { change, dragAmount ->
                            val activeId = draggingStickerId ?: return@detectDragGesturesAfterLongPress
                            change.consume()
                            dragTotalDelta += dragAmount
                            currentPointerY = change.position.y
                            trySwapUnderDraggedCenter(activeId)
                        }
                    )
                },
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Stitch header: circular back arrow + Pack Editor + Ready pill
            item(span = { GridItemSpan(3) }) {
                val statusLabel = when {
                    progress?.isRunning == true -> "Converting"
                    currentPack.isReadyForWhatsApp -> "Ready"
                    else -> "Draft"
                }
                EditorHeader(
                    statusLabel = statusLabel,
                    isReady = currentPack.isReadyForWhatsApp,
                    onBack = {
                        viewModel.persistMetadata()
                        onBack()
                    }
                )
            }

            // Side-by-side compact Pack Name & Publisher fields matching Stitch
            item(span = { GridItemSpan(3) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Pack Name",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = currentPack.name,
                                onValueChange = viewModel::updateName,
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Publisher",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = currentPack.publisher,
                                onValueChange = viewModel::updatePublisher,
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PackTypeBadge(isAnimated = currentPack.isAnimated)
                        StatusBadge(label = "${currentPack.selectedCount}/30 selected")
                        if (currentPack.convertedCount > 0) {
                            StatusBadge(
                                label = if (currentPack.convertedCount == currentPack.selectedCount) {
                                    "Converted"
                                } else {
                                    "${currentPack.convertedCount} converted"
                                },
                                icon = Icons.Rounded.Check,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Sleek Auto-Split banner matching Stitch
            if (currentPack.needsChunking) {
                val partCount = ceil(
                    currentPack.selectedCount.toDouble() / PackChunker.MAX_STICKERS_PER_PACK
                ).toInt()
                item(span = { GridItemSpan(3) }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                viewModel.splitPackIntoChunks { info ->
                                    Toast.makeText(context, info, Toast.LENGTH_LONG).show()
                                    onSplitComplete()
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallSplit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Auto-Split into $partCount Packs (max 30 each)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Split",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Minimum warning
            if (currentPack.selectedCount < PackChunker.MIN_STICKERS_PER_PACK) {
                item(span = { GridItemSpan(3) }) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = "Select at least 3 stickers for WhatsApp (currently ${currentPack.selectedCount}).",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Conversion progress bar
            progress?.let { prog ->
                item(span = { GridItemSpan(3) }) {
                    ConversionProgressCard(progress = prog)
                }
            }

            // Helper hint + tonal Select All / Deselect All pill matching Stitch
            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tap tile to toggle • Hold to drag",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.setAllSelected(!allSelected) },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = if (allSelected) "Deselect All" else "Select All",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 3-column sticker grid with smooth drift-free drag-and-drop & auto-scroll
            itemsIndexed(
                items = sortedStickers,
                key = { _, item -> item.id }
            ) { index, item ->
                val isDragging = draggingStickerId == item.id
                val isDropTarget = hoverTargetStickerId == item.id && !isDragging
                val isSettling = settlingStickerId == item.id

                val tileScale by animateFloatAsState(
                    targetValue = when {
                        isDragging && motion.transitionsActive -> 1.06f
                        isDropTarget && motion.transitionsActive -> 0.93f
                        else -> 1f
                    },
                    animationSpec = if (motion.transitionsActive) {
                        spring(
                            dampingRatio = 0.72f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    } else {
                        tween(0)
                    },
                    label = "tile_drag_scale"
                )
                val settleScale = remember { Animatable(1f) }
                LaunchedEffect(isSettling, motion.transitionsActive) {
                    if (isSettling && motion.transitionsActive) {
                        settleScale.snapTo(1.05f)
                        settleScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.65f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        if (settlingStickerId == item.id) {
                            settlingStickerId = null
                        }
                    } else if (isSettling) {
                        settleScale.snapTo(1f)
                        settlingStickerId = null
                    }
                }

                // Reactive anchor for the dragged tile so graphicsLayer tracks every scroll/reorder frame immediately
                var reactiveSlotTopLeft by remember(item.id) { mutableStateOf<Offset?>(null) }

                DisposableEffect(item.id) {
                    onDispose { slotBounds.remove(item.id) }
                }

                StickerEditorTile(
                    item = item,
                    index = index,
                    isDragging = isDragging,
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = null,
                            placementSpec = if (isDragging || !motion.transitionsActive) {
                                null
                            } else {
                                spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            },
                            fadeOutSpec = null
                        )
                        .zIndex(if (isDragging) 10f else 0f)
                        .onGloballyPositioned { coords ->
                            val rect = coords.boundsInParent()
                            slotBounds[item.id] = rect
                            if (reactiveSlotTopLeft != rect.topLeft) {
                                reactiveSlotTopLeft = rect.topLeft
                            }
                        }
                        .graphicsLayer {
                            val s = if (isDragging) tileScale else tileScale * settleScale.value
                            scaleX = s
                            scaleY = s
                            if (isDragging) {
                                val currentTopLeft = reactiveSlotTopLeft ?: draggingInitialRect.topLeft
                                translationX = draggingInitialRect.left + dragTotalDelta.x - currentTopLeft.x
                                translationY = draggingInitialRect.top + dragTotalDelta.y - currentTopLeft.y
                            }
                        },
                    onToggleSelect = {
                        if (motion.hapticFeedback) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        viewModel.toggleSelect(item.id)
                    },
                    onRemove = { viewModel.removeSticker(item.id) },
                    onPreviewAnimated = {
                        activePreviewSticker = item
                        viewModel.openLivePreview(item)
                    }
                )
            }
        }
    }

    if (showWhatsAppSheet && pack != null) {
        val currentPack = pack!!
        ModalBottomSheet(onDismissRequest = { showWhatsAppSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (currentPack.isAddedToWhatsApp) "Update in WhatsApp" else "Add to WhatsApp",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Choose which WhatsApp app should receive \"${currentPack.name}\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("WhatsApp", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP_BUSINESS) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("WhatsApp Business", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    activePreviewSticker?.let { previewItem ->
        AlertDialog(
            onDismissRequest = {
                activePreviewSticker = null
                viewModel.closeLivePreview()
            },
            title = {
                Text("Animated Preview ${previewItem.emojis.firstOrNull().orEmpty()}")
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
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
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        activePreviewSticker = null
                        viewModel.closeLivePreview()
                    }
                ) {
                    Text("Close")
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
private fun EditorHeader(
    statusLabel: String,
    isReady: Boolean,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircleIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack
        )
        Text(
            text = "Pack Editor",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        StatusBadge(
            label = statusLabel,
            containerColor = if (isReady) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isReady) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun StickerEditorTile(
    item: StickerItem,
    index: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    onToggleSelect: () -> Unit,
    onRemove: () -> Unit,
    onPreviewAnimated: () -> Unit
) {
    val borderStroke = when {
        isDragging -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        !item.conversionError.isNullOrBlank() -> BorderStroke(2.dp, MaterialTheme.colorScheme.error)
        item.isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .alpha(if (item.isSelected) 1f else 0.5f)
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = borderStroke,
        shadowElevation = if (isDragging) 12.dp else 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                        if (item.isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                    )
                    .border(
                        width = if (item.isSelected) 0.dp else 1.dp,
                        color = if (item.isSelected) Color.Transparent else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item.isSelected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Top-right circular remove button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove sticker",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }

            // Bottom-left small emoji pill + error indicator
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.emojis.firstOrNull() ?: "😊",
                    style = MaterialTheme.typography.labelSmall
                )
                if (!item.conversionError.isNullOrBlank()) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = item.conversionError,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Bottom-right blue ▶ ANIM pill matching Stitch
            if (item.isAnimated) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onPreviewAnimated),
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Preview animation",
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "ANIM",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
