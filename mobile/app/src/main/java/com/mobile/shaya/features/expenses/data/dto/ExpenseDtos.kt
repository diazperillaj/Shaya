package com.mobile.shaya.features.expenses.data.dto

import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProcessRefDto(val id: Int, @SerialName("invoice_number") val invoiceNumber: String)

/** `GeneralExpenseResponse` (`api_v1/general_expenses/schema.py`) */
@Serializable
data class ExpenseDto(
    val id: Int,
    @SerialName("expense_date") val expenseDate: String,
    val amount: Money,
    @SerialName("category_id") val categoryId: Int,
    val category: NamedOption? = null,
    @SerialName("payment_method_id") val paymentMethodId: Int? = null,
    @SerialName("payment_method") val paymentMethod: NamedOption? = null,
    @SerialName("process_id") val processId: Int? = null,
    val process: ProcessRefDto? = null,
    val description: String,
)

/** `GeneralExpenseCreate` */
@Serializable
data class ExpenseCreateDto(
    @SerialName("expense_date") val expenseDate: String,
    val amount: Money,
    @SerialName("category_id") val categoryId: Int,
    @SerialName("payment_method_id") val paymentMethodId: Int? = null,
    val description: String,
)

/** `GeneralExpenseUpdate`: sin método de pago se envía `clear_payment_method` */
@Serializable
data class ExpenseUpdateDto(
    @SerialName("expense_date") val expenseDate: String,
    val amount: Money,
    @SerialName("category_id") val categoryId: Int,
    @SerialName("payment_method_id") val paymentMethodId: Int? = null,
    val description: String,
    @SerialName("clear_payment_method") val clearPaymentMethod: Boolean = false,
)

/** Categorías de gasto y métodos de pago: solo nombre */
@Serializable
data class NameDto(val name: String)
