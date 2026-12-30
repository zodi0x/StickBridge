package com.stickbridge.app.converter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * Renders Telegram `.tgs` animated stickers (gzip-compressed Lottie JSON)
 * into a sequence of 512x512 transparent Bitmaps for animated WebP encoding.
 */
object TgsFrameRenderer {

    private const val MAX_DURATION_MS = 3000f // WhatsApp max animated sticker duration

    fun renderFrames(
        tgsFile: File,
        targetSize: Int = 512,
        fps: Int = 20
    ): Pair<List<Bitmap>, Int> {
        val json = tgsFile.inputStream().use { raw ->
            GZIPInputStream(raw).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        val result = LottieCompositionFactory.fromJsonStringSync(json, tgsFile.name)
        val composition = result.value
            ?: throw IllegalStateException("Failed to parse .tgs Lottie JSON: ${result.exception?.message}")

        val durationMs = composition.duration.coerceIn(200f, MAX_DURATION_MS)
        val frameCount = ((durationMs / 1000f) * fps).toInt().coerceIn(2, 60)
        val frameDurationMs = (durationMs / frameCount).toInt().coerceAtLeast(16)

        val drawable = LottieDrawable().apply {
            setComposition(composition)
            renderMode = com.airbnb.lottie.RenderMode.SOFTWARE
            enableMergePathsForKitKatAndAbove(true)
            setBounds(0, 0, targetSize, targetSize)
        }

        val startFrame = composition.startFrame
        val endFrame = composition.endFrame
        val frameSpan = (endFrame - startFrame).coerceAtLeast(1f)

        val frames = ArrayList<Bitmap>(frameCount)
        for (i in 0 until frameCount) {
            val progress = if (frameCount <= 1) 0f else i.toFloat() / (frameCount - 1).toFloat()
            drawable.setFrame((startFrame + progress * frameSpan).toInt())
            drawable.progress = progress
            val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            drawable.draw(canvas)
            frames.add(bitmap)
        }

        return Pair(frames, frameDurationMs)
    }

    fun renderPreviewFrame(tgsFile: File, targetSize: Int = 512): Bitmap {
        val (frames, _) = renderFrames(tgsFile, targetSize = targetSize, fps = 1)
        val first = frames.first()
        frames.drop(1).forEach { it.recycle() }
        return first
    }
}
