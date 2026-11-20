package com.mobile.shaya.features.roastedcoffee.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.BarRow
import com.mobile.shaya.core.designsystem.components.BarSeries
import com.mobile.shaya.core.designsystem.components.CachedBanner
import com.mobile.shaya.core.designsystem.components.ChartCard
import com.mobile.shaya.core.designsystem.components.EmptyState
import com.mobile.shaya.core.designsystem.components.ErrorState
import com.mobile.shaya.core.designsystem.components.GroupedColumns
import com.mobile.shaya.core.designsystem.components.HorizontalBars
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LoadingState
import com.mobile.shaya.core.designsystem.components.SearchField
import com.mobile.shaya.core.designsystem.components.SeriesColors
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.StockBar
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.roastedcoffee.domain.InventoryKpis
import com.mobile.shaya.features.roastedcoffee.domain.KindLabel
import com.mobile.shaya.features.roastedcoffee.domain.StockLot
import kotlin.math.roundToInt

private fun bags(n: Int) = "${Format.number(n)} ${if (n == 1) "bolsa" else "bolsas"}"
private fun days(n: Double) = n.roundToInt().let { "$it ${if (it == 1) "día" else "días"}" }

/**
 * ≈ `RoastedCoffeePage.tsx`: tablero del café tostado por lote — inventario
 * actual, histórico de entradas y salidas, y análisis.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoastedCoffeeScreen() {
    val vm = appViewModel { RoastedCoffeeViewModel(it.roastedCoffeeRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { vm.refresh() }

    ShayaScreen(title = "Maquilado", subtitle = "Inventario de café tostado por lote") { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf("Inventario", "Histórico", "Análisis").forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
                }
            }
            PullToRefreshBox(isRefreshing = state.data.refreshing && state.data.data != null, onRefresh = vm::refresh) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.data.data != null) item { CachedBanner(state.data.updatedAt, state.data.notice) }
                    when {
                        state.data.isLoading -> item { LoadingState(Modifier.padding(top = 48.dp)) }
                        state.data.isError -> item { ErrorState(state.data.notice.orEmpty(), vm::refresh) }
                        tab == 0 -> inventoryTab(state, vm::onQuery)
                        tab == 1 -> historyTab(state, vm::onQuery)
                        else -> analysisTab(state)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.inventoryTab(state: RoastedUiState, onQuery: (String) -> Unit) {
    state.kpis?.let { item { KpiGrid(it) } }
    item { SearchField(state.query, onQuery, "Buscar lote, factura, caficultor o producto") }
    if (state.stock.isEmpty()) item { EmptyState("No hay lotes con existencias") }
    items(state.stock, key = { it.lot.id }) { LotCard(it) }
}

@Composable
private fun KpiGrid(k: InventoryKpis) {
    val variation = if (k.exitsPrev30 > 0) (k.exits30 - k.exitsPrev30) * 100.0 / k.exitsPrev30 else null
    val outShare = if (k.totalIn > 0) (k.totalOut * 100.0 / k.totalIn).roundToInt() else 0
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard("Disponible", bags(k.available), Modifier.weight(1f), "${k.lots} lotes · ${k.products} productos")
            KpiCard(
                "Valor en bodega", Format.cop(k.value), Modifier.weight(1f),
                if (k.uncosted > 0) "${k.uncosted} productos sin costo" else "A costo de producción",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard(
                "Salidas · 30 días", bags(k.exits30), Modifier.weight(1f),
                variation?.let { "${if (it >= 0) "+" else ""}${it.roundToInt()} % vs 30 días anteriores" } ?: "Sin salidas los 30 días anteriores",
            )
            KpiCard(
                "Cobertura", k.coverageDays?.let { "≈ ${days(it)}" } ?: "—", Modifier.weight(1f),
                if (k.coverageDays == null) "Sin salidas en 90 días" else "Al ritmo de ${Format.number(k.dailyRate, 1)} bolsas/día",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard(
                "Antigüedad promedio", k.avgAgeDays?.let(::days) ?: "—", Modifier.weight(1f),
                k.oldest?.let { "Más antiguo: lote #${it.first} (${days(it.second.toDouble())})" } ?: "Sin existencias",
            )
            KpiCard("Salidas históricas", bags(k.totalOut), Modifier.weight(1f), "$outShare % de lo que ha entrado")
        }
    }
}

/** ≈ `LotCard.tsx`: origen del lote y lo que queda de cada producto */
@Composable
private fun LotCard(stock: StockLot) {
    val lot = stock.lot
    SurfaceCard {
        Text(
            "Lote #${lot.id} · Factura ${lot.invoiceNumber}",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
        )
        Row {
            Text(lot.variety ?: "Sin variedad", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            StatusChip(days(stock.ageDays.toDouble()), Tone.Neutral)
        }
        Text(
            listOfNotNull(lot.farmerName, lot.farmName).joinToString(" · ").ifBlank { "Sin caficultor" },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Procesado el ${Format.date(lot.processDate)}" + (lot.altitude?.takeIf { it > 0 }?.let { " · ${Format.number(it, 0)} msnm" } ?: ""),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        stock.available.forEach { product ->
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row {
                    Text(product.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${product.remainingQuantity}", fontWeight = FontWeight.SemiBold)
                    Text(" / ${product.totalIn}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StockBar(if (product.totalIn > 0) product.remainingQuantity.toFloat() / product.totalIn else 1f)
                Text(
                    product.unitCost?.let { "Costo ${Format.cop(it)} por bolsa" } ?: "Sin costo calculado",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        stock.value?.let {
            Text("Valor del lote ${Format.cop(it)}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private fun LazyListScope.historyTab(state: RoastedUiState, onQuery: (String) -> Unit) {
    item { SearchField(state.query, onQuery, "Buscar en el histórico") }
    if (state.history.isEmpty()) item { EmptyState("Sin movimientos") }
    items(state.history.take(300)) { event ->
        val isEntry = event.quantity > 0
        ListCard(
            title = event.productName,
            subtitle = "${Format.date(event.eventDate)} · Lote #${event.lotId}",
            trailing = (if (isEntry) "+" else "−") + bags(kotlin.math.abs(event.quantity)),
            lines = listOfNotNull(event.reference, event.note?.takeIf { it.isNotBlank() }),
        ) {
            StatusChip(KindLabel[event.kind] ?: event.kind, if (isEntry) Tone.Success else Tone.Warning)
        }
    }
}

private fun LazyListScope.analysisTab(state: RoastedUiState) {
    val a = state.analysis ?: return
    item {
        ChartCard("Entradas y salidas", "Bolsas por mes · últimos ${a.months.size} meses") {
            GroupedColumns(
                labels = a.months,
                series = listOf(BarSeries("Entradas", SeriesColors[0], a.entries), BarSeries("Salidas", SeriesColors[1], a.exits)),
            )
        }
    }
    item {
        ChartCard("Disponible por producto", "Bolsas en bodega sumando todos los lotes") {
            HorizontalBars(a.byProduct.mapIndexed { i, (name, v) -> BarRow(name, v.toDouble(), SeriesColors[i % SeriesColors.size], bags(v)) })
        }
    }
    item {
        ChartCard("¿Por dónde sale el café?", "Bolsas por canal de salida · últimos ${a.months.size} meses") {
            HorizontalBars(a.channels.mapIndexed { i, (name, v) -> BarRow(name, v.toDouble(), SeriesColors[i % SeriesColors.size], bags(v)) })
        }
    }
    item {
        ChartCard("Antigüedad del inventario", "Bolsas disponibles según los días desde el proceso") {
            HorizontalBars(a.ages.map { (name, v) -> BarRow(name, v.toDouble(), SeriesColors[2], bags(v)) })
        }
    }
}
