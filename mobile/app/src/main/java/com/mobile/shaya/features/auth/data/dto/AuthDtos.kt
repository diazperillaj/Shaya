package com.mobile.shaya.features.auth.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `LoginSchema` del backend */
@Serializable
data class LoginRequest(val username: String, val password: String)

/** `UserResponse` del backend */
@Serializable
data class UserDto(val id: Int, val username: String, val role: String? = null)

/** `TokenResponse` del backend (`POST /auth/token`) */
@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Long,
    val user: UserDto,
)
