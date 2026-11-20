package com.mobile.shaya.features.roastedmovements.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.features.roastedmovements.data.dto.MovementCreateDto
import com.mobile.shaya.features.roastedmovements.data.dto.MovementDto
import kotlinx.serialization.builtins.ListSerializer

class MovementsRepository(
    private val api: MovementsApi,
    cache: ResponseCache,
    private val outbox: OutboxRepository,
) {
    val list: CachedQuery<List<MovementDto>> =
        cache.query("roasted-movements", ListSerializer(MovementDto.serializer())) {
            api.list().sortedByDescending { it.movementDate }
        }

    /** Se encola: funciona sin conexión y el backend valida existencias al recibirlo */
    suspend fun create(body: MovementCreateDto, label: String) {
        outbox.enqueue(FEATURE, label, "POST", "roasted-movements/create", body, MovementCreateDto.serializer())
    }

    suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    companion object {
        const val FEATURE = "roasted-movements"
    }
}
