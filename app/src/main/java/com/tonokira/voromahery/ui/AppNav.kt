package com.tonokira.voromahery.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tonokira.voromahery.ui.screens.AdminLoginScreen
import com.tonokira.voromahery.ui.screens.AdminPanelScreen
import com.tonokira.voromahery.ui.screens.MainScreen
import com.tonokira.voromahery.ui.screens.PlayerScreen
import com.tonokira.voromahery.ui.screens.SettingsScreen
import com.tonokira.voromahery.ui.viewmodel.AdminViewModel
import com.tonokira.voromahery.ui.viewmodel.MainViewModel
import com.tonokira.voromahery.ui.viewmodel.PlayerViewModel

private object Routes {
    const val MAIN = "main"
    const val PLAYER = "player/{songId}"
    const val SETTINGS = "settings"
    const val ADMIN_LOGIN = "admin_login"
    const val ADMIN_PANEL = "admin_panel"
}

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val mainViewModel: MainViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,
        enterTransition = { fadeIn() + slideInHorizontally(initialOffsetX = { it / 6 }) },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() + slideOutHorizontally(targetOffsetX = { it / 6 }) }
    ) {
        composable(Routes.MAIN) {
            MainScreen(
                viewModel = mainViewModel,
                onOpenPlayer = { id -> navController.navigate("player/$id") },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onUnlockAdmin = { navController.navigate(Routes.ADMIN_LOGIN) }
            )
        }

        composable(
            route = Routes.PLAYER,
            arguments = listOf(navArgument("songId") { type = NavType.StringType })
        ) { entry ->
            val songId = entry.arguments?.getString("songId").orEmpty()
            val playerViewModel: PlayerViewModel = viewModel()
            PlayerScreen(
                songId = songId,
                viewModel = playerViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = mainViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ADMIN_LOGIN) {
            AdminLoginScreen(
                onBack = { navController.popBackStack() },
                onAuthenticated = {
                    navController.navigate(Routes.ADMIN_PANEL) {
                        popUpTo(Routes.ADMIN_LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ADMIN_PANEL) {
            val adminViewModel: AdminViewModel = viewModel()
            AdminPanelScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
