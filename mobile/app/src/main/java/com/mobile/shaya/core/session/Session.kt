package com.mobile.shaya.core.session

/** Roles del backend (`app/core/roles.py`), igual que `features/auth/roles.ts` de la web. */
object Roles {
    const val ADMIN = "admin"
    const val USER = "user"
    const val FARMER = "farmer"

    /** Personal de Shaya: módulos del negocio */
    val STAFF = setOf(ADMIN, USER)

    /** Módulo de cultivo */
    val FARM = setOf(ADMIN, FARMER)
}

data class Session(
    val token: String,
    val userId: Int,
    val username: String,
    val role: String,
    val expiresAtMillis: Long,
) {
    val isAdmin: Boolean get() = role == Roles.ADMIN
    val isStaff: Boolean get() = role in Roles.STAFF
    fun hasRole(allowed: Set<String>): Boolean = role in allowed
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now >= expiresAtMillis
}

sealed interface SessionState {
    /** Leyendo la sesión guardada al abrir la app */
    data object Loading : SessionState
    data class LoggedOut(val message: String? = null) : SessionState
    data class LoggedIn(val session: Session) : SessionState
}
