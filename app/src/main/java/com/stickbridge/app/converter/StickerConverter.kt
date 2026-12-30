package com.stickbridge.app.converter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.os.Build
import com.stickbridge.app.domain.model.StickerFormat
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

/**
 * Local media conversion pipeline enforcing WhatsApp's official sticker specifications:
 * - Static stickers: WebP, 512x512 (transparent padding, never stretched), < 100 KB
 * - Animated stickers (.tgs / .webm): Animated WebP, 512x512, < 500 KB, with
 *   auto-compression stepper progressively lowering FPS (30 -> 20 -> 15) and WebP quality.
 * - Tray icon: PNG, 96x96, < 50 KB
 */
object StickerConverter {

    const val STICKER_SIZE = 512
    const val TRAY_SIZE = 96
    const val MAX_STATIC_BYTES = 100 * 1024L
    const val MAX_ANIMATED_BYTES = 500 * 1024L
    const val MAX_TRAY_BYTES = 50 * 1024L

    private val FPS_STEPS = listOf(30, 20, 15)
    private val QUALITY_STEPS = listOf(85, 70, 55, 40, 28, 18, 12)

    data class ConversionResult(
        val outputFile: File,
        val fileSizeBytes: Long,
        val usedFps: Int? = null,
        val usedQuality: Int? = null,
        val frameCount: Int = 1
    )

    fun convertStaticSticker(sourceFile: File, outputFile: File): ConversionResult {
        val raw = BitmapFactory.decodeFile(sourceFile.absolutePath)
            ?: throw IllegalStateException("Could not decode image file: ${sourceFile.name}")
        val fitted = fitWithTransparentPadding(raw, STICKER_SIZE)
        if (fitted !== raw) raw.recycle()

        try {
            var lastBytes = ByteArray(0)
            for (quality in listOf(90, 82, 74, 65, 55, 45, 35, 25, 15, 10)) {
                val bytes = compressWebp(fitted, quality)
                lastBytes = bytes
                if (bytes.size < MAX_STATIC_BYTES) {
                    outputFile.parentFile?.mkdirs()
                    outputFile.writeBytes(bytes)
                    return ConversionResult(
                        outputFile = outputFile,
                        fileSizeBytes = bytes.size.toLong(),
                        usedQuality = quality,
                        frameCount = 1
                    )
                }
            }
            // Write smallest attempt if still over limit and let caller warn clearly
            outputFile.parentFile?.mkdirs()
            outputFile.writeBytes(lastBytes)
            throw IllegalStateException(
                "Static sticker exceeded 100 KB even after compression (${lastBytes.size / 1024} KB)."
            )
        } finally {
            fitted.recycle()
        }
    }

    fun convertAnimatedSticker(
        sourceFile: File,
        format: StickerFormat,
        outputFile: File
    ): ConversionResult {
        if (format == StickerFormat.STATIC) {
            return convertStaticToAnimatedWebp(sourceFile, outputFile)
        }

        var lastSize = 0L
        for (fps in FPS_STEPS) {
            val (frames, frameDurationMs) = when (format) {
                StickerFormat.TGS -> TgsFrameRenderer.renderFrames(sourceFile, STICKER_SIZE, fps)
                StickerFormat.WEBM -> WebmFrameExtractor.extractFrames(sourceFile, STICKER_SIZE, fps)
                StickerFormat.STATIC -> error("Handled above")
            }
            try {
                for (quality in QUALITY_STEPS) {
                    val bytes = AnimatedWebpEncoder.encode(frames, frameDurationMs, quality)
                    lastSize = bytes.size.toLong()
                    if (lastSize < MAX_ANIMATED_BYTES) {
                        outputFile.parentFile?.mkdirs()
                        outputFile.writeBytes(bytes)
                        return ConversionResult(
                            outputFile = outputFile,
                            fileSizeBytes = lastSize,
                            usedFps = fps,
                            usedQuality = quality,
                            frameCount = frames.size
                        )
                    }
                }
            } finally {
                frames.forEach { if (!it.isRecycled) it.recycle() }
            }
        }
        throw IllegalStateException(
            "Animated sticker exceeded 500 KB even at 15 FPS / low quality (${lastSize / 1024} KB)."
        )
    }

    /**
     * Converts a static image into a minimal 2-frame animated WebP so mixed Telegram packs
     * (containing both static and animated stickers) still satisfy WhatsApp's rule that
     * all stickers inside an animated pack must be animated WebP.
     */
    private fun convertStaticToAnimatedWebp(sourceFile: File, outputFile: File): ConversionResult {
        val raw = BitmapFactory.decodeFile(sourceFile.absolutePath)
            ?: throw IllegalStateException("Could not decode image file: ${sourceFile.name}")
        val fitted = fitWithTransparentPadding(raw, STICKER_SIZE)
        if (fitted !== raw) raw.recycle()
        try {
            val frames = listOf(fitted, fitted)
            for (quality in QUALITY_STEPS) {
                val bytes = AnimatedWebpEncoder.encode(frames, frameDurationMs = 500, quality = quality)
                if (bytes.size < MAX_ANIMATED_BYTES) {
                    outputFile.parentFile?.mkdirs()
                    outputFile.writeBytes(bytes)
                    return ConversionResult(
                        outputFile = outputFile,
                        fileSizeBytes = bytes.size.toLong(),
                        usedFps = 2,
                        usedQuality = quality,
                        frameCount = 2
                    )
                }
            }
            throw IllegalStateException("Static sticker converted to animated WebP exceeded 500 KB.")
        } finally {
            fitted.recycle()
        }
    }

    fun generateTrayIcon(sourceFile: File, format: StickerFormat, outputFile: File): ConversionResult {
        val rawBitmap = when (format) {
            StickerFormat.TGS -> TgsFrameRenderer.renderPreviewFrame(sourceFile, 256)
            StickerFormat.WEBM -> {
                val (frames, _) = WebmFrameExtractor.extractFrames(sourceFile, 256, fps = 1)
                val first = frames.first()
                frames.drop(1).forEach { it.recycle() }
                first
            }
            StickerFormat.STATIC -> BitmapFactory.decodeFile(sourceFile.absolutePath)
                ?: throw IllegalStateException("Could not decode tray image source: ${sourceFile.name}")
        }

        val trayBitmap = fitWithTransparentPadding(rawBitmap, TRAY_SIZE)
        if (trayBitmap !== rawBitmap) rawBitmap.recycle()

        try {
            // WhatsApp prefers PNG for tray icon (< 50 KB). Fallback to WebP if PNG exceeds 50 KB.
            val pngOut = ByteArrayOutputStream()
            trayBitmap.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
            val pngBytes = pngOut.toByteArray()
            if (pngBytes.size < MAX_TRAY_BYTES) {
                outputFile.parentFile?.mkdirs()
                outputFile.writeBytes(pngBytes)
                return ConversionResult(outputFile, pngBytes.size.toLong())
            }

            // Fallback to WebP with quality stepping
            for (q in listOf(90, 75, 60, 45)) {
                val webpBytes = compressWebp(trayBitmap, q)
                if (webpBytes.size < MAX_TRAY_BYTES) {
                    outputFile.parentFile?.mkdirs()
                    outputFile.writeBytes(webpBytes)
                    return ConversionResult(outputFile, webpBytes.size.toLong(), usedQuality = q)
                }
            }
            throw IllegalStateException("Tray icon exceeded 50 KB limit.")
        } finally {
            trayBitmap.recycle()
        }
    }

    /**
     * Centers [source] inside an exact [targetSize]x[targetSize] transparent ARGB_8888 bitmap
     * while preserving aspect ratio (never stretching).
     */
    fun fitWithTransparentPadding(source: Bitmap, targetSize: Int): Bitmap {
        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val scale = min(
            targetSize.toFloat() / source.width.coerceAtLeast(1).toFloat(),
            targetSize.toFloat() / source.height.coerceAtLeast(1).toFloat()
        )
        val drawWidth = source.width * scale
        val drawHeight = source.height * scale
        val left = (targetSize - drawWidth) / 2f
        val top = (targetSize - drawHeight) / 2f
        val dst = RectF(left, top, left + drawWidth, top + drawHeight)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, null, dst, paint)
        return output
    }

    fun compressWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality.coerceIn(1, 100), out)
        return out.toByteArray()
    }

    /**
     * Generates a clean placeholder sticker bitmap used for the optional built-in Demo Pack
     * so users can preview the editor, drag-to-reorder, auto-chunking, and conversion pipeline
     * immediately without a Telegram Bot Token.
     */
    fun createDemoStickerBitmap(label: String, colorHex: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorHex }
        val rect = RectF(48f, 48f, STICKER_SIZE - 48f, STICKER_SIZE - 48f)
        canvas.drawRoundRect(rect, 96f, 96f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 14f
        }
        canvas.drawRoundRect(rect, 96f, 96f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 190f
        }
        val yOffset = (STICKER_SIZE / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(label, STICKER_SIZE / 2f, yOffset, textPaint)
        return bitmap
    }

    @Suppress("unused")
    private fun unusedMatrixRef() = Matrix()
}
