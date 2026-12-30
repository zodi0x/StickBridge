package com.stickbridge.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stickbridge.app.ui.components.StickBridgeAppIcon
import com.stickbridge.app.ui.theme.LocalMotionPrefs
import com.stickbridge.app.ui.theme.StickBridgeMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated Material 3 Expressive splash screen matching Stitch v3 `splash/code.html`.
 * Auto-advances smoothly once the entrance choreography completes and [isReady] is true.
 */
@Composable
fun SplashScreen(
    isReady: Boolean,
    onFinished: () -> Unit
) {
    val motion = LocalMotionPrefs.current
    val animationsEnabled = motion.transitionsActive
    val wavesActive = motion.wavesActive

    val ringProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val iconProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val orbit1Progress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val orbit2Progress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val orbit3Progress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val titleProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val subProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val badgeProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val holdProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }

    val density = LocalDensity.current
    val titleShiftPx = with(density) { 20.dp.toPx() }
    val subShiftPx = with(density) { 12.dp.toPx() }
    val orbitShiftPx = with(density) { 10.dp.toPx() }
    val floatPx = with(density) { 6.dp.toPx() }
    val bobPx = with(density) { 5.dp.toPx() }

    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            launch {
                ringProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_RING_MS,
                        easing = StickBridgeMotion.SpringOvershootEasing
                    )
                )
            }
            launch {
                iconProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_ICON_MS,
                        delayMillis = StickBridgeMotion.SPLASH_ICON_DELAY_MS,
                        easing = StickBridgeMotion.SpringOvershootEasing
                    )
                )
            }
            launch {
                orbit1Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_ORBIT_MS,
                        delayMillis = StickBridgeMotion.SPLASH_ORBIT_1_DELAY_MS,
                        easing = StickBridgeMotion.SpringOvershootEasing
                    )
                )
            }
            launch {
                orbit2Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_ORBIT_MS,
                        delayMillis = StickBridgeMotion.SPLASH_ORBIT_2_DELAY_MS,
                        easing = StickBridgeMotion.SpringOvershootEasing
                    )
                )
            }
            launch {
                orbit3Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_ORBIT_MS,
                        delayMillis = StickBridgeMotion.SPLASH_ORBIT_3_DELAY_MS,
                        easing = StickBridgeMotion.SpringOvershootEasing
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
                badgeProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_BADGE_MS,
                        delayMillis = StickBridgeMotion.SPLASH_BADGE_DELAY_MS,
                        easing = StickBridgeMotion.SurfaceEnterEasing
                    )
                )
            }
            launch {
                holdProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = StickBridgeMotion.SPLASH_TOTAL_HOLD_MS.toInt(),
                        easing = LinearEasing
                    )
                )
            }
        } else {
            delay(260L)
            holdProgress.snapTo(1f)
        }
    }

    val minAnimationDone = holdProgress.value >= 0.99f
    LaunchedEffect(isReady, minAnimationDone) {
        if (isReady && minAnimationDone) {
            onFinished()
        }
    }

    // Continuous ambient wave / bob / sweep values when Idle Wave Motion is enabled
    val infinite = if (wavesActive) rememberInfiniteTransition(label = "splash_ambient") else null
    val idleFloat = if (infinite != null) {
        val v by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "idle_float"
        )
        v
    } else 0f

    val bob1 = rememberBobValue(infinite, durationMs = 3400, label = "bob_1")
    val bob2 = rememberBobValue(infinite, durationMs = 3800, label = "bob_2")
    val bob3 = rememberBobValue(infinite, durationMs = 3600, label = "bob_3")

    val wave1 = rememberPulseValue(infinite, offsetMs = 0, label = "wave_1")
    val wave2 = rememberPulseValue(infinite, offsetMs = 1133, label = "wave_2")
    val wave3 = rememberPulseValue(infinite, offsetMs = 2266, label = "wave_3")

    val sweepProgress = if (infinite != null) {
        val v by infinite.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 1800,
                    easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "progress_sweep"
        )
        v
    } else 0.5f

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
            // Expressive App Icon Showcase with Triple Concentric Ripples & Orbiting Stickers
            Box(
                modifier = Modifier
                    .size(204.dp)
                    .graphicsLayer {
                        translationY = -floatPx * idleFloat
                    },
                contentAlignment = Alignment.Center
            ) {
                if (wavesActive) {
                    WavePulseRing(
                        progress = wave1,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                    )
                    WavePulseRing(
                        progress = wave2,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                    )
                    WavePulseRing(
                        progress = wave3,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                    )
                }

                // Concentric container ring
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .graphicsLayer {
                            val p = ringProgress.value
                            alpha = p.coerceIn(0f, 1f)
                            val s = 0.55f + (0.45f * p)
                            scaleX = s
                            scaleY = s
                            rotationZ = -8f * (1f - p)
                        }
                        .clip(RoundedCornerShape(32.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    // Authentic StickBridge App Icon
                    StickBridgeAppIcon(
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                val p = iconProgress.value
                                alpha = p.coerceIn(0f, 1f)
                                val s = 0.45f + (0.55f * p)
                                scaleX = s
                                scaleY = s
                                rotationZ = -14f * (1f - p)
                            }
                    )
                }

                // 3 orbiting mini sticker badges matching Stitch v3 layout
                OrbitBadge(
                    emoji = "😺",
                    enterProgress = orbit1Progress.value,
                    bob = bob1,
                    bobPx = bobPx,
                    enterShiftPx = orbitShiftPx,
                    offsetX = (-72).dp,
                    offsetY = (-60).dp
                )
                OrbitBadge(
                    emoji = "🐸",
                    enterProgress = orbit2Progress.value,
                    bob = bob2,
                    bobPx = bobPx,
                    enterShiftPx = orbitShiftPx,
                    offsetX = 74.dp,
                    offsetY = (-52).dp
                )
                OrbitBadge(
                    emoji = "🦆",
                    enterProgress = orbit3Progress.value,
                    bob = bob3,
                    bobPx = bobPx,
                    enterShiftPx = orbitShiftPx,
                    offsetX = 66.dp,
                    offsetY = 58.dp
                )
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
                        alpha = p.coerceIn(0f, 1f)
                        translationY = titleShiftPx * (1f - p)
                        val s = 0.95f + (0.05f * p)
                        scaleX = s
                        scaleY = s
                    }
                )
                Text(
                    text = "Telegram stickers to WhatsApp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer {
                        val p = subProgress.value
                        alpha = p.coerceIn(0f, 1f)
                        translationY = subShiftPx * (1f - p)
                    }
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .graphicsLayer {
                            val p = badgeProgress.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = subShiftPx * (1f - p)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Telegram",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "WhatsApp",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Bottom sweeping progress wave capsule matching Stitch v3
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .width(120.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (wavesActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = sweepProgress * size.width * 1.4f
                        }
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(holdProgress.value.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun WavePulseRing(progress: Float, color: Color) {
    // 0 -> 0.75 expands 0.88 -> 1.65 while fading 0.6 -> 0; 0.75 -> 1 holds transparent
    val activeT = (progress / 0.75f).coerceIn(0f, 1f)
    val scale = 0.88f + (0.77f * activeT)
    val alpha = if (progress < 0.75f) (0.65f * (1f - activeT)) else 0f

    Box(
        modifier = Modifier
            .size(136.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .border(
                width = 1.5.dp,
                color = color,
                shape = RoundedCornerShape(32.dp)
            )
    )
}

@Composable
private fun OrbitBadge(
    emoji: String,
    enterProgress: Float,
    bob: Float,
    bobPx: Float,
    enterShiftPx: Float,
    offsetX: Dp,
    offsetY: Dp
) {
    Surface(
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .size(40.dp)
            .graphicsLayer {
                alpha = enterProgress.coerceIn(0f, 1f)
                val s = 0.3f + (0.7f * enterProgress)
                scaleX = s
                scaleY = s
                translationY = (enterShiftPx * (1f - enterProgress)) - (bobPx * bob)
                rotationZ = 3f * bob
            },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = emoji, fontSize = 20.sp)
        }
    }
}

@Composable
private fun rememberBobValue(
    transition: androidx.compose.animation.core.InfiniteTransition?,
    durationMs: Int,
    label: String
): Float {
    if (transition == null) return 0f
    val v by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = label
    )
    return v
}

@Composable
private fun rememberPulseValue(
    transition: androidx.compose.animation.core.InfiniteTransition?,
    offsetMs: Int,
    label: String
): Float {
    if (transition == null) return 0f
    val v by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 3400,
                easing = StickBridgeMotion.WavePulseEasing
            ),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = androidx.compose.animation.core.StartOffset(offsetMs)
        ),
        label = label
    )
    return v
}

