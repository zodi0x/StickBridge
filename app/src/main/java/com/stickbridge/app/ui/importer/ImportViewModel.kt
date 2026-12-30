package com.stickbridge.app.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stickbridge.app.data.local.SecureTokenStore
import com.stickbridge.app.data.local.SettingsDataStore
import com.stickbridge.app.data.repository.StickerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImportUiState(
    val selectedTab: Int = 0, // 0 = Direct Link, 1 = Bot Inbox
    val linkInput: String = "",
    val tokenInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class ImportViewModel(
    private val repository: StickerRepository,
    private val tokenStore: SecureTokenStore,
    private val settingsStore: SettingsDataStore,
    initialLink: String = ""
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState(linkInput = initialLink))
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    val hasToken: StateFlow<Boolean> = tokenStore.hasToken
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), tokenStore.getToken().isNotBlank())

    fun selectTab(index: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = index, errorMessage = null, infoMessage = null)
    }

    fun updateLink(value: String) {
        _uiState.value = _uiState.value.copy(linkInput = value, errorMessage = null)
    }

    fun updateTokenInput(value: String) {
        _uiState.value = _uiState.value.copy(tokenInput = value, errorMessage = null)
    }

    fun saveTokenInline() {
        val cleaned = _uiState.value.tokenInput.trim()
        if (cleaned.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Please enter a valid @BotFather token.")
            return
        }
        tokenStore.saveToken(cleaned)
        _uiState.value = _uiState.value.copy(
            tokenInput = "",
            infoMessage = "Bot token saved securely.",
            errorMessage = null
        )
    }

    fun importFromLink(onSuccess: (String) -> Unit) {
        val raw = _uiState.value.linkInput.trim()
        if (raw.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Paste a t.me/addstickers/<name> link first.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            val publisher = settingsStore.settingsFlow.first().defaultPublisher
            val result = repository.importFromTelegramLink(raw, publisher)
            _uiState.value = _uiState.value.copy(isLoading = false)
            result.onSuccess { pack ->
                viewModelScope.launch { repository.ensureThumbnailsDownloaded(pack.identifier) }
                onSuccess(pack.identifier)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    errorMessage = err.message ?: "Failed to fetch sticker pack."
                )
            }
        }
    }

    fun fetchBotInbox(onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            val publisher = settingsStore.settingsFlow.first().defaultPublisher
            val result = repository.fetchBotInboxStickers(publisher)
            _uiState.value = _uiState.value.copy(isLoading = false)
            result.onSuccess { pack ->
                viewModelScope.launch { repository.ensureThumbnailsDownloaded(pack.identifier) }
                onSuccess(pack.identifier)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    errorMessage = err.message ?: "Could not fetch updates from your bot."
                )
            }
        }
    }

    fun createSamplePack(onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val publisher = settingsStore.settingsFlow.first().defaultPublisher
            val pack = repository.createDemoPack(publisher)
            _uiState.value = _uiState.value.copy(isLoading = false)
            onSuccess(pack.identifier)
        }
    }

    class Factory(
        private val repository: StickerRepository,
        private val tokenStore: SecureTokenStore,
        private val settingsStore: SettingsDataStore,
        private val initialLink: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ImportViewModel(repository, tokenStore, settingsStore, initialLink) as T
    }
}
