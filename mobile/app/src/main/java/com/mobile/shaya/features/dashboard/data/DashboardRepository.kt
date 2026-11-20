package com.mobile.shaya.features.dashboard.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.features.dashboard.data.dto.DashboardChartsDto
import com.mobile.shaya.features.dashboard.data.dto.DashboardKpisDto

/** Solo lectura: sin conexión se muestra la última copia guardada del tablero. */
class DashboardRepository(api: DashboardApi, cache: ResponseCache) {
    val kpis: CachedQuery<DashboardKpisDto> =
        cache.query("dashboard/kpis", DashboardKpisDto.serializer()) { api.kpis() }

    val charts: CachedQuery<DashboardChartsDto> =
        cache.query("dashboard/charts", DashboardChartsDto.serializer()) { api.charts() }
}
