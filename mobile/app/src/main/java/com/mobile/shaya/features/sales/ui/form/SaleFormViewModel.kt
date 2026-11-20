package com.mobile.shaya.features.sales.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.catalog.CustomerOption
import com.mobile.shaya.core.catalog.LotProductOption
import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.catalog.UserOption
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.session.Roles
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.sales.data.SalesRepository
import com.mobile.shaya.features.sales.data.dto.SaleDetailWriteDto
import com.mobile.shaya.features.sales.data.dto.SaleWriteDto
import com.mobile.shaya.features.sales.domain.SaleLineDraft
import com.mobile.shaya.features.sales.domain.SaleStatus
import com.mobile.shaya.features.sales.domain.validateSale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SaleFormState(
    val customerId: Int? = null,
    val userId: Int? = null,
    val paymentMethodId: Int? = null,
    val date: String = Format.todayIso(),
    val status: String = SaleStatus.IN_PROGRESS,
    val observations: String = "",
    val lines: List<SaleLineDraft> = listOf(SaleLineDraft()),
    /** Bolsas que esta venta ya tenía por lote (al editar vuelven a estar disponibles) */
    val original: Map<Int, Int> = emptyMap(),
    val saving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
)

/** ≈ `SaleFormModal.tsx`. Requiere conexión. [editingId] null = venta nueva. */
class SaleFormViewModel(
    private val repository: SalesRepository,
    private val catalog: CatalogRepository,
    private val editingId: Int?,
) : ViewModel() {

    private val _state = MutableStateFlow(SaleFormState())
    val state: StateFlow<SaleFormState> = _state.asStateFlow()

    val customers: StateFlow<List<CustomerOption>> = catalog.customers.data.map { it?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val paymentMethods: StateFlow<List<NamedOption>> = catalog.paymentMethods.data.map { it?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sellers: StateFlow<List<UserOption>> = catalog.users.data
        .map { cached -> cached?.data.orEmpty().filter { it.role in Roles.STAFF } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Presentaciones vendibles: con saldo, o las que esta venta ya tenía */
    val lotOptions: StateFlow<List<LotProductOption>> = combine(catalog.roastedLots.data, _state) { cached, s ->
        cached?.data.orEmpty().flatMap { lot ->
            lot.products.filter { it.remainingQuantity > 0 || it.detailId in s.original }.map { LotProductOption(lot, it) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val isEditing: Boolean get() = editingId != null

    init {
        listOf(catalog.customers, catalog.paymentMethods, catalog.users, catalog.roastedLots).forEach {
            viewModelScope.launch { it.refresh() }
        }
        if (editingId != null) viewModelScope.launch { loadExisting(editingId) }
    }

    private suspend fun loadExisting(id: Int) {
        val sale = repository.list.data.first()?.data?.firstOrNull { it.id == id } ?: return
        _state.update {
            it.copy(
                customerId = sale.customerId,
                userId = sale.userId,
                paymentMethodId = sale.paymentMethodId,
                date = sale.saleDate,
                status = sale.status,
                observations = sale.observations.orEmpty(),
                lines = sale.details.map { d ->
                    SaleLineDraft(
                        detailId = d.detailRoastedCoffeeId,
                        quantity = d.quantity.toString(),
                        unitValue = d.unitValue.stripTrailingZeros().toPlainString(),
                        ivaPercentage = d.ivaPercentage.stripTrailingZeros().toPlainString(),
                    )
                },
                original = sale.details.groupBy { d -> d.detailRoastedCoffeeId }.mapValues { (_, v) -> v.sumOf { d -> d.quantity } },
            )
        }
    }

    fun update(transform: (SaleFormState) -> SaleFormState) = _state.update { transform(it).copy(error = null) }
    fun updateLine(index: Int, line: SaleLineDraft) = update { s -> s.copy(lines = s.lines.mapIndexed { i, l -> if (i == index) line else l }) }
    fun addLine() = update { it.copy(lines = it.lines + SaleLineDraft()) }
    fun removeLine(index: Int) = update { s -> s.copy(lines = s.lines.filterIndexed { i, _ -> i != index }) }

    fun available(detailId: Int): Int {
        val remaining = lotOptions.value.firstOrNull { it.product.detailId == detailId }?.product?.remainingQuantity ?: 0
        return remaining + (_state.value.original[detailId] ?: 0)
    }

    fun save(isAdmin: Boolean) {
        val s = _state.value
        validateSale(s.paymentMethodId, s.date, s.lines, ::available)?.let { error ->
            _state.update { it.copy(error = error) }
            return
        }
        val body = SaleWriteDto(
            customerId = s.customerId,
            userId = s.userId.takeIf { isAdmin },
            paymentMethodId = s.paymentMethodId!!,
            saleDate = s.date,
            status = s.status,
            observations = s.observations.ifBlank { null },
            details = s.lines.map { SaleDetailWriteDto(it.detailId!!, it.qty, it.value, it.ivaPct) },
        )
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = editingId?.let { repository.update(it, body) } ?: repository.create(body)
            when (result) {
                is ApiResult.Success -> {
                    repository.list.refresh()
                    catalog.roastedLots.refresh()
                    _state.update { it.copy(saving = false, saved = true) }
                }
                is ApiResult.Failure -> _state.update { it.copy(saving = false, error = result.error.message) }
            }
        }
    }
}
