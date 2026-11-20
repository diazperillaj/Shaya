package com.mobile.shaya.features.inventory.data.dto

import com.mobile.shaya.core.catalog.FarmerOption
import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class InventoryInfoDto(val observations: String? = null)

/** `ParchmentResponse` (`api_v1/inventory/schema.py`): un lote de café pergamino comprado */
@Serializable
data class ParchmentDto(
    val id: Int,
    val inventory: InventoryInfoDto? = null,
    val farmer: FarmerOption,
    val variety: String? = null,
    val altitude: Money? = null,
    val humidity: Money? = null,
    /** Valor total del lote (regla de 3 sobre la carga de 125 kg) */
    @SerialName("purchase_price") val purchasePrice: Money,
    /** Precio de la carga de 125 kg */
    @SerialName("full_price") val fullPrice: Money,
    @SerialName("initial_quantity") val initialQuantity: Money,
    @SerialName("remaining_quantity") val remainingQuantity: Money,
    @SerialName("purchase_date") val purchaseDate: String,
    @SerialName("origin_batch") val originBatch: String? = null,
    /** Secado del módulo de cultivo que lo produjo; null = café comprado */
    @SerialName("drying_id") val dryingId: Int? = null,
)

/** `ParchmentCreate`: registrar la compra a un caficultor */
@Serializable
data class ParchmentCreateDto(
    @SerialName("farmer_id") val farmerId: Int,
    @SerialName("product_id") val productId: Int,
    val variety: String? = null,
    val altitude: Money? = null,
    val humidity: Money? = null,
    @SerialName("full_price") val fullPrice: Money,
    @SerialName("initial_quantity") val initialQuantity: Money,
    @SerialName("purchase_date") val purchaseDate: String,
    @SerialName("origin_batch") val originBatch: String? = null,
    val observations: String? = null,
)

/** `ParchmentUpdate`: datos descriptivos y saldo (solo administrador) */
@Serializable
data class ParchmentUpdateDto(
    @SerialName("farmer_id") val farmerId: Int,
    val variety: String? = null,
    val altitude: Money? = null,
    val humidity: Money? = null,
    @SerialName("full_price") val fullPrice: Money,
    @SerialName("remaining_quantity") val remainingQuantity: Money,
    @SerialName("purchase_date") val purchaseDate: String,
    val observations: String? = null,
)
