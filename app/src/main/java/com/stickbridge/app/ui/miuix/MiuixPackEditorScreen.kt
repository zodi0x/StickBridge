package com.stickbridge.app.ui.miuix

import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.stickbridge.app.ui.components.ConversionProgressCard
import com.stickbridge.app.ui.components.StickerPreview
import com.stickbridge.app.ui.editor.PackEditorViewModel
import com.stickbridge.app.whatsapp.WhatsAppAddResult
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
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
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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
                viewModel.showMessage("Added to WhatsApp!")
            }
            is WhatsAppAddResult.ValidationError -> {
                viewModel.markAddedToWhatsApp(WhatsAppHelper.isPackAddedAnywhere(context, packId))
                viewModel.logWhatsAppOutcome("WhatsApp", "Validation error for '$packId': ${parsed.message}", isError = true)
                whatsAppErrorMessage = parsed.message
            }
            is WhatsAppAddResult.Cancelled -> {
                viewModel.markAddedToWhatsApp(WhatsAppHelper.isPackAddedAnywhere(context, packId))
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
            val intent = WhatsAppHelper.createAddPackIntent(readyPack.identifier, readyPack.name, target)
            if (!WhatsAppHelper.canResolveAddPackIntent(context, intent)) {
                whatsAppErrorMessage = "${target.displayName} is not installed."
            } else {
                whatsAppLauncher.launch(intent)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val currentPack = pack ?: return@Scaffold
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.startConversion(context) },
                        enabled = progress?.isRunning != true &&
                            previewProgress?.isLoading != true &&
                            currentPack.selectedCount >= PackChunker.MIN_STICKERS_PER_PACK &&
                            !currentPack.needsChunking,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (currentPack.convertedCount > 0) "Re-convert" else "Convert")
                    }
                    Button(
                        onClick = { showWhatsAppSheet = true },
                        enabled = currentPack.isReadyForWhatsApp && progress?.isRunning != true,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (currentPack.isAddedToWhatsApp) "Update WA" else "Add to WA")
                    }
                }
            }
        }
    ) { innerPadding ->
        val currentPack = pack ?: return@Scaffold

        val loadingPreviews = previewProgress
        if (loadingPreviews != null && loadingPreviews.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp)
            ) {
                MiuixTopBar(title = "Pack Editor", onBack = onBack)
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MiuixCard {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                            Text("Loading sticker previews...", style = MaterialTheme.typography.titleMedium)
                            LinearProgressIndicator(
                                progress = { loadingPreviews.fraction },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                "${loadingPreviews.current} / ${loadingPreviews.total} loaded",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            return@Scaffold
        }

        val sortedStickers = remember(currentPack.stickers) { currentPack.stickers.sortedBy { it.position } }
        val allSelected = sortedStickers.isNotEmpty() && sortedStickers.all { it.isSelected }

        var draggingIndex by remember { mutableIntStateOf(-1) }
        var dragOffsetX by remember { mutableFloatStateOf(0f) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        val cellThresholdPx = with(LocalDensity.current) { 104.dp.toPx() }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(3) }) {
                MiuixTopBar(
                    title = "Pack Editor",
                    onBack = {
                        viewModel.persistMetadata()
                        onBack()
                    }
                )
            }

            item(span = { GridItemSpan(3) }) {
                MiuixCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = currentPack.name,
                                onValueChange = viewModel::updateName,
                                label = { Text("Pack Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = currentPack.publisher,
                                onValueChange = viewModel::updatePublisher,
                                label = { Text("Publisher") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "${if (currentPack.isAnimated) "Animated" else "Static"}  •  ${currentPack.selectedCount}/30 selected  •  ${currentPack.convertedCount} converted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (currentPack.needsChunking) {
                val partCount = ceil(currentPack.selectedCount.toDouble() / PackChunker.MAX_STICKERS_PER_PACK).toInt()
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
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CallSplit, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Auto-Split into $partCount Packs (max 30)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Split", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            progress?.let { prog ->
                item(span = { GridItemSpan(3) }) {
                    ConversionProgressCard(progress = prog)
                }
            }

            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tap to toggle • Hold to reorder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { viewModel.setAllSelected(!allSelected) }) {
                        Text(if (allSelected) "Deselect All" else "Select All", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            itemsIndexed(items = sortedStickers, key = { _, item -> item.id }) { index, item ->
                val isDragging = draggingIndex == index
                val border = when {
                    isDragging -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    !item.conversionError.isNullOrBlank() -> BorderStroke(2.dp, MaterialTheme.colorScheme.error)
                    item.isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    else -> null
                }
                Surface(
                    modifier = Modifier
                        .zIndex(if (isDragging) 10f else 0f)
                        .offset {
                            if (isDragging) IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) else IntOffset.Zero
                        }
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .alpha(if (item.isSelected) 1f else 0.48f)
                        .pointerInput(item.id, sortedStickers.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { draggingIndex = index; dragOffsetX = 0f; dragOffsetY = 0f },
                                onDragEnd = { draggingIndex = -1; dragOffsetX = 0f; dragOffsetY = 0f },
                                onDragCancel = { draggingIndex = -1; dragOffsetX = 0f; dragOffsetY = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                    dragOffsetY += dragAmount.y
                                    val colShift = (dragOffsetX / cellThresholdPx).roundToInt()
                                    val rowShift = (dragOffsetY / cellThresholdPx).roundToInt()
                                    val target = (draggingIndex + colShift + rowShift * 3).coerceIn(0, sortedStickers.lastIndex)
                                    if (target != draggingIndex && draggingIndex >= 0) {
                                        viewModel.moveSticker(draggingIndex, target)
                                        draggingIndex = target
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                    }
                                }
                            )
                        }
                        .clickable { viewModel.toggleSelect(item.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = border
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        StickerPreview(
                            item = item,
                            contentDescription = "Sticker ${index + 1}",
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(if (item.isSelected) 0.dp else 1.dp, if (item.isSelected) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.isSelected) {
                                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f))
                                .clickable { viewModel.removeSticker(item.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        }
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(item.emojis.firstOrNull() ?: "😊", style = MaterialTheme.typography.labelSmall)
                            if (!item.conversionError.isNullOrBlank()) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                            }
                        }
                        if (item.isAnimated) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        activePreviewSticker = item
                                        viewModel.openLivePreview(item)
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(11.dp))
                                    Text("ANIM", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWhatsAppSheet && pack != null) {
        val currentPack = pack!!
        ModalBottomSheet(onDismissRequest = { showWhatsAppSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (currentPack.isAddedToWhatsApp) "Update in WhatsApp" else "Add to WhatsApp", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP) }, shape = RoundedCornerShape(999.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("WhatsApp")
                }
                OutlinedButton(onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP_BUSINESS) }, shape = RoundedCornerShape(999.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("WhatsApp Business")
                }
            }
        }
    }

    activePreviewSticker?.let { previewItem ->
        AlertDialog(
            onDismissRequest = { activePreviewSticker = null; viewModel.closeLivePreview() },
            title = { Text("Animated Preview ${previewItem.emojis.firstOrNull().orEmpty()}") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow),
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
                                        setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> StickerPreview(item = previewItem, contentDescription = "Preview", modifier = Modifier.fillMaxSize().padding(12.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activePreviewSticker = null; viewModel.closeLivePreview() }) { Text("Close") }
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
