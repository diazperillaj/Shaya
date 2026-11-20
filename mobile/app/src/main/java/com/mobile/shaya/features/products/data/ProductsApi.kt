package com.mobile.shaya.features.products.data

import com.mobile.shaya.features.products.data.dto.ProductCreateDto
import com.mobile.shaya.features.products.data.dto.ProductDto
import com.mobile.shaya.features.products.data.dto.ProductExpenseCreateDto
import com.mobile.shaya.features.products.data.dto.ProductExpenseDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** `api_v1/products/router.py` y `api_v1/product_expenses/router.py` */
interface ProductsApi {
    @GET("products/get")
    suspend fun list(): List<ProductDto>

    @POST("products/create")
    suspend fun create(@Body body: ProductCreateDto): ProductDto

    @PUT("products/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: ProductCreateDto): ProductDto

    @DELETE("products/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject

    @GET("product-expenses/get")
    suspend fun expenses(@Query("product_id") productId: Int): List<ProductExpenseDto>

    @POST("product-expenses/create")
    suspend fun createExpense(@Body body: ProductExpenseCreateDto): ProductExpenseDto

    @PUT("product-expenses/update/{id}")
    suspend fun updateExpense(@Path("id") id: Int, @Body body: ProductExpenseCreateDto): ProductExpenseDto

    @DELETE("product-expenses/delete/{id}")
    suspend fun deleteExpense(@Path("id") id: Int): JsonObject
}
