package com.mobile.shaya.features.products.data.dto

import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `api_v1/products/schema.py` */
@Serializable
data class ProductDto(
    val id: Int,
    val name: String,
    /** Gramos por presentación */
    val quantity: Int,
    /** parchment | processed | other */
    val type: String,
    val description: String? = null,
    @SerialName("generates_inventory") val generatesInventory: Boolean? = true,
)

@Serializable
data class ProductCreateDto(
    val name: String,
    val quantity: Int,
    val type: String,
    val description: String? = null,
    @SerialName("generates_inventory") val generatesInventory: Boolean = true,
)

/** `api_v1/product_expenses/schema.py`: costo fijo POR BOLSA del producto */
@Serializable
data class ProductExpenseDto(
    val id: Int,
    @SerialName("product_id") val productId: Int,
    /** packaging | label | supplies | other */
    val category: String,
    val amount: Money,
    val observations: String? = null,
)

@Serializable
data class ProductExpenseCreateDto(
    @SerialName("product_id") val productId: Int,
    val category: String,
    val amount: Money,
    val observations: String? = null,
)
