package com.mobile.shaya.features.roastedmovements.data.dto

import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `api_v1/roasted_movements/schema.py` */
@Serializable
data class MovementDto(
    val id: Int,
    @SerialName("movement_date") val movementDate: String,
    val observations: String? = null,
    @SerialName("created_by") val createdBy: Int? = null,
    val details: List<MovementDetailDto> = emptyList(),
)

@Serializable
data class MovementDetailDto(
    val id: Int,
    @SerialName("detail_roasted_coffee_id") val detailRoastedCoffeeId: Int,
    @SerialName("roasted_coffee_id") val roastedCoffeeId: Int,
    @SerialName("product_name") val productName: String,
    val quantity: Int,
    /** entry | exit */
    val direction: String = "exit",
    @SerialName("created_lot") val createdLot: Boolean = false,
)

@Serializable
data class MovementCreateDto(
    @SerialName("movement_date") val movementDate: String,
    val observations: String? = null,
    val details: List<MovementDetailCreateDto>,
)

/** Una línea: salida de un lote, entrada a un lote existente o producto nuevo */
@Serializable
data class MovementDetailCreateDto(
    @SerialName("detail_roasted_coffee_id") val detailRoastedCoffeeId: Int? = null,
    @SerialName("product_id") val productId: Int? = null,
    @SerialName("roasted_coffee_id") val roastedCoffeeId: Int? = null,
    val quantity: Int,
    @SerialName("grams_per_bag") val gramsPerBag: Int? = null,
    @SerialName("manual_unit_cost") val manualUnitCost: Money? = null,
    val direction: String,
)
