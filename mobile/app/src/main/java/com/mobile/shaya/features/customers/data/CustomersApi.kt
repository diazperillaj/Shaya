package com.mobile.shaya.features.customers.data

import com.mobile.shaya.features.customers.data.dto.CustomerCreateDto
import com.mobile.shaya.features.customers.data.dto.CustomerDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** `api_v1/customers/router.py` (≈ `services/customer.api.ts`) */
interface CustomersApi {
    @GET("customers/get")
    suspend fun list(): List<CustomerDto>

    @POST("customers/create")
    suspend fun create(@Body body: CustomerCreateDto): CustomerDto

    @PUT("customers/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: CustomerCreateDto): CustomerDto

    @DELETE("customers/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject
}
