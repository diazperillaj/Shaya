package com.mobile.shaya.features.sales.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.designsystem.components.matches
import com.mobile.shaya.features.sales.data.SalesRepository
import com.mobile.shaya.features.sales.data.dto.SaleDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class SalesUiState(
    val data: DataState<List<SaleDto>> = DataState(),
    val items: List<SaleDto> = emptyList(),
    val query: String = "",
    /** null = todos los estados */
    val status: String? = null,
)

class SalesViewModel(repository: SalesRepository) : ViewModel() {
    private val loader = Loader(viewModelScope, repository.list)
    private val filters = MutableStateFlow(SalesUiState())

    val state: StateFlow<SalesUiState> = combine(loader.state, filters) { data, f ->
        f.copy(
            data = data,
            items = data.data.orEmpty().filter { sale ->
                (f.status == null || sale.status == f.status) &&
                    "${sale.customer?.person?.fullName.orEmpty()} ${sale.user?.person?.fullName.orEmpty()} ${sale.observations.orEmpty()} #${sale.id}"
                        .matches(f.query)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SalesUiState())

    fun refresh() = loader.refresh()
    fun onQuery(value: String) = filters.update { it.copy(query = value) }
    fun onStatus(value: String?) = filters.update { it.copy(status = value) }
}
