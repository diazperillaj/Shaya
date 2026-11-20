package com.mobile.shaya.features.roastedcoffee.domain

import com.mobile.shaya.features.roastedcoffee.data.dto.EventDto
import com.mobile.shaya.features.roastedcoffee.data.dto.LotDto
import com.mobile.shaya.features.roastedcoffee.data.dto.LotProductDto
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * Indicadores del inventario de café tostado. Misma lógica que
 * `roasted_coffee/models/inventory.ts` de la web: el tablero se calcula en el
 * cliente a partir de los lotes y del histórico de eventos.
 */

val KindLabel = mapOf(
    "process" to "Entrada del proceso",
    "sale" to "Venta",
    "fair" to "Feria",
    "movement" to "Movimiento",
    "adjustment" to "Ajuste",
)

/** Canales de salida, en el orden de la web */
val Channels = listOf("sale" to "Ventas", "fair" to "Ferias", "movement" to "Movimientos", "adjustment" to "Ajustes")

/** Lote con existencias: sus productos disponibles, cuánto queda y su antigüedad */
data class StockLot(
    val lot: LotDto,
    val available: List<LotProductDto>,
    val remaining: Int,
    /** null si ningún producto disponible tiene costo calculado */
    val value: Double?,
    val ageDays: Int,
)

data class InventoryKpis(
    val available: Int,
    val lots: Int,
    val products: Int,
    val value: Double,
    val uncosted: Int,
    val exits30: Int,
    val exitsPrev30: Int,
    val dailyRate: Double,
    val coverageDays: Double?,
    val avgAgeDays: Double?,
    val oldest: Pair<Int, Int>?,
    val totalIn: Int,
    val totalOut: Int,
)

private fun day(iso: String): LocalDate = LocalDate.parse(iso.take(10))

fun daysSince(iso: String, today: LocalDate): Int = maxOf(0, ChronoUnit.DAYS.between(day(iso), today).toInt())

fun stockLots(lots: List<LotDto>, today: LocalDate): List<StockLot> =
    lots.mapNotNull { lot ->
        val available = lot.products.filter { it.remainingQuantity > 0 }
        if (available.isEmpty()) return@mapNotNull null
        val costed = available.filter { it.unitCost != null }
        StockLot(
            lot = lot,
            available = available,
            remaining = available.sumOf { it.remainingQuantity },
            value = if (costed.isEmpty()) null else costed.sumOf { it.remainingQuantity * (it.unitCost ?: 0.0) },
            ageDays = daysSince(lot.processDate, today),
        )
    }.sortedWith(compareByDescending<StockLot> { it.lot.processDate }.thenByDescending { it.lot.id })

/** Salidas entre `fromDays` (excluido) y `toDays` (incluido) días atrás */
private fun exitsBetween(events: List<EventDto>, today: LocalDate, fromDays: Int, toDays: Int): Int =
    events.filter { it.quantity < 0 }
        .filter {
            val age = ChronoUnit.DAYS.between(day(it.eventDate), today)
            age >= toDays && age < fromDays
        }
        .sumOf { -it.quantity }

fun inventoryKpis(lots: List<LotDto>, stock: List<StockLot>, events: List<EventDto>, today: LocalDate): InventoryKpis {
    val inStock = stock.flatMap { it.available }
    val available = inStock.sumOf { it.remainingQuantity }
    val dailyRate = exitsBetween(events, today, 90, 0) / 90.0
    val oldest = stock.maxByOrNull { it.ageDays }
    val allProducts = lots.flatMap { it.products }
    return InventoryKpis(
        available = available,
        lots = stock.size,
        products = inStock.map { it.productId }.toSet().size,
        value = inStock.sumOf { it.remainingQuantity * (it.unitCost ?: 0.0) },
        uncosted = inStock.count { it.unitCost == null },
        exits30 = exitsBetween(events, today, 30, 0),
        exitsPrev30 = exitsBetween(events, today, 60, 30),
        dailyRate = dailyRate,
        coverageDays = if (dailyRate > 0) available / dailyRate else null,
        avgAgeDays = if (available > 0) stock.sumOf { it.ageDays.toDouble() * it.remaining } / available else null,
        oldest = oldest?.let { it.lot.id to it.ageDays },
        totalIn = allProducts.sumOf { it.totalIn },
        totalOut = allProducts.sumOf { it.totalOut },
    )
}

fun matchesLot(lot: LotDto, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return (listOfNotNull("#${lot.id}", lot.invoiceNumber, lot.variety, lot.farmerName, lot.farmName) + lot.products.map { it.name })
        .any { it.lowercase().contains(q) }
}

/** Últimos [months] meses hasta el actual, sin empezar antes del primer evento (clave `yyyy-MM`) */
fun monthWindow(events: List<EventDto>, today: LocalDate, months: Int = 6): List<String> {
    if (events.isEmpty()) return emptyList()
    val first = events.minOf { it.eventDate.take(7) }
    var cursor = today.withDayOfMonth(1)
    val keys = mutableListOf<String>()
    repeat(months) {
        val key = cursor.toString().take(7)
        if (key < first) return keys
        keys.add(0, key)
        cursor = cursor.minusMonths(1)
    }
    return keys
}

/** Entradas y salidas de bolsas por mes */
fun monthlyFlow(events: List<EventDto>, months: List<String>): Pair<List<Double>, List<Double>> {
    val entries = months.map { m -> events.filter { it.eventDate.startsWith(m) && it.quantity > 0 }.sumOf { it.quantity }.toDouble() }
    val exits = months.map { m -> events.filter { it.eventDate.startsWith(m) && it.quantity < 0 }.sumOf { -it.quantity }.toDouble() }
    return entries to exits
}

/** Bolsas por canal de salida dentro de la ventana */
fun exitsByChannel(events: List<EventDto>, months: List<String>): List<Pair<String, Int>> =
    Channels.map { (kind, label) ->
        label to events.filter { it.kind == kind && it.quantity < 0 && months.any { m -> it.eventDate.startsWith(m) } }.sumOf { -it.quantity }
    }.filter { it.second > 0 }

/** Bolsas disponibles por producto, sumando todos los lotes */
fun availableByProduct(stock: List<StockLot>): List<Pair<String, Int>> =
    stock.flatMap { it.available }
        .groupBy { it.name }
        .map { (name, items) -> name to items.sumOf { it.remainingQuantity } }
        .sortedByDescending { it.second }

/** Antigüedad de lo disponible: 0–30, 31–60, 61–90 y más de 90 días */
fun ageBuckets(stock: List<StockLot>): List<Pair<String, Int>> {
    val buckets = listOf("0–30 días" to 0..30, "31–60 días" to 31..60, "61–90 días" to 61..90, "Más de 90" to 91..Int.MAX_VALUE)
    return buckets.map { (label, range) -> label to stock.filter { it.ageDays in range }.sumOf { it.remaining } }
}

fun monthLabel(key: String): String {
    val names = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
    val (year, month) = key.split("-").map { it.toInt() }
    return "${names[month - 1]} ${year.toString().takeLast(2)}"
}
