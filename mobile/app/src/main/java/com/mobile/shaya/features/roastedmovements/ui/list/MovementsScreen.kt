package com.mobile.shaya.features.roastedmovements.ui.list

import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.ConfirmDialog
import com.mobile.shaya.core.designsystem.components.DataList
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.OutboxCard
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format

/**
 * ≈ `MovementsPage.tsx`: salidas, entradas y reempaques del café tostado.
 * Registrar un movimiento funciona sin conexión (solo administrador).
 */
@Composable
fun MovementsScreen(isAdmin: Boolean, onNew: () -> Unit) {
    val vm = appViewModel { MovementsViewModel(it.movementsRepository, it.outbox, it.syncEvents) }
    val state by vm.state.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    ShayaScreen(
        title = "Movimientos",
        subtitle = "Salidas, entradas y reempaques de café tostado",
        snackbarHostState = snackbar,
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = onNew,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nuevo") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        DataList(
            state = state.data,
            items = state.items,
            onRefresh = vm::refresh,
            key = { it.id },
            query = state.query,
            onQueryChange = vm::onQuery,
            searchPlaceholder = "Buscar movimiento…",
            emptyText = "No hay movimientos",
            contentPadding = padding,
            header = {
                items(state.pending, key = { "pending-" + it.id }) { entry ->
                    OutboxCard(entry, onRetry = { vm.retry(entry.id) }, onDiscard = { vm.discard(entry.id) })
                }
            },
        ) { movement ->
            val exits = movement.details.filter { it.direction == "exit" }.sumOf { it.quantity }
            val entries = movement.details.filter { it.direction == "entry" }.sumOf { it.quantity }
            val kind = when {
                exits > 0 && entries > 0 -> "Reempaque" to Tone.Info
                entries > 0 -> "Entrada" to Tone.Success
                else -> "Salida" to Tone.Warning
            }
            ListCard(
                title = movement.observations?.takeIf { it.isNotBlank() } ?: "Movimiento #${movement.id}",
                subtitle = Format.dateTime(movement.movementDate),
                lines = movement.details.map {
                    (if (it.direction == "entry") "+" else "−") + "${it.quantity} ${it.productName} · lote #${it.roastedCoffeeId}" +
                        if (it.createdLot) " (lote nuevo)" else ""
                },
            ) {
                StatusChip(kind.first, kind.second)
                if (isAdmin) {
                    TextButton(onClick = { vm.askDelete(movement) }, enabled = online) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    state.toDelete?.let {
        ConfirmDialog(
            title = "Eliminar movimiento",
            text = "Se restituirán las bolsas de sus lotes. Esta acción no se puede deshacer.",
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(null) },
        )
    }
}
