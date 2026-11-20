package com.mobile.shaya.features.processes.ui.list

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.DataList
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format

/** ≈ `InventoryProcessedPage.tsx`: procesos de maquila (tostión) */
@Composable
fun ProcessesScreen(isAdmin: Boolean, onOpen: (Int) -> Unit, onNew: () -> Unit) {
    val vm = appViewModel { ProcessesViewModel(it.processesRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    LaunchedEffect(Unit) { vm.refresh() }

    ShayaScreen(
        title = "Procesos",
        subtitle = "Maquila y tostión del pergamino",
        floatingActionButton = {
            if (isAdmin && online) {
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
            searchPlaceholder = "Buscar por factura, variedad o caficultor",
            emptyText = "No hay procesos",
            contentPadding = padding,
        ) { process ->
            ListCard(
                title = "Factura ${process.invoiceNumber}",
                subtitle = Format.date(process.processDate) + " · " + (process.parchment?.variety ?: "Sin variedad"),
                trailing = Format.cop(process.total),
                lines = listOfNotNull(
                    process.parchment?.farmer?.label,
                    "${Format.kg(process.parchmentKg)} pergamino → ${Format.kg(process.resultantKg)} tostado",
                ),
                onClick = { onOpen(process.id) },
            ) {
                StatusChip("Rendimiento ${Format.percent(process.yieldPercentage)}", Tone.Success)
                StatusChip("${process.details.sumOf { it.bagQuantity }} bolsas", Tone.Neutral)
            }
        }
    }
}
