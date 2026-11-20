package com.mobile.shaya.features.products.ui

import android.net.Uri
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.products.ui.costs.ProductCostsScreen

private const val COSTS = "${Routes.PRODUCTS}/{id}/costs?name={name}"

/** Pantallas del módulo de productos: catálogo y costos por bolsa. */
fun NavGraphBuilder.productsGraph(session: Session, navController: NavController) {
    composable(Routes.PRODUCTS) {
        ProductsScreen(
            isAdmin = session.isAdmin,
            onOpenCosts = { navController.navigate("${Routes.PRODUCTS}/${it.id}/costs?name=${Uri.encode(it.name)}") },
        )
    }
    composable(
        COSTS,
        arguments = listOf(
            navArgument("id") { type = NavType.IntType },
            navArgument("name") { type = NavType.StringType; defaultValue = "" },
        ),
    ) { entry ->
        ProductCostsScreen(
            productId = entry.arguments?.getInt("id") ?: 0,
            productName = entry.arguments?.getString("name").orEmpty(),
            isAdmin = session.isAdmin,
        )
    }
}
