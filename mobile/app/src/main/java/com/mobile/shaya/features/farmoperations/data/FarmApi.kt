package com.mobile.shaya.features.farmoperations.data

import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborDto
import com.mobile.shaya.features.farmoperations.data.dto.EmployeeDto
import com.mobile.shaya.features.farmoperations.data.dto.FarmDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.PlotDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** `farm_operations/api/v1` (prefijo `/farm`, ≈ los `services` de `farm_operations` en la web) */
interface FarmApi {
    @GET("farm/farms/get")
    suspend fun farms(): List<FarmDto>

    @GET("farm/plots/get")
    suspend fun plots(@Query("farm_id") farmId: Int): List<PlotDto>

    @GET("farm/employees/get")
    suspend fun employees(@Query("farm_id") farmId: Int, @Query("active") active: Boolean = true): List<EmployeeDto>

    @GET("farm/harvests/get")
    suspend fun harvests(
        @Query("farm_id") farmId: Int? = null,
        @Query("plot_id") plotId: Int? = null,
        @Query("status") status: String? = null,
    ): List<HarvestDto>

    @GET("farm/harvests/get/{id}")
    suspend fun harvest(@Path("id") id: Int): HarvestDto

    @GET("farm/climate-records/get")
    suspend fun climate(@Query("farm_id") farmId: Int, @Query("date_from") dateFrom: String): List<ClimateRecordDto>

    @GET("farm/day-labors/get")
    suspend fun dayLabors(@Query("farm_id") farmId: Int, @Query("date_from") dateFrom: String): List<DayLaborDto>
}
