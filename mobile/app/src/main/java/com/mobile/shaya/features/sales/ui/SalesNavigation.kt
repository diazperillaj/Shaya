package com.mobile.shaya.features.sales.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.sales.ui.detail.SaleDetailScreen
import com.mobile.shaya.features.sales.ui.form.SaleFormScreen
import com.mobile.shaya.features.sales.ui.list.SalesScreen

/** Ventas: lista, detalle y formulario (nueva / editar, solo administrador como en la web). */
fun NavGraphBuilder.salesGraph(session: Session, navController: NavController) {
    composable(Routes.SALES) {
        SalesScreen(
            isAdmin = session.isAdmin,
            onOpen = { navController.navigate("${Routes.SALES}/$it") },
            onNew = { navController.navigate("${Routes.SALES}/new") },
        )
    }
    composable("${Routes.SALES}/new") {
        SaleFormScreen(editingId = null, isAdmin = session.isAdmin, onDone = { navController.popBackStack() })
    }
    composable("${Routes.SALES}/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        SaleDetailScreen(
            id = entry.arguments?.getInt("id") ?: 0,
            isAdmin = session.isAdmin,
            onEdit = { navController.navigate("${Routes.SALES}/$it/edit") },
            onDeleted = { navController.popBackStack() },
        )
    }
    composable("${Routes.SALES}/{id}/edit", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        SaleFormScreen(editingId = entry.arguments?.getInt("id"), isAdmin = session.isAdmin, onDone = { navController.popBackStack() })
    }
}
