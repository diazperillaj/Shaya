package com.mobile.shaya.features.processes.data.dto

import com.mobile.shaya.core.catalog.FarmerOption
import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `ProcessResponse` (`api_v1/processes/schema.py`): un proceso de maquila */
@Serializable
data class ProcessDto(
    val id: Int,
    @SerialName("invoice_number") val invoiceNumber: String,
    @SerialName("process_date") val processDate: String,
    @SerialName("parchment_id") val parchmentId: Int,
    @SerialName("parchment_kg") val parchmentKg: Money,
    @SerialName("resultant_kg") val resultantKg: Money,
    @SerialName("yield_percentage") val yieldPercentage: Money,
    val subtotal: Money,
    val iva: Money,
    val total: Money,
    val observations: String? = null,
    val parchment: ProcessParchmentDto? = null,
    val details: List<ProcessDetailDto> = emptyList(),
)

@Serializable
data class ProcessParchmentDto(
    val id: Int,
    val variety: String? = null,
    val farmer: FarmerOption? = null,
)

@Serializable
data class ProcessProductDto(val id: Int, val name: String)

@Serializable
data class ProcessDetailDto(
    val id: Int,
    @SerialName("product_id") val productId: Int,
    val product: ProcessProductDto? = null,
    @SerialName("bag_quantity") val bagQuantity: Int,
    @SerialName("grams_per_bag") val gramsPerBag: Int,
    @SerialName("unit_value") val unitValue: Money,
    val iva: Money,
    val total: Money,
    val observations: String? = null,
)

/** `ProcessCreate` / `ProcessUpdate` */
@Serializable
data class ProcessWriteDto(
    @SerialName("invoice_number") val invoiceNumber: String,
    @SerialName("process_date") val processDate: String,
    @SerialName("parchment_id") val parchmentId: Int,
    @SerialName("parchment_kg") val parchmentKg: Money,
    val observations: String? = null,
    val details: List<ProcessDetailWriteDto>,
)

@Serializable
data class ProcessDetailWriteDto(
    @SerialName("product_id") val productId: Int,
    @SerialName("bag_quantity") val bagQuantity: Int,
    @SerialName("grams_per_bag") val gramsPerBag: Int,
    @SerialName("unit_value") val unitValue: Money,
    val observations: String? = null,
)

/** `GeneralExpenseCreate` enviado a `POST /process/{id}/expenses/create` */
@Serializable
data class ProcessExpenseCreateDto(
    @SerialName("expense_date") val expenseDate: String,
    val amount: Money,
    @SerialName("category_id") val categoryId: Int,
    @SerialName("payment_method_id") val paymentMethodId: Int? = null,
    val description: String,
)

/** `GET /process/{id}/costs`: desglose de costos y costo unitario por producto */
@Serializable
data class ProcessCostsDto(
    val parchment: ParchmentCostDto,
    val maquila: MaquilaCostDto,
    @SerialName("process_expenses") val processExpenses: List<ProcessExpenseDto> = emptyList(),
    @SerialName("process_expenses_total") val processExpensesTotal: Money,
    @SerialName("total_cost") val totalCost: Money,
    val products: List<ProductCostDto> = emptyList(),
)

@Serializable
data class ParchmentCostDto(val cost: Money, @SerialName("parchment_kg") val parchmentKg: Money)

@Serializable
data class MaquilaCostDto(val subtotal: Money, val iva: Money, val total: Money)

@Serializable
data class NamedRef(val id: Int, val name: String)

@Serializable
data class ProcessExpenseDto(
    val id: Int,
    @SerialName("expense_date") val expenseDate: String,
    val amount: Money,
    val category: NamedRef? = null,
    val description: String? = null,
)

@Serializable
data class ProductCostDto(
    @SerialName("product_id") val productId: Int,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("bag_quantity") val bagQuantity: Int,
    @SerialName("grams_per_bag") val gramsPerBag: Int,
    @SerialName("maquila_line_total") val maquilaLineTotal: Money,
    @SerialName("product_expenses_per_bag") val productExpensesPerBag: Money,
    @SerialName("unit_cost") val unitCost: Money? = null,
    @SerialName("total_cost") val totalCost: Money? = null,
)
