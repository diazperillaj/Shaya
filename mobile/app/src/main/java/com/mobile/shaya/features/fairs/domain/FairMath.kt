package com.mobile.shaya.features.fairs.domain

import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.sync.OutboxState
import com.mobile.shaya.features.fairs.data.dto.FairDto
import com.mobile.shaya.features.fairs.data.dto.FairExpenseCreateDto
import com.mobile.shaya.features.fairs.data.dto.FairSaleCreateDto
import kotlinx.serialization.json.Json
import java.math.BigDecimal

/** Categorías de gasto de feria (`ExpenseCategoryEnum` del backend) */
val FairExpenseCategories = listOf(
    "food" to "Alimentación",
    "supplies" to "Insumos",
    "transport" to "Transporte",
    "other" to "Otros",
)

fun fairExpenseLabel(category: String) = FairExpenseCategories.firstOrNull { it.first == category }?.second ?: category

/** Lo registrado en la feria que todavía está en la cola del celular */
data class PendingFairWork(
    val sales: List<Pair<OutboxEntry, FairSaleCreateDto>>,
    val expenses: List<Pair<OutboxEntry, FairExpenseCreateDto>>,
) {
    /** Bolsas vendidas sin conexión por ítem de inventario (aún no descontadas en el servidor) */
    val bagsByInventory: Map<Int, Int>
        get() = sales.filter { it.second.fairInventoryId != null }
            .groupBy { it.second.fairInventoryId!! }
            .mapValues { (_, v) -> v.sumOf { it.second.quantity } }

    val salesTotal: BigDecimal get() = sales.fold(BigDecimal.ZERO) { acc, (_, s) -> acc + s.unitValue * BigDecimal(s.quantity) }
    val expensesTotal: BigDecimal get() = expenses.fold(BigDecimal.ZERO) { acc, (_, e) -> acc + e.amount }
}

/**
 * Separa los envíos pendientes de una feria por tipo. Las operaciones que el
 * servidor rechazó (FAILED) no cuentan para los saldos: no se aplicaron.
 */
fun pendingFor(fairId: Int, entries: List<OutboxEntry>, json: Json): PendingFairWork {
    val mine = entries.filter { it.state != OutboxState.DONE }
    val sales = mine.filter { it.path == "fairs/$fairId/sales/create" }
        .mapNotNull { e -> runCatching { e to json.decodeFromString(FairSaleCreateDto.serializer(), e.body.orEmpty()) }.getOrNull() }
    val expenses = mine.filter { it.path == "fairs/$fairId/expenses/create" }
        .mapNotNull { e -> runCatching { e to json.decodeFromString(FairExpenseCreateDto.serializer(), e.body.orEmpty()) }.getOrNull() }
    return PendingFairWork(
        sales.filter { it.first.state != OutboxState.FAILED },
        expenses.filter { it.first.state != OutboxState.FAILED },
    )
}

data class FairTotals(val sales: BigDecimal, val expenses: BigDecimal) {
    val net: BigDecimal get() = sales - expenses
}

/** Totales de la cabecera (≈ los de `FairDetailPage.tsx`), sumando lo que está en cola */
fun fairTotals(fair: FairDto, pending: PendingFairWork): FairTotals = FairTotals(
    sales = fair.fairSales.fold(BigDecimal.ZERO) { acc, s -> acc + s.total } + pending.salesTotal,
    expenses = fair.expenses.fold(BigDecimal.ZERO) { acc, e -> acc + e.amount } + pending.expensesTotal,
)

/**
 * Valida la venta rápida antes de encolarla: la cantidad no puede superar lo
 * disponible en la feria descontando lo ya vendido sin conexión.
 */
fun validateFairSale(quantity: Int, unitValue: BigDecimal?, paymentMethodId: Int?, available: Int?): String? = when {
    quantity <= 0 -> "La cantidad debe ser mayor a 0"
    unitValue == null || unitValue <= BigDecimal.ZERO -> "El precio debe ser mayor a 0"
    paymentMethodId == null -> "Selecciona con qué pagaron"
    available != null && quantity > available -> "Solo quedan $available en la feria"
    else -> null
}
