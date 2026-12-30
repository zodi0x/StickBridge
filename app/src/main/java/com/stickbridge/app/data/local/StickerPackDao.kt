package com.stickbridge.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerPackDao {

    @Transaction
    @Query("SELECT * FROM sticker_packs ORDER BY updatedAt DESC")
    fun observeAllPacks(): Flow<List<PackWithStickers>>

    @Transaction
    @Query("SELECT * FROM sticker_packs ORDER BY updatedAt DESC")
    suspend fun getAllPacks(): List<PackWithStickers>

    @Transaction
    @Query("SELECT * FROM sticker_packs WHERE identifier = :identifier LIMIT 1")
    fun observePack(identifier: String): Flow<PackWithStickers?>

    @Transaction
    @Query("SELECT * FROM sticker_packs WHERE identifier = :identifier LIMIT 1")
    suspend fun getPack(identifier: String): PackWithStickers?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPack(pack: StickerPackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStickers(stickers: List<StickerEntity>)

    @Query("DELETE FROM stickers WHERE packIdentifier = :packIdentifier")
    suspend fun deleteStickersForPack(packIdentifier: String)

    @Query("DELETE FROM sticker_packs WHERE identifier = :identifier")
    suspend fun deletePack(identifier: String)

    @Transaction
    suspend fun replacePackWithStickers(pack: StickerPackEntity, stickers: List<StickerEntity>) {
        upsertPack(pack)
        deleteStickersForPack(pack.identifier)
        upsertStickers(stickers)
    }

    @Query("UPDATE sticker_packs SET isAddedToWhatsApp = :added, updatedAt = :updatedAt WHERE identifier = :identifier")
    suspend fun setAddedToWhatsApp(identifier: String, added: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE stickers SET thumbnailFileId = :thumbnailFileId WHERE id = :id")
    suspend fun updateThumbnailFileId(id: String, thumbnailFileId: String?)

    @Query("UPDATE stickers SET thumbnailFilePath = :thumbnailFilePath WHERE id = :id")
    suspend fun updateThumbnailFilePath(id: String, thumbnailFilePath: String)

    @Query("UPDATE stickers SET sourceFilePath = :sourceFilePath WHERE id = :id")
    suspend fun updateSourceFilePath(id: String, sourceFilePath: String)
}
