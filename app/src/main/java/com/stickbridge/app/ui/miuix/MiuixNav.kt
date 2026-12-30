package com.stickbridge.app.ui.miuix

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
import com.stickbridge.app.ui.editor.PackEditorViewModel
import com.stickbridge.app.ui.home.HomeViewModel
import com.stickbridge.app.ui.importer.ImportViewModel
import com.stickbridge.app.ui.navigation.Routes
import com.stickbridge.app.ui.settings.SettingsViewModel
import com.stickbridge.app.ui.setup.SetupScreen
import com.stickbridge.app.ui.setup.SetupViewModel

private const val MIUIX_THEME_ROUTE = "miuix_theme"
private val MiuixEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

@Composable
fun MiuixNav(
    container: AppContainer,
    startOnSetup: Boolean,
    sharedLink: String?,
    onSharedLinkConsumed: () -> Unit
) {
    val navController = rememberNavController()

    LaunchedEffect(sharedLink) {
        if (!sharedLink.isNullOrBlank()) {
            navController.navigate(Routes.importRoute(sharedLink)) { launchSingleTop = true }
            onSharedLinkConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (startOnSetup) Routes.SETUP else Routes.HOME,
        enterTransition = {
            slideInHorizontally(tween(300, easing = MiuixEasing)) { (it * 0.2f).toInt() } + fadeIn(tween(200))
        },
        exitTransition = {
            slideOutHorizontally(tween(300, easing = MiuixEasing)) { -(it * 0.1f).toInt() } + fadeOut(tween(180))
        },
        popEnterTransition = {
            scaleIn(tween(300, easing = MiuixEasing), initialScale = 0.94f) + fadeIn(tween(200))
        },
        popExitTransition = {
            scaleOut(tween(300, easing = MiuixEasing), targetScale = 0.92f) +
                slideOutHorizontally(tween(300, easing = MiuixEasing)) { (it * 0.2f).toInt() } +
                fadeOut(tween(180))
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
                    navController.navigate(Routes.HOME) { popUpTo(Routes.SETUP) { inclusive = true } }
                }
            )
        }

        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container.repository))
            MiuixHomeScreen(
                viewModel = vm,
                onImportClick = { navController.navigate(Routes.importRoute()) },
                onOpenPack = { packId -> navController.navigate(Routes.editorRoute(packId)) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(
            route = Routes.IMPORT,
            arguments = listOf(navArgument("link") { type = NavType.StringType; defaultValue = "" })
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
            MiuixImportScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onImported = { packId ->
                    navController.navigate(Routes.editorRoute(packId)) { popUpTo(Routes.HOME) }
                }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) { backStackEntry ->
            val packId = backStackEntry.arguments?.getString("packId").orEmpty()
            val vm: PackEditorViewModel = viewModel(
                factory = PackEditorViewModel.Factory(packId, container.repository)
            )
            MiuixPackEditorScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSplitComplete = { navController.popBackStack(Routes.HOME, inclusive = false) }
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
            MiuixSettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenTheme = { navController.navigate(MIUIX_THEME_ROUTE) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }

        composable(MIUIX_THEME_ROUTE) {
            val vm: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(
                    settingsStore = container.settingsStore,
                    tokenStore = container.tokenStore,
                    telegramClient = container.telegramClient,
                    repository = container.repository,
                    logger = container.logger
                )
            )
            MiuixThemeScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.ABOUT) {
            MiuixAboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
