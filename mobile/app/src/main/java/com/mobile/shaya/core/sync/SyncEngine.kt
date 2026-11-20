package com.mobile.shaya.core.sync

import com.mobile.shaya.core.database.OutboxDao
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.network.JSON_MEDIA_TYPE
import com.mobile.shaya.core.network.parseHttpError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Envía la cola en orden de creación.
 *
 * | Respuesta            | Resultado                                               |
 * |----------------------|---------------------------------------------------------|
 * | 2xx                  | DONE; el módulo refresca su caché                       |
 * | 401                  | Se detiene y se pide login; nada se pierde              |
 * | red, 5xx, 409 con    | Vuelve a PENDING y se reintenta más tarde (en orden):   |
 * | `Retry-After`        | la misma clave sigue en curso en el servidor            |
 * | otro 4xx (incluye    | FAILED con el mensaje del backend; sigue con la próxima |
 * | 409 de negocio)      | (p. ej. cosecha cerrada, feria cerrada)                 |
 *
 * Cada envío lleva su `Idempotency-Key`: si la respuesta se perdió y se
 * reenvía, el backend devuelve la respuesta original sin duplicar.
 */
class SyncEngine(
    private val dao: OutboxDao,
    private val client: OkHttpClient,
    private val baseUrl: String,
    private val currentUserId: () -> Int?,
    private val onUnauthorized: () -> Unit,
    private val events: SyncEvents,
) {
    enum class Outcome { DONE, RETRY_LATER, STOPPED }

    suspend fun run(): Outcome {
        dao.resetInterrupted()
        while (true) {
            val userId = currentUserId() ?: return Outcome.STOPPED
            val entry = dao.nextPending(userId) ?: return Outcome.DONE
            when (send(entry)) {
                Outcome.DONE -> continue
                Outcome.RETRY_LATER -> return Outcome.RETRY_LATER
                Outcome.STOPPED -> return Outcome.STOPPED
            }
        }
    }

    private suspend fun send(entry: OutboxEntry): Outcome {
        val sending = entry.copy(
            state = OutboxState.SENDING,
            attempts = entry.attempts + 1,
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsert(sending)

        val result = try {
            withContext(Dispatchers.IO) {
                client.newCall(buildRequest(entry)).execute().use {
                    Response(it.code, it.body?.string(), it.header("Retry-After") != null)
                }
            }
        } catch (e: IOException) {
            dao.upsert(sending.copy(state = OutboxState.PENDING, lastError = "Sin conexión"))
            return Outcome.RETRY_LATER
        }

        val (code, body, retryAfter) = result
        val now = System.currentTimeMillis()
        return when {
            code in 200..299 -> {
                dao.upsert(sending.copy(state = OutboxState.DONE, lastError = null, updatedAt = now))
                events.notifySynced(entry.feature)
                Outcome.DONE
            }
            code == 401 -> {
                dao.upsert(sending.copy(state = OutboxState.PENDING, lastError = "Sesión vencida", updatedAt = now))
                onUnauthorized()
                Outcome.STOPPED
            }
            (code == 409 && retryAfter) || code >= 500 -> {
                val message = parseHttpError(code, body).message
                dao.upsert(sending.copy(state = OutboxState.PENDING, lastError = message, updatedAt = now))
                Outcome.RETRY_LATER
            }
            else -> {
                val message = parseHttpError(code, body).message
                dao.upsert(sending.copy(state = OutboxState.FAILED, lastError = message, updatedAt = now))
                Outcome.DONE
            }
        }
    }

    private data class Response(val code: Int, val body: String?, val retryAfter: Boolean)

    private fun buildRequest(entry: OutboxEntry): Request {
        val body = entry.body?.toRequestBody(JSON_MEDIA_TYPE)
        return Request.Builder()
            .url(baseUrl.trimEnd('/') + "/" + entry.path)
            .method(entry.method, body ?: if (entry.method == "GET") null else ByteArray(0).toRequestBody())
            .header("Idempotency-Key", entry.id)
            .build()
    }
}
