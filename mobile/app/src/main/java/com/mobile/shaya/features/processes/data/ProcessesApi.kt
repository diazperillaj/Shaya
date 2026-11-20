package com.mobile.shaya.features.processes.data

import com.mobile.shaya.features.processes.data.dto.ProcessCostsDto
import com.mobile.shaya.features.processes.data.dto.ProcessDto
import com.mobile.shaya.features.processes.data.dto.ProcessExpenseCreateDto
import com.mobile.shaya.features.processes.data.dto.ProcessWriteDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** `api_v1/processes/router.py` (prefijo `/process`) */
interface ProcessesApi {
    @GET("process/get")
    suspend fun list(): List<ProcessDto>

    @GET("process/{id}/costs")
    suspend fun costs(@Path("id") id: Int): ProcessCostsDto

    @POST("process/create")
    suspend fun create(@Body body: ProcessWriteDto): ProcessDto

    @PUT("process/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: ProcessWriteDto): ProcessDto

    @DELETE("process/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject

    /** Única forma de asociar un gasto a un proceso; recalcula el costo de sus lotes */
    @POST("process/{id}/expenses/create")
    suspend fun createExpense(@Path("id") id: Int, @Body body: ProcessExpenseCreateDto): JsonObject
}
