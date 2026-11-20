package com.mobile.shaya.features.roastedmovements

import com.mobile.shaya.features.roastedmovements.domain.EntryLine
import com.mobile.shaya.features.roastedmovements.domain.ExitLine
import com.mobile.shaya.features.roastedmovements.domain.MovementDraft
import com.mobile.shaya.features.roastedmovements.domain.MovementKind
import com.mobile.shaya.features.roastedmovements.domain.buildDetails
import org.junit.Assert.assertEquals
import org.junit.Test

class MovementDraftTest {

    private val stock = mapOf(10 to 5, 11 to 2)
    private val available: (Int) -> Int = { stock[it] ?: 0 }

    private fun error(draft: MovementDraft) = buildDetails(draft, available).exceptionOrNull()?.message

    @Test
    fun `salida arma una linea por lote`() {
        val draft = MovementDraft(MovementKind.Exit, "2026-11-20", exits = listOf(ExitLine(10, "3"), ExitLine(11, "2")))

        val details = buildDetails(draft, available).getOrThrow()

        assertEquals(listOf(10 to 3, 11 to 2), details.map { it.detailRoastedCoffeeId to it.quantity })
        assertEquals(setOf("exit"), details.map { it.direction }.toSet())
    }

    @Test
    fun `salida no supera el stock`() {
        assertEquals(
            "Stock insuficiente (disponible: 2)",
            error(MovementDraft(MovementKind.Exit, "d", exits = listOf(ExitLine(11, "3")))),
        )
    }

    @Test
    fun `reempaque saca del origen y exige gramos en cada entrada`() {
        val base = MovementDraft(MovementKind.Repack, "d", sourceDetailId = 10, sourceQuantity = "1")

        assertEquals(
            "En un reempaque cada entrada necesita los gramos por bolsa",
            error(base.copy(entries = listOf(EntryLine(existing = true, detailId = 11, quantity = "2")))),
        )

        val details = buildDetails(
            base.copy(entries = listOf(EntryLine(existing = false, productId = 4, quantity = "4", gramsPerBag = "125"))),
            available,
        ).getOrThrow()
        assertEquals("exit", details[0].direction)
        assertEquals(125, details[1].gramsPerBag)
        assertEquals(null, details[1].roastedCoffeeId)
    }

    @Test
    fun `entrada de producto nuevo pide el maquilado destino`() {
        val line = EntryLine(existing = false, productId = 4, quantity = "2")

        assertEquals(
            "Selecciona el maquilado destino del producto nuevo",
            error(MovementDraft(MovementKind.Entry, "d", entries = listOf(line))),
        )
        val ok = buildDetails(
            MovementDraft(MovementKind.Entry, "d", entries = listOf(line.copy(roastedCoffeeId = 6, manualUnitCost = "9000"))),
            available,
        ).getOrThrow()
        assertEquals(6, ok.single().roastedCoffeeId)
        assertEquals("9000", ok.single().manualUnitCost?.toPlainString())
    }
}
