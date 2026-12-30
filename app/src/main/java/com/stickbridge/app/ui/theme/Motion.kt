package com.stickbridge.app.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Runtime motion & haptic preferences shared across all screens via [LocalMotionPrefs].
 */
@Immutable
data class MotionPrefs(
    val idleWaveMotion: Boolean = true,
    val expressiveTransitions: Boolean = true,
    val hapticFeedback: Boolean = true,
    val systemAnimationsEnabled: Boolean = true
) {
    val wavesActive: Boolean get() = idleWaveMotion && systemAnimationsEnabled
    val transitionsActive: Boolean get() = expressiveTransitions && systemAnimationsEnabled
}

val LocalMotionPrefs = compositionLocalOf { MotionPrefs() }

/**
 * Motion tokens exported from StickBridge's Stitch v3 design system.
 */
object StickBridgeMotion {
    const val STATE_CHANGE_MS = 120
    const val SURFACE_ENTER_MS = 280
    const val SURFACE_EXIT_MS = 180
    const val ACCORDION_EXPAND_MS = 280
    const val ACCORDION_CHEVRON_MS = 260
    const val PANEL_IN_MS = 260
    const val CARD_SPRING_IN_MS = 420
    const val TILE_SETTLE_MS = 320
    const val WAVE_DURATION_MS = 14_000

    val StateChangeEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val SurfaceEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val SurfaceExitEasing = CubicBezierEasing(0.3f, 0.0f, 1.0f, 1.0f)
    val SpringOvershootEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1.0f)
    val WavePulseEasing = CubicBezierEasing(0.2f, 0.6f, 0.3f, 1.0f)

    // Splash choreography timings (matching Stitch v3 splash/code.html)
    const val SPLASH_RING_MS = 680
    const val SPLASH_ICON_MS = 640
    const val SPLASH_ICON_DELAY_MS = 110
    const val SPLASH_ORBIT_MS = 520
    const val SPLASH_ORBIT_1_DELAY_MS = 240
    const val SPLASH_ORBIT_2_DELAY_MS = 340
    const val SPLASH_ORBIT_3_DELAY_MS = 440
    const val SPLASH_TITLE_MS = 560
    const val SPLASH_TITLE_DELAY_MS = 260
    const val SPLASH_SUBTITLE_MS = 520
    const val SPLASH_SUBTITLE_DELAY_MS = 380
    const val SPLASH_BADGE_MS = 480
    const val SPLASH_BADGE_DELAY_MS = 480
    const val SPLASH_TOTAL_HOLD_MS = 1450L
}

@Composable
fun rememberAnimationsEnabled(): Boolean = remember {
    runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
}

/**
 * Applies Stitch's tactile `active:scale-95` press feedback (`120ms`, `cubic-bezier(0.2, 0, 0, 1)`).
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    targetScale: Float = 0.95f
): Modifier {
    val motion = LocalMotionPrefs.current
    if (!motion.transitionsActive) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) targetScale else 1f,
        animationSpec = tween(
            durationMillis = StickBridgeMotion.STATE_CHANGE_MS,
            easing = StickBridgeMotion.StateChangeEasing
        ),
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
