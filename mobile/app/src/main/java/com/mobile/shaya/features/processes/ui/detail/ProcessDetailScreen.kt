package com.mobile.shaya.features.processes.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.mobile.shaya.core.crud.DynamicForm
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.designsystem.components.FormSheet
import com.mobile.shaya.core.di.appContainer
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.ConfirmDialog
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MessageState
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format

@Composable
fun ProcessDetailScreen(id: Int, isAdmin: Boolean, onEdit: (Int) -> Unit, onDeleted: () -> Unit) {
    val vm = appViewModel(key = "process-$id") { ProcessDetailViewModel(it.processesRepository, it.catalog, id) }
    val container = appContainer()
    val categories by container.catalog.expenseCategories.data.collectAsState(initial = null)
    val methods by container.catalog.paymentMethods.data.collectAsState(initial = null)
    val expenseFields = ProcessDetailViewModel.expenseFields(
        categories?.data.orEmpty().map { SelectOption(it.id.toString(), it.name) },
        methods?.data.orEmpty().map { SelectOption(it.id.toString(), it.name) },
    )
    val snackbar = remember { SnackbarHostState() }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    val online = LocalSyncStatus.current.online
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }
    val process = state.process

    ShayaScreen(
        title = process?.let { "Factura ${it.invoiceNumber}" } ?: "Proceso",
        subtitle = process?.let { Format.date(it.processDate) },
        isRoot = false,
        snackbarHostState = snackbar,
        actions = {
            if (isAdmin && process != null && online) {
                IconButton(onClick = { onEdit(id) }) { Icon(Icons.Default.Edit, contentDescription = "Editar") }
                IconButton(onClick = { vm.askDelete(true) }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar") }
            }
        },
    ) { padding ->
        if (process == null) {
            if (state.processes.isLoading) LoadingState(Modifier.padding(padding))
            else MessageState("No se encontró el proceso", Modifier.padding(padding))
            return@ShayaScreen
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CachedBanner(state.processes.updatedAt, state.processes.notice)
            state.error?.let { Notice(it, Tone.Danger) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Pergamino", Format.kg(process.parchmentKg), Modifier.weight(1f), compact = true)
                KpiCard("Resultante", Format.kg(process.resultantKg), Modifier.weight(1f), compact = true)
                KpiCard("Rendimiento", Format.percent(process.yieldPercentage), Modifier.weight(1f), compact = true)
            }

            SectionTitle("Datos del proceso")
            SurfaceCard {
                InfoRow("Lote de pergamino", "#${process.parchmentId}")
                InfoRow("Caficultor", process.parchment?.farmer?.label ?: "—")
                InfoRow("Variedad del lote", process.parchment?.variety ?: "—")
                process.observations?.takeIf { it.isNotBlank() }?.let { InfoRow("Observaciones", it) }
            }

            SectionTitle("Productos")
            process.details.forEach { d ->
                SurfaceCard {
                    InfoRow(d.product?.name ?: "Producto ${d.productId}", "${d.bagQuantity} bolsas", emphasize = true)
                    InfoRow("Gramos por bolsa", "${d.gramsPerBag} g")
                    InfoRow("Valor unitario maquila", Format.cop(d.unitValue))
                    InfoRow("Total línea (IVA incl.)", Format.cop(d.total))
                }
            }

            SectionTitle("Resumen financiero")
            SurfaceCard {
                InfoRow("Subtotal", Format.cop(process.subtotal))
                InfoRow("IVA", Format.cop(process.iva))
                InfoRow("Total maquila", Format.cop(process.total), emphasize = true)
            }

            SectionTitle("Costos de producción")
            val costs = state.costs.data
            when {
                costs != null -> {
                    SurfaceCard {
                        InfoRow("Café pergamino", Format.cop(costs.parchment.cost))
                        InfoRow("Maquila (IVA incl.)", Format.cop(costs.maquila.total))
                        InfoRow("Gastos del proceso", Format.cop(costs.processExpensesTotal))
                        InfoRow("Costo total", Format.cop(costs.totalCost), emphasize = true)
                    }
                    costs.products.forEach { p ->
                        SurfaceCard {
                            InfoRow(p.productName ?: "Producto ${p.productId}", p.unitCost?.let { "${Format.cop(it)} / bolsa" } ?: "Sin costo", emphasize = true)
                            InfoRow("Bolsas", "${p.bagQuantity} × ${p.gramsPerBag} g")
                            InfoRow("Costos fijos por bolsa", Format.cop(p.productExpensesPerBag))
                            p.totalCost?.let { InfoRow("Costo de la línea", Format.cop(it)) }
                        }
                    }
                    SectionTitle("Gastos del proceso") {
                        TextButton(onClick = vm::openExpense, enabled = online) { Text("Agregar gasto") }
                    }
                    if (costs.processExpenses.isEmpty()) {
                        Text("Sin gastos registrados", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        costs.processExpenses.forEach { e ->
                            SurfaceCard {
                                InfoRow(e.category?.name ?: "Gasto", Format.cop(e.amount), emphasize = true)
                                Text(
                                    "${Format.date(e.expenseDate)}${e.description?.let { " · $it" }.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                state.costs.isLoading -> LoadingState(Modifier.padding(24.dp))
                else -> Notice(state.costs.notice ?: "Costos no disponibles", Tone.Warning)
            }
        }
    }

    state.expenseForm?.let { form ->
        FormSheet(
            title = "Gasto del proceso",
            onDismiss = vm::closeExpense,
            onSubmit = { vm.saveExpense(expenseFields) },
            submitting = form.saving,
            submitEnabled = online,
            error = form.error,
            notice = if (!online) "Sin conexión: esta operación requiere red." else null,
        ) {
            DynamicForm(expenseFields, form.values, form.errors, vm::onExpenseField)
        }
    }

    if (state.confirmDelete) {
        ConfirmDialog(
            title = "Eliminar proceso",
            text = "Se eliminan el proceso, sus productos y el café tostado que generó. Si sus lotes ya tienen ventas, ferias, movimientos o gastos, el sistema no lo permite. No se puede deshacer.",
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
        )
    }
}
