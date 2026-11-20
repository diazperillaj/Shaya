package com.mobile.shaya.features.processes

import com.mobile.shaya.features.processes.domain.ProcessLineDraft
import com.mobile.shaya.features.processes.domain.preview
import com.mobile.shaya.features.processes.domain.validateProcess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ProcessMathTest {

    private fun assertMoney(expected: String, actual: BigDecimal) =
        assertEquals("esperado $expected, llegó $actual", 0, BigDecimal(expected).compareTo(actual))

    private val lines = listOf(
        ProcessLineDraft(productId = 1, bagQuantity = "40", gramsPerBag = "250", unitValue = "3000"),
        ProcessLineDraft(productId = 2, bagQuantity = "20", gramsPerBag = "500", unitValue = "5000"),
    )

    @Test
    fun `vista previa calcula kg resultantes rendimiento e IVA de maquila`() {
        val p = preview(BigDecimal("25"), lines)

        assertMoney("20", p.resultantKg) // 40 × 250 g + 20 × 500 g
        assertMoney("80", p.yieldPercentage)
        assertMoney("220000", p.subtotal)
        assertMoney("11440", p.iva) // 5,2 %
        assertMoney("231440", p.total)
    }

    @Test
    fun `sin pergamino el rendimiento es cero`() {
        assertMoney("0", preview(BigDecimal.ZERO, lines).yieldPercentage)
    }

    @Test
    fun `no deja usar mas pergamino del disponible`() {
        val error = validateProcess("F-1", "2026-11-20", 3, BigDecimal("30"), BigDecimal("25.5"), lines)

        assertEquals("El lote solo tiene 25.5 kg disponibles", error)
    }

    @Test
    fun `valida factura fecha lote y lineas`() {
        assertEquals("El número de factura es obligatorio", validateProcess(" ", "d", 1, BigDecimal.ONE, null, lines))
        assertEquals("Selecciona el lote de pergamino", validateProcess("F", "d", null, BigDecimal.ONE, null, lines))
        assertEquals("Agrega al menos un producto", validateProcess("F", "d", 1, BigDecimal.ONE, null, emptyList()))
        assertEquals(
            "Las bolsas deben ser mayores a 0",
            validateProcess("F", "d", 1, BigDecimal.ONE, null, listOf(ProcessLineDraft(1, "0", "250", "1"))),
        )
        assertNull(validateProcess("F", "d", 1, BigDecimal.ONE, null, lines))
    }
}
