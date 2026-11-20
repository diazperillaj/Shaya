package com.mobile.shaya.features.roastedmovements.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.catalog.LotProductOption
import com.mobile.shaya.core.catalog.ProductOption
import com.mobile.shaya.core.catalog.RoastedLot
import com.mobile.shaya.core.catalog.availableProducts
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.roastedmovements.data.MovementsRepository
import com.mobile.shaya.features.roastedmovements.data.dto.MovementCreateDto
import com.mobile.shaya.features.roastedmovements.domain.EntryLine
import com.mobile.shaya.features.roastedmovements.domain.ExitLine
import com.mobile.shaya.features.roastedmovements.domain.MovementDraft
import com.mobile.shaya.features.roastedmovements.domain.MovementKind
import com.mobile.shaya.features.roastedmovements.domain.buildDetails
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MovementFormState(
    val draft: MovementDraft = MovementDraft(date = Format.todayIso()),
    val error: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
)

class MovementFormViewModel(
    private val repository: MovementsRepository,
    private val catalog: CatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MovementFormState())
    val state: StateFlow<MovementFormState> = _state.asStateFlow()

    val lots: StateFlow<List<RoastedLot>> = catalog.roastedLots.data.map { it?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val products: StateFlow<List<ProductOption>> = catalog.products.data.map { it?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Con red trae los saldos actuales; sin red se usa la última copia
        viewModelScope.launch { catalog.roastedLots.refresh() }
        viewModelScope.launch { catalog.products.refresh() }
    }

    fun options(): List<LotProductOption> = lots.value.availableProducts()

    fun update(transform: (MovementDraft) -> MovementDraft) =
        _state.update { it.copy(draft = transform(it.draft), error = null) }

    fun setKind(kind: MovementKind) = update { it.copy(kind = kind) }
    fun updateExit(index: Int, line: ExitLine) = update { d -> d.copy(exits = d.exits.mapIndexed { i, l -> if (i == index) line else l }) }
    fun addExit() = update { it.copy(exits = it.exits + ExitLine()) }
    fun removeExit(index: Int) = update { d -> d.copy(exits = d.exits.filterIndexed { i, _ -> i != index }) }
    fun updateEntry(index: Int, line: EntryLine) = update { d -> d.copy(entries = d.entries.mapIndexed { i, l -> if (i == index) line else l }) }
    fun addEntry() = update { it.copy(entries = it.entries + EntryLine(existing = it.kind != MovementKind.Repack)) }
    fun removeEntry(index: Int) = update { d -> d.copy(entries = d.entries.filterIndexed { i, _ -> i != index }) }

    fun save() {
        val draft = _state.value.draft
        if (draft.date.isBlank()) {
            _state.update { it.copy(error = "La fecha es obligatoria") }
            return
        }
        val available = options().associate { it.product.detailId to it.product.remainingQuantity }
        val details = buildDetails(draft) { available[it] ?: 0 }.getOrElse { e ->
            _state.update { it.copy(error = e.message) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            // Hoy = la hora real del registro; otra fecha = mediodía de ese día
            val date = if (draft.date == Format.todayIso()) Format.nowIso() else "${draft.date}T12:00:00-05:00"
            val bags = details.sumOf { it.quantity }
            repository.create(
                MovementCreateDto(movementDate = date, observations = draft.observations.ifBlank { null }, details = details),
                label = "${draft.kind.label} de café tostado · $bags bolsas",
            )
            _state.update { it.copy(saving = false, saved = true) }
        }
    }
}
