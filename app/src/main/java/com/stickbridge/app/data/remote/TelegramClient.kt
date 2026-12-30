package com.stickbridge.app.data.remote

import com.stickbridge.app.data.local.SecureTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class TelegramClient(private val tokenStore: SecureTokenStore) {

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedToken: String = ""

    @Volatile
    private var cachedService: TelegramApiService? = null

    private fun serviceFor(token: String): TelegramApiService {
        val cleaned = token.trim()
        require(cleaned.isNotBlank()) {
            "Telegram Bot Token is required. Add your free @BotFather token in Settings or below."
        }
        val existing = cachedService
        if (existing != null && cachedToken == cleaned) {
            return existing
        }
        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.telegram.org/bot$cleaned/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        return retrofit.create(TelegramApiService::class.java).also {
            cachedToken = cleaned
            cachedService = it
        }
    }

    suspend fun verifyBotToken(token: String): Result<TelegramUser> = withContext(Dispatchers.IO) {
        runCatching {
            val response = serviceFor(token).getMe()
            if (!response.ok || response.result == null) {
                throw IllegalStateException(response.description ?: "Invalid Bot Token.")
            }
            response.result
        }
    }

    suspend fun fetchStickerSet(packName: String): Result<TelegramStickerSet> = withContext(Dispatchers.IO) {
        runCatching {
            val token = tokenStore.getToken()
            val response = serviceFor(token).getStickerSet(packName.trim())
            if (!response.ok || response.result == null) {
                throw IllegalStateException(
                    response.description ?: "Could not load sticker pack '$packName'."
                )
            }
            response.result
        }
    }

    suspend fun fetchForwardedStickers(): Result<Pair<List<TelegramSticker>, Long>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = tokenStore.getToken()
                val offset = tokenStore.getLastUpdateOffset().takeIf { it > 0L }
                val response = serviceFor(token).getUpdates(offset = offset, limit = 100, timeout = 0)
                if (!response.ok || response.result == null) {
                    throw IllegalStateException(response.description ?: "Failed to fetch bot updates.")
                }
                val updates = response.result
                val nextOffset = updates.maxOfOrNull { it.updateId + 1 } ?: (offset ?: 0L)
                val stickers = updates.mapNotNull { it.message?.sticker }
                Pair(stickers, nextOffset)
            }
        }

    suspend fun downloadFile(fileId: String, destination: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = tokenStore.getToken()
                val fileResp = serviceFor(token).getFile(fileId)
                val remotePath = fileResp.result?.filePath
                if (!fileResp.ok || remotePath.isNullOrBlank()) {
                    throw IllegalStateException(fileResp.description ?: "Telegram did not return a file path.")
                }
                val url = "https://api.telegram.org/file/bot$token/$remotePath"
                val request = Request.Builder().url(url).build()
                okHttpClient.newCall(request).execute().use { httpResp ->
                    if (!httpResp.isSuccessful) {
                        throw IllegalStateException("Download failed with HTTP ${httpResp.code}")
                    }
                    val body = httpResp.body ?: throw IllegalStateException("Empty download response")
                    destination.parentFile?.mkdirs()
                    destination.outputStream().use { output ->
                        body.byteStream().use { input -> input.copyTo(output) }
                    }
                }
                destination
            }
        }

    companion object {
        private val PACK_LINK_REGEX = Regex(
            """(?:https?://)?(?:t\.me|telegram\.me|telegram\.dog)/(?:addstickers|addemoji)/([A-Za-z0-9_]+)""",
            RegexOption.IGNORE_CASE
        )
        private val TG_SCHEME_REGEX = Regex(
            """tg://addstickers\?set=([A-Za-z0-9_]+)""",
            RegexOption.IGNORE_CASE
        )
        private val BARE_NAME_REGEX = Regex("""^[A-Za-z0-9_]{3,64}$""")

        /**
         * Extracts the Telegram sticker pack short name from a URL, share text, tg:// URI,
         * or a bare pack name.
         */
        fun extractPackName(input: String): String? {
            val trimmed = input.trim()
            if (trimmed.isBlank()) return null

            PACK_LINK_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            TG_SCHEME_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            if (BARE_NAME_REGEX.matches(trimmed)) return trimmed
            return null
        }
    }
}
