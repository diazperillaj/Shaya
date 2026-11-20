package com.mobile.shaya.features.dashboard.domain

import com.mobile.shaya.features.dashboard.data.dto.DashboardKpisDto
import kotlin.math.roundToInt

/** Indicadores que la web calcula en el cliente (`KpiGrid` de `DashboardPage.tsx`). */
data class DashboardMetrics(
    val roastedAvailablePct: Int,
    val roastedSold: Int,
    /** «+12% vs mes anterior», o el número de gastos si el mes anterior no tuvo */
    val expenseHint: String,
    val avgTicket: Double,
    /** Utilidad / ventas del mes; null si no hubo ventas */
    val marginMonthPct: Double?,
) {
    companion object {
        fun from(k: DashboardKpisDto): DashboardMetrics {
            val variation = if (k.expensesTotalPrevMonth > 0) {
                (k.expensesTotalMonth - k.expensesTotalPrevMonth) / k.expensesTotalPrevMonth * 100
            } else null
            return DashboardMetrics(
                roastedAvailablePct = if (k.roastedBagsTotal > 0) (k.roastedBagsAvailable * 100.0 / k.roastedBagsTotal).roundToInt() else 0,
                roastedSold = k.roastedBagsTotal - k.roastedBagsAvailable,
                expenseHint = variation?.let { "${if (it >= 0) "+" else ""}${it.roundToInt()}% vs mes anterior" }
                    ?: "${k.expensesCountMonth} gasto${if (k.expensesCountMonth == 1) "" else "s"} este mes",
                avgTicket = if (k.salesCountMonth > 0) k.salesTotalMonth / k.salesCountMonth else 0.0,
                marginMonthPct = if (k.salesTotalMonth > 0) k.netMonth / k.salesTotalMonth * 100 else null,
            )
        }
    }
}

/** Participación de cada valor en el total (para las «donas» de la web). */
fun shares(values: List<Double>): List<Double> {
    val total = values.sum()
    return values.map { if (total > 0) it / total * 100 else 0.0 }
}
