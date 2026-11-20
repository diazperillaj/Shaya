package com.mobile.shaya.features.farmoperations.ui.plot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.MessageState
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.PlotDto
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class PlotDetailViewModel(repository: FarmRepository, farmId: Int, private val plotId: Int) : ViewModel() {
    private val plotsLoader = Loader(viewModelScope, repository.plots(farmId))
    private val harvestsLoader = Loader(viewModelScope, repository.plotHarvests(plotId))

    /** El lote sale de la lista de la finca: así también se ve sin conexión */
    val plot: StateFlow<DataState<PlotDto>> = plotsLoader.state
        .map { s -> DataState(s.data?.firstOrNull { it.id == plotId }, s.updatedAt, s.refreshing, s.notice) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DataState())

    /** Abiertas primero; luego de la más reciente a la más antigua */
    val harvests: StateFlow<DataState<List<HarvestDto>>> = harvestsLoader.state
        .map { s -> s.copy(data = s.data?.sortedWith(compareByDescending<HarvestDto> { it.isOpen }.thenByDescending { it.startDate })) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DataState())

    fun refresh() {
        plotsLoader.refresh()
        harvestsLoader.refresh()
    }
}

/** ≈ `PlotDetailPage.tsx` (consulta) + `HarvestsSection.tsx`. */
@Composable
fun PlotDetailScreen(farmId: Int, plotId: Int, onOpenHarvest: (Int) -> Unit) {
    val vm = appViewModel(key = "plot-$plotId") { PlotDetailViewModel(it.farmRepository, farmId, plotId) }
    val plotState by vm.plot.collectAsStateWithLifecycle()
    val harvests by vm.harvests.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val plot = plotState.data

    ShayaScreen(
        title = plot?.let { "Lote ${it.name}" } ?: "Lote",
        subtitle = plot?.farmName,
        isRoot = false,
    ) { padding ->
        if (plot == null) {
            if (plotState.isLoading) LoadingState(Modifier.padding(padding))
            else MessageState(plotState.notice ?: "No se encontró el lote", Modifier.padding(padding))
            return@ShayaScreen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { CachedBanner(harvests.updatedAt, harvests.notice) }
            item {
                SurfaceCard {
                    InfoRow("Variedad", plot.variety, emphasize = true)
                    InfoRow("Edad del cultivo", plot.effectiveAgeYears?.let { "${Format.number(it, 1)} años" } ?: "—")
                    plot.plantingDate?.let { InfoRow("Siembra", Format.date(it)) }
                    plot.lastZocaDate?.let { InfoRow("Última zoca", Format.date(it)) }
                    plot.area?.let { InfoRow("Área", "${Format.number(it, 2)} ha") }
                    plot.seedlingCount?.let { InfoRow("Árboles", Format.number(it)) }
                    plot.shadeType?.let { InfoRow("Sombrío", it) }
                    plot.soilType?.let { InfoRow("Suelo", it) }
                    plot.observations?.takeIf { it.isNotBlank() }?.let { InfoRow("Observaciones", it) }
                }
            }
            item {
                val cycle = plot.activeCycle
                when {
                    !plot.isActive -> StatusChip("Lote cerrado", Tone.Neutral)
                    cycle != null -> StatusChip("Ciclo ${cycle.cycleNumber} desde ${Format.date(cycle.startDate)}", Tone.Success)
                    else -> StatusChip("Sin ciclo activo: se abre desde la web", Tone.Warning)
                }
            }
            item { SectionTitle("Cosechas") }
            when {
                harvests.isLoading -> item { LoadingState(Modifier.padding(24.dp)) }
                harvests.data.isNullOrEmpty() -> item {
                    Text(
                        "Sin cosechas registradas. Las pasadas de cosecha se abren desde la web.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> items(harvests.data.orEmpty(), key = { it.id }) { h ->
                    ListCard(
                        title = "Pasada ${h.passNumber} · ciclo ${h.cycleNumber}",
                        subtitle = Format.date(h.startDate) + (h.endDate?.let { " – ${Format.date(it)}" } ?: ""),
                        trailing = Format.kg(h.kgRegistered),
                        lines = listOf("${h.worksCount} registros · ${Format.cop(h.valueTotal)} · por pagar ${Format.cop(h.valuePending)}"),
                        onClick = { onOpenHarvest(h.id) },
                    ) {
                        StatusChip(if (h.isOpen) "Abierta" else "Cerrada", if (h.isOpen) Tone.Success else Tone.Neutral)
                    }
                }
            }
        }
    }
}
