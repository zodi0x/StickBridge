package com.stickbridge.app.converter

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File

/**
 * Extracts frames from Telegram `.webm` video stickers.
 *
 * Primary path uses sequential [MediaExtractor] + [MediaCodec] decoding (YUV_420_888 Image -> ARGB Bitmap)
 * which avoids the notorious Android [MediaMetadataRetriever.OPTION_CLOSEST] bug on short single-keyframe
 * VP9 `.webm` stickers that returns the same frame repeatedly.
 *
 * Falls back to [MediaMetadataRetriever] only if [MediaCodec] fails on an unsupported device codec.
 */
object WebmFrameExtractor {

    private const val TAG = "StickBridge/Webm"
    private const val MAX_DURATION_MS = 3000L // WhatsApp animated sticker limit
    private const val MAX_FRAMES = 60
    private const val DEQUEUE_TIMEOUT_US = 15_000L

    fun extractFrames(
        webmFile: File,
        targetSize: Int = 512,
        fps: Int = 20
    ): Pair<List<Bitmap>, Int> {
        val codecResult = runCatching {
            extractWithMediaCodec(webmFile, targetSize, fps)
        }.onFailure { err ->
            Log.w(TAG, "MediaCodec extraction failed for ${webmFile.name}, falling back: ${err.message}")
        }.getOrNull()

        if (codecResult != null && codecResult.first.size >= 2) {
            val distinct = countDistinctFrames(codecResult.first)
            Log.i(TAG, "${webmFile.name}: MediaCodec extracted ${codecResult.first.size} frames ($distinct distinct), frameDur=${codecResult.second}ms")
            if (distinct >= 2) {
                return codecResult
            }
            // If somehow MediaCodec only produced identical frames, try retriever too before accepting
            codecResult.first.forEach { if (!it.isRecycled) it.recycle() }
        }

        val fallback = extractWithRetriever(webmFile, targetSize, fps)
        val distinct = countDistinctFrames(fallback.first)
        Log.i(TAG, "${webmFile.name}: Retriever extracted ${fallback.first.size} frames ($distinct distinct), frameDur=${fallback.second}ms")
        return fallback
    }

    private fun extractWithMediaCodec(
        webmFile: File,
        targetSize: Int,
        fps: Int
    ): Pair<List<Bitmap>, Int> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(webmFile.absolutePath)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            var mime = ""
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val m = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (m.startsWith("video/")) {
                    trackIndex = i
                    trackFormat = fmt
                    mime = m
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) {
                throw IllegalStateException("No video track found in ${webmFile.name}")
            }

            extractor.selectTrack(trackIndex)
            val rawDurationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                3_000_000L
            }
            val durationUs = rawDurationUs.coerceIn(200_000L, MAX_DURATION_MS * 1000L)
            val targetIntervalUs = (1_000_000L / fps.coerceIn(1, 30)).coerceAtLeast(33_000L)

            // Prefer flexible YUV420 output so getOutputImage() works reliably across devices
            trackFormat.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var nextSamplePtsUs = 0L
            var firstPtsUs = -1L
            var lastPtsUs = 0L
            val frames = ArrayList<Bitmap>(MAX_FRAMES)

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex)
                        if (inBuffer != null) {
                            val sampleSize = extractor.readSampleData(inBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                if (pts > durationUs + 250_000L) {
                                    codec.queueInputBuffer(
                                        inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    inputDone = true
                                } else {
                                    codec.queueInputBuffer(inIndex, 0, sampleSize, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, DEQUEUE_TIMEOUT_US)
                when {
                    outIndex >= 0 -> {
                        val ptsUs = bufferInfo.presentationTimeUs
                        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        if (bufferInfo.size > 0 && frames.size < MAX_FRAMES) {
                            if (firstPtsUs < 0L) firstPtsUs = ptsUs
                            val relPtsUs = (ptsUs - firstPtsUs).coerceAtLeast(0L)
                            if (relPtsUs <= durationUs && relPtsUs >= nextSamplePtsUs) {
                                val image = runCatching { codec.getOutputImage(outIndex) }.getOrNull()
                                if (image != null) {
                                    val rawBmp = yuvImageToBitmap(image)
                                    image.close()
                                    val fitted = StickerConverter.fitWithTransparentPadding(rawBmp, targetSize)
                                    if (fitted !== rawBmp) rawBmp.recycle()
                                    frames.add(fitted)
                                    lastPtsUs = relPtsUs
                                    nextSamplePtsUs = relPtsUs + targetIntervalUs
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (isEos || frames.size >= MAX_FRAMES) {
                            outputDone = true
                        }
                    }
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (inputDone) {
                            // No more buffers coming; break if drained
                            outputDone = true
                        }
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        // Format updated automatically for getOutputImage()
                    }
                }
            }

            if (frames.isEmpty()) {
                throw IllegalStateException("MediaCodec produced 0 frames for ${webmFile.name}")
            }
            if (frames.size == 1) {
                frames.add(frames.first().copy(Bitmap.Config.ARGB_8888, false))
            }
            val spanMs = (lastPtsUs / 1000L).coerceAtLeast((durationUs / 1000L).coerceAtLeast(200L))
            val frameDurationMs = (spanMs / frames.size).toInt().coerceIn(16, 200)
            return Pair(frames, frameDurationMs)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Converts any YUV_420_888 [Image] (I420, NV12, NV21, YV12) into an ARGB_8888 [Bitmap]
     * respecting exact cropRect, rowStride, and pixelStride.
     */
    private fun yuvImageToBitmap(image: Image): Bitmap {
        require(image.format == ImageFormat.YUV_420_888) {
            "Unsupported Image format: ${image.format}"
        }
        val crop = image.cropRect
        val width = crop.width().coerceAtLeast(1)
        val height = crop.height().coerceAtLeast(1)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer.duplicate()
        val uBuf = uPlane.buffer.duplicate()
        val vBuf = vPlane.buffer.duplicate()

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride

        val pixels = IntArray(width * height)
        var outPos = 0

        for (row in 0 until height) {
            val imgY = crop.top + row
            val yRowOffset = imgY * yRowStride
            val uvRow = imgY / 2
            val uRowOffset = uvRow * uRowStride
            val vRowOffset = uvRow * vRowStride

            for (col in 0 until width) {
                val imgX = crop.left + col
                val yIdx = yRowOffset + imgX * yPixelStride
                val uvCol = imgX / 2
                val uIdx = uRowOffset + uvCol * uPixelStride
                val vIdx = vRowOffset + uvCol * vPixelStride

                val y = (yBuf.get(yIdx).toInt() and 0xFF) - 16
                val u = (uBuf.get(uIdx).toInt() and 0xFF) - 128
                val v = (vBuf.get(vIdx).toInt() and 0xFF) - 128

                val yVal = if (y < 0) 0 else y
                val r = ((1192 * yVal + 1634 * v) shr 10).coerceIn(0, 255)
                val g = ((1192 * yVal - 833 * v - 400 * u) shr 10).coerceIn(0, 255)
                val b = ((1192 * yVal + 2066 * u) shr 10).coerceIn(0, 255)

                pixels[outPos++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    private fun extractWithRetriever(
        webmFile: File,
        targetSize: Int,
        fps: Int
    ): Pair<List<Bitmap>, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(webmFile.absolutePath)
            val rawDurationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 1500L
            val durationMs = rawDurationMs.coerceIn(200L, MAX_DURATION_MS)
            val frameCount = ((durationMs / 1000.0) * fps).toInt().coerceIn(2, MAX_FRAMES)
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
                frames.add(frames.first().copy(Bitmap.Config.ARGB_8888, false))
            }
            Pair(frames, frameDurationMs)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun countDistinctFrames(frames: List<Bitmap>): Int {
        if (frames.isEmpty()) return 0
        val hashes = HashSet<Int>()
        for (bmp in frames) {
            var h = 17
            val stepX = (bmp.width / 8).coerceAtLeast(1)
            val stepY = (bmp.height / 8).coerceAtLeast(1)
            var y = stepY / 2
            while (y < bmp.height) {
                var x = stepX / 2
                while (x < bmp.width) {
                    h = 31 * h + bmp.getPixel(x, y)
                    x += stepX
                }
                y += stepY
            }
            hashes.add(h)
        }
        return hashes.size
    }
}
