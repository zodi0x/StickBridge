package com.stickbridge.app.whatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.TextUtils
import com.stickbridge.app.BuildConfig
import java.io.FileNotFoundException

/**
 * Official WhatsApp Sticker API ContentProvider.
 *
 * Serves metadata, sticker lists (with emoji metadata), and converted WebP/PNG sticker assets
 * directly from [ContentsJsonManager] stored in app internal storage (`filesDir/stickers/`).
 */
class StickerContentProvider : ContentProvider() {

    private lateinit var contentsManager: ContentsJsonManager
    private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH)

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        contentsManager = ContentsJsonManager(ctx)

        val authority = BuildConfig.CONTENT_PROVIDER_AUTHORITY
        uriMatcher.addURI(authority, METADATA, CODE_METADATA)
        uriMatcher.addURI(authority, "$METADATA/*", CODE_METADATA_SINGLE)
        uriMatcher.addURI(authority, "$STICKERS/*", CODE_STICKERS)
        uriMatcher.addURI(authority, "$STICKERS_ASSET/*/*", CODE_STICKER_ASSET)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        return when (uriMatcher.match(uri)) {
            CODE_METADATA -> getPackCursor(uri, contentsManager.readContents().stickerPacks)
            CODE_METADATA_SINGLE -> {
                val identifier = uri.lastPathSegment ?: return null
                val matches = contentsManager.readContents().stickerPacks.filter { it.identifier == identifier }
                getPackCursor(uri, matches)
            }
            CODE_STICKERS -> {
                val identifier = uri.lastPathSegment ?: return null
                getStickersCursor(uri, identifier)
            }
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
    }

    private fun getPackCursor(uri: Uri, packs: List<WhatsAppPackJson>): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_PACK_IDENTIFIER_IN_QUERY,
                STICKER_PACK_NAME_IN_QUERY,
                STICKER_PACK_PUBLISHER_IN_QUERY,
                STICKER_PACK_ICON_IN_QUERY,
                ANDROID_APP_DOWNLOAD_LINK_IN_QUERY,
                IOS_APP_DOWNLOAD_LINK_IN_QUERY,
                PUBLISHER_EMAIL,
                PUBLISHER_WEBSITE,
                PRIVACY_POLICY_WEBSITE,
                LICENSE_AGREEMENT_WEBSITE,
                IMAGE_DATA_VERSION,
                AVOID_CACHE,
                ANIMATED_STICKER_PACK
            )
        )
        for (pack in packs) {
            cursor.newRow().apply {
                add(pack.identifier)
                add(pack.name)
                add(pack.publisher)
                add(pack.trayImageFile)
                add("")
                add("")
                add(pack.publisherEmail)
                add(pack.publisherWebsite)
                add(pack.privacyPolicyWebsite)
                add(pack.licenseAgreementWebsite)
                add(pack.imageDataVersion)
                add(if (pack.avoidCache) 1 else 0)
                add(if (pack.animatedStickerPack) 1 else 0)
            }
        }
        context?.contentResolver?.let { cursor.setNotificationUri(it, uri) }
        return cursor
    }

    private fun getStickersCursor(uri: Uri, identifier: String): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_FILE_NAME_IN_QUERY,
                STICKER_FILE_EMOJI_IN_QUERY
            )
        )
        val pack = contentsManager.readContents().stickerPacks.firstOrNull { it.identifier == identifier }
        if (pack != null) {
            for (sticker in pack.stickers) {
                cursor.addRow(
                    arrayOf<Any>(
                        sticker.imageFile,
                        TextUtils.join(",", sticker.emojis.ifEmpty { listOf("😊") })
                    )
                )
            }
        }
        context?.contentResolver?.let { cursor.setNotificationUri(it, uri) }
        return cursor
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (uriMatcher.match(uri) != CODE_STICKER_ASSET) {
            return null
        }
        val segments = uri.pathSegments
        if (segments.size < 3) {
            throw FileNotFoundException("Invalid sticker asset URI: $uri")
        }
        val identifier = segments[segments.size - 2]
        val fileName = segments[segments.size - 1]
        val file = contentsManager.getStickerAssetFile(identifier, fileName)
            ?: throw FileNotFoundException("Sticker asset not found: $identifier/$fileName")

        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    override fun getType(uri: Uri): String? {
        return when (uriMatcher.match(uri)) {
            CODE_METADATA -> "vnd.android.cursor.dir/vnd.${BuildConfig.CONTENT_PROVIDER_AUTHORITY}.$METADATA"
            CODE_METADATA_SINGLE -> "vnd.android.cursor.item/vnd.${BuildConfig.CONTENT_PROVIDER_AUTHORITY}.$METADATA"
            CODE_STICKERS -> "vnd.android.cursor.dir/vnd.${BuildConfig.CONTENT_PROVIDER_AUTHORITY}.$STICKERS"
            CODE_STICKER_ASSET -> {
                val fileName = uri.lastPathSegment?.lowercase().orEmpty()
                if (fileName.endsWith(".png")) "image/png" else "image/webp"
            }
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only provider")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Read-only provider")

    companion object {
        const val METADATA = "metadata"
        const val STICKERS = "stickers"
        const val STICKERS_ASSET = "stickers_asset"

        const val STICKER_PACK_IDENTIFIER_IN_QUERY = "sticker_pack_identifier"
        const val STICKER_PACK_NAME_IN_QUERY = "sticker_pack_name"
        const val STICKER_PACK_PUBLISHER_IN_QUERY = "sticker_pack_publisher"
        const val STICKER_PACK_ICON_IN_QUERY = "sticker_pack_icon"
        const val ANDROID_APP_DOWNLOAD_LINK_IN_QUERY = "android_play_store_link"
        const val IOS_APP_DOWNLOAD_LINK_IN_QUERY = "ios_app_download_link"
        const val PUBLISHER_EMAIL = "sticker_pack_publisher_email"
        const val PUBLISHER_WEBSITE = "sticker_pack_publisher_website"
        const val PRIVACY_POLICY_WEBSITE = "sticker_pack_privacy_policy_website"
        const val LICENSE_AGREEMENT_WEBSITE = "sticker_pack_license_agreement_website"
        const val IMAGE_DATA_VERSION = "image_data_version"
        const val AVOID_CACHE = "avoid_cache"
        const val ANIMATED_STICKER_PACK = "animated_sticker_pack"

        const val STICKER_FILE_NAME_IN_QUERY = "sticker_file_name"
        const val STICKER_FILE_EMOJI_IN_QUERY = "sticker_emoji"

        private const val CODE_METADATA = 1
        private const val CODE_METADATA_SINGLE = 2
        private const val CODE_STICKERS = 3
        private const val CODE_STICKER_ASSET = 4

        fun notifyPackChanged(context: android.content.Context, identifier: String) {
            val base = Uri.parse("content://${BuildConfig.CONTENT_PROVIDER_AUTHORITY}")
            context.contentResolver.notifyChange(base.buildUpon().appendPath(METADATA).build(), null)
            context.contentResolver.notifyChange(base.buildUpon().appendPath(METADATA).appendPath(identifier).build(), null)
            context.contentResolver.notifyChange(base.buildUpon().appendPath(STICKERS).appendPath(identifier).build(), null)
        }
    }
}
