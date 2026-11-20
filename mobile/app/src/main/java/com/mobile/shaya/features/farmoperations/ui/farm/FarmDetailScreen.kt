package com.mobile.shaya.features.farmoperations.ui.farm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import com.mobile.shaya.core.designsystem.components.DateField
import com.mobile.shaya.core.designsystem.components.DropdownField
import com.mobile.shaya.core.designsystem.components.FormSheet
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.MessageState
import com.mobile.shaya.core.designsystem.components.MoneyInput
import com.mobile.shaya.core.designsystem.components.NumberInput
import com.mobile.shaya.core.designsystem.components.OutboxCard
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.TextInput
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.model.formatPhone
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborDto
import com.mobile.shaya.features.farmoperations.data.dto.EmployeeDto
import com.mobile.shaya.features.farmoperations.data.dto.PlotDto
import com.mobile.shaya.features.farmoperations.domain.FarmLabels

private enum class FarmTab(val title: String) { PLOTS("Lotes"), CLIMATE("Clima"), LABORS("Jornales"), EMPLOYEES("Empleados") }

@Composable
fun FarmDetailScreen(
    farmId: Int,
    isAdmin: Boolean,
    onOpenPlot: (Int) -> Unit,
    onOpenHarvest: (Int) -> Unit,
) {
    val vm = appViewModel(key = "farm-$farmId") {
        FarmDetailViewModel(it.farmRepository, it.outbox, it.syncEvents, it.json, farmId)
    }
    val farmState by vm.farm.collectAsStateWithLifecycle()
    val plots by vm.plots.collectAsStateWithLifecycle()
    val employees by vm.employees.collectAsStateWithLifecycle()
    val harvests by vm.openHarvests.collectAsStateWithLifecycle()
    val climate by vm.climate.collectAsStateWithLifecycle()
    val labors by vm.dayLabors.collectAsStateWithLifecycle()
    val queued by vm.queued.collectAsStateWithLifecycle()
    val climateForm by vm.climateForm.collectAsStateWithLifecycle()
    val laborForm by vm.laborForm.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val farm = farmState.data
    val activePlots = plots.data.orEmpty().filter { it.isActive }

    ShayaScreen(
        title = farm?.name ?: "Finca",
        subtitle = farm?.let {
            "${it.village}, ${it.municipality}" + if (isAdmin) " · ${it.farmer.fullName}" else ""
        },
        isRoot = false,
        snackbarHostState = snackbar,
        floatingActionButton = {
            when (FarmTab.entries[tab]) {
                FarmTab.CLIMATE -> ExtendedFloatingActionButton(
                    onClick = vm::openClimate,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Registrar clima") },
                )
                FarmTab.LABORS -> ExtendedFloatingActionButton(
                    onClick = vm::openLabor,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Registrar jornal") },
                )
                else -> Unit
            }
        },
    ) { padding ->
        if (farm == null) {
            if (farmState.isLoading) LoadingState(Modifier.padding(padding))
            else MessageState(farmState.notice ?: "No se encontró la finca", Modifier.padding(padding))
            return@ShayaScreen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { CachedBanner(plots.updatedAt, plots.notice ?: farmState.notice) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip("${farm.activePlots} lotes activos", Tone.Success)
                    farm.altitude?.let { StatusChip("${Format.number(it, 0)} m s.n.m.") }
                    farm.totalArea?.let { StatusChip("${Format.number(it, 2)} ha") }
                }
            }

            val open = harvests.data.orEmpty()
            if (open.isNotEmpty()) {
                item { SectionTitle("Cosechas abiertas") }
                items(open, key = { "h-${it.id}" }) { h ->
                    ListCard(
                        title = "${h.plotName} · pasada ${h.passNumber}",
                        subtitle = "Desde ${Format.date(h.startDate)} · ciclo ${h.cycleNumber}",
                        trailing = Format.kg(h.kgRegistered),
                        lines = listOf("${h.worksCount} registros · por pagar ${Format.cop(h.valuePending)}"),
                        onClick = { onOpenHarvest(h.id) },
                    ) { StatusChip("Registrar recolección", Tone.Info) }
                }
            }

            items(queued, key = { "q-${it.id}" }) { entry ->
                OutboxCard(entry, onRetry = { vm.retry(entry.id) }, onDiscard = { vm.discard(entry.id) })
            }

            item {
                PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                    FarmTab.entries.forEachIndexed { i, t ->
                        val count = when (t) {
                            FarmTab.PLOTS -> plots.data?.size
                            FarmTab.CLIMATE -> climate.data?.size
                            FarmTab.LABORS -> labors.data?.size
                            FarmTab.EMPLOYEES -> employees.data?.size
                        }
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t.title + (count?.let { " ($it)" } ?: "")) })
                    }
                }
            }
            when (FarmTab.entries[tab]) {
                FarmTab.PLOTS -> plotsTab(plots.data.orEmpty(), onOpenPlot)
                FarmTab.CLIMATE -> climateTab(climate.data.orEmpty())
                FarmTab.LABORS -> laborsTab(labors.data.orEmpty())
                FarmTab.EMPLOYEES -> employeesTab(employees.data.orEmpty())
            }
        }
    }

    val offlineNotice = if (!online) "Sin conexión: el registro queda en el celular y se envía al volver la red." else null
    val submitLabel = if (online) "Registrar" else "Guardar sin conexión"

    climateForm?.let { form ->
        FormSheet(
            title = "Registrar clima",
            onDismiss = vm::closeClimate,
            onSubmit = vm::saveClimate,
            submitLabel = submitLabel,
            error = form.error,
            notice = offlineNotice ?: "Lluvia y temperaturas del día. Sin lote, aplica a toda la finca.",
        ) {
            DateField("Fecha", form.recordDate, { v -> vm.updateClimate { it.copy(recordDate = v) } })
            PlotPicker(activePlots, form.plot) { p -> vm.updateClimate { it.copy(plot = p) } }
            NumberInput("Lluvia (mm)", form.rainfall, { v -> vm.updateClimate { it.copy(rainfall = v) } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SignedNumber("Mínima (°C)", form.tempMin, Modifier.weight(1f)) { v -> vm.updateClimate { it.copy(tempMin = v) } }
                SignedNumber("Máxima (°C)", form.tempMax, Modifier.weight(1f)) { v -> vm.updateClimate { it.copy(tempMax = v) } }
            }
            TextInput(
                "Observaciones", form.observations, { v -> vm.updateClimate { it.copy(observations = v) } },
                placeholder = "Granizada, vendaval, helada…", singleLine = false,
            )
        }
    }

    laborForm?.let { form ->
        FormSheet(
            title = "Registrar jornal",
            onDismiss = vm::closeLabor,
            onSubmit = vm::saveLabor,
            submitLabel = submitLabel,
            error = form.error,
            notice = offlineNotice,
        ) {
            DropdownField(
                "Trabajador", employees.data.orEmpty().filter { it.active }, form.employee, { it.fullName },
                { e -> vm.updateLabor { it.copy(employee = e) } },
                placeholder = if (employees.data.isNullOrEmpty()) "Sin empleados guardados" else "Elige el empleado",
            )
            DateField("Fecha", form.laborDate, { v -> vm.updateLabor { it.copy(laborDate = v) } })
            DropdownField(
                "Actividad", FarmLabels.LABOR_ACTIVITIES.keys.toList(), form.activity, { FarmLabels.LABOR_ACTIVITIES.getValue(it) },
                { a -> vm.updateLabor { it.copy(activity = a) } },
            )
            if (form.activity == "other") {
                TextInput("¿Cuál actividad?", form.otherDetail, { v -> vm.updateLabor { it.copy(otherDetail = v) } })
            }
            PlotPicker(activePlots, form.plot, emptyLabel = "Sin lote específico") { p -> vm.updateLabor { it.copy(plot = p) } }
            MoneyInput("Valor del jornal", form.dailyValue, { v -> vm.updateLabor { it.copy(dailyValue = v) } })
            TextInput("Observaciones", form.observations, { v -> vm.updateLabor { it.copy(observations = v) } }, placeholder = "Opcional…")
        }
    }
}

/** Lote opcional: la primera opción es «toda la finca» (o «sin lote») */
@Composable
private fun PlotPicker(plots: List<PlotDto>, selected: PlotDto?, emptyLabel: String = "Toda la finca", onSelect: (PlotDto?) -> Unit) {
    val options: List<PlotDto?> = listOf(null) + plots
    DropdownField("Dónde", options, selected, { it?.name ?: emptyLabel }, onSelect, placeholder = emptyLabel)
}

/** Temperatura: admite negativos (heladas) */
@Composable
private fun SignedNumber(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    TextInput(
        label, value,
        { v -> if (v.isEmpty() || v.matches(Regex("-?\\d{0,2}([.,]\\d?)?"))) onChange(v.replace(',', '.')) },
        modifier,
        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    )
}

private fun LazyListScope.plotsTab(plots: List<PlotDto>, onOpen: (Int) -> Unit) {
    if (plots.isEmpty()) item { EmptyText("Esta finca no tiene lotes") }
    items(plots, key = { "p-${it.id}" }) { plot ->
        ListCard(
            title = plot.name,
            subtitle = listOfNotNull(
                plot.variety,
                plot.effectiveAgeYears?.let { "${Format.number(it, 1)} años" },
                plot.area?.let { "${Format.number(it, 2)} ha" },
            ).joinToString(" · "),
            onClick = { onOpen(plot.id) },
        ) {
            when {
                !plot.isActive -> StatusChip("Cerrado", Tone.Neutral)
                plot.activeCycle != null -> StatusChip("Ciclo ${plot.activeCycle.cycleNumber}", Tone.Success)
                else -> StatusChip("Sin ciclo activo", Tone.Warning)
            }
        }
    }
}

private fun LazyListScope.climateTab(records: List<ClimateRecordDto>) {
    item { HintText("Últimos 60 días. El histórico completo está en la web.") }
    if (records.isEmpty()) item { EmptyText("Sin registros de clima recientes") }
    items(records, key = { "c-${it.id}" }) { r ->
        ListCard(
            title = Format.date(r.recordDate),
            subtitle = r.plotName ?: "Toda la finca",
            trailing = r.rainfallMm?.let { "${Format.number(it, 1)} mm" },
            lines = listOfNotNull(
                if (r.tempMinC != null || r.tempMaxC != null) {
                    "Temperatura ${r.tempMinC?.let { Format.number(it, 1) } ?: "—"} a ${r.tempMaxC?.let { Format.number(it, 1) } ?: "—"} °C"
                } else null,
                r.observations,
            ),
        )
    }
}

private fun LazyListScope.laborsTab(labors: List<DayLaborDto>) {
    item { HintText("Últimos 60 días. Los pagos se registran en la web.") }
    if (labors.isEmpty()) item { EmptyText("Sin jornales recientes") }
    items(labors, key = { "l-${it.id}" }) { l ->
        ListCard(
            title = l.employeeName,
            subtitle = "${Format.date(l.laborDate)} · ${FarmLabels.activity(l.activityType, l.otherDetail)}",
            trailing = Format.cop(l.dailyValue),
            lines = listOfNotNull(l.plotName?.let { "Lote $it" }, l.observations),
        ) { StatusChip(if (l.paid) "Pagado" else "Por pagar", if (l.paid) Tone.Success else Tone.Warning) }
    }
}

private fun LazyListScope.employeesTab(employees: List<EmployeeDto>) {
    if (employees.isEmpty()) item { EmptyText("Sin empleados activos") }
    items(employees, key = { "e-${it.id}" }) { e ->
        ListCard(title = e.fullName, lines = listOfNotNull(e.document?.let { "Documento $it" }, e.phone?.let { formatPhone(it) }))
    }
}

@Composable
private fun EmptyText(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun HintText(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
