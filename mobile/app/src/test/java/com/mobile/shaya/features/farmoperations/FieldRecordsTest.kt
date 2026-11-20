package com.mobile.shaya.features.farmoperations

import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.network.ShayaJson
import com.mobile.shaya.core.sync.OutboxState
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestWorkCreateDto
import com.mobile.shaya.features.farmoperations.domain.WeightUnit
import com.mobile.shaya.features.farmoperations.domain.WorkInput
import com.mobile.shaya.features.farmoperations.domain.buildWork
import com.mobile.shaya.features.farmoperations.domain.estimateWorkValue
import com.mobile.shaya.features.farmoperations.domain.queuedFarmEntries
import com.mobile.shaya.features.farmoperations.domain.queuedTotals
import com.mobile.shaya.features.farmoperations.domain.queuedWorks
import com.mobile.shaya.features.farmoperations.domain.toKg
import com.mobile.shaya.features.farmoperations.domain.validateClimate
import com.mobile.shaya.features.farmoperations.domain.validateDayLabor
import com.mobile.shaya.features.farmoperations.domain.validateWork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class FieldRecordsTest {

    private val today = "2026-11-20"

    private fun harvest(status: String = "open", ratePerKg: String? = "1010", ratePerDay: String? = "70000") = HarvestDto(
        id = 20, cropCycleId = 5, cycleNumber = 5, plotId = 3, plotName = "El Plan", farmId = 4, passNumber = 2,
        startDate = "2026-10-02", status = status,
        ratePerKg = ratePerKg?.let(::BigDecimal), ratePerDay = ratePerDay?.let(::BigDecimal),
        kgRegistered = BigDecimal("692.6"), valueTotal = BigDecimal("698328"), valuePending = BigDecimal("469152"),
    )

    private fun work(kg: String = "4", unit: WeightUnit = WeightUnit.ARROBA, type: String = "per_kg", rate: String = "", day: String = "") =
        WorkInput(employeeId = 7, workDate = today, paymentType = type, kg = kg, unit = unit, ratePerKg = rate, dayValue = day)

    private fun assertMoney(expected: String, actual: BigDecimal?) =
        assertEquals("esperado $expected, llegó $actual", 0, BigDecimal(expected).compareTo(actual))

    @Test
    fun `las arrobas se convierten a kg`() {
        assertMoney("50", toKg("4", WeightUnit.ARROBA))
        assertMoney("12.5", toKg("12.5", WeightUnit.KG))
        assertNull(toKg(" ", WeightUnit.KG))
    }

    @Test
    fun `valor a pagar usa la tarifa de la cosecha o la propia`() {
        assertMoney("50500", estimateWorkValue(work(), harvest())) // 50 kg × $1.010
        assertMoney("60000", estimateWorkValue(work(rate = "1200"), harvest()))
        assertMoney("70000", estimateWorkValue(work(type = "per_day", kg = ""), harvest()))
        assertMoney("80000", estimateWorkValue(work(type = "per_day", day = "80000"), harvest()))
    }

    @Test
    fun `recoleccion valida con lo que exige el backend`() {
        assertNull(validateWork(work(), harvest(), today))
        assertEquals("La cosecha está cerrada", validateWork(work(), harvest(status = "closed"), today))
        assertEquals("Elige el recolector", validateWork(work().copy(employeeId = null), harvest(), today))
        assertEquals("La fecha no puede ser futura", validateWork(work().copy(workDate = "2026-11-21"), harvest(), today))
        assertEquals(
            "La fecha es anterior al inicio de la cosecha",
            validateWork(work().copy(workDate = "2026-10-01"), harvest(), today),
        )
        assertEquals("Indica cuánto recogió", validateWork(work(kg = ""), harvest(), today))
        assertEquals("Indica la tarifa por kg", validateWork(work(), harvest(ratePerKg = null), today))
        assertEquals(
            "Indica el valor del jornal",
            validateWork(work(type = "per_day", kg = ""), harvest(ratePerDay = null), today),
        )
    }

    @Test
    fun `al peso envia la tarifa y no el jornal`() {
        val body = buildWork(work(rate = "1200", day = "90000"))

        assertMoney("50", body.kgCollected)
        assertMoney("1200", body.ratePerKg)
        assertNull(body.dayValue)
    }

    @Test
    fun `clima pide un dato y temperaturas coherentes`() {
        val base = ClimateRecordCreateDto(farmId = 4, recordDate = today)

        assertEquals("Registra la lluvia, la temperatura o una observación", validateClimate(base, today))
        assertNull(validateClimate(base.copy(observations = "Granizada"), today))
        assertEquals(
            "La mínima no puede ser mayor que la máxima",
            validateClimate(base.copy(tempMinC = BigDecimal(20), tempMaxC = BigDecimal(15)), today),
        )
        assertEquals("Temperatura fuera de rango (−10 a 50 °C)", validateClimate(base.copy(tempMaxC = BigDecimal(51)), today))
        // Las heladas son válidas
        assertNull(validateClimate(base.copy(tempMinC = BigDecimal(-2)), today))
    }

    @Test
    fun `jornal de actividad otra pide el detalle`() {
        val body = DayLaborCreateDto(employeeId = 7, laborDate = today, activityType = "other", dailyValue = BigDecimal(70000))

        assertEquals("Indica cuál actividad", validateDayLabor(7, body, today))
        assertNull(validateDayLabor(7, body.copy(otherDetail = "Arreglo de camino"), today))
        assertEquals("Elige el trabajador", validateDayLabor(null, body, today))
        assertEquals("El jornal debe ser mayor que cero", validateDayLabor(7, body.copy(activityType = "pruning", dailyValue = BigDecimal.ZERO), today))
    }

    // ─── Cola ────────────────────────────────────────────────────────────────

    private var seq = 0

    private fun entry(path: String, body: String, state: String = OutboxState.PENDING) = OutboxEntry(
        "e${++seq}", 1, FarmRepository.FEATURE, "x", "POST", path, body, state, createdAt = 0, updatedAt = 0,
    )

    private fun workEntry(harvestId: Int, kg: String, state: String = OutboxState.PENDING) = entry(
        FarmRepository.workPath(harvestId),
        ShayaJson.encodeToString(HarvestWorkCreateDto.serializer(), HarvestWorkCreateDto(7, today, "per_kg", BigDecimal(kg))),
        state,
    )

    @Test
    fun `totales de la cosecha suman la recoleccion en cola`() {
        val entries = listOf(workEntry(20, "50"), workEntry(20, "10"), workEntry(20, "99", OutboxState.FAILED), workEntry(21, "5"))

        val totals = queuedTotals(queuedWorks(20, entries, ShayaJson), harvest())

        assertEquals(2, totals.count)
        assertMoney("60", totals.kg)
        assertMoney("60600", totals.value)
    }

    @Test
    fun `pendientes de la finca por finca del clima o empleado del jornal`() {
        val climateHere = entry(
            FarmRepository.CLIMATE_PATH,
            ShayaJson.encodeToString(ClimateRecordCreateDto.serializer(), ClimateRecordCreateDto(farmId = 4, recordDate = today, rainfallMm = BigDecimal.ONE)),
        )
        val climateOther = entry(
            FarmRepository.CLIMATE_PATH,
            ShayaJson.encodeToString(ClimateRecordCreateDto.serializer(), ClimateRecordCreateDto(farmId = 5, recordDate = today, rainfallMm = BigDecimal.ONE)),
        )
        val laborHere = entry(
            FarmRepository.DAY_LABOR_PATH,
            ShayaJson.encodeToString(DayLaborCreateDto.serializer(), DayLaborCreateDto(7, today, "pruning", dailyValue = BigDecimal(70000))),
        )

        val mine = queuedFarmEntries(4, setOf(7), listOf(climateHere, climateOther, laborHere, workEntry(20, "1")), ShayaJson)

        assertEquals(listOf(climateHere.id, laborHere.id), mine.map { it.id })
    }
}
