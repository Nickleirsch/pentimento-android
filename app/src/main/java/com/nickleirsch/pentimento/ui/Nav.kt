package com.nickleirsch.pentimento.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nickleirsch.pentimento.data.PoemRepository

object Routes {
    const val LIBRARY = "library"
    const val EDITOR = "editor/{poemId}"
    const val TIMELINE = "timeline/{poemId}"
    const val COMPARE = "compare/{poemId}?left={left}&right={right}"
    const val GRAVEYARD = "graveyard/{poemId}"
    const val READ = "read/{poemId}"

    fun editor(poemId: String) = "editor/$poemId"
    fun timeline(poemId: String) = "timeline/$poemId"
    fun compare(poemId: String, left: String, right: String) = "compare/$poemId?left=$left&right=$right"
    fun graveyard(poemId: String) = "graveyard/$poemId"
    fun read(poemId: String) = "read/$poemId"
}

@Composable
fun PentimentoNavHost(
    repository: PoemRepository,
    navController: NavHostController = rememberNavController(),
) {
    // Screens slide a short distance rather than the full width, so moving between the
    // library and a poem reads as turning to a page rather than swapping apps.
    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        enterTransition = {
            slideInHorizontally(pageSpec()) { it / 6 } + fadeIn(fadeSpec())
        },
        exitTransition = {
            slideOutHorizontally(pageSpec()) { -it / 10 } + fadeOut(fadeSpec())
        },
        popEnterTransition = {
            slideInHorizontally(pageSpec()) { -it / 10 } + fadeIn(fadeSpec())
        },
        popExitTransition = {
            slideOutHorizontally(pageSpec()) { it / 6 } + fadeOut(fadeSpec())
        },
    ) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                viewModel = viewModel(factory = libraryFactory(repository)),
                onOpen = { navController.navigate(Routes.editor(it)) },
            )
        }
        composable(
            Routes.EDITOR,
            arguments = listOf(navArgument("poemId") { type = NavType.StringType }),
        ) { entry ->
            val poemId = entry.arguments!!.getString("poemId")!!
            EditorScreen(
                viewModel = viewModel(key = "editor-$poemId", factory = editorFactory(repository, poemId)),
                onBack = { navController.popBackStack() },
                onTimeline = { navController.navigate(Routes.timeline(poemId)) },
                onGraveyard = { navController.navigate(Routes.graveyard(poemId)) },
                onRead = { navController.navigate(Routes.read(poemId)) },
            )
        }
        composable(
            Routes.TIMELINE,
            arguments = listOf(navArgument("poemId") { type = NavType.StringType }),
        ) { entry ->
            val poemId = entry.arguments!!.getString("poemId")!!
            TimelineScreen(
                viewModel = viewModel(key = "editor-$poemId", factory = editorFactory(repository, poemId)),
                onBack = { navController.popBackStack() },
                onCompare = { left, right ->
                    navController.navigate(Routes.compare(poemId, left, right))
                },
            )
        }
        composable(
            Routes.COMPARE,
            arguments = listOf(
                navArgument("poemId") { type = NavType.StringType },
                navArgument("left") { type = NavType.StringType; defaultValue = "" },
                navArgument("right") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val poemId = entry.arguments!!.getString("poemId")!!
            CompareScreen(
                viewModel = viewModel(key = "editor-$poemId", factory = editorFactory(repository, poemId)),
                leftId = entry.arguments!!.getString("left").orEmpty(),
                rightId = entry.arguments!!.getString("right").orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            Routes.GRAVEYARD,
            arguments = listOf(navArgument("poemId") { type = NavType.StringType }),
        ) { entry ->
            val poemId = entry.arguments!!.getString("poemId")!!
            GraveyardScreen(
                viewModel = viewModel(key = "editor-$poemId", factory = editorFactory(repository, poemId)),
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            Routes.READ,
            arguments = listOf(navArgument("poemId") { type = NavType.StringType }),
        ) { entry ->
            val poemId = entry.arguments!!.getString("poemId")!!
            ReadAloudScreen(
                viewModel = viewModel(key = "editor-$poemId", factory = editorFactory(repository, poemId)),
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private val PageEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private fun <T> pageSpec() = tween<T>(durationMillis = 280, easing = PageEasing)

private fun <T> fadeSpec() = tween<T>(durationMillis = 180, easing = PageEasing)

private fun editorFactory(repository: PoemRepository, poemId: String) =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(repository, poemId) as T
    }

private fun libraryFactory(repository: PoemRepository) =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(repository) as T
    }
