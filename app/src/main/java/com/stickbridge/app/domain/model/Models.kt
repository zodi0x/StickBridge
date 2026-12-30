package com.stickbridge.app.domain.model

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class StickerFormat {
    STATIC,
    TGS,
    WEBM
}

enum class LogLevel {
    INFO,
    WARN,
    ERROR
}

data class StickerItem(
    val id: String,
    val packIdentifier: String,
    val telegramFileId: String,
    val format: StickerFormat,
    val emojis: List<String>,
    val position: Int,
    val isSelected: Boolean = true,
    val isTrayIcon: Boolean = false,
    val thumbnailFileId: String? = null,
    val thumbnailFilePath: String? = null,
    val sourceFilePath: String? = null,
    val convertedFileName: String? = null,
    val convertedFilePath: String? = null,
    val fileSizeBytes: Long = 0L,
    val conversionError: String? = null
) {
    val isAnimated: Boolean
        get() = format == StickerFormat.TGS || format == StickerFormat.WEBM

    val isConverted: Boolean
        get() = !convertedFilePath.isNullOrBlank()
}

data class StickerPack(
    val identifier: String,
    val name: String,
    val publisher: String,
    val telegramShortName: String? = null,
    val isAnimated: Boolean = false,
    val trayImageFile: String? = null,
    val trayStickerId: String? = null,
    val imageDataVersion: Int = 1,
    val isAddedToWhatsApp: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val stickers: List<StickerItem> = emptyList()
) {
    val selectedStickers: List<StickerItem>
        get() = stickers.filter { it.isSelected }.sortedBy { it.position }

    val selectedCount: Int
        get() = stickers.count { it.isSelected }

    val convertedCount: Int
        get() = stickers.count { it.isSelected && it.isConverted }

    val needsChunking: Boolean
        get() = selectedCount > PackChunker.MAX_STICKERS_PER_PACK

    val isReadyForWhatsApp: Boolean
        get() = selectedCount in PackChunker.MIN_STICKERS_PER_PACK..PackChunker.MAX_STICKERS_PER_PACK &&
            selectedStickers.all { it.isConverted } &&
            !trayImageFile.isNullOrBlank()
}

data class ConversionProgress(
    val packIdentifier: String,
    val current: Int,
    val total: Int,
    val currentStickerLabel: String = "",
    val isRunning: Boolean = false,
    val isDone: Boolean = false,
    val failedCount: Int = 0,
    val lastError: String? = null
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (current.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

data class LogEntry(
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val level: LogLevel,
    val tag: String,
    val message: String
)

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColors: Boolean = true,
    val oledMode: Boolean = false,
    val idleWaveMotion: Boolean = true,
    val expressiveTransitions: Boolean = true,
    val hapticFeedback: Boolean = true,
    val defaultPublisher: String = "StickBridge",
    val defaultWhatsAppPackage: String = "com.whatsapp",
    val hasCompletedOnboarding: Boolean = false
)

data class PreviewLoadProgress(
    val packIdentifier: String,
    val current: Int = 0,
    val total: Int = 0,
    val isLoading: Boolean = false
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (current.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}
