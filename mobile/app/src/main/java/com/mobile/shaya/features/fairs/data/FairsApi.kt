package com.mobile.shaya.features.fairs.data

import com.mobile.shaya.features.fairs.data.dto.FairDto
import com.mobile.shaya.features.fairs.data.dto.FairInventoryWriteDto
import com.mobile.shaya.features.fairs.data.dto.FairProductDto
import com.mobile.shaya.features.fairs.data.dto.FairProductWriteDto
import com.mobile.shaya.features.fairs.data.dto.FairReportDto
import com.mobile.shaya.features.fairs.data.dto.FairWriteDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * `api_v1/fairs/router.py` y `api_v1/fair_products/router.py` (≈
 * `services/fairs.api.ts`). Las ventas rápidas y los gastos de la feria van
 * por la cola sin conexión.
 */
interface FairsApi {
    @GET("fairs/get") suspend fun list(): List<FairDto>
    @POST("fairs/create") suspend fun create(@Body body: FairWriteDto): FairDto
    @PUT("fairs/update/{id}") suspend fun update(@Path("id") id: Int, @Body body: FairWriteDto): FairDto
    @DELETE("fairs/delete/{id}") suspend fun delete(@Path("id") id: Int): JsonObject
    @POST("fairs/{id}/close") suspend fun close(@Path("id") id: Int): FairDto
    @GET("fairs/{id}/report") suspend fun report(@Path("id") id: Int): FairReportDto

    @POST("fairs/{id}/inventory/create")
    suspend fun addInventory(@Path("id") id: Int, @Body body: FairInventoryWriteDto): FairDto

    @PUT("fairs/{id}/inventory/{inv}")
    suspend fun updateInventory(@Path("id") id: Int, @Path("inv") inventoryId: Int, @Body body: FairInventoryWriteDto): FairDto

    @DELETE("fairs/{id}/inventory/{inv}")
    suspend fun deleteInventory(@Path("id") id: Int, @Path("inv") inventoryId: Int): FairDto

    @DELETE("fairs/{id}/sales/{sale}")
    suspend fun deleteSale(@Path("id") id: Int, @Path("sale") saleId: Int): FairDto

    @DELETE("fairs/{id}/expenses/{expense}")
    suspend fun deleteExpense(@Path("id") id: Int, @Path("expense") expenseId: Int): FairDto

    @GET("fair-products/get") suspend fun products(): List<FairProductDto>
    @POST("fair-products/create") suspend fun createProduct(@Body body: FairProductWriteDto): FairProductDto
    @PUT("fair-products/update/{id}") suspend fun updateProduct(@Path("id") id: Int, @Body body: FairProductWriteDto): FairProductDto
    @DELETE("fair-products/delete/{id}") suspend fun deleteProduct(@Path("id") id: Int): JsonObject
}
