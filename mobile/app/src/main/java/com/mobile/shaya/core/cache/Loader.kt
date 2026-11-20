package com.mobile.shaya.core.cache

import com.mobile.shaya.core.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que una pantalla necesita de una consulta cacheada. */
data class DataState<T>(
    val data: T? = null,
    val updatedAt: Long? = null,
    val refreshing: Boolean = true,
    /** Falla de la última actualización (sin red o error del servidor) */
    val notice: String? = null,
) {
    /** Primera carga, todavía sin copia local */
    val isLoading: Boolean get() = data == null && refreshing
    /** Falló y no hay copia local que mostrar */
    val isError: Boolean get() = data == null && !refreshing && notice != null
}

/**
 * Une la copia local de una [CachedQuery] con el estado de su actualización.
 * Cada ViewModel crea uno por consulta y llama [refresh] al abrir la pantalla.
 */
class Loader<T>(private val scope: CoroutineScope, private val query: CachedQuery<T>) {

    private data class Status(val refreshing: Boolean = true, val notice: String? = null)

    private val status = MutableStateFlow(Status())

    val state: StateFlow<DataState<T>> =
        combine(query.data, status) { cached, st ->
            DataState(cached?.data, cached?.updatedAt, st.refreshing, st.notice)
        }.stateIn(scope, SharingStarted.Eagerly, DataState())

    fun refresh() {
        scope.launch {
            status.value = status.value.copy(refreshing = true)
            status.value = when (val result = query.refresh()) {
                is ApiResult.Success -> Status(refreshing = false)
                is ApiResult.Failure -> Status(
                    refreshing = false,
                    notice = if (result.error.offline) "Sin conexión" else result.error.message,
                )
            }
        }
    }
}
