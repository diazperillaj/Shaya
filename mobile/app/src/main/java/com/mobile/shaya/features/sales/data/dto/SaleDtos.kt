package com.mobile.shaya.features.sales.data.dto

import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.catalog.NamedPerson
import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `api_v1/sales/schema.py` */
@Serializable
data class SaleDto(
    val id: Int,
    @SerialName("customer_id") val customerId: Int? = null,
    val customer: SaleCustomerDto? = null,
    @SerialName("user_id") val userId: Int,
    val user: SaleUserDto? = null,
    @SerialName("payment_method_id") val paymentMethodId: Int? = null,
    @SerialName("payment_method") val paymentMethod: NamedOption? = null,
    @SerialName("sale_date") val saleDate: String,
    /** in_progress | completed */
    val status: String,
    val observations: String? = null,
    val subtotal: Money,
    val iva: Money,
    val total: Money,
    val details: List<SaleDetailDto> = emptyList(),
)

@Serializable
data class SaleCustomerDto(val id: Int, val customerType: String? = null, val city: String? = null, val person: NamedPerson)

@Serializable
data class SaleUserDto(val id: Int, val username: String, val person: NamedPerson)

@Serializable
data class SaleProductDto(val id: Int, val name: String, val quantity: Int = 0)

@Serializable
data class SaleLotDetailDto(
    val id: Int,
    @SerialName("roasted_coffee_id") val roastedCoffeeId: Int,
    @SerialName("product_id") val productId: Int,
    val product: SaleProductDto? = null,
    @SerialName("remaining_quantity") val remainingQuantity: Int = 0,
)

@Serializable
data class SaleDetailDto(
    val id: Int,
    @SerialName("detail_roasted_coffee_id") val detailRoastedCoffeeId: Int,
    @SerialName("detail_roasted_coffee") val detailRoastedCoffee: SaleLotDetailDto? = null,
    val quantity: Int,
    @SerialName("unit_value") val unitValue: Money,
    @SerialName("iva_percentage") val ivaPercentage: Money,
    val subtotal: Money,
    val iva: Money,
    val total: Money,
) {
    val productName: String get() = detailRoastedCoffee?.product?.name ?: "Producto"
    val lotId: Int? get() = detailRoastedCoffee?.roastedCoffeeId
}

/** `SaleCreate` / `SaleUpdate` */
@Serializable
data class SaleWriteDto(
    @SerialName("customer_id") val customerId: Int? = null,
    @SerialName("user_id") val userId: Int? = null,
    @SerialName("payment_method_id") val paymentMethodId: Int,
    @SerialName("sale_date") val saleDate: String,
    val status: String,
    val observations: String? = null,
    val details: List<SaleDetailWriteDto>,
)

@Serializable
data class SaleDetailWriteDto(
    @SerialName("detail_roasted_coffee_id") val detailRoastedCoffeeId: Int,
    val quantity: Int,
    @SerialName("unit_value") val unitValue: Money,
    @SerialName("iva_percentage") val ivaPercentage: Money,
)
