package com.mobile.shaya.core.sync

import com.mobile.shaya.core.database.OutboxDao
import com.mobile.shaya.core.database.OutboxEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Reglas de la cola sin conexión frente a cada respuesta del servidor. */
class SyncEngineTest {

    /** La tabla `outbox` en memoria */
    private class FakeOutboxDao : OutboxDao {
        val rows = linkedMapOf<String, OutboxEntry>()
        override fun observeAll(userId: Int): Flow<List<OutboxEntry>> = flowOf(rows.values.toList())
        override fun observeUnsent(userId: Int, feature: String): Flow<List<OutboxEntry>> = flowOf(emptyList())
        override fun observePendingCount(userId: Int): Flow<Int> = flowOf(0)
        override fun observeFailedCount(userId: Int): Flow<Int> = flowOf(0)
        override suspend fun nextPending(userId: Int) =
            rows.values.filter { it.userId == userId && it.state == OutboxState.PENDING }.minByOrNull { it.createdAt }
        override suspend fun get(id: String) = rows[id]
        override suspend fun upsert(entry: OutboxEntry) { rows[entry.id] = entry }
        override suspend fun delete(id: String) { rows.remove(id) }
        override suspend fun clearDone(userId: Int) { rows.values.removeIf { it.state == OutboxState.DONE } }
        override suspend fun resetInterrupted() {
            rows.replaceAll { _, e -> if (e.state == OutboxState.SENDING) e.copy(state = OutboxState.PENDING) else e }
        }
    }

    private val server = MockWebServer()
    private val dao = FakeOutboxDao()
    private val events = SyncEvents()
    private var unauthorized = 0
    private lateinit var engine: SyncEngine

    @Before
    fun setUp() {
        server.start()
        engine = SyncEngine(dao, OkHttpClient(), server.url("/api/v1/").toString(), { 1 }, { unauthorized++ }, events)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun queue(id: String, createdAt: Long, state: String = OutboxState.PENDING) = runBlocking {
        dao.upsert(OutboxEntry(id, 1, "farm", id, "POST", "farm/climate-records/create", """{"n":"$id"}""", state, createdAt = createdAt, updatedAt = 0))
    }

    private fun state(id: String) = dao.rows.getValue(id).state

    @Test
    fun `envia en orden con su clave anti duplicados`() = runBlocking {
        queue("b", 2); queue("a", 1)
        server.enqueue(MockResponse().setBody("{}"))
        server.enqueue(MockResponse().setBody("{}"))

        assertEquals(SyncEngine.Outcome.DONE, engine.run())

        val first = server.takeRequest()
        assertEquals("/api/v1/farm/climate-records/create", first.path)
        assertEquals("a", first.getHeader("Idempotency-Key"))
        assertEquals("b", server.takeRequest().getHeader("Idempotency-Key"))
        assertEquals(OutboxState.DONE, state("a"))
        assertEquals(OutboxState.DONE, state("b"))
    }

    @Test
    fun `409 con Retry-After se reintenta despues y no pasa a la siguiente`() = runBlocking {
        queue("a", 1); queue("b", 2)
        server.enqueue(MockResponse().setResponseCode(409).setHeader("Retry-After", "5").setBody("""{"detail":"sigue en curso"}"""))

        assertEquals(SyncEngine.Outcome.RETRY_LATER, engine.run())

        assertEquals(OutboxState.PENDING, state("a"))
        assertEquals(OutboxState.PENDING, state("b"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `409 de negocio queda rechazado con el mensaje y sigue con la proxima`() = runBlocking {
        queue("a", 1); queue("b", 2)
        server.enqueue(MockResponse().setResponseCode(409).setBody("""{"detail":"La cosecha está cerrada"}"""))
        server.enqueue(MockResponse().setBody("{}"))

        assertEquals(SyncEngine.Outcome.DONE, engine.run())

        assertEquals(OutboxState.FAILED, state("a"))
        assertEquals("La cosecha está cerrada", dao.rows.getValue("a").lastError)
        assertEquals(OutboxState.DONE, state("b"))
    }

    @Test
    fun `error del servidor o sin red vuelve a la cola`() = runBlocking {
        queue("a", 1)
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(SyncEngine.Outcome.RETRY_LATER, engine.run())
        assertEquals(OutboxState.PENDING, state("a"))

        // Sin red: nadie escucha en ese puerto
        val offline = SyncEngine(dao, OkHttpClient(), "http://127.0.0.1:1/api/v1/", { 1 }, { unauthorized++ }, events)
        assertEquals(SyncEngine.Outcome.RETRY_LATER, offline.run())
        assertEquals(OutboxState.PENDING, state("a"))
        assertEquals("Sin conexión", dao.rows.getValue("a").lastError)
    }

    @Test
    fun `sesion vencida detiene la cola sin perder nada`() = runBlocking {
        queue("a", 1)
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(SyncEngine.Outcome.STOPPED, engine.run())

        assertEquals(OutboxState.PENDING, state("a"))
        assertEquals(1, unauthorized)
    }

    @Test
    fun `un envio interrumpido vuelve a salir con la misma clave`() = runBlocking {
        queue("a", 1, state = OutboxState.SENDING)
        server.enqueue(MockResponse().setBody("{}").setHeader("Idempotent-Replayed", "true"))

        assertEquals(SyncEngine.Outcome.DONE, engine.run())

        assertEquals("a", server.takeRequest().getHeader("Idempotency-Key"))
        assertTrue(state("a") == OutboxState.DONE)
    }
}
