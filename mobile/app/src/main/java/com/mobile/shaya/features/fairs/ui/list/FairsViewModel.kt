package com.mobile.shaya.features.fairs.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.FormState
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.textOrNull
import com.mobile.shaya.core.crud.validate
import com.mobile.shaya.core.designsystem.components.matches
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.SyncEvents
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.fairs.data.FairsRepository
import com.mobile.shaya.features.fairs.data.dto.FairDto
import com.mobile.shaya.features.fairs.data.dto.FairWriteDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Campos de la feria (`FairCreate`) */
val FairFields = listOf(
    FieldSpec("name", "Nombre", required = true),
    FieldSpec("location", "Lugar"),
    FieldSpec("start_date", "Fecha de inicio", FieldType.Date, required = true),
    FieldSpec("observations", "Observaciones", FieldType.TextArea),
)

data class FairsUiState(
    val data: DataState<List<FairDto>> = DataState(),
    val items: List<FairDto> = emptyList(),
    val query: String = "",
    val form: FormState? = null,
    val message: String? = null,
)

/** ≈ `FairsPage.tsx`: ferias abiertas primero; abrir y editar son del administrador. */
class FairsViewModel(private val repository: FairsRepository, events: SyncEvents) : ViewModel() {

    private val loader = Loader(viewModelScope, repository.list)
    private val local = MutableStateFlow(FairsUiState())

    val state: StateFlow<FairsUiState> = combine(loader.state, local) { data, l ->
        l.copy(data = data, items = data.data.orEmpty().filter { "${it.name} ${it.location.orEmpty()}".matches(l.query) })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FairsUiState())

    init {
        viewModelScope.launch { events.synced.filter { it == FairsRepository.FEATURE }.collect { refresh() } }
    }

    fun refresh() = loader.refresh()
    fun onQuery(value: String) = local.update { it.copy(query = value) }
    fun consumeMessage() = local.update { it.copy(message = null) }

    fun openCreate() = local.update { it.copy(form = FormState(values = mapOf("start_date" to Format.todayIso()))) }
    fun openEdit(fair: FairDto) = local.update {
        it.copy(
            form = FormState(
                editingId = fair.id,
                values = mapOf(
                    "name" to fair.name,
                    "location" to fair.location.orEmpty(),
                    "start_date" to (Format.parse(fair.startDatetime)?.toLocalDate()?.toString() ?: ""),
                    "observations" to fair.observations.orEmpty(),
                ),
            ),
        )
    }
    fun closeForm() = local.update { it.copy(form = null) }
    fun onField(key: String, value: String) = local.update {
        it.copy(form = it.form?.copy(values = it.form.values + (key to value), errors = it.form.errors - key, error = null))
    }

    fun submit() {
        val form = local.value.form ?: return
        val errors = validate(FairFields, form.values, creating = !form.isEditing)
        if (errors.isNotEmpty()) {
            local.update { it.copy(form = form.copy(errors = errors)) }
            return
        }
        local.update { it.copy(form = form.copy(submitting = true)) }
        viewModelScope.launch {
            val date = form.values.text("start_date")
            val body = FairWriteDto(
                name = form.values.text("name"),
                location = form.values.textOrNull("location"),
                // Hoy = la hora actual; otro día = 8:00 a. m. de ese día
                startDatetime = if (date == Format.todayIso()) Format.nowIso() else "${date}T08:00:00-05:00",
                observations = form.values.textOrNull("observations"),
            )
            val result = form.editingId?.let { repository.update(it, body) } ?: repository.create(body)
            when (result) {
                is ApiResult.Success -> {
                    local.update { it.copy(form = null, message = if (form.isEditing) "Feria actualizada" else "Feria abierta") }
                    refresh()
                }
                is ApiResult.Failure -> local.update { it.copy(form = form.copy(submitting = false, error = result.error.message)) }
            }
        }
    }
}
