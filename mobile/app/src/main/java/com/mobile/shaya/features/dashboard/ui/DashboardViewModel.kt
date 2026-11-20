package com.mobile.shaya.features.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.features.dashboard.data.DashboardRepository
import com.mobile.shaya.features.dashboard.data.dto.DashboardChartsDto
import com.mobile.shaya.features.dashboard.data.dto.DashboardKpisDto
import kotlinx.coroutines.flow.StateFlow

/** ≈ `useDashboard`: indicadores y gráficas se piden en paralelo. */
class DashboardViewModel(repository: DashboardRepository) : ViewModel() {
    private val kpisLoader = Loader(viewModelScope, repository.kpis)
    private val chartsLoader = Loader(viewModelScope, repository.charts)

    val kpis: StateFlow<DataState<DashboardKpisDto>> = kpisLoader.state
    val charts: StateFlow<DataState<DashboardChartsDto>> = chartsLoader.state

    fun refresh() {
        kpisLoader.refresh()
        chartsLoader.refresh()
    }
}
