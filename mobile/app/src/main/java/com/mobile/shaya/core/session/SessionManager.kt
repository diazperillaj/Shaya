package com.mobile.shaya.core.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Fuente única del estado de sesión. Mantiene el token en memoria para que el
 * interceptor de red lo lea sin bloquear.
 */
class SessionManager(
    private val store: SessionStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    init {
        scope.launch {
            val saved = store.read()
            _state.value = when {
                saved == null -> SessionState.LoggedOut()
                saved.isExpired() -> {
                    store.clear()
                    SessionState.LoggedOut(EXPIRED_MESSAGE)
                }
                else -> SessionState.LoggedIn(saved)
            }
        }
    }

    val current: Session?
        get() = (state.value as? SessionState.LoggedIn)?.session

    fun currentToken(): String? = current?.token

    suspend fun start(session: Session) {
        store.save(session)
        _state.value = SessionState.LoggedIn(session)
    }

    suspend fun logout(message: String? = null) {
        store.clear()
        _state.value = SessionState.LoggedOut(message)
    }

    /** El servidor rechazó el token (401): se cierra la sesión sin perder la cola de envíos. */
    fun expire() {
        if (current == null) return
        scope.launch { logout(EXPIRED_MESSAGE) }
    }

    companion object {
        const val EXPIRED_MESSAGE = "Tu sesión expiró. Inicia sesión de nuevo."
    }
}
