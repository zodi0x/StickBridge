package com.stickbridge.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stickbridge.app.AppContainer
import com.stickbridge.app.ui.about.AboutScreen
import com.stickbridge.app.ui.editor.PackEditorScreen
import com.stickbridge.app.ui.editor.PackEditorViewModel
import com.stickbridge.app.ui.home.HomeScreen
import com.stickbridge.app.ui.home.HomeViewModel
import com.stickbridge.app.ui.importer.ImportScreen
import com.stickbridge.app.ui.importer.ImportViewModel
import com.stickbridge.app.ui.settings.SettingsScreen
import com.stickbridge.app.ui.settings.SettingsViewModel
import com.stickbridge.app.ui.setup.SetupScreen
import com.stickbridge.app.ui.setup.SetupViewModel

import com.stickbridge.app.ui.theme.StickBridgeMotion

object Routes {
    const val SETUP = "setup"
    const val HOME = "home"
    const val IMPORT = "import?link={link}"
    const val EDITOR = "editor/{packId}"
    const val SETTINGS = "settings"
    const val ABOUT = "about"

    fun importRoute(link: String = ""): String = "import?link=${Uri.encode(link)}"
    fun editorRoute(packId: String): String = "editor/${Uri.encode(packId)}"
}

@Composable
fun StickBridgeNav(
    container: AppContainer,
    startOnSetup: Boolean,
    sharedLink: String?,
    onSharedLinkConsumed: () -> Unit
) {
    val navController = rememberNavController()

    LaunchedEffect(sharedLink) {
        if (!sharedLink.isNullOrBlank()) {
            navController.navigate(Routes.importRoute(sharedLink)) {
                launchSingleTop = true
            }
            onSharedLinkConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (startOnSetup) Routes.SETUP else Routes.HOME,
        enterTransition = {
            slideInHorizontally(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_ENTER_MS,
                    easing = StickBridgeMotion.SurfaceEnterEasing
                ),
                initialOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() }
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_ENTER_MS,
                    easing = StickBridgeMotion.SurfaceEnterEasing
                )
            )
        },
        exitTransition = {
            slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_EXIT_MS,
                    easing = StickBridgeMotion.SurfaceExitEasing
                ),
                targetOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_EXIT_MS,
                    easing = StickBridgeMotion.SurfaceExitEasing
                )
            )
        },
        popEnterTransition = {
            scaleIn(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_ENTER_MS,
                    easing = StickBridgeMotion.SurfaceEnterEasing
                ),
                initialScale = 0.94f
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_ENTER_MS,
                    easing = StickBridgeMotion.SurfaceEnterEasing
                )
            )
        },
        popExitTransition = {
            scaleOut(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_EXIT_MS,
                    easing = StickBridgeMotion.SurfaceExitEasing
                ),
                targetScale = 0.92f
            ) + slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_EXIT_MS,
                    easing = StickBridgeMotion.SurfaceExitEasing
                ),
                targetOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() }
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = StickBridgeMotion.SURFACE_EXIT_MS,
                    easing = StickBridgeMotion.SurfaceExitEasing
                )
            )
        }
    ) {
        composable(Routes.SETUP) {
            val vm: SetupViewModel = viewModel(
                factory = SetupViewModel.Factory(
                    settingsStore = container.settingsStore,
                    tokenStore = container.tokenStore,
                    telegramClient = container.telegramClient,
                    logger = container.logger
                )
            )
            SetupScreen(
                viewModel = vm,
                onComplete = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SETUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container.repository))
            HomeScreen(
                viewModel = vm,
                onImportClick = { navController.navigate(Routes.importRoute()) },
                onOpenPack = { packId -> navController.navigate(Routes.editorRoute(packId)) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(
            route = Routes.IMPORT,
            arguments = listOf(
                navArgument("link") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val initialLink = backStackEntry.arguments?.getString("link").orEmpty()
            val vm: ImportViewModel = viewModel(
                factory = ImportViewModel.Factory(
                    repository = container.repository,
                    tokenStore = container.tokenStore,
                    settingsStore = container.settingsStore,
                    initialLink = initialLink
                )
            )
            ImportScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onImported = { packId ->
                    navController.navigate(Routes.editorRoute(packId)) {
                        popUpTo(Routes.HOME)
                    }
                }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(
                navArgument("packId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val packId = backStackEntry.arguments?.getString("packId").orEmpty()
            val vm: PackEditorViewModel = viewModel(
                factory = PackEditorViewModel.Factory(
                    packIdentifier = packId,
                    repository = container.repository
                )
            )
            PackEditorScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSplitComplete = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            )
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(
                    settingsStore = container.settingsStore,
                    tokenStore = container.tokenStore,
                    telegramClient = container.telegramClient,
                    repository = container.repository,
                    logger = container.logger
                )
            )
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
