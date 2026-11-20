package com.mobile.shaya.features.processes.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** IVA de la maquila, el mismo `IVA_RATE` del backend */
val IVA_RATE = BigDecimal("0.052")

/** Línea del formulario de proceso (texto, como los inputs) */
data class ProcessLineDraft(
    val productId: Int? = null,
    val bagQuantity: String = "",
    val gramsPerBag: String = "",
    val unitValue: String = "",
    val observations: String = "",
) {
    val bags: Int get() = bagQuantity.toIntOrNull() ?: 0
    val grams: Int get() = gramsPerBag.toIntOrNull() ?: 0
    val value: BigDecimal get() = unitValue.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val kg: BigDecimal get() = BigDecimal(bags * grams).divide(BigDecimal(1000), 3, RoundingMode.HALF_UP)
    val subtotal: BigDecimal get() = value * BigDecimal(bags)
}

/** Vista previa del formulario: lo mismo que calcula la web antes de guardar */
data class ProcessPreview(
    val resultantKg: BigDecimal,
    val yieldPercentage: BigDecimal,
    val subtotal: BigDecimal,
    val iva: BigDecimal,
    val total: BigDecimal,
)

fun preview(parchmentKg: BigDecimal, lines: List<ProcessLineDraft>): ProcessPreview {
    val resultant = lines.fold(BigDecimal.ZERO) { acc, l -> acc + l.kg }
    val subtotal = lines.fold(BigDecimal.ZERO) { acc, l -> acc + l.subtotal }
    val iva = subtotal * IVA_RATE
    val yieldPct = if (parchmentKg.signum() > 0) resultant.multiply(BigDecimal(100)).divide(parchmentKg, 3, RoundingMode.HALF_UP) else BigDecimal.ZERO
    return ProcessPreview(resultant, yieldPct, subtotal, iva, subtotal + iva)
}

/** Valida como el backend (`ProcessCreate`): factura, fecha, pergamino y al menos una línea completa */
fun validateProcess(
    invoice: String,
    date: String,
    parchmentId: Int?,
    parchmentKg: BigDecimal?,
    available: BigDecimal?,
    lines: List<ProcessLineDraft>,
): String? = when {
    invoice.isBlank() -> "El número de factura es obligatorio"
    date.isBlank() -> "La fecha es obligatoria"
    parchmentId == null -> "Selecciona el lote de pergamino"
    parchmentKg == null || parchmentKg.signum() <= 0 -> "Los kg de pergamino deben ser mayores a 0"
    available != null && parchmentKg > available -> "El lote solo tiene ${available.stripTrailingZeros().toPlainString()} kg disponibles"
    lines.isEmpty() -> "Agrega al menos un producto"
    lines.any { it.productId == null } -> "Selecciona el producto en cada línea"
    lines.any { it.bags <= 0 } -> "Las bolsas deben ser mayores a 0"
    lines.any { it.value.signum() <= 0 } -> "El valor unitario debe ser mayor a 0"
    else -> null
}
