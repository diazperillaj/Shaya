package com.mobile.shaya.features.sales.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.sales.data.SalesRepository
import com.mobile.shaya.features.sales.data.dto.SaleDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SaleDetailUiState(
    val data: DataState<List<SaleDto>> = DataState(),
    val sale: SaleDto? = null,
    val confirmDelete: Boolean = false,
    val busy: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
)

/** ≈ `SaleDetailModal.tsx` */
class SaleDetailViewModel(
    private val repository: SalesRepository,
    private val catalog: CatalogRepository,
    private val id: Int,
) : ViewModel() {
    private val loader = Loader(viewModelScope, repository.list)
    private val local = MutableStateFlow(SaleDetailUiState())

    val state: StateFlow<SaleDetailUiState> = combine(loader.state, local) { data, l ->
        l.copy(data = data, sale = data.data?.firstOrNull { it.id == id })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SaleDetailUiState())

    fun refresh() = loader.refresh()
    fun askDelete(ask: Boolean) = local.update { it.copy(confirmDelete = ask) }

    /** RF-18: anular la venta restituye el inventario */
    fun delete() {
        local.update { it.copy(confirmDelete = false, busy = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.delete(id)) {
                is ApiResult.Success -> {
                    repository.list.refresh()
                    catalog.roastedLots.refresh()
                    local.update { it.copy(busy = false, deleted = true) }
                }
                is ApiResult.Failure -> local.update { it.copy(busy = false, error = result.error.message) }
            }
        }
    }
}
