package com.mobile.shaya.features.sales.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.DataList
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.sales.domain.SaleStatus
import java.math.BigDecimal

/** ≈ `SalesPage.tsx`: ventas a clientes con filtro por estado. */
@Composable
fun SalesScreen(isAdmin: Boolean, onOpen: (Int) -> Unit, onNew: () -> Unit) {
    val vm = appViewModel { SalesViewModel(it.salesRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    LaunchedEffect(Unit) { vm.refresh() }
    val total = state.items.fold(BigDecimal.ZERO) { acc, s -> acc + s.total }

    ShayaScreen(
        title = "Ventas",
        floatingActionButton = {
            if (isAdmin && online) {
                ExtendedFloatingActionButton(
                    onClick = onNew,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nueva venta") },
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
            searchPlaceholder = "Buscar venta…",
            emptyText = "No hay ventas",
            contentPadding = padding,
            header = {
                item(key = "summary") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiCard("Total vendido", Format.cop(total), hint = "${state.items.size} venta${if (state.items.size == 1) "" else "s"}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(null to "Todas", SaleStatus.COMPLETED to "Completadas", SaleStatus.IN_PROGRESS to "En progreso")
                                .forEach { (status, label) ->
                                    FilterChip(selected = state.status == status, onClick = { vm.onStatus(status) }, label = { Text(label) })
                                }
                        }
                    }
                }
            },
        ) { sale ->
            ListCard(
                title = sale.customer?.person?.fullName ?: "Sin cliente",
                subtitle = "${Format.date(sale.saleDate)} · Venta #${sale.id}",
                trailing = Format.cop(sale.total),
                lines = listOfNotNull(
                    sale.details.joinToString { "${it.quantity} ${it.productName}" }.ifBlank { null },
                    listOfNotNull(sale.paymentMethod?.name, sale.user?.person?.fullName?.let { "Vendió $it" }).joinToString(" · ").ifBlank { null },
                ),
                onClick = { onOpen(sale.id) },
            ) {
                StatusChip(SaleStatus.label(sale.status), if (sale.status == SaleStatus.COMPLETED) Tone.Success else Tone.Warning)
            }
        }
    }
}
