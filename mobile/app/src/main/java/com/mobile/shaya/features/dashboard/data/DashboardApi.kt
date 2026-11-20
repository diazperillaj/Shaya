package com.mobile.shaya.features.dashboard.data

import com.mobile.shaya.features.dashboard.data.dto.DashboardChartsDto
import com.mobile.shaya.features.dashboard.data.dto.DashboardKpisDto
import retrofit2.http.GET

/** `api_v1/dashboard/router.py` (≈ `dashboard.api.ts`) */
interface DashboardApi {
    @GET("dashboard/kpis")
    suspend fun kpis(): DashboardKpisDto

    @GET("dashboard/charts")
    suspend fun charts(): DashboardChartsDto
}
