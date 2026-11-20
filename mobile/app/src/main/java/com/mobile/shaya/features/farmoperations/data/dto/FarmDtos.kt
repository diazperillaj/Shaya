package com.mobile.shaya.features.farmoperations.data.dto

import com.mobile.shaya.core.network.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Respuestas de `farm_operations/api/v1` (≈ `farm_operations/models/types.ts`).
 * Solo se declaran los campos que usa la app; el resto se ignora.
 */

@Serializable
data class FarmerRefDto(val id: Int, @SerialName("full_name") val fullName: String)

@Serializable
data class FarmDto(
    val id: Int,
    val farmer: FarmerRefDto,
    val name: String,
    val village: String,
    val municipality: String,
    val altitude: Money? = null,
    @SerialName("total_area") val totalArea: Money? = null,
    val active: Boolean = true,
    val observations: String? = null,
    @SerialName("active_plots") val activePlots: Int = 0,
)

@Serializable
data class ActiveCycleDto(
    val id: Int,
    @SerialName("cycle_number") val cycleNumber: Int,
    @SerialName("start_date") val startDate: String,
)

@Serializable
data class PlotDto(
    val id: Int,
    @SerialName("farm_id") val farmId: Int,
    @SerialName("farm_name") val farmName: String,
    val name: String,
    val area: Money? = null,
    val slope: Money? = null,
    @SerialName("soil_type") val soilType: String? = null,
    val location: String? = null,
    val variety: String,
    @SerialName("planting_date") val plantingDate: String? = null,
    @SerialName("seedling_count") val seedlingCount: Int? = null,
    @SerialName("shade_type") val shadeType: String? = null,
    val status: String,
    @SerialName("effective_age_years") val effectiveAgeYears: Money? = null,
    @SerialName("last_zoca_date") val lastZocaDate: String? = null,
    @SerialName("active_cycle") val activeCycle: ActiveCycleDto? = null,
    val observations: String? = null,
) {
    val isActive: Boolean get() = status == "active"
}

@Serializable
data class EmployeeDto(
    val id: Int,
    @SerialName("farm_id") val farmId: Int,
    @SerialName("full_name") val fullName: String,
    val document: String? = null,
    val phone: String? = null,
    val active: Boolean = true,
)

@Serializable
data class HarvestWorkDto(
    val id: Int,
    @SerialName("employee_id") val employeeId: Int,
    @SerialName("employee_name") val employeeName: String,
    @SerialName("work_date") val workDate: String,
    @SerialName("payment_type") val paymentType: String,
    @SerialName("kg_collected") val kgCollected: Money? = null,
    @SerialName("total_value") val totalValue: Money,
    val paid: Boolean = false,
)

/** Pasada de cosecha; `works` solo viene en el detalle (`/harvests/get/{id}`) */
@Serializable
data class HarvestDto(
    val id: Int,
    @SerialName("crop_cycle_id") val cropCycleId: Int,
    @SerialName("cycle_number") val cycleNumber: Int,
    @SerialName("plot_id") val plotId: Int,
    @SerialName("plot_name") val plotName: String,
    @SerialName("farm_id") val farmId: Int,
    @SerialName("pass_number") val passNumber: Int,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String? = null,
    val status: String,
    @SerialName("rate_per_kg") val ratePerKg: Money? = null,
    @SerialName("rate_per_day") val ratePerDay: Money? = null,
    @SerialName("total_cherry_kg") val totalCherryKg: Money? = null,
    @SerialName("works_count") val worksCount: Int = 0,
    @SerialName("kg_registered") val kgRegistered: Money,
    @SerialName("value_total") val valueTotal: Money,
    @SerialName("value_pending") val valuePending: Money,
    val observations: String? = null,
    val works: List<HarvestWorkDto> = emptyList(),
) {
    val isOpen: Boolean get() = status == "open"
}

@Serializable
data class ClimateRecordDto(
    val id: Int,
    @SerialName("farm_id") val farmId: Int,
    @SerialName("plot_name") val plotName: String? = null,
    @SerialName("record_date") val recordDate: String,
    @SerialName("rainfall_mm") val rainfallMm: Money? = null,
    @SerialName("temp_min_c") val tempMinC: Money? = null,
    @SerialName("temp_max_c") val tempMaxC: Money? = null,
    val observations: String? = null,
)

@Serializable
data class DayLaborDto(
    val id: Int,
    @SerialName("employee_id") val employeeId: Int,
    @SerialName("employee_name") val employeeName: String,
    @SerialName("farm_id") val farmId: Int,
    @SerialName("labor_date") val laborDate: String,
    @SerialName("activity_type") val activityType: String,
    @SerialName("other_detail") val otherDetail: String? = null,
    @SerialName("plot_name") val plotName: String? = null,
    @SerialName("daily_value") val dailyValue: Money,
    val paid: Boolean = false,
    val observations: String? = null,
)

// ─── Escrituras que se encolan sin conexión ─────────────────────────────────

/** `HarvestWorkFields`: sin tarifa ni jornal usa los de la cosecha */
@Serializable
data class HarvestWorkCreateDto(
    @SerialName("employee_id") val employeeId: Int,
    @SerialName("work_date") val workDate: String,
    @SerialName("payment_type") val paymentType: String,
    @SerialName("kg_collected") val kgCollected: Money? = null,
    @SerialName("rate_per_kg") val ratePerKg: Money? = null,
    @SerialName("day_value") val dayValue: Money? = null,
)

/** `ClimateRecordCreate`: sin lote aplica a toda la finca */
@Serializable
data class ClimateRecordCreateDto(
    @SerialName("farm_id") val farmId: Int,
    @SerialName("plot_id") val plotId: Int? = null,
    @SerialName("record_date") val recordDate: String,
    @SerialName("rainfall_mm") val rainfallMm: Money? = null,
    @SerialName("temp_min_c") val tempMinC: Money? = null,
    @SerialName("temp_max_c") val tempMaxC: Money? = null,
    val observations: String? = null,
)

/** `DayLaborFields`: la finca sale del empleado */
@Serializable
data class DayLaborCreateDto(
    @SerialName("employee_id") val employeeId: Int,
    @SerialName("labor_date") val laborDate: String,
    @SerialName("activity_type") val activityType: String,
    @SerialName("other_detail") val otherDetail: String? = null,
    @SerialName("plot_id") val plotId: Int? = null,
    @SerialName("daily_value") val dailyValue: Money,
    val observations: String? = null,
)
