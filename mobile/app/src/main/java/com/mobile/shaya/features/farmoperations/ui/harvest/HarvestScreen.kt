package com.mobile.shaya.features.farmoperations.ui.harvest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.DateField
import com.mobile.shaya.core.designsystem.components.DropdownField
import com.mobile.shaya.core.designsystem.components.ErrorState
import com.mobile.shaya.core.designsystem.components.FormSheet
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MoneyInput
import com.mobile.shaya.core.designsystem.components.NumberInput
import com.mobile.shaya.core.designsystem.components.OutboxCard
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.domain.FarmLabels
import com.mobile.shaya.features.farmoperations.domain.WeightUnit
import com.mobile.shaya.features.farmoperations.domain.queuedTotals
import java.math.RoundingMode

@Composable
fun HarvestScreen(farmId: Int, harvestId: Int) {
    val vm = appViewModel(key = "harvest-$harvestId") {
        HarvestViewModel(it.farmRepository, it.outbox, it.syncEvents, it.json, farmId, harvestId)
    }
    val state by vm.harvest.collectAsStateWithLifecycle()
    val employees by vm.employees.collectAsStateWithLifecycle()
    val queuedEntries by vm.queuedEntries.collectAsStateWithLifecycle()
    val queued by vm.queued.collectAsStateWithLifecycle()
    val form by vm.form.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    val harvest = state.data

    ShayaScreen(
        title = harvest?.let { "Cosecha · pasada ${it.passNumber}" } ?: "Cosecha",
        subtitle = harvest?.let { "Lote ${it.plotName} · ciclo ${it.cycleNumber}" },
        isRoot = false,
        snackbarHostState = snackbar,
        floatingActionButton = {
            if (harvest?.isOpen == true) {
                ExtendedFloatingActionButton(
                    onClick = vm::openWork,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Registrar recolección") },
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            harvest == null -> ErrorState(
                state.notice?.let { "$it. Abre la finca con señal para guardar sus cosechas abiertas." } ?: "Cosecha no disponible",
                vm::refresh,
                Modifier.padding(padding),
            )
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val extra = queuedTotals(queued, harvest)
                val kg = harvest.kgRegistered + extra.kg
                item { CachedBanner(state.updatedAt, state.notice) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiCard("Recogido", Format.kg(kg), Modifier.weight(1f), "${Format.number(kg.divide(WeightUnit.ARROBA.kg, 1, RoundingMode.HALF_UP))} @", compact = true)
                        KpiCard("Valor", Format.cop(harvest.valueTotal + extra.value), Modifier.weight(1f), compact = true)
                        KpiCard("Por pagar", Format.cop(harvest.valuePending + extra.value), Modifier.weight(1f), compact = true)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusChip(if (harvest.isOpen) "Abierta" else "Cerrada", if (harvest.isOpen) Tone.Success else Tone.Neutral)
                        if (extra.count > 0) StatusChip("Incluye ${extra.count} sin enviar", Tone.Warning)
                    }
                }
                items(queuedEntries, key = { "q-${it.id}" }) { entry ->
                    OutboxCard(entry, onRetry = { vm.retry(entry.id) }, onDiscard = { vm.discard(entry.id) })
                }
                item {
                    SurfaceCard {
                        InfoRow("Inicio", Format.date(harvest.startDate))
                        harvest.endDate?.let { InfoRow("Fin", Format.date(it)) }
                        InfoRow("Tarifa por kg", harvest.ratePerKg?.let { Format.cop(it) } ?: "Sin tarifa")
                        InfoRow("Jornal", harvest.ratePerDay?.let { Format.cop(it) } ?: "Sin jornal")
                        harvest.totalCherryKg?.let { InfoRow("Cereza total (al cierre)", Format.kg(it)) }
                    }
                }

                val collectors = HarvestViewModel.collectors(harvest)
                if (collectors.isNotEmpty()) {
                    item { SectionTitle("Por recolector") }
                    item {
                        SurfaceCard {
                            collectors.forEach { c ->
                                InfoRow("${c.name} · ${c.days} d", "${Format.kg(c.kg)} · ${Format.cop(c.value)}")
                            }
                        }
                    }
                }

                item { SectionTitle("Recolección (${harvest.works.size})") }
                if (harvest.works.isEmpty()) {
                    item {
                        Text("Aún no hay recolección registrada", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(harvest.works.sortedByDescending { it.workDate }, key = { it.id }) { w ->
                    ListCard(
                        title = w.employeeName,
                        subtitle = "${Format.date(w.workDate)} · ${FarmLabels.paymentType(w.paymentType)}",
                        trailing = Format.cop(w.totalValue),
                        lines = listOfNotNull(w.kgCollected?.let { Format.kg(it) }),
                    ) { StatusChip(if (w.paid) "Pagado" else "Por pagar", if (w.paid) Tone.Success else Tone.Warning) }
                }
            }
        }
    }

    val h = harvest
    form?.let { f ->
        if (h == null) return@let
        FormSheet(
            title = "Registrar recolección",
            onDismiss = vm::closeWork,
            onSubmit = vm::saveWork,
            submitLabel = if (online) "Registrar" else "Guardar sin conexión",
            error = f.error,
            notice = if (!online) "Sin conexión: la recolección queda en el celular y se envía al volver la red." else null,
        ) {
            DropdownField(
                "Recolector", employees, f.employee, { it.fullName }, { e -> vm.updateWork { it.copy(employee = e) } },
                placeholder = if (employees.isEmpty()) "Sin empleados guardados" else "Elige el empleado",
            )
            DateField("Fecha", f.workDate, { v -> vm.updateWork { it.copy(workDate = v) } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FarmLabels.PAYMENT_TYPES.forEach { (value, label) ->
                    FilterChip(
                        selected = f.paymentType == value,
                        onClick = { vm.updateWork { it.copy(paymentType = value) } },
                        label = { Text(label) },
                    )
                }
            }
            val perKg = f.paymentType == "per_kg"
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberInput(
                    if (perKg) "Café recogido" else "Café recogido (opcional)",
                    f.kg, { v -> vm.updateWork { it.copy(kg = v) } }, Modifier.weight(1f),
                    supportingText = if (f.unit == WeightUnit.ARROBA) f.kg.toBigDecimalOrNull()?.let { Format.kg(it * WeightUnit.ARROBA.kg) } else null,
                )
                WeightUnit.entries.forEach { u ->
                    FilterChip(selected = f.unit == u, onClick = { vm.updateWork { it.copy(unit = u) } }, label = { Text(u.label) })
                }
            }
            if (perKg) {
                MoneyInput("Tarifa por kg (vacío = ${h.ratePerKg?.let { Format.cop(it) } ?: "sin tarifa"})", f.ratePerKg, { v -> vm.updateWork { it.copy(ratePerKg = v) } })
            } else {
                MoneyInput("Valor del jornal (vacío = ${h.ratePerDay?.let { Format.cop(it) } ?: "sin jornal"})", f.dayValue, { v -> vm.updateWork { it.copy(dayValue = v) } })
            }
            Text(
                "Valor a pagar: ${vm.estimate(f)?.let { Format.cop(it) } ?: "—"}",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

