package com.mobile.shaya.features.sales.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Estados de una venta (`SaleStatusEnum` del backend) */
object SaleStatus {
    const val IN_PROGRESS = "in_progress"
    const val COMPLETED = "completed"
    fun label(status: String) = if (status == COMPLETED) "Completada" else "En progreso"
}

/** Línea del formulario de venta (≈ el detalle de `SaleFormModal.tsx`) */
data class SaleLineDraft(
    val detailId: Int? = null,
    val quantity: String = "1",
    val unitValue: String = "",
    val ivaPercentage: String = "0",
) {
    val qty: Int get() = quantity.toIntOrNull() ?: 0
    val value: BigDecimal get() = unitValue.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val ivaPct: BigDecimal get() = ivaPercentage.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val subtotal: BigDecimal get() = value * BigDecimal(qty)
    val iva: BigDecimal get() = subtotal * ivaPct.divide(BigDecimal(100), 6, RoundingMode.HALF_UP)
    val total: BigDecimal get() = subtotal + iva
}

data class SaleTotals(val subtotal: BigDecimal, val iva: BigDecimal, val total: BigDecimal)

/** RF-16: subtotal, IVA y total de la venta, calculados por línea */
fun totals(lines: List<SaleLineDraft>): SaleTotals {
    val subtotal = lines.fold(BigDecimal.ZERO) { acc, l -> acc + l.subtotal }
    val iva = lines.fold(BigDecimal.ZERO) { acc, l -> acc + l.iva }
    return SaleTotals(subtotal, iva, subtotal + iva)
}

/**
 * Valida antes de enviar (RF-15): pago, fecha, al menos un producto y
 * existencias suficientes. [available] = bolsas que se pueden vender de cada
 * lote (al editar incluye lo que esta misma venta ya tenía).
 */
fun validateSale(paymentMethodId: Int?, date: String, lines: List<SaleLineDraft>, available: (Int) -> Int): String? {
    if (paymentMethodId == null) return "Selecciona el método de pago"
    if (date.isBlank()) return "La fecha es obligatoria"
    if (lines.isEmpty()) return "Agrega al menos un producto"
    for (line in lines) {
        val detail = line.detailId ?: return "Selecciona el producto en cada línea"
        if (line.qty <= 0) return "Las cantidades deben ser mayores a 0"
        if (line.value <= BigDecimal.ZERO) return "El valor unitario debe ser mayor a 0"
        if (line.ivaPct < BigDecimal.ZERO || line.ivaPct > BigDecimal(100)) return "El IVA debe estar entre 0 y 100 %"
    }
    lines.groupBy { it.detailId!! }.forEach { (detail, group) ->
        val qty = group.sumOf { it.qty }
        if (qty > available(detail)) return "Stock insuficiente (disponible: ${available(detail)})"
    }
    return null
}
