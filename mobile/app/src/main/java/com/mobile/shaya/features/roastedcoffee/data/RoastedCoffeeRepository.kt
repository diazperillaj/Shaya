package com.mobile.shaya.features.roastedcoffee.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.features.roastedcoffee.data.dto.DashboardDto

class RoastedCoffeeRepository(api: RoastedCoffeeApi, cache: ResponseCache) {
    /** Lotes con su origen y todo el histórico de entradas y salidas */
    val dashboard: CachedQuery<DashboardDto> =
        cache.query("maquilado/dashboard", DashboardDto.serializer()) { api.dashboard() }
}
