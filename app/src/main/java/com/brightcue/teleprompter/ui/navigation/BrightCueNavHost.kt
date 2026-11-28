package com.brightcue.teleprompter.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.brightcue.teleprompter.AppContainer
import com.brightcue.teleprompter.ui.editor.EditorScreen
import com.brightcue.teleprompter.ui.library.LibraryScreen
import com.brightcue.teleprompter.ui.prompter.PrompterScreen

private object Routes {
    const val LIBRARY = "library"
    const val EDITOR = "editor/{scriptId}"
    const val PROMPTER = "prompter/{scriptId}"

    fun editor(scriptId: String) = "editor/$scriptId"
    fun prompter(scriptId: String) = "prompter/$scriptId"
}

@Composable
fun BrightCueNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val pendingShare by container.incomingShareController.pendingShare.collectAsStateWithLifecycle()

    LaunchedEffect(pendingShare) {
        val draft = pendingShare ?: return@LaunchedEffect
        val created = container.scriptRepository.createScript(
            title = draft.title,
            body = draft.body
        )
        container.incomingShareController.consume()
        navController.navigate(Routes.editor(created.id)) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        enterTransition = {
            fadeIn(animationSpec = tween(220)) + slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(220)
            )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(220))
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(180)) + slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(220)
            )
        }
    ) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                scriptRepository = container.scriptRepository,
                settingsRepository = container.settingsRepository,
                speechEngineManager = container.speechEngineManager,
                onOpenEditor = { scriptId ->
                    navController.navigate(Routes.editor(scriptId))
                },
                onOpenPrompter = { scriptId ->
                    navController.navigate(Routes.prompter(scriptId))
                }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("scriptId") { type = NavType.StringType })
        ) { backStackEntry ->
            val scriptId = backStackEntry.arguments?.getString("scriptId") ?: return@composable
            EditorScreen(
                scriptId = scriptId,
                scriptRepository = container.scriptRepository,
                settingsRepository = container.settingsRepository,
                onNavigateBack = { navController.popBackStack() },
                onStartPrompt = { id ->
                    navController.navigate(Routes.prompter(id))
                }
            )
        }

        composable(
            route = Routes.PROMPTER,
            arguments = listOf(navArgument("scriptId") { type = NavType.StringType })
        ) { backStackEntry ->
            val scriptId = backStackEntry.arguments?.getString("scriptId") ?: return@composable
            PrompterScreen(
                scriptId = scriptId,
                scriptRepository = container.scriptRepository,
                settingsRepository = container.settingsRepository,
                speechEngineManager = container.speechEngineManager,
                hardwareRemoteController = container.hardwareRemoteController,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
