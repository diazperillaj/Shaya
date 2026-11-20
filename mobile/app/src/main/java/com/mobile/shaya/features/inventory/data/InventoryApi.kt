package com.mobile.shaya.features.inventory.data

import com.mobile.shaya.features.inventory.data.dto.ParchmentDto
import com.mobile.shaya.features.inventory.data.dto.ParchmentUpdateDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * `api_v1/inventory/router.py` (≈ `services/inventory.api.ts`). La compra
 * (`POST inventory/create`) no está aquí: va por la cola sin conexión.
 */
interface InventoryApi {
    @GET("inventory/get")
    suspend fun list(): List<ParchmentDto>

    @PUT("inventory/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: ParchmentUpdateDto): JsonObject

    @DELETE("inventory/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject
}
