package com.mobile.shaya.features.fairs.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.catalog.LotProductOption
import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.catalog.availableProducts
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.sync.SyncEvents
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.fairs.data.FairsRepository
import com.mobile.shaya.features.fairs.data.dto.FairDto
import com.mobile.shaya.features.fairs.data.dto.FairExpenseCreateDto
import com.mobile.shaya.features.fairs.data.dto.FairInventoryDto
import com.mobile.shaya.features.fairs.data.dto.FairInventoryWriteDto
import com.mobile.shaya.features.fairs.data.dto.FairProductDto
import com.mobile.shaya.features.fairs.data.dto.FairSaleCreateDto
import com.mobile.shaya.features.fairs.domain.FairTotals
import com.mobile.shaya.features.fairs.domain.PendingFairWork
import com.mobile.shaya.features.fairs.domain.fairExpenseLabel
import com.mobile.shaya.features.fairs.domain.fairTotals
import com.mobile.shaya.features.fairs.domain.pendingFor
import com.mobile.shaya.features.fairs.domain.validateFairSale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.math.BigDecimal

/** Qué se vende: bolsas del inventario de la feria o un producto de feria */
sealed interface SaleItem {
    val label: String
    val price: BigDecimal
    data class Inventory(val item: FairInventoryDto, val available: Int) : SaleItem {
        override val label get() = "${item.name} · lote #${item.lot?.roastedCoffeeId ?: "?"} ($available disp.)"
        override val price get() = item.unitValue
    }
    data class Product(val product: FairProductDto) : SaleItem {
        override val label get() = product.name
        override val price get() = product.defaultPrice
    }
}

data class QuickSaleForm(
    val item: SaleItem? = null,
    val quantity: String = "1",
    val unitValue: String = "",
    val paymentMethodId: Int? = null,
    val observations: String = "",
    val error: String? = null,
)

data class FairExpenseForm(
    val category: String = "food",
    val description: String = "",
    val amount: String = "",
    val error: String? = null,
)

data class InventoryForm(
    /** null = asignar un lote nuevo */
    val editingId: Int? = null,
    val lot: LotProductOption? = null,
    val quantity: String = "",
    val unitValue: String = "",
    val saving: Boolean = false,
    val error: String? = null,
)

/** Acción que espera confirmación */
sealed interface Confirm {
    data object CloseFair : Confirm
    data object DeleteFair : Confirm
    data class DeleteSale(val id: Int) : Confirm
    data class DeleteExpense(val id: Int) : Confirm
    data class DeleteInventory(val id: Int) : Confirm
}

data class FairDetailUiState(
    val data: DataState<List<FairDto>> = DataState(),
    val fair: FairDto? = null,
    val pending: PendingFairWork = PendingFairWork(emptyList(), emptyList()),
    /** Envíos de esta feria en la cola (pendientes o rechazados), para mostrarlos */
    val queued: List<com.mobile.shaya.core.database.OutboxEntry> = emptyList(),
    val totals: FairTotals = FairTotals(BigDecimal.ZERO, BigDecimal.ZERO),
    val saleItems: List<SaleItem> = emptyList(),
    val sale: QuickSaleForm? = null,
    val expense: FairExpenseForm? = null,
    val inventory: InventoryForm? = null,
    val confirm: Confirm? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val deleted: Boolean = false,
)

/** ≈ `FairDetailPage.tsx` + `FairSaleModal.tsx` */
class FairDetailViewModel(
    private val repository: FairsRepository,
    private val catalog: CatalogRepository,
    private val outbox: OutboxRepository,
    events: SyncEvents,
    private val json: Json,
    private val fairId: Int,
) : ViewModel() {

    private val loader = Loader(viewModelScope, repository.list)
    private val products = repository.products.data.map { it?.data.orEmpty() }
    private val local = MutableStateFlow(FairDetailUiState())

    val paymentMethods: StateFlow<List<NamedOption>> = catalog.paymentMethods.data.map { it?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val lotOptions: StateFlow<List<LotProductOption>> = catalog.roastedLots.data.map { it?.data.orEmpty().availableProducts() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val state: StateFlow<FairDetailUiState> =
        combine(loader.state, outbox.observeUnsent(FairsRepository.FEATURE), products, local) { data, entries, fairProducts, l ->
            val fair = data.data?.firstOrNull { it.id == fairId }
            val pending = pendingFor(fairId, entries, json)
            val items = fair?.let { f ->
                f.inventory.map { SaleItem.Inventory(it, it.remainingQuantity - (pending.bagsByInventory[it.id] ?: 0)) }
                    .filter { it.available > 0 } + fairProducts.map { SaleItem.Product(it) }
            }.orEmpty()
            l.copy(
                data = data,
                fair = fair,
                pending = pending,
                queued = entries.filter { it.path.startsWith("fairs/$fairId/") },
                totals = fair?.let { fairTotals(it, pending) } ?: l.totals,
                saleItems = items,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, FairDetailUiState())

    init {
        viewModelScope.launch { events.synced.filter { it == FairsRepository.FEATURE }.collect { loader.refresh() } }
    }

    fun refresh() {
        loader.refresh()
        viewModelScope.launch { repository.products.refresh() }
        viewModelScope.launch { catalog.paymentMethods.refresh() }
    }

    fun consumeMessage() = local.update { it.copy(message = null) }

    // ─── Venta rápida (sin conexión) ──────────────────────────────────────────

    fun openSale() = local.update { it.copy(sale = QuickSaleForm(paymentMethodId = paymentMethods.value.firstOrNull()?.id)) }
    fun closeSale() = local.update { it.copy(sale = null) }
    fun updateSale(transform: (QuickSaleForm) -> QuickSaleForm) = local.update { it.copy(sale = it.sale?.let(transform)?.copy(error = null)) }
    fun selectItem(item: SaleItem) = updateSale { it.copy(item = item, unitValue = item.price.stripTrailingZeros().toPlainString()) }

    fun saveSale() {
        val form = local.value.sale ?: return
        val item = form.item ?: return updateSaleError("Selecciona qué se vendió")
        val qty = form.quantity.toIntOrNull() ?: 0
        val value = form.unitValue.toBigDecimalOrNull()
        val available = (item as? SaleItem.Inventory)?.available
        validateFairSale(qty, value, form.paymentMethodId, available)?.let { return updateSaleError(it) }
        val body = FairSaleCreateDto(
            fairInventoryId = (item as? SaleItem.Inventory)?.item?.id,
            fairProductId = (item as? SaleItem.Product)?.product?.id,
            paymentMethodId = form.paymentMethodId!!,
            quantity = qty,
            unitValue = value!!,
            saleDatetime = Format.nowIso(),
            observations = form.observations.ifBlank { null },
        )
        viewModelScope.launch {
            val name = when (item) {
                is SaleItem.Inventory -> item.item.name
                is SaleItem.Product -> item.product.name
            }
            repository.queueSale(fairId, body, "Venta en feria · $qty $name · ${Format.cop(value * BigDecimal(qty))}")
            local.update { it.copy(sale = null, message = "Venta registrada") }
        }
    }

    private fun updateSaleError(message: String) = local.update { it.copy(sale = it.sale?.copy(error = message)) }

    // ─── Gasto de feria (sin conexión) ───────────────────────────────────────

    fun openExpense() = local.update { it.copy(expense = FairExpenseForm()) }
    fun closeExpense() = local.update { it.copy(expense = null) }
    fun updateExpense(transform: (FairExpenseForm) -> FairExpenseForm) =
        local.update { it.copy(expense = it.expense?.let(transform)?.copy(error = null)) }

    fun saveExpense() {
        val form = local.value.expense ?: return
        val amount = form.amount.toBigDecimalOrNull()
        val error = when {
            form.description.isBlank() -> "Describe el gasto"
            amount == null || amount <= BigDecimal.ZERO -> "El valor debe ser mayor a 0"
            else -> null
        }
        if (error != null) return local.update { it.copy(expense = form.copy(error = error)) }
        viewModelScope.launch {
            repository.queueExpense(
                fairId,
                FairExpenseCreateDto(form.category, form.description.trim(), amount!!, Format.nowIso()),
                "Gasto de feria · ${fairExpenseLabel(form.category)} · ${Format.cop(amount)}",
            )
            local.update { it.copy(expense = null, message = "Gasto registrado") }
        }
    }

    // ─── Inventario asignado (en línea) ──────────────────────────────────────

    fun openInventory(item: FairInventoryDto? = null) {
        viewModelScope.launch { catalog.roastedLots.refresh() }
        local.update {
            it.copy(
                inventory = InventoryForm(
                    editingId = item?.id,
                    quantity = item?.initialQuantity?.toString().orEmpty(),
                    unitValue = item?.unitValue?.stripTrailingZeros()?.toPlainString().orEmpty(),
                ),
            )
        }
    }
    fun closeInventory() = local.update { it.copy(inventory = null) }
    fun updateInventory(transform: (InventoryForm) -> InventoryForm) =
        local.update { it.copy(inventory = it.inventory?.let(transform)?.copy(error = null)) }

    fun saveInventory() {
        val form = local.value.inventory ?: return
        val qty = form.quantity.toIntOrNull() ?: 0
        val value = form.unitValue.toBigDecimalOrNull()
        val error = when {
            form.editingId == null && form.lot == null -> "Selecciona el lote"
            qty <= 0 -> "Las bolsas deben ser mayores a 0"
            form.editingId == null && qty > (form.lot?.product?.remainingQuantity ?: 0) -> "El lote solo tiene ${form.lot?.product?.remainingQuantity} bolsas"
            value == null || value <= BigDecimal.ZERO -> "El precio debe ser mayor a 0"
            else -> null
        }
        if (error != null) return local.update { it.copy(inventory = form.copy(error = error)) }
        local.update { it.copy(inventory = form.copy(saving = true)) }
        viewModelScope.launch {
            val body = FairInventoryWriteDto(form.lot?.product?.detailId, qty, value!!)
            val result = form.editingId?.let { repository.updateInventory(fairId, it, body) } ?: repository.addInventory(fairId, body)
            when (result) {
                is ApiResult.Success -> {
                    loader.refresh()
                    catalog.roastedLots.refresh()
                    local.update { it.copy(inventory = null, message = "Inventario de la feria actualizado") }
                }
                is ApiResult.Failure -> local.update { it.copy(inventory = form.copy(saving = false, error = result.error.message)) }
            }
        }
    }

    // ─── Confirmaciones (en línea) ───────────────────────────────────────────

    fun ask(confirm: Confirm?) = local.update { it.copy(confirm = confirm) }

    fun confirm() {
        val action = local.value.confirm ?: return
        local.update { it.copy(confirm = null, busy = true) }
        viewModelScope.launch {
            val (result, success) = when (action) {
                Confirm.CloseFair -> repository.close(fairId) to "Feria cerrada: se generó la venta consolidada"
                Confirm.DeleteFair -> repository.delete(fairId) to "Feria eliminada"
                is Confirm.DeleteSale -> repository.deleteSale(fairId, action.id) to "Venta eliminada"
                is Confirm.DeleteExpense -> repository.deleteExpense(fairId, action.id) to "Gasto eliminado"
                is Confirm.DeleteInventory -> repository.deleteInventory(fairId, action.id) to "Inventario devuelto a bodega"
            }
            when (result) {
                is ApiResult.Success -> {
                    loader.refresh()
                    catalog.roastedLots.refresh()
                    local.update { it.copy(busy = false, message = success, deleted = action == Confirm.DeleteFair) }
                }
                is ApiResult.Failure -> local.update { it.copy(busy = false, message = result.error.message) }
            }
        }
    }

    fun retry(id: String) = viewModelScope.launch { outbox.retry(id) }
    fun discard(id: String) = viewModelScope.launch { outbox.discard(id) }
}
