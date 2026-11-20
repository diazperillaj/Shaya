package com.mobile.shaya.features.roastedmovements.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.designsystem.components.matches
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.sync.SyncEvents
import com.mobile.shaya.features.roastedmovements.data.MovementsRepository
import com.mobile.shaya.features.roastedmovements.data.dto.MovementDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MovementsUiState(
    val data: DataState<List<MovementDto>> = DataState(),
    val items: List<MovementDto> = emptyList(),
    val query: String = "",
    val pending: List<OutboxEntry> = emptyList(),
    val toDelete: MovementDto? = null,
    val message: String? = null,
)

class MovementsViewModel(
    private val repository: MovementsRepository,
    private val outbox: OutboxRepository,
    events: SyncEvents,
) : ViewModel() {

    private val loader = Loader(viewModelScope, repository.list)
    private val local = MutableStateFlow(MovementsUiState())

    val state: StateFlow<MovementsUiState> = combine(
        loader.state, outbox.observeUnsent(MovementsRepository.FEATURE), local,
    ) { data, pending, l ->
        l.copy(
            data = data,
            pending = pending,
            items = data.data.orEmpty().filter { m ->
                "${m.observations.orEmpty()} ${m.details.joinToString { it.productName }} #${m.id}".matches(l.query)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MovementsUiState())

    init {
        viewModelScope.launch { events.synced.filter { it == MovementsRepository.FEATURE }.collect { refresh() } }
    }

    fun refresh() = loader.refresh()
    fun onQuery(value: String) = local.update { it.copy(query = value) }
    fun askDelete(movement: MovementDto?) = local.update { it.copy(toDelete = movement) }
    fun consumeMessage() = local.update { it.copy(message = null) }
    fun retry(id: String) = viewModelScope.launch { outbox.retry(id) }
    fun discard(id: String) = viewModelScope.launch { outbox.discard(id) }

    fun delete() {
        val movement = local.value.toDelete ?: return
        local.update { it.copy(toDelete = null) }
        viewModelScope.launch {
            val message = when (val result = repository.delete(movement.id)) {
                is ApiResult.Success -> "Movimiento eliminado: el inventario se restituyó".also { refresh() }
                is ApiResult.Failure -> result.error.message
            }
            local.update { it.copy(message = message) }
        }
    }
}
