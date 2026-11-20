package com.mobile.shaya.features.roastedcoffee.data

import com.mobile.shaya.features.roastedcoffee.data.dto.DashboardDto
import retrofit2.http.GET

/** `api_v1/roasted_coffee/router.py` (prefijo `/maquilado`) */
interface RoastedCoffeeApi {
    @GET("maquilado/dashboard")
    suspend fun dashboard(): DashboardDto
}
