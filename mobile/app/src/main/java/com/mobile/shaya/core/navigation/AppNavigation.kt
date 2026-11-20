package com.mobile.shaya.core.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mobile.shaya.core.designsystem.components.AppChrome
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.LocalAppChrome
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MessageState
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.SyncStatus
import com.mobile.shaya.core.designsystem.theme.ShayaTheme
import com.mobile.shaya.core.di.AppContainer
import com.mobile.shaya.core.di.appContainer
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.core.session.SessionState
import com.mobile.shaya.core.sync.PendingScreen
import com.mobile.shaya.features.auth.ui.login.LoginScreen
import com.mobile.shaya.features.assistant.ui.AssistantScreen
import com.mobile.shaya.features.customers.ui.CustomersScreen
import com.mobile.shaya.features.dashboard.ui.DashboardScreen
import com.mobile.shaya.features.farmers.ui.FarmersScreen
import com.mobile.shaya.features.products.ui.productsGraph
import com.mobile.shaya.features.inventory.ui.InventoryScreen
import com.mobile.shaya.features.expenses.ui.expensesGraph
import com.mobile.shaya.features.sales.ui.salesGraph
import com.mobile.shaya.features.fairs.ui.fairsGraph
import com.mobile.shaya.features.farmoperations.ui.farmGraph
import com.mobile.shaya.features.processes.ui.processesGraph
import com.mobile.shaya.features.roastedcoffee.ui.RoastedCoffeeScreen
import com.mobile.shaya.features.roastedmovements.ui.movementsGraph
import com.mobile.shaya.features.users.ui.UsersScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Raíz: pantalla de login o la app, según la sesión. */
@Composable
fun ShayaRoot() {
    val container = appContainer()
    val sessionState by container.sessionManager.state.collectAsStateWithLifecycle()

    when (val state = sessionState) {
        SessionState.Loading -> LoadingState()
        is SessionState.LoggedOut -> LoginScreen(sessionMessage = state.message)
        // La clave reinicia la navegación y los ViewModels al cambiar de usuario
        is SessionState.LoggedIn -> androidx.compose.runtime.key(state.session.userId) {
            MainShell(state.session)
        }
    }
}

class ShellViewModel(container: AppContainer, userId: Int) : ViewModel() {
    private val auth = container.authRepository

    val syncStatus: StateFlow<SyncStatus> = combine(
        container.connectivity.isOnline,
        container.outbox.observePendingCount(userId),
        container.outbox.observeFailedCount(userId),
    ) { online, pending, failed -> SyncStatus(online, pending, failed) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncStatus())

    fun logout() = viewModelScope.launch { auth.logout() }
}

/** Menú lateral (≈ `MainLayout` de la web) y navegación entre módulos. */
@Composable
private fun MainShell(session: Session) {
    val vm = appViewModel { ShellViewModel(it, session.userId) }
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    var confirmLogout by remember { mutableStateOf(false) }

    val chrome = remember(navController) {
        AppChrome(
            openDrawer = { scope.launch { drawerState.open() } },
            openPending = { navController.navigate(Routes.PENDING) { launchSingleTop = true } },
            navigateBack = { navController.popBackStack() },
        )
    }

    CompositionLocalProvider(LocalAppChrome provides chrome, LocalSyncStatus provides syncStatus) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                DrawerContent(
                    session = session,
                    currentRoute = currentRoute,
                    onSelect = { route ->
                        scope.launch { drawerState.close() }
                        navController.navigateToMenu(route)
                    },
                    onLogout = {
                        scope.launch { drawerState.close() }
                        confirmLogout = true
                    },
                )
            },
        ) {
            NavHost(navController = navController, startDestination = Routes.HOME) {
                shayaGraph(session, navController)
                composable(Routes.PENDING) { PendingScreen() }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Cerrar sesión") },
            text = {
                Text(
                    if (syncStatus.pending + syncStatus.failed > 0)
                        "Tienes ${syncStatus.pending + syncStatus.failed} envío(s) sin completar. Se guardan y se enviarán cuando vuelvas a iniciar sesión."
                    else "¿Quieres cerrar la sesión?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    vm.logout()
                }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancelar") } },
        )
    }
}

/** Un módulo del menú reemplaza la pila: el botón atrás no recorre módulos anteriores. */
fun NavHostController.navigateToMenu(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun DrawerContent(
    session: Session,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    onLogout: () -> Unit,
) {
    ModalDrawerSheet(drawerContainerColor = ShayaTheme.status.sidebar) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text("Shaya Café", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    "${session.username} · ${if (session.isAdmin) "Administrador" else "Usuario"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.15f))

            val itemColors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color.White.copy(alpha = 0.15f),
                unselectedContainerColor = Color.Transparent,
                selectedTextColor = Color.White,
                unselectedTextColor = Color.White.copy(alpha = 0.85f),
                selectedIconColor = Color.White,
                unselectedIconColor = Color.White.copy(alpha = 0.85f),
            )
            MenuEntries.filter { session.hasRole(it.roles) }.forEach { entry ->
                NavigationDrawerItem(
                    label = { Text(entry.title) },
                    icon = { Icon(entry.icon, contentDescription = null) },
                    selected = currentRoute?.substringBefore('/') == entry.route,
                    onClick = { onSelect(entry.route) },
                    colors = itemColors,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
            NavigationDrawerItem(
                label = { Text("Cerrar sesión") },
                icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                selected = false,
                onClick = onLogout,
                colors = itemColors,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Pantallas de todos los módulos. Cada módulo aporta su función
 * `NavGraphBuilder.<módulo>Graph()`; los que aún no existen muestran un aviso.
 */
private fun NavGraphBuilder.shayaGraph(session: Session, navController: NavHostController) {
    composable(Routes.HOME) { DashboardScreen() }
    composable(Routes.CUSTOMERS) { CustomersScreen(session.isAdmin) }
    composable(Routes.FARMERS) { FarmersScreen(session.isAdmin) }
    composable(Routes.USERS) { UsersScreen(session.isAdmin) }
    productsGraph(session, navController)
    composable(Routes.INVENTORY) { InventoryScreen(session.isAdmin) }
    composable(Routes.ROASTED_COFFEE) { RoastedCoffeeScreen() }
    movementsGraph(session, navController)
    processesGraph(session, navController)
    expensesGraph(session, navController)
    salesGraph(session, navController)
    fairsGraph(session, navController)
    farmGraph(session, navController)
    composable(Routes.ASSISTANT) { AssistantScreen() }

    val built = setOf(
        Routes.HOME, Routes.CUSTOMERS, Routes.FARMERS, Routes.USERS, Routes.PRODUCTS,
        Routes.INVENTORY, Routes.ROASTED_COFFEE, Routes.MOVEMENTS, Routes.PROCESSES,
        Routes.EXPENSES, Routes.SALES, Routes.FAIRS, Routes.FARM, Routes.ASSISTANT,
    )
    MenuEntries.filter { it.route !in built }.forEach { entry ->
        composable(entry.route) { PlaceholderScreen(entry.title) }
    }
}

@Composable
private fun PlaceholderScreen(title: String) {
    ShayaScreen(title = title) { padding ->
        MessageState(
            "Este módulo se está construyendo.",
            Modifier.fillMaxWidth().padding(padding).padding(top = 48.dp),
            icon = Icons.Default.Construction,
        )
    }
}
