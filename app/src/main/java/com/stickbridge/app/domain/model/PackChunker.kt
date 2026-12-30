package com.stickbridge.app.domain.model

import kotlin.math.ceil

object PackChunker {
    const val MIN_STICKERS_PER_PACK = 3
    const val MAX_STICKERS_PER_PACK = 30

    /**
     * Splits a sticker pack with > 30 selected stickers into WhatsApp-compliant chunks
     * named "Pack Name (1/3)", "Pack Name (2/3)", etc.
     *
     * If the final chunk would have fewer than 3 stickers, stickers are balanced from the
     * previous chunk so every resulting pack meets WhatsApp's minimum of 3 stickers.
     */
    fun splitPack(source: StickerPack): List<StickerPack> {
        val selected = source.selectedStickers
        if (selected.size <= MAX_STICKERS_PER_PACK) {
            return listOf(source)
        }

        val chunkCount = ceil(selected.size.toDouble() / MAX_STICKERS_PER_PACK).toInt()
        val rawChunks = selected.chunked(MAX_STICKERS_PER_PACK).map { it.toMutableList() }.toMutableList()

        // Balance tail chunk if it has fewer than MIN_STICKERS_PER_PACK
        if (rawChunks.size >= 2 && rawChunks.last().size < MIN_STICKERS_PER_PACK) {
            val prev = rawChunks[rawChunks.lastIndex - 1]
            val last = rawChunks.last()
            while (last.size < MIN_STICKERS_PER_PACK && prev.size > MIN_STICKERS_PER_PACK) {
                last.add(0, prev.removeAt(prev.lastIndex))
            }
        }

        val baseName = source.name.replace(Regex("""\s*\(\d+/\d+\)$"""), "").trim()
        val baseId = sanitizeIdentifier(source.identifier.replace(Regex("""_part\d+$"""), ""))
        val now = System.currentTimeMillis()

        return rawChunks.mapIndexed { index, items ->
            val partNumber = index + 1
            val newId = sanitizeIdentifier("${baseId}_part$partNumber")
            val newName = "$baseName ($partNumber/$chunkCount)"
            val remappedStickers = items.mapIndexed { pos, item ->
                item.copy(
                    id = "${newId}_${pos + 1}",
                    packIdentifier = newId,
                    position = pos,
                    isTrayIcon = pos == 0,
                    isSelected = true
                )
            }
            StickerPack(
                identifier = newId,
                name = newName,
                publisher = source.publisher,
                telegramShortName = source.telegramShortName,
                isAnimated = remappedStickers.any { it.isAnimated },
                trayImageFile = if (index == 0) source.trayImageFile else null,
                trayStickerId = remappedStickers.firstOrNull()?.id,
                imageDataVersion = 1,
                isAddedToWhatsApp = false,
                createdAt = now + index,
                updatedAt = now + index,
                stickers = remappedStickers
            )
        }
    }

    /**
     * WhatsApp pack identifiers must contain only [a-zA-Z0-9._ -] and be <= 128 chars.
     */
    fun sanitizeIdentifier(raw: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("""[^a-z0-9._-]"""), "_")
            .replace(Regex("""_+"""), "_")
            .trim('_')
            .take(100)
        return cleaned.ifBlank { "pack_${System.currentTimeMillis()}" }
    }
}
