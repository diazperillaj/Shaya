package com.mobile.shaya.features.fairs.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.fairs.ui.detail.FairDetailScreen
import com.mobile.shaya.features.fairs.ui.list.FairsScreen
import com.mobile.shaya.features.fairs.ui.products.FairProductsScreen
import com.mobile.shaya.features.fairs.ui.report.FairReportScreen

/** Ferias: lista, detalle (ventas, gastos, inventario), informe y productos de feria. */
fun NavGraphBuilder.fairsGraph(session: Session, navController: NavController) {
    composable(Routes.FAIRS) {
        FairsScreen(
            isAdmin = session.isAdmin,
            onOpen = { navController.navigate("${Routes.FAIRS}/$it") },
            onOpenProducts = { navController.navigate("${Routes.FAIRS}/products") },
        )
    }
    composable("${Routes.FAIRS}/products") { FairProductsScreen(session.isAdmin) }
    composable("${Routes.FAIRS}/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        FairDetailScreen(
            id = entry.arguments?.getInt("id") ?: 0,
            isAdmin = session.isAdmin,
            onReport = { navController.navigate("${Routes.FAIRS}/$it/report") },
            onDeleted = { navController.popBackStack() },
        )
    }
    composable("${Routes.FAIRS}/{id}/report", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        FairReportScreen(entry.arguments?.getInt("id") ?: 0)
    }
}
