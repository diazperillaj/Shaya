package com.mobile.shaya.features.fairs.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.ConfirmDialog
import com.mobile.shaya.core.designsystem.components.DropdownField
import com.mobile.shaya.core.designsystem.components.EmptyState
import com.mobile.shaya.core.designsystem.components.FormSheet
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MessageState
import com.mobile.shaya.core.designsystem.components.MoneyInput
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.NumberInput
import com.mobile.shaya.core.designsystem.components.OutboxCard
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.StockBar
import com.mobile.shaya.core.designsystem.components.TextInput
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.fairs.domain.FairExpenseCategories
import com.mobile.shaya.features.fairs.domain.fairExpenseLabel
import java.math.BigDecimal

/**
 * ≈ `FairDetailPage.tsx`: lo que se vende en el evento. Las ventas rápidas y
 * los gastos se registran aunque no haya señal y se envían al volver la red.
 */
@Composable
fun FairDetailScreen(id: Int, isAdmin: Boolean, onReport: (Int) -> Unit, onDeleted: () -> Unit) {
    val vm = appViewModel(key = "fair-$id") {
        FairDetailViewModel(it.fairsRepository, it.catalog, it.outbox, it.syncEvents, it.json, id)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val methods by vm.paymentMethods.collectAsStateWithLifecycle()
    val lots by vm.lotOptions.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }
    val fair = state.fair

    ShayaScreen(
        title = fair?.name ?: "Feria",
        subtitle = fair?.let { listOfNotNull(it.location, Format.date(it.startDatetime)).joinToString(" · ") },
        isRoot = false,
        snackbarHostState = snackbar,
        actions = {
            if (fair != null) {
                IconButton(onClick = { onReport(id) }) { Icon(Icons.Default.BarChart, contentDescription = "Informe") }
                if (isAdmin && online && fair.isOpen) {
                    IconButton(onClick = { vm.ask(Confirm.CloseFair) }) { Icon(Icons.Default.Lock, contentDescription = "Cerrar feria") }
                }
                if (isAdmin && online) {
                    IconButton(onClick = { vm.ask(Confirm.DeleteFair) }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar feria") }
                }
            }
        },
    ) { padding ->
        if (fair == null) {
            if (state.data.isLoading) LoadingState(Modifier.padding(padding))
            else MessageState("No se encontró la feria", Modifier.padding(padding))
            return@ShayaScreen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { CachedBanner(state.data.updatedAt, state.data.notice) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("Ventas", Format.cop(state.totals.sales), Modifier.weight(1f), compact = true)
                    KpiCard("Gastos", Format.cop(state.totals.expenses), Modifier.weight(1f), compact = true)
                    KpiCard("Ganancia", Format.cop(state.totals.net), Modifier.weight(1f), compact = true)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(if (fair.isOpen) "Abierta" else "Cerrada", if (fair.isOpen) Tone.Success else Tone.Neutral)
                    if (state.pending.sales.isNotEmpty() || state.pending.expenses.isNotEmpty()) {
                        StatusChip("Incluye ${state.pending.sales.size + state.pending.expenses.size} sin enviar", Tone.Warning)
                    }
                }
            }
            items(state.queued, key = { "q-" + it.id }) { entry ->
                OutboxCard(entry, onRetry = { vm.retry(entry.id) }, onDiscard = { vm.discard(entry.id) })
            }
            item {
                PrimaryTabRow(selectedTabIndex = tab) {
                    listOf(
                        "Ventas (${fair.fairSales.size})", "Gastos (${fair.expenses.size})", "Inventario (${fair.inventory.size})",
                    ).forEachIndexed { i, label -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) }) }
                }
            }
            when (tab) {
                0 -> salesTab(fair, isAdmin, online, vm)
                1 -> expensesTab(fair, isAdmin, online, vm)
                else -> inventoryTab(fair, isAdmin, online, state.pending.bagsByInventory, vm)
            }
        }
    }

    state.sale?.let { form ->
        FormSheet(
            title = "Registrar venta",
            onDismiss = vm::closeSale,
            onSubmit = vm::saveSale,
            submitLabel = if (online) "Registrar" else "Guardar sin conexión",
            error = form.error,
            notice = if (!online) "Sin conexión: la venta queda en el celular y se envía al volver la red." else null,
        ) {
            DropdownField("Producto", state.saleItems, form.item, { it.label }, vm::selectItem)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberInput("Cantidad", form.quantity, { v -> vm.updateSale { it.copy(quantity = v) } }, Modifier.weight(1f), decimals = false)
                MoneyInput("Precio unit.", form.unitValue, { v -> vm.updateSale { it.copy(unitValue = v) } }, Modifier.weight(1f))
            }
            DropdownField("Pagado con", methods, methods.firstOrNull { it.id == form.paymentMethodId }, { it.name }, { m -> vm.updateSale { it.copy(paymentMethodId = m.id) } })
            TextInput("Observaciones", form.observations, { v -> vm.updateSale { it.copy(observations = v) } }, placeholder = "Opcional…")
            val total = (form.unitValue.toBigDecimalOrNull() ?: BigDecimal.ZERO) * BigDecimal(form.quantity.toIntOrNull() ?: 0)
            Text("Total: ${Format.cop(total)}", style = MaterialTheme.typography.titleMedium)
        }
    }

    state.expense?.let { form ->
        FormSheet(
            title = "Registrar gasto",
            onDismiss = vm::closeExpense,
            onSubmit = vm::saveExpense,
            submitLabel = if (online) "Registrar" else "Guardar sin conexión",
            error = form.error,
            notice = if (!online) "Sin conexión: el gasto queda en el celular y se envía al volver la red." else null,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FairExpenseCategories.forEach { (value, label) ->
                    FilterChip(selected = form.category == value, onClick = { vm.updateExpense { it.copy(category = value) } }, label = { Text(label) })
                }
            }
            TextInput("Descripción", form.description, { v -> vm.updateExpense { it.copy(description = v) } })
            MoneyInput("Valor", form.amount, { v -> vm.updateExpense { it.copy(amount = v) } })
        }
    }

    state.inventory?.let { form ->
        FormSheet(
            title = if (form.editingId == null) "Asignar inventario" else "Editar inventario",
            onDismiss = vm::closeInventory,
            onSubmit = vm::saveInventory,
            submitting = form.saving,
            submitEnabled = online,
            error = form.error,
            notice = if (!online) "Sin conexión: asignar inventario requiere red." else null,
        ) {
            if (form.editingId == null) {
                DropdownField("Lote", lots, form.lot, { it.label }, { o -> vm.updateInventory { it.copy(lot = o) } })
            }
            NumberInput("Bolsas para la feria", form.quantity, { v -> vm.updateInventory { it.copy(quantity = v) } }, decimals = false)
            MoneyInput("Precio de referencia por bolsa", form.unitValue, { v -> vm.updateInventory { it.copy(unitValue = v) } })
        }
    }

    state.confirm?.let { action ->
        val (title, text, label) = when (action) {
            Confirm.CloseFair -> Triple("Cerrar feria", "Se generará la venta consolidada y se devolverá el inventario remanente a bodega.", "Cerrar")
            Confirm.DeleteFair -> Triple("Eliminar feria", "Se deshace todo su efecto: las bolsas vuelven a bodega y se borran sus ventas, gastos y la venta consolidada. No se puede deshacer.", "Eliminar")
            is Confirm.DeleteSale -> Triple("Eliminar venta", "Las bolsas vuelven al inventario de la feria.", "Eliminar")
            is Confirm.DeleteExpense -> Triple("Eliminar gasto", "No se puede deshacer.", "Eliminar")
            is Confirm.DeleteInventory -> Triple("Quitar inventario", "Las bolsas vuelven al lote en bodega. No se puede quitar si ya tiene ventas.", "Quitar")
        }
        ConfirmDialog(title, text, vm::confirm, { vm.ask(null) }, confirmLabel = label)
    }
}

private fun LazyListScope.salesTab(fair: com.mobile.shaya.features.fairs.data.dto.FairDto, isAdmin: Boolean, online: Boolean, vm: FairDetailViewModel) {
    if (fair.isOpen) item { Button(onClick = vm::openSale, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Text(" Registrar venta") } }
    if (fair.fairSales.isEmpty()) item { EmptyState("No hay ventas registradas") }
    items(fair.fairSales.sortedByDescending { it.saleDatetime }, key = { "s" + it.id }) { sale ->
        ListCard(
            title = "${sale.quantity} × ${sale.itemName}",
            subtitle = "${Format.time(sale.saleDatetime)} · ${sale.paymentMethod?.name ?: ""}",
            trailing = Format.cop(sale.total),
            lines = listOfNotNull(sale.observations?.takeIf { it.isNotBlank() }),
        ) {
            if (fair.isOpen && isAdmin) {
                TextButton(onClick = { vm.ask(Confirm.DeleteSale(sale.id)) }, enabled = online) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun LazyListScope.expensesTab(fair: com.mobile.shaya.features.fairs.data.dto.FairDto, isAdmin: Boolean, online: Boolean, vm: FairDetailViewModel) {
    if (fair.isOpen) item { Button(onClick = vm::openExpense, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Text(" Registrar gasto") } }
    if (fair.expenses.isEmpty()) item { EmptyState("No hay gastos registrados") }
    items(fair.expenses.sortedByDescending { it.expenseDatetime }, key = { "e" + it.id }) { expense ->
        ListCard(
            title = expense.description,
            subtitle = Format.dateTime(expense.expenseDatetime),
            trailing = Format.cop(expense.amount),
        ) {
            StatusChip(fairExpenseLabel(expense.category), Tone.Neutral)
            if (fair.isOpen && isAdmin) {
                TextButton(onClick = { vm.ask(Confirm.DeleteExpense(expense.id)) }, enabled = online) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun LazyListScope.inventoryTab(
    fair: com.mobile.shaya.features.fairs.data.dto.FairDto,
    isAdmin: Boolean,
    online: Boolean,
    pendingBags: Map<Int, Int>,
    vm: FairDetailViewModel,
) {
    if (fair.isOpen) {
        item {
            OutlinedButton(onClick = { vm.openInventory() }, enabled = online, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null); Text(" Asignar inventario")
            }
        }
    }
    if (fair.inventory.isEmpty()) item { EmptyState("No hay inventario asignado a esta feria") }
    items(fair.inventory, key = { "i" + it.id }) { inv ->
        val pending = pendingBags[inv.id] ?: 0
        val remaining = inv.remainingQuantity - pending
        ListCard(
            title = inv.name,
            subtitle = "Lote #${inv.lot?.roastedCoffeeId ?: "?"} · ${Format.cop(inv.unitValue)} por bolsa",
            trailing = "$remaining / ${inv.initialQuantity}",
            lines = listOfNotNull(if (pending > 0) "$pending vendidas sin enviar" else null),
            onClick = if (fair.isOpen && online) ({ vm.openInventory(inv) }) else null,
        ) {
            Column(Modifier.weight(1f)) {
                StockBar(if (inv.initialQuantity > 0) remaining.toFloat() / inv.initialQuantity else 0f)
                if (fair.isOpen && isAdmin) {
                    TextButton(onClick = { vm.ask(Confirm.DeleteInventory(inv.id)) }, enabled = online) {
                        Text("Quitar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (!fair.isOpen) item { Notice("Feria cerrada: el inventario sobrante volvió a bodega.", Tone.Info) }
}
