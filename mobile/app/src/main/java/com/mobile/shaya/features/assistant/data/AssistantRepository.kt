package com.mobile.shaya.features.assistant.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.network.apiCall
import com.mobile.shaya.features.assistant.data.dto.ChatEvent
import com.mobile.shaya.features.assistant.data.dto.ConversationDetailDto
import com.mobile.shaya.features.assistant.data.dto.ConversationDto
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.ListSerializer

/**
 * Asistente: las respuestas se calculan en el servidor, así que preguntar
 * requiere conexión. Las conversaciones quedan guardadas para releerlas sin señal.
 */
class AssistantRepository(
    private val api: ChatApi,
    private val stream: ChatStream,
    private val cache: ResponseCache,
) {
    val conversations: CachedQuery<List<ConversationDto>> =
        cache.query("assistant/conversations", ListSerializer(ConversationDto.serializer())) { api.conversations() }

    fun conversation(id: Int): CachedQuery<ConversationDetailDto> =
        cache.query("assistant/conversations/$id", ConversationDetailDto.serializer()) { api.conversation(id) }

    suspend fun create(): ApiResult<ConversationDto> = apiCall { api.create() }

    suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    fun send(conversationId: Int, text: String): Flow<ChatEvent> = stream.send(conversationId, text)
}
