package com.mobile.shaya.features.assistant

import com.mobile.shaya.core.network.ShayaJson
import com.mobile.shaya.features.assistant.data.ChatStream
import com.mobile.shaya.features.assistant.data.dto.ChatEvent
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** El SSE del asistente contra un servidor simulado (`chatbot/app/schemas/events.py`). */
class ChatStreamTest {

    private val server = MockWebServer()
    private lateinit var stream: ChatStream

    @Before
    fun setUp() {
        server.start()
        stream = ChatStream(OkHttpClient(), ShayaJson, server.url("/chat/api/v1/").toString())
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `lee estado texto y fin en orden`() = runBlocking {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "text/event-stream").setBody(
                ": latido\n\n" +
                    "event: status\ndata: {\"tool\": \"estado_inventario\", \"label\": \"Revisando el inventario…\"}\n\n" +
                    "event: text_delta\ndata: {\"text\": \"Quedan \"}\n\n" +
                    "event: text_delta\ndata: {\"text\": \"58 bolsas\"}\n\n" +
                    "event: done\ndata: {\"message_id\": 9, \"usage\": {\"input\": 1, \"output\": 2}, \"latency_ms\": 900}\n\n",
            ),
        )

        val events = stream.send(3, "¿Cuánto café queda?").toList()

        assertEquals(
            listOf(
                ChatEvent.Status("estado_inventario", "Revisando el inventario…"),
                ChatEvent.TextDelta("Quedan "),
                ChatEvent.TextDelta("58 bolsas"),
                ChatEvent.Done,
            ),
            events,
        )
        val request = server.takeRequest()
        assertEquals("/chat/api/v1/conversations/3/messages", request.path)
        assertEquals("""{"text":"¿Cuánto café queda?"}""", request.body.readUtf8())
    }

    @Test
    fun `respuesta de error del servicio llega como evento`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"detail": "Conversación no encontrada"}"""))

        assertEquals(listOf(ChatEvent.Error("Conversación no encontrada")), stream.send(99, "hola").toList())
    }

    @Test
    fun `evento error del turno`() = runBlocking {
        server.enqueue(MockResponse().setBody("event: error\ndata: {\"detail\": \"El modelo no respondió\"}\n\n"))

        assertEquals(listOf(ChatEvent.Error("El modelo no respondió")), stream.send(3, "hola").toList())
    }
}
