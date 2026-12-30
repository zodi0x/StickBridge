package com.stickbridge.app.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Motion tokens exported from StickBridge's Stitch design system (`stickbridge_design_system.md`).
 */
object StickBridgeMotion {
    const val STATE_CHANGE_MS = 120
    const val SURFACE_ENTER_MS = 280
    const val SURFACE_EXIT_MS = 180

    val StateChangeEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val SurfaceEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val SurfaceExitEasing = CubicBezierEasing(0.3f, 0.0f, 1.0f, 1.0f)

    // Splash choreography timings (matching splash/code.html)
    const val SPLASH_RING_MS = 520
    const val SPLASH_ICON_MS = 560
    const val SPLASH_ICON_DELAY_MS = 80
    const val SPLASH_TITLE_MS = 480
    const val SPLASH_TITLE_DELAY_MS = 200
    const val SPLASH_SUBTITLE_MS = 480
    const val SPLASH_SUBTITLE_DELAY_MS = 300
    const val SPLASH_TOTAL_HOLD_MS = 1150L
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
