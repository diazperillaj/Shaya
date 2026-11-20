package com.mobile.shaya.features.expenses.data

import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.features.expenses.data.dto.ExpenseDto
import com.mobile.shaya.features.expenses.data.dto.ExpenseUpdateDto
import com.mobile.shaya.features.expenses.data.dto.NameDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * `general_expenses`, `expense_categories` y `payment_methods` (≈
 * `services/expenses.api.ts`). Registrar un gasto va por la cola sin conexión.
 */
interface ExpensesApi {
    @GET("general-expenses/get")
    suspend fun list(): List<ExpenseDto>

    @PUT("general-expenses/update/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: ExpenseUpdateDto): ExpenseDto

    @DELETE("general-expenses/delete/{id}")
    suspend fun delete(@Path("id") id: Int): JsonObject

    @POST("expense-categories/create") suspend fun createCategory(@Body body: NameDto): NamedOption
    @PUT("expense-categories/update/{id}") suspend fun updateCategory(@Path("id") id: Int, @Body body: NameDto): NamedOption
    @DELETE("expense-categories/delete/{id}") suspend fun deleteCategory(@Path("id") id: Int): JsonObject

    @POST("payment-methods/create") suspend fun createPaymentMethod(@Body body: NameDto): NamedOption
    @PUT("payment-methods/update/{id}") suspend fun updatePaymentMethod(@Path("id") id: Int, @Body body: NameDto): NamedOption
    @DELETE("payment-methods/delete/{id}") suspend fun deletePaymentMethod(@Path("id") id: Int): JsonObject
}
