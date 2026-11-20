package com.mobile.shaya.features.assistant.data

import com.mobile.shaya.core.network.JSON_MEDIA_TYPE
import com.mobile.shaya.core.network.parseHttpError
import com.mobile.shaya.features.assistant.data.dto.ChatEvent
import com.mobile.shaya.features.assistant.data.dto.NewMessageDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Turno del asistente por SSE sobre un POST (≈ `streamMessage` de la web).
 * Cancelar la corrutina que recolecta el flujo corta la conexión: es el
 * botón «Detener».
 */
class ChatStream(client: OkHttpClient, private val json: Json, private val baseUrl: String) {

    /** El asistente puede pensar varios segundos entre eventos (consultas a la base) */
    private val client = client.newBuilder().readTimeout(120, TimeUnit.SECONDS).build()

    fun send(conversationId: Int, text: String): Flow<ChatEvent> = flow {
        val request = Request.Builder()
            .url("${baseUrl}conversations/$conversationId/messages")
            .post(json.encodeToString(NewMessageDto.serializer(), NewMessageDto(text)).toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "text/event-stream")
            .build()
        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    emit(ChatEvent.Error(parseHttpError(response.code, response.body?.string()).message))
                    return@use
                }
                val source = response.body?.source() ?: return@use
                var event = "message"
                val data = StringBuilder()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.isEmpty() -> {
                            // Fin del evento: línea en blanco
                            parse(event, data.toString())?.let { emit(it) }
                            event = "message"
                            data.clear()
                        }
                        line.startsWith(":") -> Unit // comentario o latido
                        line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> data.append(line.removePrefix("data:").trim())
                    }
                }
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            emit(ChatEvent.Error("Se perdió la conexión con el asistente."))
        } finally {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    private fun parse(event: String, data: String): ChatEvent? {
        if (data.isEmpty()) return null
        val payload: JsonObject = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return null
        fun field(name: String) = payload[name]?.jsonPrimitive?.content.orEmpty()
        return when (event) {
            "status" -> ChatEvent.Status(field("tool"), field("label"))
            "text_delta" -> ChatEvent.TextDelta(field("text"))
            "done" -> ChatEvent.Done
            "error" -> ChatEvent.Error(field("detail"))
            else -> null
        }
    }
}
