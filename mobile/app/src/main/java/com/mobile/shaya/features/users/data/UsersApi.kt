package com.mobile.shaya.features.users.data

import com.mobile.shaya.features.users.data.dto.UserDto
import com.mobile.shaya.features.users.data.dto.UserWriteDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** `api_v1/users/router.py` (≈ `services/user.api.ts`) */
interface UsersApi {
    @GET("users/get")
    suspend fun list(): List<UserDto>

    @POST("users/create")
    suspend fun create(@Body body: UserWriteDto): UserDto

    @PUT("users/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: UserWriteDto): UserDto

    @DELETE("users/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject
}
