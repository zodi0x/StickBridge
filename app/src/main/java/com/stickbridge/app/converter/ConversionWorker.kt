package com.stickbridge.app.converter

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.stickbridge.app.StickBridgeApp

/**
 * Background WorkManager worker that converts a sticker pack's selected stickers
 * into WhatsApp-compliant WebP assets and updates contents.json.
 */
class ConversionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val packId = inputData.getString(KEY_PACK_ID) ?: return Result.failure()
        val app = applicationContext as? StickBridgeApp ?: return Result.failure()

        return try {
            app.container.repository.convertPack(packId)
            Result.success(workDataOf(KEY_PACK_ID to packId))
        } catch (e: Exception) {
            app.container.logger.error("Worker", "Conversion worker failed for $packId", e)
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Unknown conversion error")))
        }
    }

    companion object {
        const val KEY_PACK_ID = "pack_id"
        const val KEY_ERROR = "error"

        fun enqueue(context: Context, packIdentifier: String) {
            val request = OneTimeWorkRequestBuilder<ConversionWorker>()
                .setInputData(workDataOf(KEY_PACK_ID to packIdentifier))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "convert_$packIdentifier",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
