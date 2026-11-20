package com.mobile.shaya.features.roastedcoffee.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `RoastedInventoryDashboardResponse` (`api_v1/roasted_coffee/schema.py`) */
@Serializable
data class DashboardDto(
    val lots: List<LotDto> = emptyList(),
    val events: List<EventDto> = emptyList(),
)

@Serializable
data class LotDto(
    val id: Int,
    @SerialName("process_id") val processId: Int,
    @SerialName("invoice_number") val invoiceNumber: String,
    @SerialName("process_date") val processDate: String,
    val variety: String? = null,
    @SerialName("farmer_name") val farmerName: String? = null,
    @SerialName("farm_name") val farmName: String? = null,
    val altitude: Double? = null,
    @SerialName("yield_percentage") val yieldPercentage: Double? = null,
    val observations: String? = null,
    val products: List<LotProductDto> = emptyList(),
)

@Serializable
data class LotProductDto(
    @SerialName("detail_id") val detailId: Int,
    @SerialName("product_id") val productId: Int,
    val name: String,
    @SerialName("total_in") val totalIn: Int,
    @SerialName("total_out") val totalOut: Int,
    @SerialName("remaining_quantity") val remainingQuantity: Int,
    @SerialName("unit_cost") val unitCost: Double? = null,
)

/** Entrada (+) o salida (−) de bolsas de un lote */
@Serializable
data class EventDto(
    @SerialName("event_date") val eventDate: String,
    @SerialName("lot_id") val lotId: Int,
    @SerialName("detail_id") val detailId: Int,
    @SerialName("product_id") val productId: Int,
    @SerialName("product_name") val productName: String,
    /** process | sale | fair | movement | adjustment */
    val kind: String,
    val quantity: Int,
    val reference: String,
    val note: String? = null,
)
