package com.mobile.shaya.features.dashboard.data.dto

import com.mobile.shaya.core.model.BarChartDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `dashboard/schema.py` → `DashboardKPIs` */
@Serializable
data class DashboardKpisDto(
    @SerialName("sales_total_month") val salesTotalMonth: Double,
    @SerialName("sales_count_month") val salesCountMonth: Int,
    @SerialName("sales_total_all_time") val salesTotalAllTime: Double,
    @SerialName("sales_count_all_time") val salesCountAllTime: Int,
    @SerialName("expenses_total_month") val expensesTotalMonth: Double,
    @SerialName("expenses_count_month") val expensesCountMonth: Int,
    @SerialName("expenses_total_prev_month") val expensesTotalPrevMonth: Double,
    @SerialName("expenses_total_all_time") val expensesTotalAllTime: Double,
    @SerialName("net_month") val netMonth: Double,
    @SerialName("net_all_time") val netAllTime: Double,
    @SerialName("parchment_available_kg") val parchmentAvailableKg: Double,
    @SerialName("roasted_bags_available") val roastedBagsAvailable: Int,
    @SerialName("roasted_bags_total") val roastedBagsTotal: Int,
    @SerialName("coffee_price_raw") val coffeePriceRaw: String,
    @SerialName("coffee_price_value") val coffeePriceValue: Double? = null,
)

/** `dashboard/schema.py` → `DashboardCharts` */
@Serializable
data class DashboardChartsDto(
    @SerialName("sales_by_month") val salesByMonth: BarChartDto,
    @SerialName("top_products") val topProducts: BarChartDto,
    @SerialName("inventory_status") val inventoryStatus: BarChartDto,
    @SerialName("income_vs_expenses") val incomeVsExpenses: BarChartDto,
    @SerialName("expenses_by_category") val expensesByCategory: BarChartDto,
    @SerialName("sales_by_payment_method") val salesByPaymentMethod: BarChartDto,
)
