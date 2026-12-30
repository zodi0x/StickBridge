package com.stickbridge.app.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stickbridge.app.data.local.SecureTokenStore
import com.stickbridge.app.data.local.SettingsDataStore
import com.stickbridge.app.data.remote.TelegramClient
import com.stickbridge.app.data.repository.DiagnosticsLogger
import com.stickbridge.app.whatsapp.WhatsAppTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SetupUiState(
    val step: Int = 0, // 0 = Welcome, 1 = Bot API, 2 = Defaults
    val tokenInput: String = "",
    val isVerifying: Boolean = false,
    val tokenVerified: Boolean = false,
    val tokenStatus: String? = null,
    val selectedWhatsAppPackage: String = WhatsAppTarget.WHATSAPP.packageName,
    val publisherName: String = "StickBridge"
)

class SetupViewModel(
    private val settingsStore: SettingsDataStore,
    private val tokenStore: SecureTokenStore,
    private val telegramClient: TelegramClient,
    private val logger: DiagnosticsLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SetupUiState(tokenVerified = tokenStore.getToken().isNotBlank())
    )
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val current = settingsStore.settingsFlow.first()
            _uiState.value = _uiState.value.copy(
                selectedWhatsAppPackage = current.defaultWhatsAppPackage,
                publisherName = current.defaultPublisher
            )
        }
    }

    fun nextStep() {
        val next = (_uiState.value.step + 1).coerceAtMost(2)
        _uiState.value = _uiState.value.copy(step = next)
    }

    fun previousStep() {
        val prev = (_uiState.value.step - 1).coerceAtLeast(0)
        _uiState.value = _uiState.value.copy(step = prev)
    }

    fun updateToken(value: String) {
        _uiState.value = _uiState.value.copy(tokenInput = value, tokenStatus = null)
    }

    fun verifyToken() {
        val cleaned = _uiState.value.tokenInput.trim()
        if (cleaned.isBlank()) {
            _uiState.value = _uiState.value.copy(tokenStatus = "Paste a token from @BotFather first.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isVerifying = true, tokenStatus = "Verifying with Telegram...")
            val result = telegramClient.verifyBotToken(cleaned)
            result.onSuccess { user ->
                tokenStore.saveToken(cleaned)
                val handle = user.username?.let { "@$it" } ?: user.firstName
                logger.info("Setup", "Connected Telegram bot $handle during onboarding.")
                _uiState.value = _uiState.value.copy(
                    isVerifying = false,
                    tokenVerified = true,
                    tokenInput = "",
                    tokenStatus = "Verified as $handle"
                )
            }.onFailure { err ->
                logger.error("Setup", "Bot token verification failed", err)
                _uiState.value = _uiState.value.copy(
                    isVerifying = false,
                    tokenVerified = false,
                    tokenStatus = err.message ?: "Invalid bot token."
                )
            }
        }
    }

    fun selectWhatsAppTarget(target: WhatsAppTarget) {
        _uiState.value = _uiState.value.copy(selectedWhatsAppPackage = target.packageName)
    }

    fun updatePublisher(value: String) {
        _uiState.value = _uiState.value.copy(publisherName = value)
    }

    fun finish(onComplete: () -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            settingsStore.setDefaultWhatsAppPackage(state.selectedWhatsAppPackage)
            settingsStore.setDefaultPublisher(state.publisherName.ifBlank { "StickBridge" })
            settingsStore.setOnboardingCompleted(true)
            onComplete()
        }
    }

    fun skip(onComplete: () -> Unit) {
        viewModelScope.launch {
            settingsStore.setOnboardingCompleted(true)
            onComplete()
        }
    }

    class Factory(
        private val settingsStore: SettingsDataStore,
        private val tokenStore: SecureTokenStore,
        private val telegramClient: TelegramClient,
        private val logger: DiagnosticsLogger
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SetupViewModel(settingsStore, tokenStore, telegramClient, logger) as T
    }
}
