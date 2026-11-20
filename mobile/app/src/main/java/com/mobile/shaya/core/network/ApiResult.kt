package com.mobile.shaya.core.network

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

/** Error de una llamada, con el mensaje listo para mostrar (el `detail` del backend). */
data class ApiError(
    val message: String,
    val code: Int? = null,
    /** No hubo conexión con el servidor: la operación puede reintentarse luego. */
    val offline: Boolean = false,
)

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

inline fun <T> ApiResult<T>.onSuccess(block: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) block(data)
    return this
}

inline fun <T> ApiResult<T>.onFailure(block: (ApiError) -> Unit): ApiResult<T> {
    if (this is ApiResult.Failure) block(error)
    return this
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Failure -> this
}

/** Ejecuta una llamada a la API y traduce sus fallas a [ApiError]. */
suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: HttpException) {
    ApiResult.Failure(parseHttpError(e.code(), e.response()?.errorBody()?.string()))
} catch (e: IOException) {
    ApiResult.Failure(ApiError(OFFLINE_MESSAGE, offline = true))
} catch (e: SerializationException) {
    ApiResult.Failure(ApiError("Respuesta inesperada del servidor"))
}

const val OFFLINE_MESSAGE = "Sin conexión con el servidor"

/**
 * Lee el cuerpo de error del backend: `{"detail": "texto"}` o, en errores de
 * validación de FastAPI, `{"detail": [{"msg": "..."}]}`.
 */
fun parseHttpError(code: Int, body: String?): ApiError {
    val detail = runCatching {
        when (val element = ShayaJson.parseToJsonElement(body.orEmpty()).jsonObject["detail"]) {
            is JsonPrimitive -> element.content
            is JsonArray -> element.joinToString("\n") {
                (it as? JsonObject)?.get("msg")?.jsonPrimitive?.content ?: it.toString()
            }
            else -> null
        }
    }.getOrNull()

    val fallback = when (code) {
        401 -> "Tu sesión expiró. Inicia sesión de nuevo."
        403 -> "No tienes permisos para esta acción"
        404 -> "No se encontró el registro"
        in 500..599 -> "Error del servidor. Intenta más tarde."
        else -> "No se pudo completar la operación"
    }
    return ApiError(detail?.takeIf { it.isNotBlank() } ?: fallback, code)
}
