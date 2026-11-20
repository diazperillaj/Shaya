package com.mobile.shaya.features.roastedmovements.data

import com.mobile.shaya.features.roastedmovements.data.dto.MovementDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * `api_v1/roasted_movements/router.py`. Registrar un movimiento
 * (`POST roasted-movements/create`) va por la cola sin conexión.
 */
interface MovementsApi {
    @GET("roasted-movements/get")
    suspend fun list(): List<MovementDto>

    @DELETE("roasted-movements/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject
}
