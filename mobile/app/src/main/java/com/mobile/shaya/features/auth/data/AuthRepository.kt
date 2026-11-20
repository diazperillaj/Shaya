package com.mobile.shaya.features.auth.data

import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.network.ApiError
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.network.apiCall
import com.mobile.shaya.core.session.Session
import com.mobile.shaya.core.session.SessionManager
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.features.auth.data.dto.LoginRequest

class AuthRepository(
    private val api: AuthApi,
    private val sessionManager: SessionManager,
    private val cache: ResponseCache,
    private val outbox: OutboxRepository,
) {
    /**
     * Inicia sesión y guarda el token. La app es para el personal: un
     * caficultor recibe un aviso (su acceso es por la web, en Cultivo).
     */
    suspend fun login(username: String, password: String): ApiResult<Session> {
        val result = apiCall { api.token(LoginRequest(username.trim(), password)) }
        if (result is ApiResult.Failure) {
            val message = if (result.error.code == 401) "Usuario o contraseña incorrectos" else result.error.message
            return ApiResult.Failure(result.error.copy(message = message))
        }
        val token = (result as ApiResult.Success).data
        val role = token.user.role.orEmpty()
        val session = Session(
            token = token.accessToken,
            userId = token.user.id,
            username = token.user.username,
            role = role,
            expiresAtMillis = System.currentTimeMillis() + token.expiresIn * 1000,
        )
        if (!session.isStaff) {
            return ApiResult.Failure(
                ApiError("Esta app es para el personal de Shaya. Ingresa a Cultivo desde la web.")
            )
        }
        sessionManager.start(session)
        // Lo que este usuario dejó en cola antes de que venciera su sesión
        outbox.syncNow()
        return ApiResult.Success(session)
    }

    /** Cierra sesión y borra la copia local. La cola de envíos se conserva para ese usuario. */
    suspend fun logout() {
        cache.clear()
        sessionManager.logout()
    }
}
