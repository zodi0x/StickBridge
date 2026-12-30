package com.stickbridge.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stickbridge.app.data.repository.StickerRepository
import com.stickbridge.app.domain.model.ConversionProgress
import com.stickbridge.app.domain.model.StickerPack
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: StickerRepository
) : ViewModel() {

    val packs: StateFlow<List<StickerPack>> = repository.allPacksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conversionProgress: StateFlow<Map<String, ConversionProgress>> = repository.conversionProgress

    fun deletePack(identifier: String) {
        viewModelScope.launch {
            repository.deletePack(identifier)
        }
    }

    fun refreshWhatsAppStatus() {
        viewModelScope.launch {
            repository.refreshWhatsAppStatus()
        }
    }

    fun markAddedToWhatsApp(identifier: String, added: Boolean) {
        viewModelScope.launch {
            repository.markAddedToWhatsApp(identifier, added)
        }
    }

    fun prepareForWhatsApp(onReady: () -> Unit) {
        viewModelScope.launch {
            repository.syncContentsJson()
            onReady()
        }
    }

    fun logWhatsAppOutcome(tag: String, message: String, isError: Boolean = false) {
        if (isError) {
            repository.logger.error(tag, message)
        } else {
            repository.logger.info(tag, message)
        }
    }

    class Factory(private val repository: StickerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(repository) as T
    }
}
