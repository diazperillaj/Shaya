package com.mobile.shaya.core.cache

import com.mobile.shaya.core.database.CacheDao
import com.mobile.shaya.core.database.CacheEntry
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.network.apiCall
import com.mobile.shaya.core.network.onSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Dato leído de la caché local, con la hora en que llegó del servidor. */
data class Cached<T>(val data: T, val updatedAt: Long)

class ResponseCache(private val dao: CacheDao, private val json: Json) {

    fun <T> observe(key: String, serializer: KSerializer<T>): Flow<Cached<T>?> =
        dao.observe(key).map { entry ->
            entry?.let {
                // Una copia que ya no coincide con el modelo (versión vieja) se ignora
                runCatching { Cached(json.decodeFromString(serializer, it.json), it.updatedAt) }
                    .getOrNull()
            }
        }

    suspend fun <T> put(key: String, serializer: KSerializer<T>, value: T) {
        dao.upsert(CacheEntry(key, json.encodeToString(serializer, value), System.currentTimeMillis()))
    }

    suspend fun clear() = dao.clear()

    /** Consulta GET con copia local: ver [CachedQuery]. */
    fun <T> query(key: String, serializer: KSerializer<T>, fetch: suspend () -> T) =
        CachedQuery(key, serializer, this, fetch)
}

/**
 * Consulta cacheada: la UI observa [data] (siempre desde la base local) y
 * llama [refresh] para traer la versión del servidor. Sin conexión, [data]
 * sigue mostrando la última copia.
 */
class CachedQuery<T>(
    private val key: String,
    private val serializer: KSerializer<T>,
    private val cache: ResponseCache,
    private val fetch: suspend () -> T,
) {
    val data: Flow<Cached<T>?> = cache.observe(key, serializer)

    suspend fun refresh(): ApiResult<T> =
        apiCall { fetch() }.onSuccess { cache.put(key, serializer, it) }
}
