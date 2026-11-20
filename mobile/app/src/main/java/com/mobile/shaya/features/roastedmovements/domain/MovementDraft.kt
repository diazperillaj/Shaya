package com.mobile.shaya.features.roastedmovements.domain

import com.mobile.shaya.features.roastedmovements.data.dto.MovementDetailCreateDto
import java.math.BigDecimal

/** Tipos de movimiento del formulario (≈ `KIND_OPTIONS` de la web) */
enum class MovementKind(val label: String, val hint: String) {
    Exit("Salida", "Sacar bolsas del inventario (envíos, bajas)"),
    Entry("Entrada", "Agregar bolsas al inventario (ajustes, hallazgos)"),
    Repack("Reempaque", "Sacar de un lote y convertirlo en otras presentaciones"),
}

data class ExitLine(val detailId: Int? = null, val quantity: String = "1")

data class EntryLine(
    /** true = a un lote existente; false = producto nuevo (crea el lote) */
    val existing: Boolean = true,
    val detailId: Int? = null,
    val productId: Int? = null,
    /** Maquilado destino del producto nuevo (solo en Entrada) */
    val roastedCoffeeId: Int? = null,
    val quantity: String = "1",
    val gramsPerBag: String = "",
    val manualUnitCost: String = "",
)

data class MovementDraft(
    val kind: MovementKind = MovementKind.Exit,
    val date: String,
    val observations: String = "",
    val exits: List<ExitLine> = listOf(ExitLine()),
    val sourceDetailId: Int? = null,
    val sourceQuantity: String = "1",
    val entries: List<EntryLine> = listOf(EntryLine()),
)

/**
 * Arma las líneas del movimiento con las mismas validaciones de la web
 * (`buildDetails` de `MovementFormModal.tsx`). [available] = bolsas
 * disponibles por lote (`detail_id`), según la última copia del inventario.
 */
fun buildDetails(draft: MovementDraft, available: (Int) -> Int): Result<List<MovementDetailCreateDto>> {
    fun fail(message: String) = Result.failure<List<MovementDetailCreateDto>>(IllegalArgumentException(message))
    val details = mutableListOf<MovementDetailCreateDto>()

    if (draft.kind == MovementKind.Exit) {
        if (draft.exits.isEmpty()) return fail("Agrega al menos una salida")
        for (line in draft.exits) {
            val detail = line.detailId ?: return fail("Selecciona un lote en cada salida")
            val qty = line.quantity.toIntOrNull() ?: 0
            if (qty <= 0) return fail("Las cantidades deben ser mayores a 0")
            if (qty > available(detail)) return fail("Stock insuficiente (disponible: ${available(detail)})")
            details += MovementDetailCreateDto(detailRoastedCoffeeId = detail, quantity = qty, direction = "exit")
        }
        return Result.success(details)
    }

    if (draft.kind == MovementKind.Repack) {
        val source = draft.sourceDetailId ?: return fail("Selecciona el lote de origen")
        val qty = draft.sourceQuantity.toIntOrNull() ?: 0
        if (qty <= 0) return fail("La cantidad a sacar debe ser mayor a 0")
        if (qty > available(source)) return fail("Stock insuficiente en el origen (disponible: ${available(source)})")
        details += MovementDetailCreateDto(detailRoastedCoffeeId = source, quantity = qty, direction = "exit")
    }

    if (draft.entries.isEmpty()) return fail("Agrega al menos una entrada")
    val repack = draft.kind == MovementKind.Repack
    for (line in draft.entries) {
        val qty = line.quantity.toIntOrNull() ?: 0
        if (qty <= 0) return fail("Las cantidades deben ser mayores a 0")
        val grams = line.gramsPerBag.toIntOrNull()
        if (repack && (grams == null || grams <= 0)) return fail("En un reempaque cada entrada necesita los gramos por bolsa")
        if (line.existing) {
            val detail = line.detailId ?: return fail("Selecciona el lote destino en cada entrada")
            details += MovementDetailCreateDto(
                detailRoastedCoffeeId = detail, quantity = qty, direction = "entry",
                gramsPerBag = grams.takeIf { repack },
            )
        } else {
            val product = line.productId ?: return fail("Selecciona el producto en cada entrada nueva")
            if (!repack && line.roastedCoffeeId == null) return fail("Selecciona el maquilado destino del producto nuevo")
            details += MovementDetailCreateDto(
                productId = product, quantity = qty, direction = "entry",
                gramsPerBag = grams.takeIf { repack },
                roastedCoffeeId = line.roastedCoffeeId.takeIf { !repack },
                manualUnitCost = line.manualUnitCost.toBigDecimalOrNull()
                    ?.takeIf { !repack && it > BigDecimal.ZERO },
            )
        }
    }
    return Result.success(details)
}
