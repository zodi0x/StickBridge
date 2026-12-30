package com.stickbridge.app

import android.app.Application
import com.stickbridge.app.data.local.SecureTokenStore
import com.stickbridge.app.data.local.SettingsDataStore
import com.stickbridge.app.data.local.StickBridgeDatabase
import com.stickbridge.app.data.remote.TelegramClient
import com.stickbridge.app.data.repository.DiagnosticsLogger
import com.stickbridge.app.data.repository.StickerRepository
import com.stickbridge.app.whatsapp.ContentsJsonManager

class AppContainer(app: Application) {
    val database = StickBridgeDatabase.getInstance(app)
    val logger = DiagnosticsLogger(database.logDao())
    val settingsStore = SettingsDataStore(app)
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
