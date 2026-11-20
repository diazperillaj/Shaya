package com.mobile.shaya.features.processes.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.processes.data.dto.ProcessCostsDto
import com.mobile.shaya.features.processes.data.dto.ProcessDto
import com.mobile.shaya.features.processes.data.dto.ProcessExpenseCreateDto
import com.mobile.shaya.features.processes.data.dto.ProcessWriteDto
import kotlinx.serialization.builtins.ListSerializer

/**
 * Procesos de maquila. Crear, editar y eliminar requieren conexión: el
 * backend descuenta el pergamino y recalcula costos en la misma operación.
 */
class ProcessesRepository(private val api: ProcessesApi, private val cache: ResponseCache) {

    val list: CachedQuery<List<ProcessDto>> =
        cache.query("processes", ListSerializer(ProcessDto.serializer())) {
            api.list().sortedWith(compareByDescending<ProcessDto> { it.processDate }.thenByDescending { it.id })
        }

    fun costs(id: Int): CachedQuery<ProcessCostsDto> =
        cache.query("processes/$id/costs", ProcessCostsDto.serializer()) { api.costs(id) }

    suspend fun create(body: ProcessWriteDto): ApiResult<Unit> = write { api.create(body) }
    suspend fun update(id: Int, body: ProcessWriteDto): ApiResult<Unit> = write { api.update(id, body) }
    suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }
    suspend fun addExpense(id: Int, body: ProcessExpenseCreateDto): ApiResult<Unit> = write { api.createExpense(id, body) }
}
