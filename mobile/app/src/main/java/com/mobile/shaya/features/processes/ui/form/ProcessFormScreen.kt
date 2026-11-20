package com.mobile.shaya.features.processes.ui.form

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
import com.mobile.shaya.features.processes.domain.preview
import java.math.BigDecimal

@Composable
fun ProcessFormScreen(editingId: Int?, onDone: () -> Unit) {
    val vm = appViewModel(key = "process-form-${editingId ?: "new"}") {
        ProcessFormViewModel(it.processesRepository, it.catalog, editingId)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val parchments by vm.parchments.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    // Lotes con saldo, más el del proceso que se edita
    val parchmentOptions = parchments.filter { it.remainingQuantity.signum() > 0 || it.id == state.parchmentId }
    val totals = preview(state.parchmentKg.toBigDecimalOrNull() ?: BigDecimal.ZERO, state.lines)

    ShayaScreen(title = if (vm.isEditing) "Editar proceso" else "Nuevo proceso", isRoot = false) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!online) Notice("Sin conexión: los procesos requieren red para guardarse.", Tone.Warning)
            SectionTitle("Datos del proceso")
            TextInput("No. factura", state.invoice, { v -> vm.update { it.copy(invoice = v) } })
            DateField("Fecha", state.date, { v -> vm.update { it.copy(date = v) } })
            DropdownField(
                "Pergamino", parchmentOptions, parchmentOptions.firstOrNull { it.id == state.parchmentId },
                { it.label }, { o -> vm.update { it.copy(parchmentId = o.id) } },
            )
            NumberInput("Pergamino enviado (kg)", state.parchmentKg, { v -> vm.update { it.copy(parchmentKg = v) } })
            TextInput("Observaciones", state.observations, { v -> vm.update { it.copy(observations = v) } }, singleLine = false)

            SectionTitle("Productos resultantes")
            state.lines.forEachIndexed { i, line ->
                SurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Producto ${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (state.lines.size > 1) IconButton(onClick = { vm.removeLine(i) }) { Icon(Icons.Default.Close, "Quitar") }
                    }
                    DropdownField("Producto", products, products.firstOrNull { it.id == line.productId }, { it.name }, { vm.selectProduct(i, it) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInput("Bolsas", line.bagQuantity, { vm.updateLine(i, line.copy(bagQuantity = it)) }, Modifier.weight(1f), decimals = false)
                        NumberInput("Gramos / bolsa", line.gramsPerBag, { vm.updateLine(i, line.copy(gramsPerBag = it)) }, Modifier.weight(1f), decimals = false)
                    }
                    MoneyInput("Valor unitario maquila", line.unitValue, { vm.updateLine(i, line.copy(unitValue = it)) })
                    InfoRow("Kg resultante", Format.kg(line.kg))
                    InfoRow("Subtotal línea", Format.cop(line.subtotal))
                }
            }
            OutlinedButton(onClick = vm::addLine) { Icon(Icons.Default.Add, null); Text(" Agregar producto") }

            SectionTitle("Resumen (calculado)")
            SurfaceCard {
                InfoRow("Resultante", Format.kg(totals.resultantKg))
                InfoRow("Rendimiento", Format.percent(totals.yieldPercentage))
                InfoRow("Subtotal", Format.cop(totals.subtotal))
                InfoRow("IVA (5,2 %)", Format.cop(totals.iva))
                InfoRow("Total", Format.cop(totals.total), emphasize = true)
            }

            state.error?.let { Notice(it, Tone.Danger) }
            Button(onClick = vm::save, enabled = online && !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (vm.isEditing) "Guardar cambios" else "Registrar proceso")
            }
        }
    }
}
