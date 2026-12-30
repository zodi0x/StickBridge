package com.stickbridge.app.ui.editor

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.stickbridge.app.ui.components.PackTypeBadge
import com.stickbridge.app.ui.components.ShimmerBox
import com.stickbridge.app.ui.components.StatusBadge
import com.stickbridge.app.ui.components.StickerPreview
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
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = pack?.name ?: "Pack Editor",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.persistMetadata() },
                        enabled = pack != null
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save pack")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val currentPack = pack ?: return@Scaffold
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.startConversion(context) },
                        enabled = progress?.isRunning != true &&
                            previewProgress?.isLoading != true &&
                            currentPack.selectedCount >= PackChunker.MIN_STICKERS_PER_PACK &&
                            !currentPack.needsChunking,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (currentPack.convertedCount > 0) "Re-convert" else "Convert")
                    }
                    Button(
                        onClick = { showWhatsAppSheet = true },
                        enabled = currentPack.isReadyForWhatsApp && progress?.isRunning != true,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (currentPack.isAddedToWhatsApp) "Update WA" else "Add to WA")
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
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
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Pack metadata form
            item(span = { GridItemSpan(3) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPack.name,
                        onValueChange = viewModel::updateName,
                        label = { Text("Pack Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = currentPack.publisher,
                        onValueChange = viewModel::updatePublisher,
                        label = { Text("Publisher") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PackTypeBadge(isAnimated = currentPack.isAnimated)
                        StatusBadge(
                            label = "${currentPack.selectedCount}/30 selected",
                            isAccent = currentPack.selectedCount in 3..30
                        )
                        if (currentPack.convertedCount > 0) {
                            StatusBadge(label = "${currentPack.convertedCount} converted")
                        }
                    }
                }
            }

            // Auto-chunking banner when >30 stickers
            if (currentPack.needsChunking) {
                val partCount = ceil(
                    currentPack.selectedCount.toDouble() / PackChunker.MAX_STICKERS_PER_PACK
                ).toInt()
                item(span = { GridItemSpan(3) }) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ContentCut, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "WhatsApp allows max 30 stickers per pack",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Split this pack into $partCount compliant packs named \"${currentPack.name} (1/$partCount)\", \"${currentPack.name} (2/$partCount)\"...",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = {
                                    viewModel.splitPackIntoChunks { info ->
                                        Toast.makeText(context, info, Toast.LENGTH_LONG).show()
                                        onSplitComplete()
                                    }
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Auto-Split into $partCount Packs")
                            }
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

            // Helper hint + Select All / Deselect All button
            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tap to toggle • Long-press to reorder",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.setAllSelected(!allSelected) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (allSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (allSelected) "Deselect All" else "Select All",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Sticker grid with drag-and-drop reorder
            itemsIndexed(
                items = sortedStickers,
                key = { _, item -> item.id }
            ) { index, item ->
                val isDragging = draggingIndex == index
                StickerEditorTile(
                    item = item,
                    index = index,
                    isDragging = isDragging,
                    modifier = Modifier
                        .zIndex(if (isDragging) 10f else 0f)
                        .offset {
                            if (isDragging) {
                                IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt())
                            } else {
                                IntOffset.Zero
                            }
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("WhatsApp")
                }
                OutlinedButton(
                    onClick = { launchWhatsApp(WhatsAppTarget.WHATSAPP_BUSINESS) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("WhatsApp Business")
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
        item.isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        else -> null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .alpha(if (item.isSelected) 1f else 0.55f)
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = borderStroke,
        shadowElevation = if (isDragging) 8.dp else 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            StickerPreview(
                item = item,
                contentDescription = "Sticker ${index + 1}",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            )

            // Top-left selection badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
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

            // Top-right remove button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove sticker",
                    modifier = Modifier.size(14.dp)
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
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = item.emojis.firstOrNull() ?: "😊",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                if (!item.conversionError.isNullOrBlank()) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = item.conversionError,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Tappable live animation preview pill on unconverted animated stickers
            if (item.isAnimated && !item.isConverted) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clickable(onClick = onPreviewAnimated),
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Preview animation",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "ANIM",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
