package com.stickbridge.app.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface TelegramApiService {

    @GET("getMe")
    suspend fun getMe(): TelegramResponse<TelegramUser>

    @GET("getStickerSet")
    suspend fun getStickerSet(
        @Query("name") name: String
    ): TelegramResponse<TelegramStickerSet>

    @GET("getFile")
    suspend fun getFile(
        @Query("file_id") fileId: String
    ): TelegramResponse<TelegramFile>

    @GET("getUpdates")
    suspend fun getUpdates(
        @Query("offset") offset: Long? = null,
        @Query("limit") limit: Int = 100,
        @Query("timeout") timeout: Int = 0
    ): TelegramResponse<List<TelegramUpdate>>
}
