package com.stickbridge.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stickbridge.app.ui.theme.StickBridgeMotion
import com.stickbridge.app.ui.theme.rememberAnimationsEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated Material 3 Expressive splash screen matching Stitch `splash/code.html`.
 * Auto-advances smoothly once the entrance choreography completes and [isReady] is true.
 */
@Composable
fun SplashScreen(
    isReady: Boolean,
    onFinished: () -> Unit
) {
    val animationsEnabled = rememberAnimationsEnabled()

    val ringProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val iconProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val titleProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val subProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val barProgress = remember { Animatable(if (animationsEnabled) 0.08f else 1f) }

    val density = LocalDensity.current
    val titleShiftPx = with(density) { 16.dp.toPx() }
    val subShiftPx = with(density) { 10.dp.toPx() }

    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            launch {
                ringProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_RING_MS,
                        easing = StickBridgeMotion.SurfaceEnterEasing
                    )
                )
            }
            launch {
                iconProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_ICON_MS,
                        delayMillis = StickBridgeMotion.SPLASH_ICON_DELAY_MS,
                        easing = StickBridgeMotion.SurfaceEnterEasing
                    )
                )
            }
            launch {
                titleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_TITLE_MS,
                        delayMillis = StickBridgeMotion.SPLASH_TITLE_DELAY_MS,
                        easing = StickBridgeMotion.SurfaceEnterEasing
                    )
                )
            }
            launch {
                subProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_SUBTITLE_MS,
                        delayMillis = StickBridgeMotion.SPLASH_SUBTITLE_DELAY_MS,
                        easing = StickBridgeMotion.SurfaceEnterEasing
                    )
                )
            }
            launch {
                barProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_TOTAL_HOLD_MS.toInt(),
                        easing = StickBridgeMotion.SurfaceEnterEasing
                    )
                )
            }
            delay(StickBridgeMotion.SPLASH_TOTAL_HOLD_MS)
        } else {
            delay(280L)
        }
    }

    val minAnimationDone = barProgress.value >= 0.99f
    LaunchedEffect(isReady, minAnimationDone) {
        if (isReady && minAnimationDone) {
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        // Centered animated brand lockup
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Concentric Material 3 Expressive emblem
            Box(
                modifier = Modifier
                    .size(128.dp)
                    .graphicsLayer {
                        val p = ringProgress.value
                        alpha = p
                        val s = 0.72f + (0.28f * p)
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer {
                            val p = iconProgress.value
                            alpha = p
                            val s = 0.60f + (0.40f * p)
                            scaleX = s
                            scaleY = s
                            rotationZ = -12f * (1f - p)
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "StickBridge",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "StickBridge",
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-0.4).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.graphicsLayer {
                        val p = titleProgress.value
                        alpha = p
                        translationY = titleShiftPx * (1f - p)
                    }
                )
                Text(
                    text = "Telegram stickers to WhatsApp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer {
                        val p = subProgress.value
                        alpha = p
                        translationY = subShiftPx * (1f - p)
                    }
                )
            }
        }

        // Bottom slim progress indicator
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .width(112.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barProgress.value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Spacer(Modifier.height(1.dp))
    }
}
