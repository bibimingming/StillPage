package com.stillpage.app.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stillpage.app.presentation.editor.EditorScreenV2
import com.stillpage.app.presentation.home.HomeScreen
import com.stillpage.app.presentation.settings.SettingsScreen
import com.stillpage.app.presentation.snapshots.SnapshotsScreen
import com.stillpage.app.presentation.library.LibraryScreenV2
import com.stillpage.app.presentation.prototype.PrototypeScreen
import com.stillpage.app.presentation.statistics.GlobalStatisticsScreen
import com.stillpage.app.presentation.statistics.ProjectStatisticsScreen
import com.stillpage.app.presentation.works.WorksScreen

/** 应用路由。 */
object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"

    fun library(create: Boolean = false): String =
        if (create) "library?create=true" else "library"
    const val EDITOR = "editor"
    const val WORKS = "works"
    const val PROTOTYPE = "prototype"
    const val STATISTICS = "statistics"
    const val SETTINGS = "settings"
    const val SNAPSHOTS = "snapshots"
    const val STATISTICS_ALL = "statistics_all"

    /** 编辑器目的地路由模式（用于 popUpTo 去重）。 */
    const val EDITOR_ROUTE =
        "editor/{projectId}?chapterId={chapterId}&cursor={cursor}&query={query}"

    fun editor(
        projectId: String,
        chapterId: String? = null,
        cursor: Int? = null,
        query: String? = null,
    ): String =
        if (chapterId == null) {
            "$EDITOR/$projectId"
        } else {
            val encodedQuery = android.net.Uri.encode(query.orEmpty())
            "$EDITOR/$projectId?chapterId=$chapterId&cursor=${cursor ?: 0}&query=$encodedQuery"
        }

    fun statistics(projectId: String): String = "$STATISTICS/$projectId"
}

@Composable
fun StillpageNavHost() {
    val navController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    // 有最近打开的作品时直接进入编辑页；否则显示欢迎页。异步读取，不阻塞主线程。
    var startDestination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val prefs = com.stillpage.app.data.prefs.AppPreferences
        val recent = prefs.getRecentProjectId(context)
        val lastChapter = recent?.let { prefs.getLastChapterId(context, it) }
        startDestination = if (recent != null) {
            Routes.editor(recent, lastChapter)
        } else {
            Routes.HOME
        }
    }

    val destination = startDestination
    if (destination == null) {
        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        )
        return
    }

    NavHost(
        navController = navController,
        startDestination = destination,
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenLibrary = { navController.navigate(Routes.library()) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenStatistics = { navController.navigate(Routes.STATISTICS_ALL) },
                onOpenSnapshots = { navController.navigate(Routes.SNAPSHOTS) },
            )
        }
        composable(
            route = "library?create={create}",
            arguments = listOf(
                navArgument("create") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { entry ->
            LibraryScreenV2(
                initialCreateDialog = entry.arguments?.getBoolean("create") ?: false,
                onOpenEditor = { projectId ->
                    navController.navigate(Routes.editor(projectId)) {
                        popUpTo(Routes.EDITOR_ROUTE) { inclusive = true }
                    }
                },
                onOpenHome = {
                    if (!navController.popBackStack(Routes.HOME, false)) {
                        navController.navigate(Routes.HOME)
                    }
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenStatistics = { navController.navigate(Routes.STATISTICS_ALL) },
                onOpenSnapshots = { navController.navigate(Routes.SNAPSHOTS) },
                onOpenChapter = { projectId, chapterId ->
                    navController.navigate(Routes.editor(projectId, chapterId))
                },
            )
        }
        composable(
            route = Routes.EDITOR_ROUTE,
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
                navArgument("query") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            // 切换书籍时强制重建编辑器实例（entry.id 每次导航唯一）。
            androidx.compose.runtime.key(entry.id) {
            EditorScreenV2(
                projectId = projectId,
                chapterIdParam = entry.arguments?.getString("chapterId"),
                initialCursorParam = entry.arguments?.getInt("cursor") ?: 0,
                initialSearchQuery = entry.arguments?.getString("query"),
                onBack = {
                    // 软件主界面是编辑器：在编辑器退出即退出应用。
                    (context as? android.app.Activity)?.finish()
                },
                onOpenLibrary = { navController.navigate(Routes.library()) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenStatistics = { navController.navigate(Routes.statistics(projectId)) },
                onOpenSnapshots = { navController.navigate(Routes.SNAPSHOTS) },
                onOpenChapter = { chapterId ->
                    navController.navigate(Routes.editor(projectId, chapterId)) {
                        popUpTo(Routes.EDITOR_ROUTE) { inclusive = true }
                    }
                },
                onOpenChapterAt = { chapterId, cursor, query ->
                    navController.navigate(
                        Routes.editor(projectId, chapterId, cursor, query),
                    ) {
                        popUpTo(Routes.EDITOR_ROUTE) { inclusive = true }
                    }
                },
                onOpenLibraryWithCreate = { navController.navigate(Routes.library(create = true)) },
            )
            }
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
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SNAPSHOTS) {
            SnapshotsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PROTOTYPE) {
            PrototypeScreen(onBack = { navController.popBackStack() })
        }
    }
}
