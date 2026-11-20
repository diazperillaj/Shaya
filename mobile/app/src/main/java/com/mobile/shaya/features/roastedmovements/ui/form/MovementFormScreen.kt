package com.mobile.shaya.features.roastedmovements.ui.form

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
import com.mobile.shaya.core.catalog.LotProductOption
import com.mobile.shaya.core.catalog.availableProducts
import com.mobile.shaya.core.designsystem.components.DateField
import com.mobile.shaya.core.designsystem.components.DropdownField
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
import com.mobile.shaya.features.roastedmovements.domain.EntryLine
import com.mobile.shaya.features.roastedmovements.domain.MovementKind

/** ≈ `MovementFormModal.tsx`: salida, entrada o reempaque. Se guarda aunque no haya red. */
@Composable
fun MovementFormScreen(onDone: () -> Unit) {
    val vm = appViewModel { MovementFormViewModel(it.movementsRepository, it.catalog) }
    val state by vm.state.collectAsStateWithLifecycle()
    val lots by vm.lots.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val draft = state.draft
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    // Se derivan del estado observado: se actualizan cuando llegan los saldos del servidor
    val available = lots.availableProducts()
    val allLotProducts = lots.flatMap { lot -> lot.products.map { LotProductOption(lot, it) } }

    ShayaScreen(title = "Nuevo movimiento", isRoot = false) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MovementKind.entries.forEach { kind ->
                    FilterChip(selected = draft.kind == kind, onClick = { vm.setKind(kind) }, label = { Text(kind.label) })
                }
            }
            Text(draft.kind.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!online) Notice("Sin conexión: se guardará en el celular y se enviará cuando vuelva la red. Los saldos son los de la última copia.", Tone.Warning)

            DateField("Fecha", draft.date, { v -> vm.update { it.copy(date = v) } })
            TextInput("Observaciones", draft.observations, { v -> vm.update { it.copy(observations = v) } }, singleLine = false)

            when (draft.kind) {
                MovementKind.Exit -> {
                    SectionTitle("Lotes a sacar")
                    draft.exits.forEachIndexed { i, line ->
                        SurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Salida ${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                if (draft.exits.size > 1) IconButton(onClick = { vm.removeExit(i) }) { Icon(Icons.Default.Close, "Quitar") }
                            }
                            DropdownField("Lote", available, available.firstOrNull { it.product.detailId == line.detailId }, { it.label }, { vm.updateExit(i, line.copy(detailId = it.product.detailId)) })
                            NumberInput("Bolsas", line.quantity, { vm.updateExit(i, line.copy(quantity = it)) }, decimals = false)
                        }
                    }
                    OutlinedButton(onClick = vm::addExit) { Icon(Icons.Default.Add, null); Text(" Agregar salida") }
                }
                MovementKind.Entry, MovementKind.Repack -> {
                    if (draft.kind == MovementKind.Repack) {
                        SectionTitle("Lote de origen (se saca)")
                        DropdownField("Lote", available, available.firstOrNull { it.product.detailId == draft.sourceDetailId }, { it.label }, { o -> vm.update { it.copy(sourceDetailId = o.product.detailId) } })
                        NumberInput("Bolsas a sacar", draft.sourceQuantity, { v -> vm.update { it.copy(sourceQuantity = v) } }, decimals = false)
                    }
                    SectionTitle(if (draft.kind == MovementKind.Repack) "Entradas (lo que se reempaca)" else "Entradas")
                    draft.entries.forEachIndexed { i, line ->
                        EntryCard(
                            index = i,
                            line = line,
                            repack = draft.kind == MovementKind.Repack,
                            removable = draft.entries.size > 1,
                            lotProducts = allLotProducts,
                            products = products,
                            lots = lots,
                            onChange = { vm.updateEntry(i, it) },
                            onRemove = { vm.removeEntry(i) },
                        )
                    }
                    OutlinedButton(onClick = vm::addEntry) { Icon(Icons.Default.Add, null); Text(" Agregar entrada") }
                }
            }

            state.error?.let { Notice(it, Tone.Danger) }
            Button(onClick = vm::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (online) "Guardar movimiento" else "Guardar sin conexión")
            }
        }
    }
}

@Composable
private fun EntryCard(
    index: Int,
    line: EntryLine,
    repack: Boolean,
    removable: Boolean,
    lotProducts: List<com.mobile.shaya.core.catalog.LotProductOption>,
    products: List<com.mobile.shaya.core.catalog.ProductOption>,
    lots: List<com.mobile.shaya.core.catalog.RoastedLot>,
    onChange: (EntryLine) -> Unit,
    onRemove: () -> Unit,
) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Entrada ${index + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (removable) IconButton(onClick = onRemove) { Icon(Icons.Default.Close, "Quitar") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = line.existing, onClick = { onChange(line.copy(existing = true)) }, label = { Text("Lote existente") })
            FilterChip(selected = !line.existing, onClick = { onChange(line.copy(existing = false)) }, label = { Text("Producto nuevo") })
        }
        if (line.existing) {
            DropdownField("Lote destino", lotProducts, lotProducts.firstOrNull { it.product.detailId == line.detailId }, { it.label }, { onChange(line.copy(detailId = it.product.detailId)) })
        } else {
            val coffee = products.filter { it.type == "processed" }
            DropdownField("Producto", coffee, coffee.firstOrNull { it.id == line.productId }, { it.name }, { onChange(line.copy(productId = it.id)) })
            if (!repack) {
                DropdownField("Maquilado destino", lots, lots.firstOrNull { it.id == line.roastedCoffeeId }, { "Lote #${it.id}${it.variety?.let { v -> " · $v" }.orEmpty()}" }, { onChange(line.copy(roastedCoffeeId = it.id)) })
            }
        }
        NumberInput("Bolsas", line.quantity, { onChange(line.copy(quantity = it)) }, decimals = false)
        if (repack) NumberInput("Gramos por bolsa", line.gramsPerBag, { onChange(line.copy(gramsPerBag = it)) }, decimals = false)
        if (!repack && !line.existing) MoneyInput("Costo unitario (opcional)", line.manualUnitCost, { onChange(line.copy(manualUnitCost = it)) })
    }
}
