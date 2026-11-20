package com.mobile.shaya.features.expenses.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.expenses.ui.catalogs.NamedCatalogScreen

/** Gastos y sus catálogos (categorías y métodos de pago). */
fun NavGraphBuilder.expensesGraph(session: Session, navController: NavController) {
    composable(Routes.EXPENSES) {
        ExpensesScreen(
            isAdmin = session.isAdmin,
            onOpenCategories = { navController.navigate("${Routes.EXPENSES}/categories") },
            onOpenPaymentMethods = { navController.navigate("${Routes.EXPENSES}/payment-methods") },
        )
    }
    composable("${Routes.EXPENSES}/categories") {
        NamedCatalogScreen("Categorías de gastos", "categoría", "expense-categories", session.isAdmin) { it.expensesRepository.categories }
    }
    composable("${Routes.EXPENSES}/payment-methods") {
        NamedCatalogScreen("Métodos de pago", "método de pago", "payment-methods", session.isAdmin) { it.expensesRepository.paymentMethods }
    }
}
