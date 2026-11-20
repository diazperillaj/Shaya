package com.mobile.shaya.features.farmers.data

import com.mobile.shaya.features.farmers.data.dto.FarmerCreateDto
import com.mobile.shaya.features.farmers.data.dto.FarmerDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** `api_v1/farmers/router.py` (≈ `services/farmer.api.ts`) */
interface FarmersApi {
    @GET("farmers/get")
    suspend fun list(): List<FarmerDto>

    @POST("farmers/create")
    suspend fun create(@Body body: FarmerCreateDto): FarmerDto

    @PUT("farmers/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: FarmerCreateDto): FarmerDto

    @DELETE("farmers/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject
}
