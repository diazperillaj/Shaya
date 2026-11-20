package com.mobile.shaya.features.assistant.data

import com.mobile.shaya.features.assistant.data.dto.ConversationDetailDto
import com.mobile.shaya.features.assistant.data.dto.ConversationDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** `chatbot/app/api/v1/chat/router.py`, relativo a `/chat/api/v1/` (≈ `chat.api.ts`) */
interface ChatApi {
    @GET("conversations")
    suspend fun conversations(): List<ConversationDto>

    @POST("conversations")
    suspend fun create(@Body body: JsonObject = JsonObject(emptyMap())): ConversationDto

    @GET("conversations/{id}")
    suspend fun conversation(@Path("id") id: Int): ConversationDetailDto

    @DELETE("conversations/{id}")
    suspend fun delete(@Path("id") id: Int)
}
