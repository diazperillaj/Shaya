package com.mobile.shaya.features.sales.data

import com.mobile.shaya.features.sales.data.dto.SaleDto
import com.mobile.shaya.features.sales.data.dto.SaleWriteDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** `api_v1/sales/router.py` (≈ `services/sales.api.ts`) */
interface SalesApi {
    @GET("sales/get")
    suspend fun list(): List<SaleDto>

    @POST("sales/create")
    suspend fun create(@Body body: SaleWriteDto): SaleDto

    @PUT("sales/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: SaleWriteDto): SaleDto

    @DELETE("sales/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject
}
