package com.mobile.shaya.features.farmoperations.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborDto
import com.mobile.shaya.features.farmoperations.data.dto.EmployeeDto
import com.mobile.shaya.features.farmoperations.data.dto.FarmDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestWorkCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.PlotDto
import kotlinx.serialization.builtins.ListSerializer

/**
 * Cultivo en el celular: consulta de fincas, lotes y cosechas, y los registros
 * de campo (recolección, clima y jornales), que se encolan para funcionar sin
 * señal. Crear fincas, lotes, ciclos o cosechas sigue en la web.
 */
class FarmRepository(
    private val api: FarmApi,
    private val cache: ResponseCache,
    private val outbox: OutboxRepository,
) {
    val farms: CachedQuery<List<FarmDto>> =
        cache.query("farm/farms", ListSerializer(FarmDto.serializer())) { api.farms() }

    fun plots(farmId: Int): CachedQuery<List<PlotDto>> =
        cache.query("farm/$farmId/plots", ListSerializer(PlotDto.serializer())) {
            api.plots(farmId).sortedWith(compareByDescending<PlotDto> { it.isActive }.thenBy { it.name })
        }

    /** Empleados activos: los que pueden recibir recolección o jornales */
    fun employees(farmId: Int): CachedQuery<List<EmployeeDto>> =
        cache.query("farm/$farmId/employees", ListSerializer(EmployeeDto.serializer())) {
            api.employees(farmId).sortedBy { it.fullName }
        }

    /** Cosechas abiertas de la finca: lo que se trabaja en el campo */
    fun openHarvests(farmId: Int): CachedQuery<List<HarvestDto>> =
        cache.query("farm/$farmId/harvests/open", ListSerializer(HarvestDto.serializer())) {
            api.harvests(farmId = farmId, status = "open")
        }

    fun plotHarvests(plotId: Int): CachedQuery<List<HarvestDto>> =
        cache.query("farm/plots/$plotId/harvests", ListSerializer(HarvestDto.serializer())) {
            api.harvests(plotId = plotId)
        }

    fun harvest(id: Int): CachedQuery<HarvestDto> =
        cache.query("farm/harvests/$id", HarvestDto.serializer()) { api.harvest(id) }

    /** Últimos [HISTORY_DAYS] días: la web pagina todo el histórico, el celular solo lo reciente */
    fun climate(farmId: Int): CachedQuery<List<ClimateRecordDto>> =
        cache.query("farm/$farmId/climate", ListSerializer(ClimateRecordDto.serializer())) {
            api.climate(farmId, Format.daysAgoIso(HISTORY_DAYS))
        }

    fun dayLabors(farmId: Int): CachedQuery<List<DayLaborDto>> =
        cache.query("farm/$farmId/day-labors", ListSerializer(DayLaborDto.serializer())) {
            api.dayLabors(farmId, Format.daysAgoIso(HISTORY_DAYS))
        }

    // ─── Sin conexión ───────────────────────────────────────────────────────

    suspend fun queueWork(harvestId: Int, body: HarvestWorkCreateDto, label: String) =
        outbox.enqueue(FEATURE, label, "POST", workPath(harvestId), body, HarvestWorkCreateDto.serializer())

    suspend fun queueClimate(body: ClimateRecordCreateDto, label: String) =
        outbox.enqueue(FEATURE, label, "POST", CLIMATE_PATH, body, ClimateRecordCreateDto.serializer())

    suspend fun queueDayLabor(body: DayLaborCreateDto, label: String) =
        outbox.enqueue(FEATURE, label, "POST", DAY_LABOR_PATH, body, DayLaborCreateDto.serializer())

    companion object {
        const val FEATURE = "farm"
        const val HISTORY_DAYS = 60L
        const val CLIMATE_PATH = "farm/climate-records/create"
        const val DAY_LABOR_PATH = "farm/day-labors/create"
        fun workPath(harvestId: Int) = "farm/harvests/$harvestId/works/create"
    }
}
