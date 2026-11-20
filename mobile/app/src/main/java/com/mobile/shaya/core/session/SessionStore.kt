package com.mobile.shaya.core.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.sessionDataStore by preferencesDataStore(name = "session")

/**
 * Sesión persistida en el almacenamiento privado de la app (DataStore), para
 * que la app abra sin pedir login mientras el token siga vigente.
 */
class SessionStore(private val context: Context) {

    suspend fun read(): Session? {
        val prefs = context.sessionDataStore.data.first()
        return Session(
            token = prefs[TOKEN] ?: return null,
            userId = prefs[USER_ID] ?: return null,
            username = prefs[USERNAME] ?: return null,
            role = prefs[ROLE] ?: return null,
            expiresAtMillis = prefs[EXPIRES_AT] ?: return null,
        )
    }

    suspend fun save(session: Session) {
        context.sessionDataStore.edit {
            it[TOKEN] = session.token
            it[USER_ID] = session.userId
            it[USERNAME] = session.username
            it[ROLE] = session.role
            it[EXPIRES_AT] = session.expiresAtMillis
        }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { it.clear() }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = intPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val ROLE = stringPreferencesKey("role")
        val EXPIRES_AT = longPreferencesKey("expires_at")
    }
}
