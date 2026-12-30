package com.stickbridge.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.stickbridge.app.domain.model.AppSettings
import com.stickbridge.app.domain.model.AppThemeMode
import com.stickbridge.app.ui.navigation.StickBridgeNav
import com.stickbridge.app.ui.splash.SplashScreen
import com.stickbridge.app.ui.theme.StickBridgeMotion
import com.stickbridge.app.ui.theme.StickBridgeTheme
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {

    private var pendingSharedLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureCoilForAnimatedWebp()

        pendingSharedLink = extractSharedText(intent)
        val container = (application as StickBridgeApp).container

        setContent {
            val settings by container.settingsStore.settingsFlow
                .collectAsStateWithLifecycle(
                    initialValue = AppSettings(
                        themeMode = AppThemeMode.DARK,
                        dynamicColors = true,
                        oledMode = false
                    )
                )

            var startOnSetup by remember { mutableStateOf<Boolean?>(null) }
            // Skip splash hold when arriving directly via Telegram Share Sheet so sharing feels instant
            var showSplash by remember { mutableStateOf(pendingSharedLink.isNullOrBlank()) }
            LaunchedEffect(Unit) {
                val savedSettings = container.settingsStore.settingsFlow.first()
                val existingPacks = container.repository.allPacksFlow.first()
                // Only show onboarding on true fresh installs with no existing packs
                startOnSetup = !savedSettings.hasCompletedOnboarding &&
                    existingPacks.isEmpty() &&
                    pendingSharedLink.isNullOrBlank()
            }

            StickBridgeTheme(
                themeMode = settings.themeMode,
                dynamicColors = settings.dynamicColors,
                oledMode = settings.oledMode
            ) {
                AnimatedContent(
                    targetState = showSplash || startOnSetup == null,
                    transitionSpec = {
                        (fadeIn(
                            animationSpec = tween(
                                durationMillis = StickBridgeMotion.SURFACE_ENTER_MS,
                                easing = StickBridgeMotion.SurfaceEnterEasing
                            )
                        ) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(
                                durationMillis = StickBridgeMotion.SURFACE_ENTER_MS,
                                easing = StickBridgeMotion.SurfaceEnterEasing
                            )
                        )) togetherWith fadeOut(
                            animationSpec = tween(
                                durationMillis = StickBridgeMotion.SURFACE_EXIT_MS,
                                easing = StickBridgeMotion.SurfaceExitEasing
                            )
                        )
                    },
                    label = "splash_to_app"
                ) { isSplashVisible ->
                    if (isSplashVisible) {
                        SplashScreen(
                            isReady = startOnSetup != null,
                            onFinished = { showSplash = false }
                        )
                    } else {
                        StickBridgeNav(
                            container = container,
                            startOnSetup = startOnSetup ?: false,
                            sharedLink = pendingSharedLink,
                            onSharedLinkConsumed = { pendingSharedLink = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedText(intent)?.let { shared ->
            pendingSharedLink = shared
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            return intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun configureCoilForAnimatedWebp() {
        val loader = ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(false)
            .allowHardware(false)
            .build()
        Coil.setImageLoader(loader)
    }
}
