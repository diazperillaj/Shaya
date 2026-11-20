package com.mobile.shaya.features.roastedcoffee.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.roastedcoffee.data.RoastedCoffeeRepository
import com.mobile.shaya.features.roastedcoffee.data.dto.DashboardDto
import com.mobile.shaya.features.roastedcoffee.data.dto.EventDto
import com.mobile.shaya.features.roastedcoffee.domain.InventoryKpis
import com.mobile.shaya.features.roastedcoffee.domain.StockLot
import com.mobile.shaya.features.roastedcoffee.domain.ageBuckets
import com.mobile.shaya.features.roastedcoffee.domain.availableByProduct
import com.mobile.shaya.features.roastedcoffee.domain.exitsByChannel
import com.mobile.shaya.features.roastedcoffee.domain.inventoryKpis
import com.mobile.shaya.features.roastedcoffee.domain.matchesLot
import com.mobile.shaya.features.roastedcoffee.domain.monthLabel
import com.mobile.shaya.features.roastedcoffee.domain.monthWindow
import com.mobile.shaya.features.roastedcoffee.domain.monthlyFlow
import com.mobile.shaya.features.roastedcoffee.domain.stockLots
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class RoastedAnalysis(
    val months: List<String>,
    val entries: List<Double>,
    val exits: List<Double>,
    val channels: List<Pair<String, Int>>,
    val byProduct: List<Pair<String, Int>>,
    val ages: List<Pair<String, Int>>,
)

data class RoastedUiState(
    val data: DataState<DashboardDto> = DataState(),
    val kpis: InventoryKpis? = null,
    val stock: List<StockLot> = emptyList(),
    val history: List<EventDto> = emptyList(),
    val analysis: RoastedAnalysis? = null,
    val query: String = "",
)

/** ≈ `useInventoryDashboard` + los cálculos de `RoastedCoffeePage.tsx` */
class RoastedCoffeeViewModel(repository: RoastedCoffeeRepository) : ViewModel() {

    private val loader = Loader(viewModelScope, repository.dashboard)
    private val query = MutableStateFlow("")

    val state: StateFlow<RoastedUiState> = combine(loader.state, query) { data, q ->
        val dashboard = data.data ?: return@combine RoastedUiState(data = data, query = q)
        val today = LocalDate.now(Format.BOGOTA)
        val events = dashboard.events.sortedBy { it.eventDate }
        val stock = stockLots(dashboard.lots, today)
        val months = monthWindow(events, today)
        val (entries, exits) = monthlyFlow(events, months)
        RoastedUiState(
            data = data,
            kpis = inventoryKpis(dashboard.lots, stock, events, today),
            stock = stock.filter { matchesLot(it.lot, q) },
            history = events.reversed().filter {
                q.isBlank() || "${it.productName} ${it.reference} ${it.note.orEmpty()} #${it.lotId}".contains(q, ignoreCase = true)
            },
            analysis = RoastedAnalysis(
                months = months.map(::monthLabel),
                entries = entries,
                exits = exits,
                channels = exitsByChannel(events, months),
                byProduct = availableByProduct(stock),
                ages = ageBuckets(stock),
            ),
            query = q,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RoastedUiState())

    fun refresh() = loader.refresh()
    fun onQuery(value: String) = query.update { value }
}
