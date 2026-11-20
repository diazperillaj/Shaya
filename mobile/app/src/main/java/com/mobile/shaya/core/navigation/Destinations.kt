package com.mobile.shaya.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Store
import androidx.compose.ui.graphics.vector.ImageVector
import com.mobile.shaya.core.session.Roles

/** Rutas de la app. Los detalles llevan su id: `fairs/{id}`. */
object Routes {
    const val HOME = "home"
    const val SALES = "sales"
    const val EXPENSES = "expenses"
    const val ROASTED_COFFEE = "roasted_coffee"
    const val PROCESSES = "processes"
    const val FAIRS = "fairs"
    const val CUSTOMERS = "customers"
    const val PRODUCTS = "products"
    const val INVENTORY = "inventory"
    const val FARMERS = "farmers"
    const val FARM = "farm"
    const val MOVEMENTS = "movements"
    const val USERS = "users"
    const val ASSISTANT = "assistant"
    const val PENDING = "pending"
}

data class MenuEntry(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val roles: Set<String>,
)

/** Mismo menú, orden y roles que `config/menuConfig.tsx` de la web. */
@Suppress("DEPRECATION")
val MenuEntries = listOf(
    MenuEntry(Routes.HOME, "Inicio", Icons.Default.Home, Roles.STAFF),
    MenuEntry(Routes.SALES, "Ventas", Icons.Default.ShoppingBag, Roles.STAFF),
    MenuEntry(Routes.EXPENSES, "Gastos", Icons.Default.Receipt, Roles.STAFF),
    MenuEntry(Routes.ROASTED_COFFEE, "Maquilado", Icons.Default.Coffee, Roles.STAFF),
    MenuEntry(Routes.PROCESSES, "Procesos", Icons.Default.Newspaper, Roles.STAFF),
    MenuEntry(Routes.FAIRS, "Ferias", Icons.Default.Store, Roles.STAFF),
    MenuEntry(Routes.CUSTOMERS, "Clientes", Icons.Default.People, Roles.STAFF),
    MenuEntry(Routes.PRODUCTS, "Productos", Icons.Default.Grass, Roles.STAFF),
    MenuEntry(Routes.INVENTORY, "Inventario", Icons.Default.Assignment, Roles.STAFF),
    MenuEntry(Routes.FARMERS, "Caficultores", Icons.Default.Person, Roles.STAFF),
    MenuEntry(Routes.FARM, "Cultivo", Icons.Default.Spa, Roles.FARM),
    MenuEntry(Routes.MOVEMENTS, "Movimientos", Icons.AutoMirrored.Filled.CompareArrows, Roles.STAFF),
    MenuEntry(Routes.USERS, "Usuarios", Icons.Default.ManageAccounts, Roles.STAFF),
    MenuEntry(Routes.ASSISTANT, "Asistente", Icons.Default.SmartToy, Roles.STAFF),
)
