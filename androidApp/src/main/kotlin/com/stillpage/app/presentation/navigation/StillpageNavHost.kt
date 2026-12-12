package com.stillpage.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stillpage.app.presentation.editor.EditorScreen
import com.stillpage.app.presentation.library.LibraryScreen
import com.stillpage.app.presentation.prototype.PrototypeScreen
import com.stillpage.app.presentation.statistics.GlobalStatisticsScreen
import com.stillpage.app.presentation.statistics.ProjectStatisticsScreen
import com.stillpage.app.presentation.works.WorksScreen

/** 应用路由。 */
object Routes {
    const val LIBRARY = "library"
    const val EDITOR = "editor"
    const val WORKS = "works"
    const val PROTOTYPE = "prototype"
    const val STATISTICS = "statistics"
    const val STATISTICS_ALL = "statistics_all"

    fun editor(projectId: String, chapterId: String? = null, cursor: Int? = null): String =
        if (chapterId == null) {
            "$EDITOR/$projectId"
        } else {
            "$EDITOR/$projectId?chapterId=$chapterId&cursor=${cursor ?: 0}"
        }

    fun statistics(projectId: String): String = "$STATISTICS/$projectId"
}

@Composable
fun StillpageNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
    ) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onOpenEditor = { projectId -> navController.navigate(Routes.editor(projectId)) },
                onOpenWorks = { navController.navigate(Routes.WORKS) },
                onOpenPrototype = { navController.navigate(Routes.PROTOTYPE) },
            )
        }
        composable(
            route = "${Routes.EDITOR}/{projectId}?chapterId={chapterId}&cursor={cursor}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("chapterId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("cursor") {
                    type = NavType.IntType
                    defaultValue = 0
                },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            EditorScreen(
                projectId = projectId,
                onBack = { navController.popBackStack() },
                onOpenWorks = { navController.navigate(Routes.WORKS) },
                onOpenStatistics = { navController.navigate(Routes.statistics(projectId)) },
                chapterIdParam = entry.arguments?.getString("chapterId"),
                cursorParam = entry.arguments?.getInt("cursor"),
                onOpenChapter = { chapterId, cursor ->
                    navController.navigate(Routes.editor(projectId, chapterId, cursor))
                },
            )
        }
        composable(
            route = "${Routes.STATISTICS}/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { entry ->
            ProjectStatisticsScreen(
                projectId = entry.arguments?.getString("projectId").orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.WORKS) {
            WorksScreen(
                onBack = { navController.popBackStack() },
                onOpenGlobalStatistics = { navController.navigate(Routes.STATISTICS_ALL) },
            )
        }
        composable(Routes.STATISTICS_ALL) {
            GlobalStatisticsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PROTOTYPE) {
            PrototypeScreen(onBack = { navController.popBackStack() })
        }
    }
}
