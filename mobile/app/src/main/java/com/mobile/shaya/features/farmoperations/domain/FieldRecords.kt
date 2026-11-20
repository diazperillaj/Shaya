package com.mobile.shaya.features.farmoperations.domain

import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.sync.OutboxState
import com.mobile.shaya.features.farmoperations.data.FarmRepository
import com.mobile.shaya.features.farmoperations.data.dto.ClimateRecordCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.DayLaborCreateDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestDto
import com.mobile.shaya.features.farmoperations.data.dto.HarvestWorkCreateDto
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.RoundingMode

/*
 * Reglas de los registros de campo (≈ `harvests/workForm.ts`, `ClimateFormDialog`
 * y `DayLaborFormDialog`). Se validan en el celular porque se guardan sin
 * conexión: si el servidor los rechaza después, el usuario ya no está mirando.
 */

/** La recolección se pesa en kg o en arrobas; la API solo recibe kg */
enum class WeightUnit(val label: String, val kg: BigDecimal) {
    KG("kg", BigDecimal.ONE),
    ARROBA("@", BigDecimal("12.5")),
}

fun toKg(text: String, unit: WeightUnit): BigDecimal? =
    text.trim().toBigDecimalOrNull()?.multiply(unit.kg)?.setScale(3, RoundingMode.HALF_UP)?.stripTrailingZeros()

data class WorkInput(
    val employeeId: Int?,
    val workDate: String,
    val paymentType: String,
    val kg: String,
    val unit: WeightUnit,
    val ratePerKg: String,
    val dayValue: String,
) {
    val perKg: Boolean get() = paymentType == "per_kg"
}

/** Valor a pagar que calculará el servidor, para verlo antes de guardar */
fun estimateWorkValue(input: WorkInput, harvest: HarvestDto): BigDecimal? =
    if (input.perKg) {
        val kg = toKg(input.kg, input.unit)
        val rate = input.ratePerKg.toBigDecimalOrNull() ?: harvest.ratePerKg
        if (kg != null && rate != null) (kg * rate).setScale(0, RoundingMode.HALF_UP) else null
    } else {
        input.dayValue.toBigDecimalOrNull() ?: harvest.ratePerDay
    }

/** Primer problema del formulario, o null si está completo */
fun validateWork(input: WorkInput, harvest: HarvestDto, today: String): String? {
    val kg = toKg(input.kg, input.unit)
    return when {
        !harvest.isOpen -> "La cosecha está cerrada"
        input.employeeId == null -> "Elige el recolector"
        input.workDate.isBlank() -> "Indica la fecha"
        input.workDate > today -> "La fecha no puede ser futura"
        input.workDate < harvest.startDate -> "La fecha es anterior al inicio de la cosecha"
        input.perKg && kg == null -> "Indica cuánto recogió"
        kg != null && kg <= BigDecimal.ZERO -> "Los kg deben ser mayores que cero"
        input.perKg && input.ratePerKg.isBlank() && harvest.ratePerKg == null -> "Indica la tarifa por kg"
        !input.perKg && input.dayValue.isBlank() && harvest.ratePerDay == null -> "Indica el valor del jornal"
        else -> null
    }
}

fun buildWork(input: WorkInput): HarvestWorkCreateDto = HarvestWorkCreateDto(
    employeeId = input.employeeId!!,
    workDate = input.workDate,
    paymentType = input.paymentType,
    kgCollected = toKg(input.kg, input.unit),
    ratePerKg = if (input.perKg) input.ratePerKg.toBigDecimalOrNull() else null,
    dayValue = if (input.perKg) null else input.dayValue.toBigDecimalOrNull(),
)

fun validateClimate(body: ClimateRecordCreateDto, today: String): String? {
    val (min, max) = body.tempMinC to body.tempMaxC
    return when {
        body.recordDate.isBlank() -> "Indica la fecha"
        body.recordDate > today -> "La fecha no puede ser futura"
        body.rainfallMm == null && min == null && max == null && body.observations.isNullOrBlank() ->
            "Registra la lluvia, la temperatura o una observación"
        body.rainfallMm != null && body.rainfallMm < BigDecimal.ZERO -> "La lluvia no puede ser negativa"
        listOfNotNull(min, max).any { it < BigDecimal(-10) || it > BigDecimal(50) } -> "Temperatura fuera de rango (−10 a 50 °C)"
        min != null && max != null && min > max -> "La mínima no puede ser mayor que la máxima"
        else -> null
    }
}

fun validateDayLabor(employeeId: Int?, body: DayLaborCreateDto?, today: String): String? = when {
    employeeId == null -> "Elige el trabajador"
    body == null -> "Indica el valor del jornal"
    body.laborDate.isBlank() -> "Indica la fecha"
    body.laborDate > today -> "La fecha no puede ser futura"
    body.dailyValue <= BigDecimal.ZERO -> "El jornal debe ser mayor que cero"
    body.activityType == "other" && body.otherDetail.isNullOrBlank() -> "Indica cuál actividad"
    else -> null
}

// ─── Lo que está en la cola ─────────────────────────────────────────────────

/** Registros en cola (sin enviar ni rechazar) de una ruta, ya decodificados */
private fun <T> queued(entries: List<OutboxEntry>, path: String, serializer: KSerializer<T>, json: Json): List<T> =
    entries.filter { it.path == path && it.state != OutboxState.DONE && it.state != OutboxState.FAILED }
        .mapNotNull { runCatching { json.decodeFromString(serializer, it.body.orEmpty()) }.getOrNull() }

fun queuedWorks(harvestId: Int, entries: List<OutboxEntry>, json: Json) =
    queued(entries, FarmRepository.workPath(harvestId), HarvestWorkCreateDto.serializer(), json)

/** Pendientes de la finca: el clima trae la finca; el jornal, el empleado (que es de una sola finca) */
fun queuedFarmEntries(farmId: Int, employeeIds: Set<Int>, entries: List<OutboxEntry>, json: Json): List<OutboxEntry> =
    entries.filter { e ->
        val body = e.body.orEmpty()
        when (e.path) {
            FarmRepository.CLIMATE_PATH ->
                runCatching { json.decodeFromString(ClimateRecordCreateDto.serializer(), body).farmId == farmId }.getOrDefault(false)
            FarmRepository.DAY_LABOR_PATH ->
                runCatching { json.decodeFromString(DayLaborCreateDto.serializer(), body).employeeId in employeeIds }.getOrDefault(false)
            else -> false
        }
    }

/** kg y valor que suman las recolecciones en cola (el valor, con las tarifas de la cosecha) */
data class QueuedWorkTotals(val count: Int, val kg: BigDecimal, val value: BigDecimal)

fun queuedTotals(works: List<HarvestWorkCreateDto>, harvest: HarvestDto): QueuedWorkTotals = QueuedWorkTotals(
    count = works.size,
    kg = works.fold(BigDecimal.ZERO) { acc, w -> acc + (w.kgCollected ?: BigDecimal.ZERO) },
    value = works.fold(BigDecimal.ZERO) { acc, w ->
        acc + if (w.paymentType == "per_kg") {
            (w.kgCollected ?: BigDecimal.ZERO) * (w.ratePerKg ?: harvest.ratePerKg ?: BigDecimal.ZERO)
        } else {
            w.dayValue ?: harvest.ratePerDay ?: BigDecimal.ZERO
        }
    },
)
