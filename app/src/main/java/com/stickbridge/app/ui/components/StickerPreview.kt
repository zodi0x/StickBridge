package com.stickbridge.app.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import coil.request.repeatCount
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.stickbridge.app.domain.model.StickerFormat
import com.stickbridge.app.domain.model.StickerItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * Renders the best available preview for a [StickerItem]:
 * 1. Converted WebP (animated or static) with infinite looping & cache-busting
 * 2. Live Lottie animation for downloaded `.tgs` files
 * 3. Downloaded static source image (`.webp` / `.png`)
 * 4. Downloaded Telegram thumbnail (so unconverted stickers show real artwork, not just emojis)
 * 5. Emoji fallback while preview is loading
 */
@Composable
fun StickerPreview(
    item: StickerItem,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val convertedFile = remember(item.convertedFilePath, item.fileSizeBytes) {
        item.convertedFilePath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    }
    val sourceFile = remember(item.sourceFilePath) {
        item.sourceFilePath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    }
    val thumbFile = remember(item.thumbnailFilePath) {
        item.thumbnailFilePath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    }

    when {
        convertedFile != null -> {
            val request = remember(convertedFile.absolutePath, convertedFile.lastModified(), convertedFile.length()) {
                ImageRequest.Builder(context)
                    .data(convertedFile)
                    .memoryCacheKey("${convertedFile.absolutePath}_${convertedFile.lastModified()}_${convertedFile.length()}")
                    .diskCacheKey("${convertedFile.absolutePath}_${convertedFile.lastModified()}_${convertedFile.length()}")
                    .crossfade(false)
                    .allowHardware(false)
                    .apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            repeatCount(android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE)
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Fit
            )
        }

        sourceFile != null && item.format == StickerFormat.TGS -> {
            TgsLivePreview(
                tgsFile = sourceFile,
                fallbackThumb = thumbFile,
                fallbackEmoji = item.emojis.firstOrNull() ?: "🙂",
                contentDescription = contentDescription,
                modifier = modifier
            )
        }

        sourceFile != null && item.format == StickerFormat.STATIC -> {
            val request = remember(sourceFile.absolutePath, sourceFile.lastModified()) {
                ImageRequest.Builder(context)
                    .data(sourceFile)
                    .crossfade(false)
                    .allowHardware(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Fit
            )
        }

        thumbFile != null -> {
            val request = remember(thumbFile.absolutePath, thumbFile.lastModified()) {
                ImageRequest.Builder(context)
                    .data(thumbFile)
                    .crossfade(false)
                    .allowHardware(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Fit
            )
        }

        else -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = item.emojis.firstOrNull() ?: "🙂",
                    style = MaterialTheme.typography.headlineLarge
                )
            }
        }
    }
}

@Composable
private fun TgsLivePreview(
    tgsFile: File,
    fallbackThumb: File?,
    fallbackEmoji: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val composition by produceState<LottieComposition?>(initialValue = null, key1 = tgsFile.absolutePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val json = tgsFile.inputStream().use { raw ->
                    GZIPInputStream(raw).bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                LottieCompositionFactory.fromJsonStringSync(json, tgsFile.name).value
            }.getOrNull()
        }
    }

    if (composition != null) {
        val progress by animateLottieCompositionAsState(
            composition = composition,
            iterations = LottieConstants.IterateForever
        )
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else if (fallbackThumb != null) {
        AsyncImage(
            model = fallbackThumb,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = fallbackEmoji, style = MaterialTheme.typography.headlineLarge)
        }
    }
}
