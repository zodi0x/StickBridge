package com.stickbridge.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stickbridge.app.data.local.SecureTokenStore
import com.stickbridge.app.data.local.SettingsDataStore
import com.stickbridge.app.data.remote.TelegramClient
import com.stickbridge.app.data.repository.DiagnosticsLogger
import com.stickbridge.app.data.repository.StickerRepository
import com.stickbridge.app.domain.model.AppSettings
import com.stickbridge.app.domain.model.AppThemeMode
import com.stickbridge.app.domain.model.LogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsStore: SettingsDataStore,
    private val tokenStore: SecureTokenStore,
    private val telegramClient: TelegramClient,
    private val repository: StickerRepository,
    private val logger: DiagnosticsLogger
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val logs: StateFlow<List<LogEntry>> = logger.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hasToken: StateFlow<Boolean> = tokenStore.hasToken

    private val _cacheBytes = MutableStateFlow(repository.getCacheSizeBytes())
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _tokenStatus = MutableStateFlow<String?>(null)
    val tokenStatus: StateFlow<String?> = _tokenStatus.asStateFlow()

    private val _isVerifying = MutableStateFlow(false)
    val isVerifying: StateFlow<Boolean> = _isVerifying.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setDynamicColors(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColors(enabled) }
    }

    fun setOledMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setOledMode(enabled) }
    }

    fun setIdleWaveMotion(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setIdleWaveMotion(enabled) }
    }

    fun setExpressiveTransitions(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setExpressiveTransitions(enabled) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHapticFeedback(enabled) }
    }

    fun setDefaultPublisher(publisher: String) {
        viewModelScope.launch { settingsStore.setDefaultPublisher(publisher) }
    }

    fun saveAndVerifyToken(token: String) {
        val cleaned = token.trim()
        if (cleaned.isBlank()) {
            _tokenStatus.value = "Token cannot be empty."
            return
        }
        viewModelScope.launch {
            _isVerifying.value = true
            _tokenStatus.value = "Verifying token with Telegram..."
            val result = telegramClient.verifyBotToken(cleaned)
            _isVerifying.value = false
            result.onSuccess { user ->
                tokenStore.saveToken(cleaned)
                val name = user.username?.let { "@$it" } ?: user.firstName
                _tokenStatus.value = "Connected as $name"
                logger.info("Settings", "Verified Telegram bot token for $name.")
            }.onFailure { err ->
                _tokenStatus.value = "Verification failed: ${err.message}"
                logger.error("Settings", "Bot token verification failed", err)
            }
        }
    }

    fun clearToken() {
        tokenStore.clearToken()
        _tokenStatus.value = "Bot token removed."
        logger.info("Settings", "Cleared Telegram bot token.")
    }

    fun clearCache() {
        repository.clearCache()
        _cacheBytes.value = repository.getCacheSizeBytes()
    }

    fun clearLogs() {
        viewModelScope.launch { logger.clear() }
    }

    class Factory(
        private val settingsStore: SettingsDataStore,
        private val tokenStore: SecureTokenStore,
        private val telegramClient: TelegramClient,
        private val repository: StickerRepository,
        private val logger: DiagnosticsLogger
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsStore, tokenStore, telegramClient, repository, logger) as T
    }
}
