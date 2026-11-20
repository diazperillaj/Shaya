package com.mobile.shaya.features.auth.data

import com.mobile.shaya.features.auth.data.dto.LoginRequest
import com.mobile.shaya.features.auth.data.dto.TokenResponse
import com.mobile.shaya.features.auth.data.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** `api_v1/auth/router.py` */
interface AuthApi {
    @POST("auth/token")
    suspend fun token(@Body body: LoginRequest): TokenResponse

    @GET("auth/me")
    suspend fun me(): UserDto
}
