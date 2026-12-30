package com.stickbridge.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stickbridge.app.AppContainer
import com.stickbridge.app.ui.editor.PackEditorScreen
import com.stickbridge.app.ui.editor.PackEditorViewModel
import com.stickbridge.app.ui.home.HomeScreen
import com.stickbridge.app.ui.home.HomeViewModel
import com.stickbridge.app.ui.importer.ImportScreen
import com.stickbridge.app.ui.importer.ImportViewModel
import com.stickbridge.app.ui.settings.SettingsScreen
import com.stickbridge.app.ui.settings.SettingsViewModel

object Routes {
    const val HOME = "home"
    const val IMPORT = "import?link={link}"
    const val EDITOR = "editor/{packId}"
    const val SETTINGS = "settings"

    fun importRoute(link: String = ""): String = "import?link=${Uri.encode(link)}"
    fun editorRoute(packId: String): String = "editor/${Uri.encode(packId)}"
}

@Composable
fun StickBridgeNav(
    container: AppContainer,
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
        startDestination = Routes.HOME
    ) {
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
                onBack = { navController.popBackStack() }
            )
        }
    }
}
