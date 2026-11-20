package com.mobile.shaya.features.farmoperations.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.farmoperations.ui.farm.FarmDetailScreen
import com.mobile.shaya.features.farmoperations.ui.farms.FarmsScreen
import com.mobile.shaya.features.farmoperations.ui.harvest.HarvestScreen
import com.mobile.shaya.features.farmoperations.ui.plot.PlotDetailScreen

private const val FARM = "${Routes.FARM}/{farmId}"
private const val PLOT = "${Routes.FARM}/{farmId}/plots/{plotId}"
private const val HARVEST = "${Routes.FARM}/{farmId}/harvests/{harvestId}"

/**
 * Cultivo (≈ las rutas `/cultivo` de la web): fincas → finca (lotes, clima, jornales,
 * empleados) → lote → cosecha. La finca va en cada ruta porque sus empleados
 * y lotes guardados son los que usan los formularios sin conexión.
 */
fun NavGraphBuilder.farmGraph(session: Session, navController: NavController) {
    val farmArg = navArgument("farmId") { type = NavType.IntType }

    composable(Routes.FARM) {
        FarmsScreen(isAdmin = session.isAdmin, onOpen = { navController.navigate("${Routes.FARM}/$it") })
    }
    composable(FARM, arguments = listOf(farmArg)) { entry ->
        val farmId = entry.arguments?.getInt("farmId") ?: 0
        FarmDetailScreen(
            farmId = farmId,
            isAdmin = session.isAdmin,
            onOpenPlot = { navController.navigate("${Routes.FARM}/$farmId/plots/$it") },
            onOpenHarvest = { navController.navigate("${Routes.FARM}/$farmId/harvests/$it") },
        )
    }
    composable(PLOT, arguments = listOf(farmArg, navArgument("plotId") { type = NavType.IntType })) { entry ->
        val farmId = entry.arguments?.getInt("farmId") ?: 0
        PlotDetailScreen(
            farmId = farmId,
            plotId = entry.arguments?.getInt("plotId") ?: 0,
            onOpenHarvest = { navController.navigate("${Routes.FARM}/$farmId/harvests/$it") },
        )
    }
    composable(HARVEST, arguments = listOf(farmArg, navArgument("harvestId") { type = NavType.IntType })) { entry ->
        HarvestScreen(
            farmId = entry.arguments?.getInt("farmId") ?: 0,
            harvestId = entry.arguments?.getInt("harvestId") ?: 0,
        )
    }
}
