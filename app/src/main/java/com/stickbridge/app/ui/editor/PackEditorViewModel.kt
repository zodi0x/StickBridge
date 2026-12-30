package com.stickbridge.app.ui.editor

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stickbridge.app.converter.ConversionWorker
import com.stickbridge.app.data.repository.StickerRepository
import com.stickbridge.app.domain.model.ConversionProgress
import com.stickbridge.app.domain.model.StickerPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PackEditorViewModel(
    private val packIdentifier: String,
    private val repository: StickerRepository
) : ViewModel() {

    private val _pack = MutableStateFlow<StickerPack?>(null)
    val pack: StateFlow<StickerPack?> = _pack.asStateFlow()

    private val _progress = MutableStateFlow<ConversionProgress?>(null)
    val progress: StateFlow<ConversionProgress?> = _progress.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observePack(packIdentifier).collectLatest { updated ->
                _pack.value = updated
            }
        }
        viewModelScope.launch {
            repository.conversionProgress.collectLatest { map ->
                _progress.value = map[packIdentifier]
            }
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

    fun setTrayIcon(stickerId: String) {
        val current = _pack.value ?: return
        val updatedStickers = current.stickers.map { item ->
            item.copy(isTrayIcon = item.id == stickerId)
        }
        val updated = current.copy(trayStickerId = stickerId, stickers = updatedStickers)
        _pack.value = updated
        viewModelScope.launch {
            repository.savePack(updated, bumpVersion = true)
            _message.value = "Tray icon updated. Re-convert to refresh the 96x96 icon."
        }
    }

    fun removeSticker(stickerId: String) {
        val current = _pack.value ?: return
        val remaining = current.stickers
            .filterNot { it.id == stickerId }
            .mapIndexed { idx, item -> item.copy(position = idx) }
        val newTrayId = current.trayStickerId?.takeIf { id -> remaining.any { it.id == id } }
            ?: remaining.firstOrNull()?.id
        val updated = current.copy(
            trayStickerId = newTrayId,
            stickers = remaining.map { it.copy(isTrayIcon = it.id == newTrayId) }
        )
        _pack.value = updated
        viewModelScope.launch { repository.savePack(updated) }
    }

    fun moveSticker(fromIndex: Int, toIndex: Int) {
        val current = _pack.value ?: return
        val list = current.stickers.sortedBy { it.position }.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        val reindexed = list.mapIndexed { idx, item -> item.copy(position = idx) }
        val updated = current.copy(stickers = reindexed)
        _pack.value = updated
        viewModelScope.launch { repository.savePack(updated) }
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

    fun markAddedToWhatsApp() {
        viewModelScope.launch {
            repository.markAddedToWhatsApp(packIdentifier, true)
        }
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
