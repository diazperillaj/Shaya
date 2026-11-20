package com.mobile.shaya.features.processes.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.processes.ui.detail.ProcessDetailScreen
import com.mobile.shaya.features.processes.ui.form.ProcessFormScreen
import com.mobile.shaya.features.processes.ui.list.ProcessesScreen

/** Pantallas de procesos: lista, detalle con costos y formulario (nuevo / editar). */
fun NavGraphBuilder.processesGraph(session: Session, navController: NavController) {
    composable(Routes.PROCESSES) {
        ProcessesScreen(
            isAdmin = session.isAdmin,
            onOpen = { navController.navigate("${Routes.PROCESSES}/$it") },
            onNew = { navController.navigate("${Routes.PROCESSES}/new") },
        )
    }
    composable("${Routes.PROCESSES}/new") {
        ProcessFormScreen(editingId = null, onDone = { navController.popBackStack() })
    }
    composable("${Routes.PROCESSES}/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        ProcessDetailScreen(
            id = entry.arguments?.getInt("id") ?: 0,
            isAdmin = session.isAdmin,
            onEdit = { navController.navigate("${Routes.PROCESSES}/$it/edit") },
            onDeleted = { navController.popBackStack() },
        )
    }
    composable("${Routes.PROCESSES}/{id}/edit", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        ProcessFormScreen(editingId = entry.arguments?.getInt("id"), onDone = { navController.popBackStack() })
    }
}
