package com.stickbridge.app.ui.editor

import android.widget.Toast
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.stickbridge.app.domain.model.PackChunker
import com.stickbridge.app.domain.model.StickerItem
import com.stickbridge.app.ui.components.ConversionProgressCard
import com.stickbridge.app.ui.components.PackTypeBadge
import com.stickbridge.app.ui.components.ShimmerBox
import com.stickbridge.app.ui.components.StatusBadge
import com.stickbridge.app.whatsapp.WhatsAppHelper
import com.stickbridge.app.whatsapp.WhatsAppTarget
import java.io.File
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
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showWhatsAppSheet by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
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
                        Icon(Icons.Rounded.Send, null, modifier = Modifier.size(18.dp))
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

        val sortedStickers = remember(currentPack.stickers) {
            currentPack.stickers.sortedBy { it.position }
        }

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

            // Helper hint
            item(span = { GridItemSpan(3) }) {
                Text(
                    text = "Tap to select/deselect • Long-press & drag to reorder • Star sets 96×96 tray icon",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )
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
                    isTray = item.id == currentPack.trayStickerId || item.isTrayIcon,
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
                    onSetTray = { viewModel.setTrayIcon(item.id) },
                    onRemove = { viewModel.removeSticker(item.id) }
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
                    onClick = {
                        showWhatsAppSheet = false
                        WhatsAppHelper.launchAddPack(
                            context,
                            currentPack.identifier,
                            currentPack.name,
                            WhatsAppTarget.WHATSAPP
                        ).onSuccess {
                            viewModel.markAddedToWhatsApp()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("WhatsApp")
                }
                OutlinedButton(
                    onClick = {
                        showWhatsAppSheet = false
                        WhatsAppHelper.launchAddPack(
                            context,
                            currentPack.identifier,
                            currentPack.name,
                            WhatsAppTarget.WHATSAPP_BUSINESS
                        ).onSuccess {
                            viewModel.markAddedToWhatsApp()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("WhatsApp Business")
                }
            }
        }
    }
}

@Composable
private fun StickerEditorTile(
    item: StickerItem,
    index: Int,
    isTray: Boolean,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    onToggleSelect: () -> Unit,
    onSetTray: () -> Unit,
    onRemove: () -> Unit
) {
    val borderStroke = when {
        isDragging -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        !item.conversionError.isNullOrBlank() -> BorderStroke(2.dp, MaterialTheme.colorScheme.error)
        isTray -> BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary)
        item.isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        else -> null
    }

    val previewFile = remember(item.convertedFilePath, item.sourceFilePath) {
        item.convertedFilePath?.let(::File)?.takeIf(File::exists)
            ?: item.sourceFilePath?.let(::File)?.takeIf(File::exists)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .alpha(if (item.isSelected) 1f else 0.45f)
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = borderStroke,
        shadowElevation = if (isDragging) 8.dp else 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (previewFile != null) {
                AsyncImage(
                    model = previewFile,
                    contentDescription = "Sticker ${index + 1}",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(
                    text = item.emojis.firstOrNull() ?: "🙂",
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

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

            // Bottom-left emoji + error indicator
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

            // Bottom-right tray icon star
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .clickable(onClick = onSetTray),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTray) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "Set as tray icon",
                    tint = if (isTray) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
