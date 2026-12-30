package com.stickbridge.app.data.remote

import com.google.gson.annotations.SerializedName

data class TelegramResponse<T>(
    @SerializedName("ok") val ok: Boolean = false,
    @SerializedName("result") val result: T? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("error_code") val errorCode: Int? = null
)

data class TelegramStickerSet(
    @SerializedName("name") val name: String,
    @SerializedName("title") val title: String,
    @SerializedName("sticker_type") val stickerType: String? = null,
    @SerializedName("is_animated") val isAnimated: Boolean = false,
    @SerializedName("is_video") val isVideo: Boolean = false,
    @SerializedName("stickers") val stickers: List<TelegramSticker> = emptyList()
)

data class TelegramPhotoSize(
    @SerializedName("file_id") val fileId: String,
    @SerializedName("file_unique_id") val fileUniqueId: String,
    @SerializedName("width") val width: Int = 128,
    @SerializedName("height") val height: Int = 128,
    @SerializedName("file_size") val fileSize: Long? = null
)

data class TelegramSticker(
    @SerializedName("file_id") val fileId: String,
    @SerializedName("file_unique_id") val fileUniqueId: String,
    @SerializedName("width") val width: Int = 512,
    @SerializedName("height") val height: Int = 512,
    @SerializedName("is_animated") val isAnimated: Boolean = false,
    @SerializedName("is_video") val isVideo: Boolean = false,
    @SerializedName("thumbnail") val thumbnail: TelegramPhotoSize? = null,
    @SerializedName("thumb") val thumb: TelegramPhotoSize? = null,
    @SerializedName("emoji") val emoji: String? = null,
    @SerializedName("set_name") val setName: String? = null,
    @SerializedName("file_size") val fileSize: Long? = null
) {
    val bestThumbnailFileId: String?
        get() = thumbnail?.fileId ?: thumb?.fileId
}

data class TelegramFile(
    @SerializedName("file_id") val fileId: String,
    @SerializedName("file_unique_id") val fileUniqueId: String,
    @SerializedName("file_size") val fileSize: Long? = null,
    @SerializedName("file_path") val filePath: String? = null
)

data class TelegramUpdate(
    @SerializedName("update_id") val updateId: Long,
    @SerializedName("message") val message: TelegramMessage? = null
)

data class TelegramMessage(
    @SerializedName("message_id") val messageId: Long,
    @SerializedName("date") val date: Long,
    @SerializedName("sticker") val sticker: TelegramSticker? = null,
    @SerializedName("text") val text: String? = null
)

data class TelegramUser(
    @SerializedName("id") val id: Long,
    @SerializedName("is_bot") val isBot: Boolean = false,
    @SerializedName("first_name") val firstName: String = "",
    @SerializedName("username") val username: String? = null
)
