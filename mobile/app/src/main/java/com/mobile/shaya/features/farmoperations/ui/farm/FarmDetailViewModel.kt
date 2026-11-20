package com.mobile.shaya.features.farmoperations.ui.farm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.database.OutboxEntry

import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.sync.SyncEvents
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborDto
import com.mobile.shaya.features.farmoperations.data.dto.EmployeeDto
import com.mobile.shaya.features.farmoperations.data.dto.FarmDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.PlotDto
import com.mobile.shaya.features.farmoperations.domain.FarmLabels
import com.mobile.shaya.features.farmoperations.domain.queuedFarmEntries
import com.mobile.shaya.features.farmoperations.domain.validateClimate
import com.mobile.shaya.features.farmoperations.domain.validateDayLabor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

data class ClimateForm(
    val recordDate: String = Format.todayIso(),
    val plot: PlotDto? = null,
    val rainfall: String = "",
    val tempMin: String = "",
    val tempMax: String = "",
    val observations: String = "",
    val error: String? = null,
)

data class DayLaborForm(
    val employee: EmployeeDto? = null,
    val laborDate: String = Format.todayIso(),
    val activity: String = "weeding",
    val otherDetail: String = "",
    val plot: PlotDto? = null,
    val dailyValue: String = "",
    val observations: String = "",
    val error: String? = null,
)

/**
 * ≈ `FarmDetailPage.tsx` + `ClimateCard` + `DayLaborsCard` + `EmployeesCard`.
 * Al abrir la finca con señal se guardan también las cosechas abiertas con su
 * recolección, para poder registrar en el lote aunque allí no haya señal.
 */
class FarmDetailViewModel(
    private val repository: FarmRepository,
    private val outbox: OutboxRepository,
    events: SyncEvents,
    private val json: Json,
    private val farmId: Int,
) : ViewModel() {

    private val farmsLoader = Loader(viewModelScope, repository.farms)
    private val plotsLoader = Loader(viewModelScope, repository.plots(farmId))
    private val employeesLoader = Loader(viewModelScope, repository.employees(farmId))
    private val harvestsLoader = Loader(viewModelScope, repository.openHarvests(farmId))
    private val climateLoader = Loader(viewModelScope, repository.climate(farmId))
    private val laborsLoader = Loader(viewModelScope, repository.dayLabors(farmId))

    val farm: StateFlow<DataState<FarmDto>> = farmsLoader.state
        .map { s -> DataState(s.data?.firstOrNull { it.id == farmId }, s.updatedAt, s.refreshing, s.notice) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DataState())
    val plots: StateFlow<DataState<List<PlotDto>>> = plotsLoader.state
    val employees: StateFlow<DataState<List<EmployeeDto>>> = employeesLoader.state
    val openHarvests: StateFlow<DataState<List<HarvestDto>>> = harvestsLoader.state
    val climate: StateFlow<DataState<List<ClimateRecordDto>>> = climateLoader.state
    val dayLabors: StateFlow<DataState<List<DayLaborDto>>> = laborsLoader.state

    /** Clima y jornales de esta finca que están en la cola */
    val queued: StateFlow<List<OutboxEntry>> =
        combine(outbox.observeUnsent(FarmRepository.FEATURE), employeesLoader.state) { entries, emp ->
            queuedFarmEntries(farmId, emp.data.orEmpty().map { it.id }.toSet(), entries, json)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _climateForm = MutableStateFlow<ClimateForm?>(null)
    val climateForm = _climateForm.asStateFlow()
    private val _laborForm = MutableStateFlow<DayLaborForm?>(null)
    val laborForm = _laborForm.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    init {
        // Una cosecha abierta que aparece al actualizar también se guarda
        viewModelScope.launch {
            openHarvests.map { s -> s.data.orEmpty().map { it.id } }.distinctUntilChanged().drop(1)
                .collect { ids -> ids.forEach(::prefetch) }
        }
        viewModelScope.launch {
            events.synced.filter { it == FarmRepository.FEATURE }.collect {
                climateLoader.refresh()
                laborsLoader.refresh()
                harvestsLoader.refresh()
            }
        }
    }

    fun refresh() {
        listOf(farmsLoader, plotsLoader, employeesLoader, harvestsLoader, climateLoader, laborsLoader).forEach { it.refresh() }
        openHarvests.value.data.orEmpty().forEach { prefetch(it.id) }
    }

    /** Guarda la cosecha con su recolección para trabajarla sin señal */
    private fun prefetch(harvestId: Int) {
        viewModelScope.launch { repository.harvest(harvestId).refresh() }
    }

    fun consumeMessage() = _message.update { null }
    fun retry(id: String) = viewModelScope.launch { outbox.retry(id) }
    fun discard(id: String) = viewModelScope.launch { outbox.discard(id) }

    // ─── Clima (sin conexión) ────────────────────────────────────────────────

    fun openClimate() = _climateForm.update { ClimateForm() }
    fun closeClimate() = _climateForm.update { null }
    fun updateClimate(transform: (ClimateForm) -> ClimateForm) =
        _climateForm.update { it?.let(transform)?.copy(error = null) }

    fun saveClimate() {
        val form = _climateForm.value ?: return
        val body = ClimateRecordCreateDto(
            farmId = farmId,
            plotId = form.plot?.id,
            recordDate = form.recordDate,
            rainfallMm = form.rainfall.toBigDecimalOrNull(),
            tempMinC = form.tempMin.toBigDecimalOrNull(),
            tempMaxC = form.tempMax.toBigDecimalOrNull(),
            observations = form.observations.trim().ifBlank { null },
        )
        validateClimate(body, Format.todayIso())?.let { e -> return _climateForm.update { it?.copy(error = e) } }
        val parts = listOfNotNull(
            body.rainfallMm?.let { "${Format.number(it, 1)} mm" },
            if (body.tempMinC != null || body.tempMaxC != null) {
                "${body.tempMinC?.let { Format.number(it, 1) } ?: "—"}–${body.tempMaxC?.let { Format.number(it, 1) } ?: "—"} °C"
            } else null,
        )
        viewModelScope.launch {
            repository.queueClimate(body, "Clima ${Format.date(body.recordDate)} · ${parts.joinToString(" · ").ifBlank { "observación" }}")
            _climateForm.update { null }
            _message.update { "Clima registrado" }
        }
    }

    // ─── Jornales (sin conexión) ─────────────────────────────────────────────

    /** Sugiere el valor del último jornal registrado, como la web */
    fun openLabor() = _laborForm.update {
        DayLaborForm(dailyValue = dayLabors.value.data?.firstOrNull()?.dailyValue?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    fun closeLabor() = _laborForm.update { null }
    fun updateLabor(transform: (DayLaborForm) -> DayLaborForm) =
        _laborForm.update { it?.let(transform)?.copy(error = null) }

    fun saveLabor() {
        val form = _laborForm.value ?: return
        val value = form.dailyValue.toBigDecimalOrNull()
        val isOther = form.activity == "other"
        val body = if (form.employee != null && value != null) {
            DayLaborCreateDto(
                employeeId = form.employee.id,
                laborDate = form.laborDate,
                activityType = form.activity,
                otherDetail = if (isOther) form.otherDetail.trim().ifBlank { null } else null,
                plotId = form.plot?.id,
                dailyValue = value,
                observations = form.observations.trim().ifBlank { null },
            )
        } else null
        validateDayLabor(form.employee?.id, body, Format.todayIso())?.let { e -> return _laborForm.update { it?.copy(error = e) } }
        viewModelScope.launch {
            val activity = FarmLabels.activity(body!!.activityType, body.otherDetail)
            repository.queueDayLabor(body, "Jornal · ${form.employee!!.fullName} · $activity · ${Format.cop(body.dailyValue)}")
            _laborForm.update { null }
            _message.update { "Jornal registrado" }
        }
    }
}
