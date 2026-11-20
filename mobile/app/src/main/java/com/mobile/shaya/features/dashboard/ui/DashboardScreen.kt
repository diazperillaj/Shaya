package com.mobile.shaya.features.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.BarRow
import com.mobile.shaya.core.designsystem.components.BarSeries
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.ChartCard
import com.mobile.shaya.core.designsystem.components.ErrorState
import com.mobile.shaya.core.designsystem.components.GroupedColumns
import com.mobile.shaya.core.designsystem.components.HorizontalBars
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.designsystem.components.SectionTitle
import com.mobile.shaya.core.designsystem.components.SeriesColors
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StockBar
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.model.BarChartDto
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.dashboard.data.dto.DashboardChartsDto
import com.mobile.shaya.features.dashboard.data.dto.DashboardKpisDto
import com.mobile.shaya.features.dashboard.domain.DashboardMetrics
import com.mobile.shaya.features.dashboard.domain.shares

private val ExpenseColor = Color(0xFFDC2626)

/** Inicio (≈ `DashboardPage.tsx`): indicadores del negocio y gráficas de los últimos meses. */
@Composable
fun DashboardScreen() {
    val vm = appViewModel(key = "dashboard") { DashboardViewModel(it.dashboardRepository) }
    val kpis by vm.kpis.collectAsStateWithLifecycle()
    val charts by vm.charts.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }

    ShayaScreen(
        title = "Inicio",
        subtitle = "Resumen del negocio",
        actions = {
            IconButton(onClick = vm::refresh, enabled = !kpis.refreshing) {
                Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
            }
        },
    ) { padding ->
        val k = kpis.data
        when {
            kpis.isLoading -> LoadingState(Modifier.padding(padding))
            kpis.isError || k == null -> ErrorState(kpis.notice ?: "Error cargando el tablero", vm::refresh, Modifier.padding(padding))
            else -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CachedBanner(kpis.updatedAt, kpis.notice)
                KpiGrid(k)
                val c = charts.data
                when {
                    c != null -> Charts(c)
                    charts.isLoading -> LoadingState(Modifier.padding(24.dp))
                    else -> Notice(charts.notice ?: "Gráficas no disponibles", Tone.Warning)
                }
            }
        }
    }
}

@Composable
private fun KpiGrid(k: DashboardKpisDto) {
    val m = DashboardMetrics.from(k)
    KpiCard("Precio café", k.coffeePriceRaw, hint = "Bolsa 125 kg · COP")
    KpiRow(
        { KpiCard("Ventas este mes", Format.cop(k.salesTotalMonth), it, "${k.salesCountMonth} ${if (k.salesCountMonth == 1) "venta" else "ventas"}") },
        { KpiCard("Total acumulado", Format.cop(k.salesTotalAllTime), it, "${k.salesCountAllTime} ventas en total") },
    )
    KpiRow(
        { KpiCard("Inventario tostado", "${Format.number(k.roastedBagsAvailable)} bolsas", it, "${m.roastedAvailablePct}% disponible") },
        { KpiCard("Pergamino disponible", "${Format.number(k.parchmentAvailableKg, 1)} kg", it, "Stock pergamino seco") },
    )
    KpiRow(
        { KpiCard("Bolsas producidas", Format.number(k.roastedBagsTotal), it, "${Format.number(m.roastedSold)} vendidas") },
        { KpiCard("Gastos este mes", Format.cop(k.expensesTotalMonth), it, m.expenseHint) },
    )
    KpiRow(
        { KpiCard("Utilidad del mes", Format.cop(k.netMonth), it, "Ventas − gastos del mes") },
        { KpiCard("Después de gastos", Format.cop(k.netAllTime), it, "Utilidad histórica") },
    )
    KpiRow(
        { KpiCard("Gastos acumulados", Format.cop(k.expensesTotalAllTime), it, "Total histórico") },
        { KpiCard("Ticket promedio", Format.cop(m.avgTicket), it, if (k.salesCountMonth > 0) "Por venta este mes" else "Sin ventas este mes") },
    )
    KpiCard(
        "Margen del mes",
        m.marginMonthPct?.let { Format.number(it, 1) + " %" } ?: "—",
        hint = "Utilidad / ventas del mes",
    )
}

@Composable
private fun KpiRow(left: @Composable (Modifier) -> Unit, right: @Composable (Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        left(Modifier.weight(1f))
        right(Modifier.weight(1f))
    }
}

@Composable
private fun Charts(c: DashboardChartsDto) {
    // Ingresos y número de ventas tienen escalas distintas: una fila por mes con ambos
    val revenue = c.salesByMonth.series("Ingresos")
    val counts = c.salesByMonth.series("N°")
    ChartCard("Ingresos por mes", "Últimos 6 meses") {
        HorizontalBars(c.salesByMonth.labels.mapIndexed { i, label ->
            val v = c.salesByMonth.value(revenue, i)
            BarRow("$label · ${c.salesByMonth.value(counts, i).toInt()} ventas", v, SeriesColors[0], Format.cop(v))
        })
    }

    val units = c.topProducts.series("Unidades")
    ChartCard("Top productos vendidos", "Por unidades vendidas") {
        HorizontalBars(c.topProducts.labels.mapIndexed { i, label ->
            val u = c.topProducts.value(units, i)
            BarRow(label, u, SeriesColors[2], "${Format.number(u)} u.")
        })
    }

    IncomeVsExpenses(c.incomeVsExpenses)
    Distribution("Gastos por categoría", "Distribución del gasto acumulado", c.expensesByCategory, 1)
    Distribution("Ventas por método de pago", "Total vendido por método", c.salesByPaymentMethod, 0)

    SectionTitle("Estado del inventario tostado")
    val inv = c.inventoryStatus
    val total = inv.series("Total")
    val available = inv.series("Disponible")
    val sold = inv.series("Vendido")
    if (inv.labels.isEmpty()) InfoRow("Sin inventario", "—")
    inv.labels.forEachIndexed { i, label ->
        val t = inv.value(total, i)
        val a = inv.value(available, i)
        ChartCard(label) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                InfoRow("Disponible", "${Format.number(a)} de ${Format.number(t)} bolsas", emphasize = true)
                StockBar(if (t > 0) (a / t).toFloat() else 0f)
                InfoRow("Vendido", "${Format.number(inv.value(sold, i))} bolsas")
            }
        }
    }
}

@Composable
private fun IncomeVsExpenses(chart: BarChartDto) {
    val income = chart.series("Ingresos")
    val expenses = chart.series("Gastos")
    val net = chart.series("Utilidad")
    ChartCard("Ingresos vs Gastos", "Ingresos, gastos generales y utilidad · Últimos 6 meses") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupedColumns(
                chart.labels,
                listOf(BarSeries("Ingresos", SeriesColors[0], income), BarSeries("Gastos", ExpenseColor, expenses)),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // La utilidad puede ser negativa: se lista en lugar de dibujarla
            chart.labels.forEachIndexed { i, label ->
                InfoRow("Utilidad $label", Format.cop(chart.value(net, i)))
            }
        }
    }
}

/** ≈ `DonutChart` de la web: cada categoría con su valor y su participación. */
@Composable
private fun Distribution(title: String, subtitle: String, chart: BarChartDto, colorOffset: Int) {
    val values = chart.series.firstOrNull()?.data.orEmpty()
    val pct = shares(values)
    ChartCard(title, subtitle) {
        HorizontalBars(chart.labels.mapIndexed { i, label ->
            val v = chart.value(values, i)
            BarRow(
                "$label · ${Format.number(pct.getOrElse(i) { 0.0 }, 0)} %",
                v,
                SeriesColors[(i + colorOffset) % SeriesColors.size],
                Format.cop(v),
            )
        })
    }
}
