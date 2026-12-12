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
import com.stillpage.app.presentation.works.WorksScreen

/** 应用路由。 */
object Routes {
    const val LIBRARY = "library"
    const val EDITOR = "editor"
    const val WORKS = "works"
    const val PROTOTYPE = "prototype"

    fun editor(projectId: String): String = "$EDITOR/$projectId"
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
            route = "${Routes.EDITOR}/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { entry ->
            EditorScreen(
                projectId = entry.arguments?.getString("projectId").orEmpty(),
                onBack = { navController.popBackStack() },
                onOpenWorks = { navController.navigate(Routes.WORKS) },
            )
        }
        composable(Routes.WORKS) {
            WorksScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PROTOTYPE) {
            PrototypeScreen(onBack = { navController.popBackStack() })
        }
    }
}
