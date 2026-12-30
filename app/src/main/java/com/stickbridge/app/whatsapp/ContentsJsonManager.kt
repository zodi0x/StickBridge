package com.stickbridge.app.whatsapp

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import com.stickbridge.app.domain.model.PackChunker
import com.stickbridge.app.domain.model.StickerPack
import java.io.File

data class WhatsAppContents(
    @SerializedName("android_play_store_link") val androidPlayStoreLink: String = "",
    @SerializedName("ios_app_store_link") val iosAppStoreLink: String = "",
    @SerializedName("sticker_packs") val stickerPacks: List<WhatsAppPackJson> = emptyList()
)

data class WhatsAppPackJson(
    @SerializedName("identifier") val identifier: String,
    @SerializedName("name") val name: String,
    @SerializedName("publisher") val publisher: String,
    @SerializedName("tray_image_file") val trayImageFile: String,
    @SerializedName("image_data_version") val imageDataVersion: String,
    @SerializedName("avoid_cache") val avoidCache: Boolean = false,
    @SerializedName("publisher_email") val publisherEmail: String = "",
    @SerializedName("publisher_website") val publisherWebsite: String = "",
    @SerializedName("privacy_policy_website") val privacyPolicyWebsite: String = "",
    @SerializedName("license_agreement_website") val licenseAgreementWebsite: String = "",
    @SerializedName("animated_sticker_pack") val animatedStickerPack: Boolean = false,
    @SerializedName("stickers") val stickers: List<WhatsAppStickerJson> = emptyList()
)

data class WhatsAppStickerJson(
    @SerializedName("image_file") val imageFile: String,
    @SerializedName("emojis") val emojis: List<String> = listOf("😊")
)

class ContentsJsonManager(private val context: Context) {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    val stickersRootDir: File
        get() = File(context.filesDir, "stickers").apply { mkdirs() }

    val contentsFile: File
        get() = File(stickersRootDir, "contents.json")

    fun packDir(identifier: String): File =
        File(stickersRootDir, identifier).apply { mkdirs() }

    fun getStickerAssetFile(identifier: String, fileName: String): File? {
        // Guard against path traversal
        val safeName = File(fileName).name
        val safeId = File(identifier).name
        val file = File(File(stickersRootDir, safeId), safeName)
        return if (file.exists() && file.isFile) file else null
    }

    @Synchronized
    fun writeContents(packs: List<StickerPack>) {
        val validPacks = packs
            .filter { pack ->
                val selected = pack.selectedStickers.filter { item ->
                    val name = item.convertedFileName
                    !name.isNullOrBlank() && getStickerAssetFile(pack.identifier, name) != null
                }
                val trayFile = pack.trayImageFile
                selected.size in PackChunker.MIN_STICKERS_PER_PACK..PackChunker.MAX_STICKERS_PER_PACK &&
                    !trayFile.isNullOrBlank() &&
                    getStickerAssetFile(pack.identifier, trayFile) != null
            }
            .map { pack ->
                val stickers = pack.selectedStickers
                    .filter { item ->
                        val name = item.convertedFileName
                        !name.isNullOrBlank() && getStickerAssetFile(pack.identifier, name) != null
                    }
                    .map { item ->
                        WhatsAppStickerJson(
                            imageFile = item.convertedFileName!!,
                            emojis = item.emojis.take(3).ifEmpty { listOf("😊") }
                        )
                    }
                WhatsAppPackJson(
                    identifier = pack.identifier,
                    name = pack.name.take(128).ifBlank { pack.identifier },
                    publisher = pack.publisher.take(128).ifBlank { "StickBridge" },
                    trayImageFile = pack.trayImageFile!!,
                    imageDataVersion = pack.imageDataVersion.toString(),
                    avoidCache = false,
                    animatedStickerPack = pack.isAnimated || pack.selectedStickers.any { it.isAnimated },
                    stickers = stickers
                )
            }

        val payload = WhatsAppContents(stickerPacks = validPacks)
        contentsFile.writeText(gson.toJson(payload), Charsets.UTF_8)
    }

    @Synchronized
    fun readContents(): WhatsAppContents {
        if (!contentsFile.exists()) return WhatsAppContents()
        return runCatching {
            gson.fromJson(contentsFile.readText(Charsets.UTF_8), WhatsAppContents::class.java)
                ?: WhatsAppContents()
        }.getOrDefault(WhatsAppContents())
    }

    fun deletePackFiles(identifier: String) {
        val dir = File(stickersRootDir, File(identifier).name)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    fun getCacheSizeBytes(): Long {
        val cacheBytes = context.cacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        val rawDownloads = File(context.filesDir, "downloads").takeIf { it.exists() }
            ?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        return cacheBytes + rawDownloads
    }

    fun clearTemporaryCache() {
        context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
        File(context.filesDir, "downloads").takeIf { it.exists() }?.deleteRecursively()
    }
}
