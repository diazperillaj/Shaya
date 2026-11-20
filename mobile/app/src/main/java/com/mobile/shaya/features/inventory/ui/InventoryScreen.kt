package com.mobile.shaya.features.inventory.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.OfflineSupport
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.StockBar
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appContainer
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.inventory.data.InventoryRepository
import com.mobile.shaya.features.inventory.data.dto.ParchmentDto
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** ≈ `inventory/models/fields.ts`. Al editar, la cantidad inicial pasa a ser el saldo. */
private fun parchmentFields(farmers: List<SelectOption>, editing: Boolean) = listOf(
    FieldSpec("farmer", "Caficultor", FieldType.Select, farmers, required = true),
    FieldSpec("variety", "Variedad", minLength = 2),
    FieldSpec("altitude", "Altitud (m.s.n.m)", FieldType.Number, hint = "Entre 800 y 2.500"),
    FieldSpec("humidity", "Humedad (%)", FieldType.Decimal),
    FieldSpec("full_price", "Precio por carga (125 kg)", FieldType.Money, required = true),
    if (editing) FieldSpec("remaining_quantity", "Cantidad restante (kg)", FieldType.Decimal, required = true)
    else FieldSpec("quantity", "Cantidad inicial (kg)", FieldType.Decimal, required = true),
    FieldSpec("date", "Fecha de compra", FieldType.Date, required = true),
    FieldSpec("observation", "Observaciones", FieldType.TextArea),
)

/** Reglas de `ParchmentCreate` del backend: fecha no futura, altitud y humedad en rango. */
private fun validateParchment(values: FormValues, creating: Boolean): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    val date = runCatching { LocalDate.parse(values.text("date")) }.getOrNull()
    if (date != null && date.isAfter(LocalDate.now(Format.BOGOTA))) errors["date"] = "La fecha no puede ser futura"
    values.decimal("altitude")?.let {
        if (it > BigDecimal.ZERO && (it < BigDecimal(800) || it > BigDecimal(2500))) errors["altitude"] = "Debe estar entre 800 y 2.500 m"
    }
    values.decimal("humidity")?.let { if (it > BigDecimal(100)) errors["humidity"] = "Máximo 100 %" }
    if (creating) values.decimal("quantity")?.let { if (it <= BigDecimal.ZERO) errors["quantity"] = "Debe ser mayor a 0" }
    values.decimal("full_price")?.let { if (it <= BigDecimal.ZERO) errors["full_price"] = "Debe ser mayor a 0" }
    return errors
}

/** Valor de lo que queda del lote: saldo × (valor del lote / kg comprados) */
private fun ParchmentDto.remainingValue(): BigDecimal =
    if (initialQuantity.signum() == 0) BigDecimal.ZERO
    else remainingQuantity * purchasePrice.divide(initialQuantity, 6, RoundingMode.HALF_UP)

/**
 * ≈ `InventoryPage.tsx`: lotes de café pergamino comprados. Registrar una
 * compra funciona sin conexión; editar y eliminar son del administrador.
 */
@Composable
fun InventoryScreen(isAdmin: Boolean) {
    val container = appContainer()
    val farmers by container.catalog.farmers.data.collectAsState(initial = null)
    LaunchedEffect(Unit) { container.catalog.farmers.refresh(); container.catalog.products.refresh() }
    val farmerOptions = farmers?.data.orEmpty().map { SelectOption(it.id.toString(), it.label) }

    val vm = appViewModel {
        CrudViewModel(
            repository = it.inventoryRepository,
            fields = parchmentFields(emptyList(), editing = false),
            searchText = { p: ParchmentDto -> "${p.farmer.label} ${p.variety.orEmpty()} ${p.originBatch.orEmpty()} #${p.id}" },
            defaults = mapOf("date" to Format.todayIso()),
            offline = OfflineSupport(it.outbox, it.syncEvents, InventoryRepository.FEATURE),
            extraValidation = ::validateParchment,
            fieldsForMode = { editing -> parchmentFields(emptyList(), editing) },
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var onlyAvailable by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(onlyAvailable) { vm.setFilter { p: ParchmentDto -> !onlyAvailable || p.remainingQuantity.signum() > 0 } }

    val lots = state.data.data.orEmpty()
    val available = lots.fold(BigDecimal.ZERO) { acc, p -> acc + p.remainingQuantity }
    val value = lots.fold(BigDecimal.ZERO) { acc, p -> acc + p.remainingValue() }

    CrudScreen(
        title = "Inventario pergamino",
        entityName = "compra",
        vm = vm,
        fields = parchmentFields(farmerOptions, editing = false),
        fieldsFor = { editing -> parchmentFields(farmerOptions, editing) },
        canWrite = true,
        canDelete = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar por caficultor, variedad o lote",
        emptyText = if (onlyAvailable) "No hay lotes con saldo" else "No hay compras registradas",
        filters = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard("Disponible", Format.kg(available), Modifier.weight(1f), hint = "${lots.count { it.remainingQuantity.signum() > 0 }} lotes con saldo")
                    KpiCard("Valor en bodega", Format.cop(value), Modifier.weight(1f), hint = "A precio de compra")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = onlyAvailable, onClick = { onlyAvailable = true }, label = { Text("Con saldo") })
                    FilterChip(selected = !onlyAvailable, onClick = { onlyAvailable = false }, label = { Text("Todos") })
                }
            }
        },
    ) { lot, onEdit ->
        ListCard(
            title = "Lote #${lot.id} · ${lot.variety ?: "Sin variedad"}",
            subtitle = lot.farmer.label,
            trailing = Format.kg(lot.remainingQuantity),
            lines = listOfNotNull(
                "Comprado el ${Format.date(lot.purchaseDate)} · ${Format.kg(lot.initialQuantity)} iniciales",
                "Carga ${Format.cop(lot.fullPrice)} · lote ${Format.cop(lot.purchasePrice)}",
                listOfNotNull(
                    lot.altitude?.takeIf { it.signum() > 0 }?.let { "${Format.number(it, 0)} msnm" },
                    lot.humidity?.let { "Humedad ${Format.percent(it)}" },
                ).joinToString(" · ").ifBlank { null },
            ),
            // El administrador edita; el resto del personal solo registra compras
            onClick = onEdit.takeIf { isAdmin },
        ) {
            val fraction = if (lot.initialQuantity.signum() == 0) 0f
            else lot.remainingQuantity.divide(lot.initialQuantity, 4, RoundingMode.HALF_UP).toFloat()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StockBar(fraction)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (lot.remainingQuantity.signum() == 0) StatusChip("Agotado", Tone.Neutral)
                    if (lot.dryingId != null) StatusChip("Producción propia", Tone.Success)
                    lot.originBatch?.let {
                        Text("Lote origen $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
