package com.stickbridge.app.data.repository

import android.content.Context
import android.graphics.Color
import com.stickbridge.app.converter.StickerConverter
import com.stickbridge.app.data.local.SecureTokenStore
import com.stickbridge.app.data.local.StickerPackDao
import com.stickbridge.app.data.local.toEntity
import com.stickbridge.app.data.remote.TelegramClient
import com.stickbridge.app.data.remote.TelegramSticker
import com.stickbridge.app.domain.model.ConversionProgress
import com.stickbridge.app.domain.model.PackChunker
import com.stickbridge.app.domain.model.StickerFormat
import com.stickbridge.app.domain.model.StickerItem
import com.stickbridge.app.domain.model.StickerPack
import com.stickbridge.app.whatsapp.ContentsJsonManager
import com.stickbridge.app.whatsapp.StickerContentProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class StickerRepository(
    private val context: Context,
    private val packDao: StickerPackDao,
    private val telegramClient: TelegramClient,
    private val tokenStore: SecureTokenStore,
    private val contentsManager: ContentsJsonManager,
    private val logger: DiagnosticsLogger
) {

    private val _conversionProgress = MutableStateFlow<Map<String, ConversionProgress>>(emptyMap())
    val conversionProgress: StateFlow<Map<String, ConversionProgress>> = _conversionProgress.asStateFlow()

    val allPacksFlow: Flow<List<StickerPack>> = packDao.observeAllPacks().map { list ->
        list.map { it.toDomain() }
    }

    fun observePack(identifier: String): Flow<StickerPack?> =
        packDao.observePack(identifier).map { it?.toDomain() }

    suspend fun getPack(identifier: String): StickerPack? =
        withContext(Dispatchers.IO) { packDao.getPack(identifier)?.toDomain() }

    /**
     * Fetches a Telegram sticker set by link or short name, persists it locally in Room,
     * and returns the saved pack identifier so the UI can navigate to the Pack Editor.
     */
    suspend fun importFromTelegramLink(
        input: String,
        defaultPublisher: String
    ): Result<StickerPack> = withContext(Dispatchers.IO) {
        val shortName = TelegramClient.extractPackName(input)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Please paste a valid t.me/addstickers/<name> link or pack name.")
            )

        logger.info("Import", "Fetching Telegram sticker set '$shortName'...")
        val setResult = telegramClient.fetchStickerSet(shortName)
        if (setResult.isFailure) {
            val err = setResult.exceptionOrNull()
            logger.error("Import", "Failed to fetch '$shortName'", err)
            return@withContext Result.failure(err ?: IllegalStateException("Unknown Telegram error"))
        }

        val stickerSet = setResult.getOrThrow()
        val identifier = PackChunker.sanitizeIdentifier(stickerSet.name)
        val now = System.currentTimeMillis()
        val stickers = stickerSet.stickers.mapIndexed { idx, tgSticker ->
            val format = resolveFormat(tgSticker)
            val emojis = tgSticker.emoji?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: listOf("😊")
            StickerItem(
                id = "${identifier}_${idx + 1}",
                packIdentifier = identifier,
                telegramFileId = tgSticker.fileId,
                format = format,
                emojis = emojis,
                position = idx,
                isSelected = true,
                isTrayIcon = idx == 0
            )
        }

        val pack = StickerPack(
            identifier = identifier,
            name = stickerSet.title.ifBlank { stickerSet.name },
            publisher = defaultPublisher.ifBlank { "StickBridge" },
            telegramShortName = stickerSet.name,
            isAnimated = stickerSet.isAnimated || stickerSet.isVideo || stickers.any { it.isAnimated },
            trayStickerId = stickers.firstOrNull()?.id,
            imageDataVersion = 1,
            createdAt = now,
            updatedAt = now,
            stickers = stickers
        )

        packDao.replacePackWithStickers(pack.toEntity(), stickers.map { it.toEntity() })
        logger.info("Import", "Imported '${pack.name}' (${stickers.size} stickers).")
        Result.success(pack)
    }

    /**
     * Fetches individual stickers forwarded by the user to their own BotFather bot via getUpdates
     * and adds them into a dedicated "Bot Inbox" pack (creating it if needed).
     */
    suspend fun fetchBotInboxStickers(defaultPublisher: String): Result<StickerPack> =
        withContext(Dispatchers.IO) {
            logger.info("BotInbox", "Checking bot updates for forwarded stickers...")
            val updatesResult = telegramClient.fetchForwardedStickers()
            if (updatesResult.isFailure) {
                val err = updatesResult.exceptionOrNull()
                logger.error("BotInbox", "Failed to read bot updates", err)
                return@withContext Result.failure(err ?: IllegalStateException("Failed to read bot updates"))
            }

            val (incoming, nextOffset) = updatesResult.getOrThrow()
            if (incoming.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No new stickers found. Forward stickers to your bot on Telegram first.")
                )
            }

            tokenStore.saveLastUpdateOffset(nextOffset)
            val inboxId = "bot_inbox"
            val existing = packDao.getPack(inboxId)?.toDomain()
            val existingStickers = existing?.stickers.orEmpty().toMutableList()
            val existingFileIds = existingStickers.map { it.telegramFileId }.toSet()

            var added = 0
            for (tgSticker in incoming) {
                if (tgSticker.fileId in existingFileIds) continue
                val pos = existingStickers.size
                existingStickers.add(
                    StickerItem(
                        id = "${inboxId}_${System.currentTimeMillis()}_$pos",
                        packIdentifier = inboxId,
                        telegramFileId = tgSticker.fileId,
                        format = resolveFormat(tgSticker),
                        emojis = tgSticker.emoji?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: listOf("😊"),
                        position = pos,
                        isSelected = true,
                        isTrayIcon = pos == 0 && existingStickers.none { it.isTrayIcon }
                    )
                )
                added++
            }

            val now = System.currentTimeMillis()
            val pack = (existing ?: StickerPack(
                identifier = inboxId,
                name = "Bot Inbox",
                publisher = defaultPublisher.ifBlank { "StickBridge" },
                createdAt = now
            )).copy(
                isAnimated = existingStickers.any { it.isAnimated },
                trayStickerId = existingStickers.firstOrNull { it.isTrayIcon }?.id
                    ?: existingStickers.firstOrNull()?.id,
                updatedAt = now,
                stickers = existingStickers
            )

            packDao.replacePackWithStickers(pack.toEntity(), existingStickers.map { it.toEntity() })
            logger.info("BotInbox", "Added $added new sticker(s) to Bot Inbox.")
            Result.success(pack)
        }

    /**
     * Creates a built-in demo pack with local sample stickers so users can explore the
     * editor, drag-to-reorder, tray selection, auto-chunking, and WhatsApp export immediately.
     */
    suspend fun createDemoPack(defaultPublisher: String): StickerPack = withContext(Dispatchers.IO) {
        val identifier = "demo_pack_${System.currentTimeMillis() % 10000}"
        val rawDir = File(context.filesDir, "downloads/$identifier").apply { mkdirs() }
        val samples = listOf(
            "😀" to Color.parseColor("#0E7C6B"),
            "🚀" to Color.parseColor("#2563EB"),
            "🔥" to Color.parseColor("#EA580C"),
            "✨" to Color.parseColor("#7C3AED"),
            "💚" to Color.parseColor("#16A34A"),
            "😎" to Color.parseColor("#0F172A")
        )
        val stickers = samples.mapIndexed { idx, (emoji, color) ->
            val sourceFile = File(rawDir, "demo_${idx + 1}.png")
            val bmp = StickerConverter.createDemoStickerBitmap(emoji, color)
            sourceFile.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()

            StickerItem(
                id = "${identifier}_${idx + 1}",
                packIdentifier = identifier,
                telegramFileId = "demo_$idx",
                format = StickerFormat.STATIC,
                emojis = listOf(emoji),
                position = idx,
                isSelected = true,
                isTrayIcon = idx == 0,
                sourceFilePath = sourceFile.absolutePath
            )
        }

        val now = System.currentTimeMillis()
        val pack = StickerPack(
            identifier = identifier,
            name = "StickBridge Samples",
            publisher = defaultPublisher.ifBlank { "StickBridge" },
            isAnimated = false,
            trayStickerId = stickers.first().id,
            createdAt = now,
            updatedAt = now,
            stickers = stickers
        )
        packDao.replacePackWithStickers(pack.toEntity(), stickers.map { it.toEntity() })
        logger.info("Demo", "Created sample pack '${pack.name}' with ${stickers.size} stickers.")
        pack
    }

    suspend fun savePack(pack: StickerPack, bumpVersion: Boolean = false) = withContext(Dispatchers.IO) {
        val updated = pack.copy(
            imageDataVersion = if (bumpVersion) pack.imageDataVersion + 1 else pack.imageDataVersion,
            isAnimated = pack.selectedStickers.any { it.isAnimated },
            updatedAt = System.currentTimeMillis()
        )
        packDao.replacePackWithStickers(updated.toEntity(), updated.stickers.map { it.toEntity() })
        syncContentsJson()
    }

    /**
     * Auto-chunks a pack with >30 selected stickers into multiple WhatsApp-compliant packs.
     */
    suspend fun splitPack(source: StickerPack): List<StickerPack> = withContext(Dispatchers.IO) {
        val chunks = PackChunker.splitPack(source)
        if (chunks.size <= 1) return@withContext chunks

        for (chunk in chunks) {
            packDao.replacePackWithStickers(chunk.toEntity(), chunk.stickers.map { it.toEntity() })
        }
        packDao.deletePack(source.identifier)
        logger.info("Chunker", "Split '${source.name}' into ${chunks.size} packs.")
        syncContentsJson()
        chunks
    }

    suspend fun deletePack(identifier: String) = withContext(Dispatchers.IO) {
        packDao.deletePack(identifier)
        contentsManager.deletePackFiles(identifier)
        File(context.filesDir, "downloads/$identifier").takeIf { it.exists() }?.deleteRecursively()
        syncContentsJson()
        logger.info("Pack", "Deleted pack '$identifier'.")
    }

    suspend fun markAddedToWhatsApp(identifier: String, added: Boolean) = withContext(Dispatchers.IO) {
        packDao.setAddedToWhatsApp(identifier, added)
    }

    /**
     * Downloads (if needed) and converts all selected stickers in [packIdentifier] to
     * WhatsApp-compliant WebP files + 96x96 tray icon, reporting real-time progress.
     */
    suspend fun convertPack(packIdentifier: String): Result<StickerPack> = withContext(Dispatchers.IO) {
        val pack = getPack(packIdentifier)
            ?: return@withContext Result.failure(IllegalArgumentException("Pack not found: $packIdentifier"))

        val selected = pack.selectedStickers
        if (selected.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Select at least 3 stickers to convert."))
        }

        val packDir = contentsManager.packDir(packIdentifier)
        val rawDir = File(context.filesDir, "downloads/$packIdentifier").apply { mkdirs() }
        val total = selected.size
        var failedCount = 0
        var lastError: String? = null

        updateProgress(
            ConversionProgress(
                packIdentifier = packIdentifier,
                current = 0,
                total = total,
                currentStickerLabel = "Preparing...",
                isRunning = true
            )
        )

        val updatedStickersMap = pack.stickers.associateBy { it.id }.toMutableMap()

        selected.forEachIndexed { index, item ->
            val label = "Converting ${index + 1}/$total..."
            updateProgress(
                ConversionProgress(
                    packIdentifier = packIdentifier,
                    current = index,
                    total = total,
                    currentStickerLabel = label,
                    isRunning = true,
                    failedCount = failedCount,
                    lastError = lastError
                )
            )

            try {
                // 1. Ensure source file exists locally
                val sourceFile = item.sourceFilePath?.let { File(it) }?.takeIf { it.exists() }
                    ?: run {
                        val ext = when (item.format) {
                            StickerFormat.TGS -> "tgs"
                            StickerFormat.WEBM -> "webm"
                            StickerFormat.STATIC -> "webp"
                        }
                        val dest = File(rawDir, "${item.id}.$ext")
                        telegramClient.downloadFile(item.telegramFileId, dest).getOrThrow()
                    }

                // 2. Convert to WhatsApp-compliant 512x512 WebP
                val outputName = "sticker_${String.format("%02d", index + 1)}.webp"
                val outputFile = File(packDir, outputName)
                val result = if (item.isAnimated) {
                    StickerConverter.convertAnimatedSticker(sourceFile, item.format, outputFile)
                } else {
                    StickerConverter.convertStaticSticker(sourceFile, outputFile)
                }

                val detail = if (result.usedFps != null) {
                    "${result.fileSizeBytes / 1024} KB (${result.usedFps}fps, q${result.usedQuality})"
                } else {
                    "${result.fileSizeBytes / 1024} KB (q${result.usedQuality})"
                }
                logger.info("Convert", "${pack.name} #${index + 1} OK — $detail")

                updatedStickersMap[item.id] = item.copy(
                    sourceFilePath = sourceFile.absolutePath,
                    convertedFileName = outputName,
                    convertedFilePath = outputFile.absolutePath,
                    fileSizeBytes = result.fileSizeBytes,
                    conversionError = null
                )
            } catch (e: Exception) {
                failedCount++
                lastError = "Sticker #${index + 1}: ${e.message ?: "Conversion failed"}"
                logger.error("Convert", "Sticker #${index + 1} in '${pack.name}' failed", e)
                updatedStickersMap[item.id] = item.copy(
                    conversionError = e.message ?: "Conversion failed"
                )
            }
        }

        // 3. Generate 96x96 tray icon (< 50 KB)
        val traySourceItem = updatedStickersMap.values.firstOrNull { it.id == pack.trayStickerId && it.isSelected }
            ?: updatedStickersMap.values.firstOrNull { it.isTrayIcon && it.isSelected }
            ?: updatedStickersMap.values.firstOrNull { it.isSelected && it.sourceFilePath != null }

        var trayFileName: String? = pack.trayImageFile
        if (traySourceItem?.sourceFilePath != null) {
            runCatching {
                val trayFile = File(packDir, "tray_icon.png")
                StickerConverter.generateTrayIcon(
                    sourceFile = File(traySourceItem.sourceFilePath),
                    format = traySourceItem.format,
                    outputFile = trayFile
                )
                trayFileName = trayFile.name
            }.onFailure { err ->
                logger.error("Convert", "Tray icon generation failed for '${pack.name}'", err)
                lastError = "Tray icon: ${err.message}"
            }
        }

        val finalStickers = pack.stickers.map { updatedStickersMap[it.id] ?: it }
        val finalPack = pack.copy(
            trayImageFile = trayFileName,
            trayStickerId = traySourceItem?.id,
            imageDataVersion = pack.imageDataVersion + 1,
            isAnimated = finalStickers.any { it.isSelected && it.isAnimated },
            updatedAt = System.currentTimeMillis(),
            stickers = finalStickers
        )

        packDao.replacePackWithStickers(finalPack.toEntity(), finalStickers.map { it.toEntity() })
        syncContentsJson()
        StickerContentProvider.notifyPackChanged(context, packIdentifier)

        updateProgress(
            ConversionProgress(
                packIdentifier = packIdentifier,
                current = total,
                total = total,
                currentStickerLabel = if (failedCount == 0) "Done!" else "Done with $failedCount error(s)",
                isRunning = false,
                isDone = true,
                failedCount = failedCount,
                lastError = lastError
            )
        )

        Result.success(finalPack)
    }

    suspend fun syncContentsJson() = withContext(Dispatchers.IO) {
        val allPacks = packDao.getAllPacks().map { it.toDomain() }
        contentsManager.writeContents(allPacks)
    }

    fun clearConversionProgress(packIdentifier: String) {
        _conversionProgress.value = _conversionProgress.value - packIdentifier
    }

    fun getCacheSizeBytes(): Long = contentsManager.getCacheSizeBytes()

    fun clearCache() {
        contentsManager.clearTemporaryCache()
        logger.info("Cache", "Cleared temporary download and image cache.")
    }

    private fun updateProgress(progress: ConversionProgress) {
        _conversionProgress.value = _conversionProgress.value + (progress.packIdentifier to progress)
    }

    private fun resolveFormat(sticker: TelegramSticker): StickerFormat = when {
        sticker.isVideo -> StickerFormat.WEBM
        sticker.isAnimated -> StickerFormat.TGS
        else -> StickerFormat.STATIC
    }
}
