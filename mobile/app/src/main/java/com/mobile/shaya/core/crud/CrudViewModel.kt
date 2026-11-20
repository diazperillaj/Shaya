package com.mobile.shaya.core.crud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.designsystem.components.matches
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.sync.SyncEvents
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Repositorio de un catálogo: lista cacheada y escrituras en línea.
 * Cada módulo lo implementa con su API y su mapeo de campos.
 */
interface CrudRepository<T> {
    val list: CachedQuery<List<T>>
    fun idOf(item: T): Int
    /** Valores del formulario al editar (≈ el `item` que recibe el `Modal` de la web) */
    fun toValues(item: T): FormValues
    suspend fun create(values: FormValues): ApiResult<Unit>
    suspend fun update(id: Int, values: FormValues): ApiResult<Unit>
    suspend fun delete(id: Int): ApiResult<Unit>

    /**
     * true = [create] encola la operación (cola sin conexión) en lugar de
     * llamar la API: funciona sin red y se envía cuando vuelva.
     */
    val queuesCreate: Boolean get() = false
}

/** Cola sin conexión de un módulo: sus envíos pendientes y el aviso de cuando se envían. */
data class OfflineSupport(val outbox: OutboxRepository, val events: SyncEvents, val feature: String)

data class FormState(
    /** null = creando */
    val editingId: Int? = null,
    val values: FormValues = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
    val submitting: Boolean = false,
    val error: String? = null,
    val confirmDelete: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null
}

data class CrudUiState<T>(
    val data: DataState<List<T>> = DataState(),
    val query: String = "",
    val items: List<T> = emptyList(),
)

/**
 * Lista + formulario de un catálogo (≈ una página CRUD de la web: buscador,
 * `DataTable` y `Modal` para crear, editar y eliminar).
 */
open class CrudViewModel<T>(
    private val repository: CrudRepository<T>,
    private val fields: List<FieldSpec>,
    /** Texto donde busca el buscador */
    private val searchText: (T) -> String,
    /** Valores iniciales al crear */
    private val defaults: FormValues = emptyMap(),
    private val offline: OfflineSupport? = null,
    /** Reglas propias del módulo, además de las de cada campo */
    private val extraValidation: (FormValues, creating: Boolean) -> Map<String, String> = { _, _ -> emptyMap() },
    /** Campos que se validan según el modo, si cambian al editar */
    private val fieldsForMode: (editing: Boolean) -> List<FieldSpec> = { fields },
) : ViewModel() {

    val queuesCreate: Boolean get() = repository.queuesCreate

    /** Envíos de este módulo que aún no llegan al servidor (se muestran arriba de la lista) */
    val pending: StateFlow<List<OutboxEntry>> =
        (offline?.outbox?.observeUnsent(offline.feature) ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Cuando la cola envía algo de este módulo, la lista se actualiza
        offline?.let { o ->
            viewModelScope.launch { o.events.synced.filter { it == o.feature }.collect { refresh() } }
        }
    }

    fun retryPending(id: String) = viewModelScope.launch { offline?.outbox?.retry(id) }
    fun discardPending(id: String) = viewModelScope.launch { offline?.outbox?.discard(id) }

    private val loader = Loader(viewModelScope, repository.list)
    private val query = MutableStateFlow("")
    private val extraFilter = MutableStateFlow<(T) -> Boolean>({ true })

    val state: StateFlow<CrudUiState<T>> =
        combine(loader.state, query, extraFilter) { data, q, filter ->
            CrudUiState(
                data = data,
                query = q,
                items = data.data.orEmpty().filter { filter(it) && searchText(it).matches(q) },
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, CrudUiState())

    private val _form = MutableStateFlow<FormState?>(null)
    val form: StateFlow<FormState?> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    /** Confirmación para mostrar en el snackbar (≈ las alertas de éxito de la web) */
    val message: StateFlow<String?> = _message.asStateFlow()

    /** La pantalla lo llama cada vez que se abre (el ViewModel sobrevive entre visitas) */
    fun refresh() = loader.refresh()
    fun onQuery(value: String) = query.update { value }
    fun setFilter(filter: (T) -> Boolean) = extraFilter.update { filter }
    fun consumeMessage() = _message.update { null }

    fun openCreate() = _form.update { FormState(values = defaults) }
    fun openEdit(item: T) = _form.update { FormState(repository.idOf(item), repository.toValues(item)) }
    fun closeForm() = _form.update { null }

    fun onFieldChange(key: String, value: String) = _form.update {
        it?.copy(values = it.values + (key to value), errors = it.errors - key, error = null)
    }

    /** [online]: si la operación se encoló sin red, el aviso lo dice */
    fun submit(online: Boolean = true) {
        val current = _form.value ?: return
        val errors = validate(fieldsForMode(current.isEditing), current.values, creating = !current.isEditing) +
            extraValidation(current.values, !current.isEditing)
        if (errors.isNotEmpty()) {
            _form.update { it?.copy(errors = errors) }
            return
        }
        _form.update { it?.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val result = current.editingId?.let { repository.update(it, current.values) }
                ?: repository.create(current.values)
            val success = when {
                current.isEditing -> "Cambios guardados"
                repository.queuesCreate && !online -> "Guardado sin conexión: se enviará cuando vuelva la red"
                else -> "Registro guardado"
            }
            finish(result, success)
        }
    }

    fun askDelete() = _form.update { it?.copy(confirmDelete = true) }
    fun cancelDelete() = _form.update { it?.copy(confirmDelete = false) }

    fun delete() {
        val id = _form.value?.editingId ?: return
        _form.update { it?.copy(confirmDelete = false, submitting = true, error = null) }
        viewModelScope.launch { finish(repository.delete(id), "Registro eliminado") }
    }

    private fun finish(result: ApiResult<Unit>, success: String) {
        when (result) {
            is ApiResult.Success -> {
                _form.update { null }
                _message.update { success }
                refresh()
            }
            is ApiResult.Failure -> _form.update { it?.copy(submitting = false, error = result.error.message) }
        }
    }
}
