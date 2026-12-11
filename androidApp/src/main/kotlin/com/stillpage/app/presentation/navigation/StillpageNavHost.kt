package com.stillpage.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.stillpage.app.presentation.editor.EditorScreen
import com.stillpage.app.presentation.library.LibraryScreen
import com.stillpage.app.presentation.prototype.PrototypeScreen
import com.stillpage.app.presentation.works.WorksScreen

/** 应用路由（SP-0203 导航骨架）。 */
object Routes {
    const val LIBRARY = "library"
    const val EDITOR = "editor"
    const val WORKS = "works"
    const val PROTOTYPE = "prototype"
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
                onOpenEditor = { navController.navigate(Routes.EDITOR) },
                onOpenWorks = { navController.navigate(Routes.WORKS) },
                onOpenPrototype = { navController.navigate(Routes.PROTOTYPE) },
            )
        }
        composable(Routes.EDITOR) {
            EditorScreen(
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
