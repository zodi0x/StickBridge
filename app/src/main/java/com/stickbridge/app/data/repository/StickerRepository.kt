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
import com.stickbridge.app.domain.model.PreviewLoadProgress
import com.stickbridge.app.domain.model.StickerFormat
import com.stickbridge.app.domain.model.StickerItem
import com.stickbridge.app.domain.model.StickerPack
import com.stickbridge.app.whatsapp.ContentsJsonManager
import com.stickbridge.app.whatsapp.StickerContentProvider
import com.stickbridge.app.whatsapp.WhatsAppHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class StickerRepository(
    private val context: Context,
    private val packDao: StickerPackDao,
    private val telegramClient: TelegramClient,
    private val tokenStore: SecureTokenStore,
    private val contentsManager: ContentsJsonManager,
    val logger: DiagnosticsLogger
) {

    private val _conversionProgress = MutableStateFlow<Map<String, ConversionProgress>>(emptyMap())
    val conversionProgress: StateFlow<Map<String, ConversionProgress>> = _conversionProgress.asStateFlow()

    private val _previewProgress = MutableStateFlow<Map<String, PreviewLoadProgress>>(emptyMap())
    val previewProgress: StateFlow<Map<String, PreviewLoadProgress>> = _previewProgress.asStateFlow()

    // Repository-scoped so preview downloads are never cancelled when ImportScreen pops off the back stack
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val thumbnailJobs = ConcurrentHashMap<String, Job>()

    val allPacksFlow: Flow<List<StickerPack>> = packDao.observeAllPacks().map { list ->
        list.map { it.toDomain() }
    }

    fun observePack(identifier: String): Flow<StickerPack?> =
        packDao.observePack(identifier).map { it?.toDomain() }

    suspend fun getPack(identifier: String): StickerPack? =
        withContext(Dispatchers.IO) { packDao.getPack(identifier)?.toDomain() }

    /**
     * Fetches a Telegram sticker set by link or short name, persists it locally in Room
     * (including Telegram thumbnail file IDs for instant visual preview), and returns the saved pack.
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
                isTrayIcon = idx == 0,
                thumbnailFileId = tgSticker.bestThumbnailFileId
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
        // Clear any stale conversion banner from a previous import of this same pack
        _conversionProgress.value = _conversionProgress.value - identifier
        startThumbnailDownload(identifier, initialTotal = stickers.size)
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
                        isTrayIcon = pos == 0,
                        thumbnailFileId = tgSticker.bestThumbnailFileId
                    )
                )
                added++
            }

            val now = System.currentTimeMillis()
            val firstSelectedId = existingStickers.firstOrNull { it.isSelected }?.id
                ?: existingStickers.firstOrNull()?.id
            val pack = (existing ?: StickerPack(
                identifier = inboxId,
                name = "Bot Inbox",
                publisher = defaultPublisher.ifBlank { "StickBridge" },
                createdAt = now
            )).copy(
                isAnimated = existingStickers.any { it.isAnimated },
                trayStickerId = firstSelectedId,
                updatedAt = now,
                stickers = existingStickers.map { it.copy(isTrayIcon = it.id == firstSelectedId) }
            )

            packDao.replacePackWithStickers(pack.toEntity(), pack.stickers.map { it.toEntity() })
            if (added > 0) {
                startThumbnailDownload(pack.identifier, initialTotal = added)
            }
            logger.info("BotInbox", "Added $added new sticker(s) to Bot Inbox.")
            Result.success(pack)
        }

    /**
     * Downloads small Telegram preview thumbnails for any sticker missing a local preview so
     * unconverted stickers display their actual artwork instead of just an emoji.
     *
     * For packs imported before thumbnailFileId existed, refreshes metadata from getStickerSet
     * automatically if telegramShortName is present.
     */
    fun startThumbnailDownload(packIdentifier: String, initialTotal: Int = 0): Job {
        synchronized(thumbnailJobs) {
            val existing = thumbnailJobs[packIdentifier]
            if (existing != null && existing.isActive) {
                return existing
            }
            if (initialTotal > 0) {
                _previewProgress.value = _previewProgress.value + (
                    packIdentifier to PreviewLoadProgress(
                        packIdentifier = packIdentifier,
                        current = 0,
                        total = initialTotal,
                        isLoading = true
                    )
                )
            }
            val job = repositoryScope.launch {
                runThumbnailDownload(packIdentifier)
            }
            thumbnailJobs[packIdentifier] = job
            return job
        }
    }

    suspend fun ensureThumbnailsDownloaded(packIdentifier: String) {
        startThumbnailDownload(packIdentifier).join()
    }

    private suspend fun runThumbnailDownload(packIdentifier: String) {
        try {
            var pack = getPack(packIdentifier) ?: return
            val needsThumbIdBackfill = pack.stickers.any {
                it.thumbnailFileId.isNullOrBlank() &&
                    it.thumbnailFilePath.isNullOrBlank() &&
                    it.sourceFilePath.isNullOrBlank() &&
                    it.convertedFilePath.isNullOrBlank()
            }

            if (needsThumbIdBackfill && !pack.telegramShortName.isNullOrBlank() && tokenStore.getToken().isNotBlank()) {
                val refreshed = telegramClient.fetchStickerSet(pack.telegramShortName!!).getOrNull()
                if (refreshed != null) {
                    val byFileId = refreshed.stickers.associateBy { it.fileId }
                    pack.stickers.forEach { item ->
                        val tg = byFileId[item.telegramFileId]
                        if (tg != null && item.thumbnailFileId.isNullOrBlank() && !tg.bestThumbnailFileId.isNullOrBlank()) {
                            packDao.updateThumbnailFileId(item.id, tg.bestThumbnailFileId)
                        }
                    }
                    pack = getPack(packIdentifier) ?: return
                }
            }

            val missing = pack.stickers.filter { item ->
                val hasConverted = item.convertedFilePath?.let(::File)?.exists() == true
                val hasSource = item.sourceFilePath?.let(::File)?.exists() == true
                val hasThumb = item.thumbnailFilePath?.let(::File)?.exists() == true
                val needsLiveTgs = item.format == StickerFormat.TGS && !hasSource && !hasConverted
                (!hasConverted && !hasSource && !hasThumb && !item.telegramFileId.startsWith("demo_")) ||
                    (needsLiveTgs && !item.telegramFileId.startsWith("demo_"))
            }

            if (missing.isEmpty() || tokenStore.getToken().isBlank()) return

            val total = missing.size
            val done = AtomicInteger(0)
            _previewProgress.value = _previewProgress.value + (
                packIdentifier to PreviewLoadProgress(
                    packIdentifier = packIdentifier,
                    current = 0,
                    total = total,
                    isLoading = true
                )
            )

            val thumbDir = File(context.filesDir, "thumbnails/$packIdentifier").apply { mkdirs() }
            val rawDir = File(context.filesDir, "downloads/$packIdentifier").apply { mkdirs() }
            val semaphore = Semaphore(5)

            coroutineScope {
                missing.map { item ->
                    async {
                        semaphore.withPermit {
                            try {
                                if (item.format == StickerFormat.TGS) {
                                    // Download tiny .tgs directly so Lottie renders live animated previews in the grid
                                    val tgsDest = File(rawDir, "${item.id}.tgs")
                                    if (!tgsDest.exists() || tgsDest.length() == 0L) {
                                        telegramClient.downloadFile(item.telegramFileId, tgsDest)
                                    }
                                    if (tgsDest.exists() && tgsDest.length() > 0L) {
                                        packDao.updateSourceFilePath(item.id, tgsDest.absolutePath)
                                    }
                                }
                                val hasThumb = item.thumbnailFilePath?.let(::File)?.exists() == true
                                if (!hasThumb) {
                                    val fileIdToFetch = item.thumbnailFileId
                                        ?: if (item.format == StickerFormat.STATIC) item.telegramFileId else null
                                    if (fileIdToFetch != null) {
                                        val dest = File(thumbDir, "${item.id}_thumb.webp")
                                        if (!dest.exists() || dest.length() == 0L) {
                                            telegramClient.downloadFile(fileIdToFetch, dest)
                                        }
                                        if (dest.exists() && dest.length() > 0L) {
                                            packDao.updateThumbnailFilePath(item.id, dest.absolutePath)
                                        }
                                    }
                                }
                            } finally {
                                val currentDone = done.incrementAndGet()
                                _previewProgress.value = _previewProgress.value + (
                                    packIdentifier to PreviewLoadProgress(
                                        packIdentifier = packIdentifier,
                                        current = currentDone,
                                        total = total,
                                        isLoading = currentDone < total
                                    )
                                )
                            }
                        }
                    }
                }.awaitAll()
            }

            logger.info("Preview", "Loaded $total sticker preview(s) for '${pack.name}'.")
        } catch (e: Exception) {
            logger.warn("Preview", "Could not fetch previews for '$packIdentifier': ${e.message}")
        } finally {
            synchronized(thumbnailJobs) {
                _previewProgress.value = _previewProgress.value - packIdentifier
                thumbnailJobs.remove(packIdentifier)
            }
        }
    }

    /**
     * Downloads a single sticker's full source file (e.g. `.webm`) so the user can preview its
     * live looping animation before converting. Uses targeted DAO update so selections are untouched.
     */
    suspend fun downloadSourceForPreview(item: StickerItem): Result<File> = withContext(Dispatchers.IO) {
        val existing = item.sourceFilePath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        if (existing != null) return@withContext Result.success(existing)

        val ext = when (item.format) {
            StickerFormat.TGS -> "tgs"
            StickerFormat.WEBM -> "webm"
            StickerFormat.STATIC -> "webp"
        }
        val dest = File(context.filesDir, "downloads/${item.packIdentifier}/${item.id}.$ext")
        val result = telegramClient.downloadFile(item.telegramFileId, dest)
        result.onSuccess { file ->
            packDao.updateSourceFilePath(item.id, file.absolutePath)
        }
        result
    }

    /**
     * Creates a built-in demo pack with local sample stickers so users can explore the
     * editor, drag-to-reorder, auto-chunking, and WhatsApp export immediately.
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
        val firstSelectedId = pack.selectedStickers.firstOrNull()?.id
            ?: pack.stickers.firstOrNull()?.id
        val normalizedStickers = pack.stickers.map { it.copy(isTrayIcon = it.id == firstSelectedId) }
        val updated = pack.copy(
            trayStickerId = firstSelectedId,
            imageDataVersion = if (bumpVersion) pack.imageDataVersion + 1 else pack.imageDataVersion,
            isAnimated = pack.selectedStickers.any { it.isAnimated },
            updatedAt = System.currentTimeMillis(),
            stickers = normalizedStickers
        )
        packDao.replacePackWithStickers(updated.toEntity(), normalizedStickers.map { it.toEntity() })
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
        File(context.filesDir, "thumbnails/$identifier").takeIf { it.exists() }?.deleteRecursively()
        syncContentsJson()
        logger.info("Pack", "Deleted pack '$identifier'.")
    }

    suspend fun markAddedToWhatsApp(identifier: String, added: Boolean) = withContext(Dispatchers.IO) {
        packDao.setAddedToWhatsApp(identifier, added)
    }

    /**
     * Verifies actual whitelist status against WhatsApp & WhatsApp Business so the
     * "In WhatsApp" badge never displays stale or false state.
     */
    suspend fun refreshWhatsAppStatus(packIdentifier: String? = null) = withContext(Dispatchers.IO) {
        val targets = if (packIdentifier != null) {
            listOfNotNull(getPack(packIdentifier))
        } else {
            packDao.getAllPacks().map { it.toDomain() }
        }
        for (pack in targets) {
            val actuallyAdded = WhatsAppHelper.isPackAddedAnywhere(context, pack.identifier)
            if (actuallyAdded != pack.isAddedToWhatsApp) {
                packDao.setAddedToWhatsApp(pack.identifier, actuallyAdded, pack.updatedAt)
            }
        }
    }

    /**
     * Downloads (if needed) and converts all selected stickers in [packIdentifier] to
     * WhatsApp-compliant WebP files + 96x96 tray icon (automatically using the first selected
     * sticker as the tray icon), reporting real-time progress.
     */
    suspend fun convertPack(packIdentifier: String): Result<StickerPack> = withContext(Dispatchers.IO) {
        val pack = getPack(packIdentifier)
            ?: return@withContext Result.failure(IllegalArgumentException("Pack not found: $packIdentifier"))

        val selected = pack.selectedStickers
        if (selected.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Select at least 3 stickers to convert."))
        }

        val packIsAnimated = selected.any { it.isAnimated }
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

                // 2. Convert to WhatsApp-compliant 512x512 WebP.
                //    If the pack is animated, encode ALL stickers as animated WebP to prevent mixed-pack rejection.
                val outputName = "sticker_${String.format("%02d", index + 1)}.webp"
                val outputFile = File(packDir, outputName)
                val result = if (packIsAnimated) {
                    StickerConverter.convertAnimatedSticker(sourceFile, item.format, outputFile)
                } else {
                    StickerConverter.convertStaticSticker(sourceFile, outputFile)
                }

                val detail = if (result.usedFps != null) {
                    "${result.fileSizeBytes / 1024} KB (${result.frameCount} frames, ${result.usedFps}fps, q${result.usedQuality})"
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

        // 3. Auto-generate 96x96 tray icon (< 50 KB) from the first selected sticker
        val traySourceItem = selected
            .mapNotNull { updatedStickersMap[it.id] }
            .firstOrNull { !it.sourceFilePath.isNullOrBlank() && File(it.sourceFilePath).exists() }

        var trayFileName: String? = null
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

        val finalStickers = pack.stickers.map { item ->
            (updatedStickersMap[item.id] ?: item).copy(isTrayIcon = item.id == traySourceItem?.id)
        }
        val finalPack = pack.copy(
            trayImageFile = trayFileName ?: pack.trayImageFile,
            trayStickerId = traySourceItem?.id,
            imageDataVersion = pack.imageDataVersion + 1,
            isAnimated = packIsAnimated,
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

    fun getCacheSizeBytes(): Long = contentsManager.getCacheSizeBytes()

    fun clearCache() {
        contentsManager.clearTemporaryCache()
        File(context.filesDir, "thumbnails").takeIf { it.exists() }?.deleteRecursively()
        logger.info("Cache", "Cleared temporary download, thumbnail, and image cache.")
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
