package com.mobile.shaya.features.sales.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.sales.data.dto.SaleDto
import com.mobile.shaya.features.sales.data.dto.SaleWriteDto
import kotlinx.serialization.builtins.ListSerializer

/**
 * Ventas a clientes. Requieren conexión: eligen lotes y el backend descuenta
 * las existencias en la misma transacción (RNF-12).
 */
class SalesRepository(private val api: SalesApi, cache: ResponseCache) {

    val list: CachedQuery<List<SaleDto>> =
        cache.query("sales", ListSerializer(SaleDto.serializer())) {
            api.list().sortedWith(compareByDescending<SaleDto> { it.saleDate }.thenByDescending { it.id })
        }

    suspend fun create(body: SaleWriteDto): ApiResult<Unit> = write { api.create(body) }
    suspend fun update(id: Int, body: SaleWriteDto): ApiResult<Unit> = write { api.update(id, body) }
    suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }
}
