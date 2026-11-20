package com.mobile.shaya.features.processes.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.designsystem.components.matches
import com.mobile.shaya.features.processes.data.ProcessesRepository
import com.mobile.shaya.features.processes.data.dto.ProcessDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ProcessesUiState(
    val data: DataState<List<ProcessDto>> = DataState(),
    val items: List<ProcessDto> = emptyList(),
    val query: String = "",
)

class ProcessesViewModel(repository: ProcessesRepository) : ViewModel() {
    private val loader = Loader(viewModelScope, repository.list)
    private val query = MutableStateFlow("")

    val state: StateFlow<ProcessesUiState> = combine(loader.state, query) { data, q ->
        ProcessesUiState(
            data = data,
            query = q,
            items = data.data.orEmpty().filter {
                "${it.invoiceNumber} ${it.parchment?.variety.orEmpty()} ${it.parchment?.farmer?.label.orEmpty()}".matches(q)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProcessesUiState())

    fun refresh() = loader.refresh()
    fun onQuery(value: String) = query.update { value }
}
