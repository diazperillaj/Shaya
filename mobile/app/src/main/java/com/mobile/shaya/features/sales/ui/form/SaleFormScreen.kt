package com.mobile.shaya.features.sales.ui.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.DateField
import com.mobile.shaya.core.designsystem.components.DropdownField
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MoneyInput
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.NumberInput
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.TextInput
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.sales.domain.SaleStatus
import com.mobile.shaya.features.sales.domain.totals

@Composable
fun SaleFormScreen(editingId: Int?, isAdmin: Boolean, onDone: () -> Unit) {
    val vm = appViewModel(key = "sale-form-${editingId ?: "new"}") { SaleFormViewModel(it.salesRepository, it.catalog, editingId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val methods by vm.paymentMethods.collectAsStateWithLifecycle()
    val sellers by vm.sellers.collectAsStateWithLifecycle()
    val lots by vm.lotOptions.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    LaunchedEffect(state.saved) { if (state.saved) onDone() }
    val sum = totals(state.lines)

    ShayaScreen(title = if (vm.isEditing) "Editar venta" else "Nueva venta", isRoot = false) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!online) Notice("Sin conexión: las ventas requieren red para descontar el inventario.", Tone.Warning)

            SectionTitle("Datos de la venta")
            DropdownField("Cliente", customers, customers.firstOrNull { it.id == state.customerId }, { it.label }, { c -> vm.update { it.copy(customerId = c.id) } })
            DateField("Fecha", state.date, { v -> vm.update { it.copy(date = v) } })
            DropdownField("Método de pago", methods, methods.firstOrNull { it.id == state.paymentMethodId }, { it.name }, { m -> vm.update { it.copy(paymentMethodId = m.id) } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SaleStatus.IN_PROGRESS, SaleStatus.COMPLETED).forEach { status ->
                    FilterChip(selected = state.status == status, onClick = { vm.update { it.copy(status = status) } }, label = { Text(SaleStatus.label(status)) })
                }
            }
            if (isAdmin) {
                DropdownField(
                    "Asignar a vendedor", sellers, sellers.firstOrNull { it.id == state.userId }, { it.label },
                    { u -> vm.update { it.copy(userId = u.id) } }, placeholder = "Yo",
                )
            }
            TextInput("Observaciones", state.observations, { v -> vm.update { it.copy(observations = v) } }, singleLine = false)

            SectionTitle("Productos")
            state.lines.forEachIndexed { i, line ->
                SurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Producto ${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (state.lines.size > 1) IconButton(onClick = { vm.removeLine(i) }) { Icon(Icons.Default.Close, "Quitar") }
                    }
                    DropdownField("Lote y presentación", lots, lots.firstOrNull { it.product.detailId == line.detailId }, { it.label }, { vm.updateLine(i, line.copy(detailId = it.product.detailId)) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInput("Cantidad", line.quantity, { vm.updateLine(i, line.copy(quantity = it)) }, Modifier.weight(1f), decimals = false)
                        NumberInput("IVA (%)", line.ivaPercentage, { vm.updateLine(i, line.copy(ivaPercentage = it)) }, Modifier.weight(1f))
                    }
                    MoneyInput("Valor unitario", line.unitValue, { vm.updateLine(i, line.copy(unitValue = it)) })
                    line.detailId?.let { InfoRow("Disponibles", "${vm.available(it)} bolsas") }
                    InfoRow("Total línea", Format.cop(line.total), emphasize = true)
                }
            }
            OutlinedButton(onClick = vm::addLine) { Icon(Icons.Default.Add, null); Text(" Agregar producto") }

            SectionTitle("Resumen financiero (calculado)")
            SurfaceCard {
                InfoRow("Subtotal", Format.cop(sum.subtotal))
                InfoRow("IVA", Format.cop(sum.iva))
                InfoRow("Total", Format.cop(sum.total), emphasize = true)
            }

            state.error?.let { Notice(it, Tone.Danger) }
            Button(onClick = { vm.save(isAdmin) }, enabled = online && !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (vm.isEditing) "Guardar cambios" else "Registrar venta")
            }
        }
    }
}
