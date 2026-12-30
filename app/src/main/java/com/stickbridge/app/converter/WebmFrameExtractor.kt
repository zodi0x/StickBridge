package com.stickbridge.app.converter

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.File

/**
 * Extracts frames from Telegram `.webm` video stickers using Android's MediaMetadataRetriever
 * and returns them scaled cleanly to a 512x512 transparent canvas.
 */
object WebmFrameExtractor {

    private const val MAX_DURATION_MS = 3000L // WhatsApp animated sticker limit

    fun extractFrames(
        webmFile: File,
        targetSize: Int = 512,
        fps: Int = 20
    ): Pair<List<Bitmap>, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(webmFile.absolutePath)
            val rawDurationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 1500L
            val durationMs = rawDurationMs.coerceIn(200L, MAX_DURATION_MS)
            val frameCount = ((durationMs / 1000.0) * fps).toInt().coerceIn(2, 60)
            val durationUs = durationMs * 1000L
            val stepUs = (durationUs / frameCount).coerceAtLeast(16_000L)
            val frameDurationMs = (durationMs / frameCount).toInt().coerceAtLeast(16)

            val frames = ArrayList<Bitmap>(frameCount)
            for (i in 0 until frameCount) {
                val timeUs = (i * stepUs).coerceAtMost((durationUs - 1_000L).coerceAtLeast(0L))
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val fitted = StickerConverter.fitWithTransparentPadding(raw, targetSize)
                    if (fitted !== raw) raw.recycle()
                    frames.add(fitted)
                }
            }

            if (frames.isEmpty()) {
                throw IllegalStateException("No video frames could be extracted from ${webmFile.name}.")
            }
            if (frames.size == 1) {
                // Guarantee at least 2 frames for animated WebP container
                frames.add(frames.first().copy(Bitmap.Config.ARGB_8888, false))
            }
            Pair(frames, frameDurationMs)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
