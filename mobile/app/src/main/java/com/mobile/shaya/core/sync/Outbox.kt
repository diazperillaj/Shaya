package com.mobile.shaya.core.sync

import com.mobile.shaya.core.database.OutboxDao
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

/** Estados de una operación en la cola. */
object OutboxState {
    /** Esperando turno (o reintento) */
    const val PENDING = "PENDING"
    const val SENDING = "SENDING"
    /** El servidor la aceptó */
    const val DONE = "DONE"
    /** El servidor la rechazó (4xx): requiere que el usuario la corrija o descarte */
    const val FAILED = "FAILED"
}

/** Avisa qué módulo tuvo envíos aceptados, para que refresque su caché. */
class SyncEvents {
    private val _synced = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val synced: SharedFlow<String> = _synced.asSharedFlow()
    fun notifySynced(feature: String) {
        _synced.tryEmit(feature)
    }
}

/**
 * Cola de escrituras sin conexión. Los repositorios de cada módulo encolan
 * aquí sus operaciones; [SyncEngine] las envía en orden cuando hay red.
 */
class OutboxRepository(
    private val dao: OutboxDao,
    private val session: SessionManager,
    private val json: Json,
    private val scheduler: SyncScheduler,
) {
    suspend fun <T> enqueue(
        feature: String,
        label: String,
        method: String,
        path: String,
        body: T,
        serializer: KSerializer<T>,
    ): OutboxEntry {
        val userId = checkNotNull(session.current?.userId) { "Sin sesión" }
        val now = System.currentTimeMillis()
        val entry = OutboxEntry(
            id = UUID.randomUUID().toString(),
            userId = userId,
            feature = feature,
            label = label,
            method = method,
            path = path.trimStart('/'),
            body = json.encodeToString(serializer, body),
            state = OutboxState.PENDING,
            createdAt = now,
            updatedAt = now,
        )
        dao.upsert(entry)
        scheduler.schedule()
        return entry
    }

    fun observeAll(): Flow<List<OutboxEntry>> =
        session.current?.let { dao.observeAll(it.userId) } ?: emptyFlow()

    /** Pendientes y fallidas de un módulo, para mostrarlas arriba de su lista */
    fun observeUnsent(feature: String): Flow<List<OutboxEntry>> =
        session.current?.let { dao.observeUnsent(it.userId, feature) } ?: emptyFlow()

    fun observePendingCount(userId: Int): Flow<Int> = dao.observePendingCount(userId)
    fun observeFailedCount(userId: Int): Flow<Int> = dao.observeFailedCount(userId)

    suspend fun retry(id: String) {
        val entry = dao.get(id) ?: return
        dao.upsert(
            entry.copy(state = OutboxState.PENDING, lastError = null, updatedAt = System.currentTimeMillis())
        )
        scheduler.schedule()
    }

    suspend fun discard(id: String) = dao.delete(id)

    suspend fun clearDone() {
        session.current?.let { dao.clearDone(it.userId) }
    }

    fun syncNow() = scheduler.schedule()
}
