package com.stickbridge.app

import android.app.Application
import com.stickbridge.app.data.local.SecureTokenStore
import com.stickbridge.app.data.local.SettingsDataStore
import com.stickbridge.app.data.local.StickBridgeDatabase
import com.stickbridge.app.data.remote.TelegramClient
import com.stickbridge.app.data.repository.DiagnosticsLogger
import com.stickbridge.app.data.repository.StickerRepository
import com.stickbridge.app.domain.model.AppSettings
import com.stickbridge.app.domain.model.AppThemeMode
import com.stickbridge.app.whatsapp.ContentsJsonManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class AppContainer(app: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database = StickBridgeDatabase.getInstance(app)
    val logger = DiagnosticsLogger(database.logDao())
    val settingsStore = SettingsDataStore(app)
    val settingsState: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = AppSettings(
                themeMode = AppThemeMode.DARK,
                dynamicColors = false,
                oledMode = false
            )
        )
    val tokenStore = SecureTokenStore(app)
    val telegramClient = TelegramClient(tokenStore)
    val contentsManager = ContentsJsonManager(app)
    val repository = StickerRepository(
        context = app,
        packDao = database.stickerPackDao(),
        telegramClient = telegramClient,
        tokenStore = tokenStore,
        contentsManager = contentsManager,
        logger = logger
    )
}

class StickBridgeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.logger.info("App", "StickBridge initialized.")
    }
}
