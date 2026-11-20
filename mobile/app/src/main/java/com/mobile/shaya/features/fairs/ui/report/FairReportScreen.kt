package com.mobile.shaya.features.fairs.ui.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.mobile.shaya.core.designsystem.components.BarRow
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.ChartCard
import com.mobile.shaya.core.designsystem.components.ErrorState
import com.mobile.shaya.core.designsystem.components.HorizontalBars
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.SeriesColors
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StockBar
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.fairs.data.FairsRepository
import com.mobile.shaya.features.fairs.data.dto.FairReportDto
import com.mobile.shaya.features.fairs.domain.fairExpenseLabel
import kotlinx.coroutines.flow.StateFlow

class FairReportViewModel(repository: FairsRepository, id: Int) : ViewModel() {
    private val loader = Loader(viewModelScope, repository.report(id))
    val state: StateFlow<DataState<FairReportDto>> = loader.state
    fun refresh() = loader.refresh()
}

/** ≈ `FairReportPage.tsx`: resultados de la feria (calculados por el backend) */
@Composable
fun FairReportScreen(id: Int) {
    val vm = appViewModel(key = "fair-report-$id") { FairReportViewModel(it.fairsRepository, id) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val report = state.data

    ShayaScreen(title = "Informe de feria", subtitle = report?.fair?.name, isRoot = false) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.isError || report == null -> ErrorState(state.notice ?: "Informe no disponible", vm::refresh, Modifier.padding(padding))
            else -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CachedBanner(state.updatedAt, state.notice)
                val k = report.kpis
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard("Ventas", Format.cop(k.totalSales), Modifier.weight(1f), "${k.totalTransactions} transacciones")
                    KpiCard("Ticket promedio", Format.cop(k.avgSaleValue), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard("Gastos", Format.cop(k.totalExpenses), Modifier.weight(1f))
                    KpiCard("Ganancia neta", Format.cop(k.netProfit), Modifier.weight(1f), "Margen ${Format.percent(k.marginPercentage)}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard("Bolsas vendidas", "${k.totalBagsSold} / ${k.totalBagsAssigned}", Modifier.weight(1f), "Quedan ${k.totalBagsRemaining}")
                    KpiCard("Aprovechamiento", Format.percent(k.inventoryUtilization), Modifier.weight(1f), k.durationHours?.let { "Duración ${Format.number(it, 1)} h" })
                }

                // El backend envía dos series: «Unidades vendidas» e «Ingresos ($)»
                val series = report.salesByProduct.series
                val revenue = (series.firstOrNull { it.name.startsWith("Ingresos") } ?: series.lastOrNull())?.data.orEmpty()
                val units = series.firstOrNull { it.name.startsWith("Unidades") }?.data.orEmpty()
                ChartCard("Ventas por producto", "Ingresos y unidades vendidas") {
                    HorizontalBars(report.salesByProduct.labels.mapIndexed { i, label ->
                        val v = revenue.getOrElse(i) { 0.0 }
                        val u = units.getOrNull(i)?.toInt()
                        BarRow(label + (u?.let { " · $it u." } ?: ""), v, SeriesColors[i % SeriesColors.size], Format.cop(v))
                    })
                }
                ChartCard("Gastos por categoría") {
                    HorizontalBars(report.expensesByCategory.labels.mapIndexed { i, label ->
                        val v = report.expensesByCategory.data.getOrElse(i) { 0.0 }
                        BarRow(fairExpenseLabel(label), v, SeriesColors[(i + 1) % SeriesColors.size], Format.cop(v))
                    })
                }

                SectionTitle("Inventario de la feria")
                report.inventoryStatus.forEach { item ->
                    SurfaceCard {
                        InfoRow(item.productName, "${item.soldQuantity} de ${item.initialQuantity} vendidas", emphasize = true)
                        StockBar(item.utilization.toFloat() / 100f)
                        InfoRow("Ingresos", Format.cop(item.revenue))
                        InfoRow("Sobrante", "${item.remainingQuantity} bolsas")
                    }
                }
            }
        }
    }
}
