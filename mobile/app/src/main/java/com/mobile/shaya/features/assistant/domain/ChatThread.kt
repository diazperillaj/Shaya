package com.mobile.shaya.features.assistant.domain

import com.mobile.shaya.features.assistant.data.dto.ApiMessageDto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Consulta que hizo el asistente («Consultando ventas…») */
data class ToolStep(val tool: String, val label: String, val done: Boolean)

/** Mensaje del hilo (≈ `ChatMessage` de la web) */
data class ChatMessage(
    val key: String,
    val fromUser: Boolean,
    val text: String,
    val steps: List<ToolStep> = emptyList(),
    val streaming: Boolean = false,
    val error: String? = null,
    val stopped: Boolean = false,
) {
    fun finishSteps() = copy(steps = steps.map { it.copy(done = true) })
}

/** Texto plano de un contenido del historial: cadena o bloques `[{type: "text", text}]` */
fun blocksToText(content: JsonElement?): String = when (content) {
    is JsonPrimitive -> content.contentOrNull.orEmpty()
    is JsonArray -> content.joinToString("") { block ->
        (block as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
    }
    else -> ""
}

/**
 * Reconstruye el hilo desde el historial (≈ `mapHistory`): los mensajes `tool`
 * quedan como pasos del mensaje del asistente que los siguió.
 */
fun mapHistory(messages: List<ApiMessageDto>): List<ChatMessage> {
    val out = mutableListOf<ChatMessage>()
    var pending = mutableListOf<ToolStep>()
    messages.forEach { msg ->
        when (msg.role) {
            "tool" -> {
                val name = msg.toolName ?: "consulta"
                pending.add(ToolStep(name, name, done = true))
            }
            "user" -> {
                out += ChatMessage("h${msg.id}", fromUser = true, text = blocksToText(msg.content))
                pending = mutableListOf()
            }
            else -> {
                out += ChatMessage("h${msg.id}", fromUser = false, text = blocksToText(msg.content), steps = pending.toList())
                pending = mutableListOf()
            }
        }
    }
    return out
}

/** Preguntas de ejemplo del hilo vacío (las generales de `SuggestionCards.tsx`) */
val Suggestions = listOf(
    "¿Cómo va el negocio este mes?",
    "¿Cuál es el cliente que más ha comprado y qué productos?",
    "¿Cuánto café tostado queda en inventario?",
    "¿Cuánto hemos vendido este año?",
)
