package com.stickbridge.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.stickbridge.app.domain.model.LogEntry
import com.stickbridge.app.domain.model.LogLevel
import com.stickbridge.app.domain.model.StickerFormat
import com.stickbridge.app.domain.model.StickerItem
import com.stickbridge.app.domain.model.StickerPack

@Entity(tableName = "sticker_packs")
data class StickerPackEntity(
    @PrimaryKey val identifier: String,
    val name: String,
    val publisher: String,
    val telegramShortName: String?,
    val isAnimated: Boolean,
    val trayImageFile: String?,
    val trayStickerId: String?,
    val imageDataVersion: Int,
    val isAddedToWhatsApp: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "stickers",
    foreignKeys = [
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["identifier"],
            childColumns = ["packIdentifier"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("packIdentifier")]
)
data class StickerEntity(
    @PrimaryKey val id: String,
    val packIdentifier: String,
    val telegramFileId: String,
    val format: String,
    val emojisJoined: String,
    val position: Int,
    val isSelected: Boolean,
    val isTrayIcon: Boolean,
    val thumbnailFileId: String?,
    val thumbnailFilePath: String?,
    val sourceFilePath: String?,
    val convertedFileName: String?,
    val convertedFilePath: String?,
    val fileSizeBytes: Long,
    val conversionError: String?
)

@Entity(tableName = "diagnostic_logs")
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val level: String,
    val tag: String,
    val message: String
)

data class PackWithStickers(
    @Embedded val pack: StickerPackEntity,
    @Relation(
        parentColumn = "identifier",
        entityColumn = "packIdentifier"
    )
    val stickers: List<StickerEntity>
) {
    fun toDomain(): StickerPack = StickerPack(
        identifier = pack.identifier,
        name = pack.name,
        publisher = pack.publisher,
        telegramShortName = pack.telegramShortName,
        isAnimated = pack.isAnimated,
        trayImageFile = pack.trayImageFile,
        trayStickerId = pack.trayStickerId,
        imageDataVersion = pack.imageDataVersion,
        isAddedToWhatsApp = pack.isAddedToWhatsApp,
        createdAt = pack.createdAt,
        updatedAt = pack.updatedAt,
        stickers = stickers.sortedBy { it.position }.map { it.toDomain() }
    )
}

fun StickerEntity.toDomain(): StickerItem = StickerItem(
    id = id,
    packIdentifier = packIdentifier,
    telegramFileId = telegramFileId,
    format = runCatching { StickerFormat.valueOf(format) }.getOrDefault(StickerFormat.STATIC),
    emojis = if (emojisJoined.isBlank()) emptyList() else emojisJoined.split(",").filter { it.isNotBlank() },
    position = position,
    isSelected = isSelected,
    isTrayIcon = isTrayIcon,
    thumbnailFileId = thumbnailFileId,
    thumbnailFilePath = thumbnailFilePath,
    sourceFilePath = sourceFilePath,
    convertedFileName = convertedFileName,
    convertedFilePath = convertedFilePath,
    fileSizeBytes = fileSizeBytes,
    conversionError = conversionError
)

fun StickerPack.toEntity(): StickerPackEntity = StickerPackEntity(
    identifier = identifier,
    name = name,
    publisher = publisher,
    telegramShortName = telegramShortName,
    isAnimated = isAnimated,
    trayImageFile = trayImageFile,
    trayStickerId = trayStickerId,
    imageDataVersion = imageDataVersion,
    isAddedToWhatsApp = isAddedToWhatsApp,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun StickerItem.toEntity(): StickerEntity = StickerEntity(
    id = id,
    packIdentifier = packIdentifier,
    telegramFileId = telegramFileId,
    format = format.name,
    emojisJoined = emojis.joinToString(","),
    position = position,
    isSelected = isSelected,
    isTrayIcon = isTrayIcon,
    thumbnailFileId = thumbnailFileId,
    thumbnailFilePath = thumbnailFilePath,
    sourceFilePath = sourceFilePath,
    convertedFileName = convertedFileName,
    convertedFilePath = convertedFilePath,
    fileSizeBytes = fileSizeBytes,
    conversionError = conversionError
)

fun LogEntity.toDomain(): LogEntry = LogEntry(
    id = id,
    timestamp = timestamp,
    level = runCatching { LogLevel.valueOf(level) }.getOrDefault(LogLevel.INFO),
    tag = tag,
    message = message
)
