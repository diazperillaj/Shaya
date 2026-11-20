package com.mobile.shaya.features.roastedmovements.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.mobile.shaya.core.navigation.Routes
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.features.roastedmovements.ui.form.MovementFormScreen
import com.mobile.shaya.features.roastedmovements.ui.list.MovementsScreen

/** Pantallas de movimientos: lista y registro (salida, entrada, reempaque). */
fun NavGraphBuilder.movementsGraph(session: Session, navController: NavController) {
    composable(Routes.MOVEMENTS) {
        MovementsScreen(isAdmin = session.isAdmin, onNew = { navController.navigate("${Routes.MOVEMENTS}/new") })
    }
    composable("${Routes.MOVEMENTS}/new") {
        MovementFormScreen(onDone = { navController.popBackStack() })
    }
}
