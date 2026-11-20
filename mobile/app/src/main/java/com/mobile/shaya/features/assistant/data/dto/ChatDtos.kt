package com.mobile.shaya.features.assistant.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Respuestas del microservicio del asistente (≈ `chat/models/types.ts`). */

@Serializable
data class ConversationDto(
    val id: Int,
    val title: String? = null,
    val preview: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

/** Mensaje crudo del historial: `user`, `assistant` o `tool` (consulta que hizo el asistente) */
@Serializable
data class ApiMessageDto(
    val id: Int,
    val role: String,
    /** Texto o bloques `[{type: "text", text}]` */
    val content: JsonElement? = null,
    @SerialName("tool_name") val toolName: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ConversationDetailDto(
    val id: Int,
    val title: String? = null,
    val messages: List<ApiMessageDto> = emptyList(),
)

@Serializable
data class NewMessageDto(val text: String)

/** Evento SSE de un turno: `status | text_delta | done | error` (`chatbot/app/schemas/events.py`) */
sealed interface ChatEvent {
    data class Status(val tool: String, val label: String) : ChatEvent
    data class TextDelta(val text: String) : ChatEvent
    data object Done : ChatEvent
    data class Error(val detail: String) : ChatEvent
}
