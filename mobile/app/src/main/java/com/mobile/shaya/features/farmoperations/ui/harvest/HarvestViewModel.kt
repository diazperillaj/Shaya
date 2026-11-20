package com.mobile.shaya.features.farmoperations.ui.harvest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.sync.SyncEvents
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.farmoperations.data.dto.EmployeeDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestWorkCreateDto
import com.mobile.shaya.features.farmoperations.domain.FarmLabels
import com.mobile.shaya.features.farmoperations.domain.WeightUnit
import com.mobile.shaya.features.farmoperations.domain.WorkInput
import com.mobile.shaya.features.farmoperations.domain.buildWork
import com.mobile.shaya.features.farmoperations.domain.estimateWorkValue
import com.mobile.shaya.features.farmoperations.domain.queuedWorks
import com.mobile.shaya.features.farmoperations.domain.validateWork
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.math.BigDecimal

data class WorkForm(
    val employee: EmployeeDto? = null,
    val workDate: String = Format.todayIso(),
    val paymentType: String = "per_kg",
    val kg: String = "",
    val unit: WeightUnit = WeightUnit.KG,
    val ratePerKg: String = "",
    val dayValue: String = "",
    val error: String? = null,
) {
    val input: WorkInput get() = WorkInput(employee?.id, workDate, paymentType, kg, unit, ratePerKg, dayValue)
}

/** Lo recogido por una persona en la pasada */
data class CollectorTotal(val name: String, val days: Int, val kg: BigDecimal, val value: BigDecimal)

/** ≈ `HarvestPage.tsx`: resumen de la pasada y registro de la recolección diaria. */
class HarvestViewModel(
    private val repository: FarmRepository,
    private val outbox: OutboxRepository,
    events: SyncEvents,
    private val json: Json,
    farmId: Int,
    private val harvestId: Int,
) : ViewModel() {

    private val loader = Loader(viewModelScope, repository.harvest(harvestId))
    private val employeesLoader = Loader(viewModelScope, repository.employees(farmId))

    val harvest: StateFlow<DataState<HarvestDto>> = loader.state
    val employees: StateFlow<List<EmployeeDto>> = employeesLoader.state.map { s -> s.data.orEmpty().filter { it.active } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Recolección de esta pasada en la cola, para las tarjetas y los totales */
    val queuedEntries: StateFlow<List<OutboxEntry>> = outbox.observeUnsent(FarmRepository.FEATURE)
        .map { list -> list.filter { it.path == FarmRepository.workPath(harvestId) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val queued: StateFlow<List<HarvestWorkCreateDto>> = queuedEntries.map { queuedWorks(harvestId, it, json) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _form = MutableStateFlow<WorkForm?>(null)
    val form = _form.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    init {
        viewModelScope.launch { events.synced.filter { it == FarmRepository.FEATURE }.collect { loader.refresh() } }
    }

    fun refresh() {
        loader.refresh()
        employeesLoader.refresh()
    }

    fun consumeMessage() = _message.update { null }
    fun retry(id: String) = viewModelScope.launch { outbox.retry(id) }
    fun discard(id: String) = viewModelScope.launch { outbox.discard(id) }

    fun openWork() = _form.update { WorkForm() }
    fun closeWork() = _form.update { null }
    fun updateWork(transform: (WorkForm) -> WorkForm) = _form.update { it?.let(transform)?.copy(error = null) }

    fun estimate(form: WorkForm): BigDecimal? = harvest.value.data?.let { estimateWorkValue(form.input, it) }

    fun saveWork() {
        val form = _form.value ?: return
        val harvest = harvest.value.data ?: return
        validateWork(form.input, harvest, Format.todayIso())?.let { e -> return _form.update { it?.copy(error = e) } }
        val body = buildWork(form.input)
        val what = if (body.paymentType == "per_kg") Format.kg(body.kgCollected) else FarmLabels.paymentType(body.paymentType)
        viewModelScope.launch {
            repository.queueWork(
                harvestId, body,
                "Recolección · ${form.employee!!.fullName} · $what · ${Format.cop(estimateWorkValue(form.input, harvest))}",
            )
            _form.update { null }
            _message.update { "Recolección registrada" }
        }
    }

    companion object {
        fun collectors(harvest: HarvestDto): List<CollectorTotal> =
            harvest.works.groupBy { it.employeeId }.values.map { works ->
                CollectorTotal(
                    name = works.first().employeeName,
                    days = works.size,
                    kg = works.fold(BigDecimal.ZERO) { acc, w -> acc + (w.kgCollected ?: BigDecimal.ZERO) },
                    value = works.fold(BigDecimal.ZERO) { acc, w -> acc + w.totalValue },
                )
            }.sortedByDescending { it.kg }
    }
}
