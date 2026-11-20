package com.mobile.shaya.features.processes.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.catalog.ParchmentOption
import com.mobile.shaya.core.catalog.ProductOption
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.processes.data.ProcessesRepository
import com.mobile.shaya.features.processes.data.dto.ProcessDetailWriteDto
import com.mobile.shaya.features.processes.data.dto.ProcessWriteDto
import com.mobile.shaya.features.processes.domain.ProcessLineDraft
import com.mobile.shaya.features.processes.domain.validateProcess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProcessFormState(
    val invoice: String = "",
    val date: String = Format.todayIso(),
    val parchmentId: Int? = null,
    val parchmentKg: String = "",
    val observations: String = "",
    val lines: List<ProcessLineDraft> = listOf(ProcessLineDraft()),
    val saving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
)

/** ≈ `ProcessFormModal.tsx`. [editingId] null = proceso nuevo. Requiere conexión. */
class ProcessFormViewModel(
    private val repository: ProcessesRepository,
    private val catalog: CatalogRepository,
    private val editingId: Int?,
) : ViewModel() {

    private val _state = MutableStateFlow(ProcessFormState())
    val state: StateFlow<ProcessFormState> = _state.asStateFlow()

    val parchments: StateFlow<List<ParchmentOption>> = catalog.parchments.data.map { it?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val products: StateFlow<List<ProductOption>> = catalog.products.data
        .map { cached -> cached?.data.orEmpty().filter { it.type != "parchment" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { catalog.parchments.refresh() }
        viewModelScope.launch { catalog.products.refresh() }
        if (editingId != null) viewModelScope.launch { loadExisting(editingId) }
    }

    private suspend fun loadExisting(id: Int) {
        val process = repository.list.data.first()?.data?.firstOrNull { it.id == id } ?: return
        _state.update {
            it.copy(
                invoice = process.invoiceNumber,
                date = process.processDate,
                parchmentId = process.parchmentId,
                parchmentKg = process.parchmentKg.stripTrailingZeros().toPlainString(),
                observations = process.observations.orEmpty(),
                lines = process.details.map { d ->
                    ProcessLineDraft(
                        productId = d.productId,
                        bagQuantity = d.bagQuantity.toString(),
                        gramsPerBag = d.gramsPerBag.toString(),
                        unitValue = d.unitValue.stripTrailingZeros().toPlainString(),
                        observations = d.observations.orEmpty(),
                    )
                }.ifEmpty { listOf(ProcessLineDraft()) },
            )
        }
    }

    val isEditing: Boolean get() = editingId != null

    fun update(transform: (ProcessFormState) -> ProcessFormState) = _state.update { transform(it).copy(error = null) }

    fun updateLine(index: Int, line: ProcessLineDraft) =
        update { s -> s.copy(lines = s.lines.mapIndexed { i, l -> if (i == index) line else l }) }

    /** Al elegir el producto se proponen sus gramos, como en la web */
    fun selectProduct(index: Int, product: ProductOption) {
        val line = _state.value.lines[index]
        updateLine(index, line.copy(productId = product.id, gramsPerBag = product.quantity.toString()))
    }

    fun addLine() = update { it.copy(lines = it.lines + ProcessLineDraft()) }
    fun removeLine(index: Int) = update { s -> s.copy(lines = s.lines.filterIndexed { i, _ -> i != index }) }

    fun save() {
        val s = _state.value
        val kg = s.parchmentKg.toBigDecimalOrNull()
        // Al editar, el saldo del lote ya descontó los kg de este proceso
        val available = parchments.value.firstOrNull { it.id == s.parchmentId }?.remainingQuantity
            ?.takeIf { !isEditing }
        validateProcess(s.invoice, s.date, s.parchmentId, kg, available, s.lines)?.let { error ->
            _state.update { it.copy(error = error) }
            return
        }
        val body = ProcessWriteDto(
            invoiceNumber = s.invoice.trim(),
            processDate = s.date,
            parchmentId = s.parchmentId!!,
            parchmentKg = kg!!,
            observations = s.observations.ifBlank { null },
            details = s.lines.map {
                ProcessDetailWriteDto(it.productId!!, it.bags, it.grams, it.value, it.observations.ifBlank { null })
            },
        )
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = editingId?.let { repository.update(it, body) } ?: repository.create(body)
            when (result) {
                is ApiResult.Success -> {
                    repository.list.refresh()
                    catalog.parchments.refresh()
                    catalog.roastedLots.refresh()
                    _state.update { it.copy(saving = false, saved = true) }
                }
                is ApiResult.Failure -> _state.update { it.copy(saving = false, error = result.error.message) }
            }
        }
    }
}
