package com.stickbridge.app.ui.editor

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stickbridge.app.converter.ConversionWorker
import com.stickbridge.app.data.repository.StickerRepository
import com.stickbridge.app.domain.model.ConversionProgress
import com.stickbridge.app.domain.model.PreviewLoadProgress
import com.stickbridge.app.domain.model.StickerItem
import com.stickbridge.app.domain.model.StickerPack
import com.stickbridge.app.whatsapp.StickerContentProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

class PackEditorViewModel(
    private val packIdentifier: String,
    private val repository: StickerRepository
) : ViewModel() {

    private val _pack = MutableStateFlow<StickerPack?>(null)
    val pack: StateFlow<StickerPack?> = _pack.asStateFlow()

    private val _progress = MutableStateFlow<ConversionProgress?>(null)
    val progress: StateFlow<ConversionProgress?> = _progress.asStateFlow()

    private val _previewProgress = MutableStateFlow<PreviewLoadProgress?>(null)
    val previewProgress: StateFlow<PreviewLoadProgress?> = _previewProgress.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _previewModalFile = MutableStateFlow<File?>(null)
    val previewModalFile: StateFlow<File?> = _previewModalFile.asStateFlow()

    private val _previewModalLoading = MutableStateFlow(false)
    val previewModalLoading: StateFlow<Boolean> = _previewModalLoading.asStateFlow()

    @Volatile
    private var isDraggingReorder: Boolean = false

    init {
        viewModelScope.launch {
            repository.observePack(packIdentifier).collectLatest { updated ->
                if (!isDraggingReorder) {
                    _pack.value = updated
                }
            }
        }
        viewModelScope.launch {
            repository.conversionProgress.collectLatest { map ->
                _progress.value = map[packIdentifier]
            }
        }
        viewModelScope.launch {
            repository.previewProgress.collectLatest { map ->
                _previewProgress.value = map[packIdentifier]
            }
        }
        // Download Telegram preview thumbnails (and .tgs files for live Lottie previews)
        // using targeted DB updates so user selections are never overwritten.
        viewModelScope.launch {
            repository.ensureThumbnailsDownloaded(packIdentifier)
        }
    }

    fun refreshWhatsAppStatus() {
        viewModelScope.launch {
            repository.refreshWhatsAppStatus(packIdentifier)
        }
    }

    fun updateName(name: String) {
        val current = _pack.value ?: return
        _pack.value = current.copy(name = name)
    }

    fun updatePublisher(publisher: String) {
        val current = _pack.value ?: return
        _pack.value = current.copy(publisher = publisher)
    }

    fun persistMetadata() {
        val current = _pack.value ?: return
        viewModelScope.launch {
            repository.savePack(current)
            _message.value = "Pack details saved."
        }
    }

    fun toggleSelect(stickerId: String) {
        val current = _pack.value ?: return
        val updatedStickers = current.stickers.map { item ->
            if (item.id == stickerId) item.copy(isSelected = !item.isSelected) else item
        }
        val updated = current.copy(stickers = updatedStickers)
        _pack.value = updated
        viewModelScope.launch { repository.savePack(updated) }
    }

    fun setAllSelected(selected: Boolean) {
        val current = _pack.value ?: return
        val updatedStickers = current.stickers.map { it.copy(isSelected = selected) }
        val updated = current.copy(stickers = updatedStickers)
        _pack.value = updated
        viewModelScope.launch { repository.savePack(updated) }
    }

    fun openLivePreview(item: StickerItem) {
        _previewModalFile.value = null
        _previewModalLoading.value = true
        viewModelScope.launch {
            val result = repository.downloadSourceForPreview(item)
            _previewModalLoading.value = false
            result.onSuccess { file ->
                _previewModalFile.value = file
            }.onFailure { err ->
                _message.value = "Could not load animated preview: ${err.message}"
            }
        }
    }

    fun closeLivePreview() {
        _previewModalFile.value = null
        _previewModalLoading.value = false
    }

    fun removeSticker(stickerId: String) {
        val current = _pack.value ?: return
        val remaining = current.stickers
            .filterNot { it.id == stickerId }
            .mapIndexed { idx, item -> item.copy(position = idx) }
        val updated = current.copy(stickers = remaining)
        _pack.value = updated
        viewModelScope.launch { repository.savePack(updated) }
    }

    fun beginDragReorder() {
        isDraggingReorder = true
    }

    fun moveSticker(fromIndex: Int, toIndex: Int) {
        val current = _pack.value ?: return
        val list = current.stickers.sortedBy { it.position }.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        val reindexed = list.mapIndexed { idx, item -> item.copy(position = idx) }
        _pack.value = current.copy(stickers = reindexed)
    }

    fun finishDragReorder() {
        isDraggingReorder = false
        val current = _pack.value ?: return
        viewModelScope.launch { repository.savePack(current) }
    }

    fun splitPackIntoChunks(onSplitDone: (String) -> Unit) {
        val current = _pack.value ?: return
        viewModelScope.launch {
            val chunks = repository.splitPack(current)
            if (chunks.size > 1) {
                onSplitDone("Split into ${chunks.size} packs: ${chunks.first().name} ... ${chunks.last().name}")
            }
        }
    }

    fun startConversion(context: Context) {
        val current = _pack.value ?: return
        viewModelScope.launch {
            repository.savePack(current)
            ConversionWorker.enqueue(context, current.identifier)
        }
    }

    fun prepareForWhatsApp(context: Context, onReady: (StickerPack) -> Unit) {
        val current = _pack.value ?: return
        viewModelScope.launch {
            repository.savePack(current)
            StickerContentProvider.notifyPackChanged(context, current.identifier)
            onReady(current)
        }
    }

    fun markAddedToWhatsApp(added: Boolean) {
        viewModelScope.launch {
            repository.markAddedToWhatsApp(packIdentifier, added)
        }
    }

    fun logWhatsAppOutcome(tag: String, message: String, isError: Boolean = false) {
        if (isError) {
            repository.logger.error(tag, message)
        } else {
            repository.logger.info(tag, message)
        }
    }

    fun showMessage(msg: String) {
        _message.value = msg
    }

    fun clearMessage() {
        _message.value = null
    }

    class Factory(
        private val packIdentifier: String,
        private val repository: StickerRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PackEditorViewModel(packIdentifier, repository) as T
    }
}
