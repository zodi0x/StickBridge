package com.stickbridge.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.stickbridge.app.domain.model.AppSettings
import com.stickbridge.app.ui.navigation.StickBridgeNav
import com.stickbridge.app.ui.theme.StickBridgeTheme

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
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            StickBridgeTheme(
                themeMode = settings.themeMode,
                dynamicColors = settings.dynamicColors
            ) {
                StickBridgeNav(
                    container = container,
                    sharedLink = pendingSharedLink,
                    onSharedLinkConsumed = { pendingSharedLink = null }
                )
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
