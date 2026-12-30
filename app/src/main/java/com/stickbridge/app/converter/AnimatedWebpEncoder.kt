package com.stickbridge.app.converter

import android.graphics.Bitmap
import android.os.Build
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin RIFF/VP8X/ANIM/ANMF animated WebP muxer.
 *
 * Encodes each Bitmap frame using Android's built-in WebP encoder, extracts its
 * VP8/VP8L (and optional ALPH) payload chunk, and packs all frames into a valid
 * animated WebP container accepted by WhatsApp.
 */
object AnimatedWebpEncoder {

    private data class FramePayload(
        val width: Int,
        val height: Int,
        val hasAlpha: Boolean,
        val payloadBytes: ByteArray // ALPH (if present) + VP8/VP8L chunk(s)
    )

    fun encode(
        frames: List<Bitmap>,
        frameDurationMs: Int,
        quality: Int
    ): ByteArray {
        require(frames.isNotEmpty()) { "At least one frame is required to encode animated WebP." }
        val width = frames.first().width
        val height = frames.first().height
        var anyAlpha = false

        val encodedFrames = frames.map { frame ->
            val rawWebp = compressFrameToWebp(frame, quality)
            val payload = extractChunksFromWebp(rawWebp)
            if (payload.hasAlpha) anyAlpha = true
            FramePayload(
                width = frame.width,
                height = frame.height,
                hasAlpha = payload.hasAlpha,
                payloadBytes = payload.bytes
            )
        }

        val body = ByteArrayOutputStream()

        // 1. VP8X chunk (10 bytes payload)
        val vp8xFlags = 0x02 or (if (anyAlpha) 0x10 else 0x00) // Animation bit | Alpha bit
        val vp8x = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(vp8xFlags.toByte())
            put(0)
            put(0)
            put(0)
            putUInt24LE(width - 1)
            putUInt24LE(height - 1)
        }.array()
        writeChunk(body, "VP8X", vp8x)

        // 2. ANIM chunk (6 bytes payload: BGRA background color + loop count 0 = infinite)
        val anim = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x00000000) // transparent background
            putShort(0) // infinite loop
        }.array()
        writeChunk(body, "ANIM", anim)

        // 3. ANMF chunks (16-byte header + frame chunk payload)
        val maxPerFrame = (10_000 / encodedFrames.size).coerceAtLeast(16)
        val clampedDuration = frameDurationMs.coerceIn(16, maxPerFrame)
        for (frame in encodedFrames) {
            val anmfStream = ByteArrayOutputStream(16 + frame.payloadBytes.size)
            val header = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
                putUInt24LE(0) // frame X / 2
                putUInt24LE(0) // frame Y / 2
                putUInt24LE(frame.width - 1)
                putUInt24LE(frame.height - 1)
                putUInt24LE(clampedDuration)
                // bit 1 (0x02) = do not blend (replace previous frame cleanly), bit 0 = dispose to background (1)
                put(0x03.toByte())
            }.array()
            anmfStream.write(header)
            anmfStream.write(frame.payloadBytes)
            writeChunk(body, "ANMF", anmfStream.toByteArray())
        }

        val bodyBytes = body.toByteArray()
        val riffStream = ByteArrayOutputStream(12 + bodyBytes.size)
        val riffHeader = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(4 + bodyBytes.size) // "WEBP" + body
            put("WEBP".toByteArray(Charsets.US_ASCII))
        }.array()
        riffStream.write(riffHeader)
        riffStream.write(bodyBytes)
        return riffStream.toByteArray()
    }

    private fun compressFrameToWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality.coerceIn(10, 100), out)
        return out.toByteArray()
    }

    private data class ExtractedPayload(val bytes: ByteArray, val hasAlpha: Boolean)

    private fun extractChunksFromWebp(webpBytes: ByteArray): ExtractedPayload {
        if (webpBytes.size < 12) {
            throw IllegalStateException("Encoded WebP frame is too small (${webpBytes.size} bytes).")
        }
        val out = ByteArrayOutputStream()
        var hasAlpha = false
        var pos = 12 // skip RIFF + size + WEBP

        while (pos + 8 <= webpBytes.size) {
            val tag = String(webpBytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = readUInt32LE(webpBytes, pos + 4)
            val paddedSize = chunkSize + (chunkSize and 1)
            val chunkEnd = (pos + 8 + paddedSize).coerceAtMost(webpBytes.size)

            when (tag) {
                "ALPH" -> {
                    hasAlpha = true
                    out.write(webpBytes, pos, chunkEnd - pos)
                }
                "VP8 ", "VP8L" -> {
                    out.write(webpBytes, pos, chunkEnd - pos)
                }
                "VP8X" -> {
                    if (pos + 8 < webpBytes.size) {
                        val flags = webpBytes[pos + 8].toInt() and 0xFF
                        if ((flags and 0x10) != 0) hasAlpha = true
                    }
                }
            }
            pos += 8 + paddedSize
        }

        val result = out.toByteArray()
        if (result.isEmpty()) {
            throw IllegalStateException("Could not extract VP8/VP8L bitstream from WebP frame.")
        }
        return ExtractedPayload(result, hasAlpha)
    }

    private fun writeChunk(out: ByteArrayOutputStream, fourCc: String, data: ByteArray) {
        val header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(fourCc.toByteArray(Charsets.US_ASCII))
            putInt(data.size)
        }.array()
        out.write(header)
        out.write(data)
        if ((data.size and 1) == 1) {
            out.write(0)
        }
    }

    private fun ByteBuffer.putUInt24LE(value: Int) {
        put((value and 0xFF).toByte())
        put(((value ushr 8) and 0xFF).toByte())
        put(((value ushr 16) and 0xFF).toByte())
    }

    private fun readUInt32LE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
