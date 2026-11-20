package com.mobile.shaya.features.fairs.data.dto

import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.catalog.NamedPerson
import com.mobile.shaya.core.model.BarChartDto
import com.mobile.shaya.core.model.PieChartDto
import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `FairResponse` (`api_v1/fairs/schema.py`): la feria con su inventario, ventas y gastos */
@Serializable
data class FairDto(
    val id: Int,
    val name: String,
    val location: String? = null,
    @SerialName("start_datetime") val startDatetime: String,
    @SerialName("end_datetime") val endDatetime: String? = null,
    /** open | closed */
    val status: String,
    val user: FairUserDto? = null,
    @SerialName("sale_id") val saleId: Int? = null,
    val observations: String? = null,
    val inventory: List<FairInventoryDto> = emptyList(),
    @SerialName("fair_sales") val fairSales: List<FairSaleDto> = emptyList(),
    val expenses: List<FairExpenseDto> = emptyList(),
) {
    val isOpen: Boolean get() = status == "open"
}

@Serializable
data class FairUserDto(val id: Int, val username: String, val person: NamedPerson)

@Serializable
data class FairProductRefDto(val id: Int, val name: String, val quantity: Int = 0)

@Serializable
data class FairLotDto(
    val id: Int,
    @SerialName("roasted_coffee_id") val roastedCoffeeId: Int,
    val product: FairProductRefDto? = null,
    @SerialName("remaining_quantity") val remainingQuantity: Int = 0,
)

/** Bolsas de un lote asignadas a la feria */
@Serializable
data class FairInventoryDto(
    val id: Int,
    @SerialName("detail_roasted_coffee_id") val detailRoastedCoffeeId: Int,
    @SerialName("detail_roasted_coffee") val lot: FairLotDto? = null,
    @SerialName("initial_quantity") val initialQuantity: Int,
    @SerialName("remaining_quantity") val remainingQuantity: Int,
    @SerialName("unit_value") val unitValue: Money,
) {
    val name: String get() = lot?.product?.name ?: "Café"
}

/** Producto propio de la feria (café preparado, galletas…) */
@Serializable
data class FairProductDto(
    val id: Int,
    val name: String,
    @SerialName("default_price") val defaultPrice: Money,
)

@Serializable
data class FairSaleDto(
    val id: Int,
    @SerialName("fair_inventory_id") val fairInventoryId: Int? = null,
    @SerialName("fair_inventory") val fairInventory: FairInventoryDto? = null,
    @SerialName("fair_product_id") val fairProductId: Int? = null,
    @SerialName("fair_product") val fairProduct: FairProductDto? = null,
    @SerialName("payment_method") val paymentMethod: NamedOption? = null,
    @SerialName("sale_datetime") val saleDatetime: String,
    val quantity: Int,
    @SerialName("unit_value") val unitValue: Money,
    val total: Money,
    val observations: String? = null,
) {
    val itemName: String get() = fairInventory?.name ?: fairProduct?.name ?: "Venta"
}

@Serializable
data class FairExpenseDto(
    val id: Int,
    /** food | supplies | transport | other */
    val category: String,
    val description: String,
    val amount: Money,
    @SerialName("expense_datetime") val expenseDatetime: String,
    val user: FairUserDto? = null,
)

// ─── Escritura ───────────────────────────────────────────────────────────────

@Serializable
data class FairWriteDto(
    val name: String,
    val location: String? = null,
    @SerialName("start_datetime") val startDatetime: String,
    val observations: String? = null,
)

@Serializable
data class FairInventoryWriteDto(
    @SerialName("detail_roasted_coffee_id") val detailRoastedCoffeeId: Int? = null,
    @SerialName("initial_quantity") val initialQuantity: Int,
    @SerialName("unit_value") val unitValue: Money,
)

/** Venta rápida: exactamente uno de `fair_inventory_id` o `fair_product_id` */
@Serializable
data class FairSaleCreateDto(
    @SerialName("fair_inventory_id") val fairInventoryId: Int? = null,
    @SerialName("fair_product_id") val fairProductId: Int? = null,
    @SerialName("payment_method_id") val paymentMethodId: Int,
    val quantity: Int,
    @SerialName("unit_value") val unitValue: Money,
    /** La hora real de la venta, aunque se envíe después */
    @SerialName("sale_datetime") val saleDatetime: String,
    val observations: String? = null,
)

@Serializable
data class FairExpenseCreateDto(
    val category: String,
    val description: String,
    val amount: Money,
    @SerialName("expense_datetime") val expenseDatetime: String,
)

@Serializable
data class FairProductWriteDto(val name: String, @SerialName("default_price") val defaultPrice: Money)

// ─── Informe ─────────────────────────────────────────────────────────────────

/** `FairReportResponse` */
@Serializable
data class FairReportDto(
    val fair: FairDto,
    val kpis: FairKpisDto,
    @SerialName("sales_by_product") val salesByProduct: BarChartDto,
    @SerialName("sales_timeline") val salesTimeline: BarChartDto,
    @SerialName("expenses_by_category") val expensesByCategory: PieChartDto,
    @SerialName("inventory_status") val inventoryStatus: List<InventoryStatusDto> = emptyList(),
)

@Serializable
data class FairKpisDto(
    @SerialName("total_sales") val totalSales: Money,
    @SerialName("total_transactions") val totalTransactions: Int,
    @SerialName("avg_sale_value") val avgSaleValue: Money,
    @SerialName("total_expenses") val totalExpenses: Money,
    @SerialName("net_profit") val netProfit: Money,
    @SerialName("margin_percentage") val marginPercentage: Money,
    @SerialName("total_bags_assigned") val totalBagsAssigned: Int,
    @SerialName("total_bags_sold") val totalBagsSold: Int,
    @SerialName("total_bags_remaining") val totalBagsRemaining: Int,
    @SerialName("inventory_utilization_percentage") val inventoryUtilization: Money,
    @SerialName("duration_hours") val durationHours: Double? = null,
)

@Serializable
data class InventoryStatusDto(
    @SerialName("product_name") val productName: String,
    @SerialName("initial_quantity") val initialQuantity: Int,
    @SerialName("sold_quantity") val soldQuantity: Int,
    @SerialName("remaining_quantity") val remainingQuantity: Int,
    @SerialName("utilization_percentage") val utilization: Money,
    val revenue: Money,
)
