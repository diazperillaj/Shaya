package com.mobile.shaya.features.sales

import com.mobile.shaya.features.sales.domain.SaleLineDraft
import com.mobile.shaya.features.sales.domain.totals
import com.mobile.shaya.features.sales.domain.validateSale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class SaleMathTest {

    private fun line(detail: Int?, qty: String, value: String, iva: String = "0") =
        SaleLineDraft(detailId = detail, quantity = qty, unitValue = value, ivaPercentage = iva)

    private fun assertMoney(expected: String, actual: BigDecimal) =
        assertEquals(0, BigDecimal(expected).compareTo(actual))

    @Test
    fun `totales suman subtotal e IVA por linea`() {
        val t = totals(listOf(line(1, "2", "25000"), line(2, "1", "10000", iva = "19")))

        assertMoney("60000", t.subtotal)
        assertMoney("1900", t.iva)
        assertMoney("61900", t.total)
    }

    @Test
    fun `venta valida no devuelve error`() {
        assertNull(validateSale(1, "2026-11-20", listOf(line(1, "2", "25000")), available = { 5 }))
    }

    @Test
    fun `exige metodo de pago fecha y productos`() {
        assertEquals("Selecciona el método de pago", validateSale(null, "2026-11-20", listOf(line(1, "1", "1")), { 9 }))
        assertEquals("La fecha es obligatoria", validateSale(1, "", listOf(line(1, "1", "1")), { 9 }))
        assertEquals("Agrega al menos un producto", validateSale(1, "2026-11-20", emptyList(), { 9 }))
        assertEquals("Selecciona el producto en cada línea", validateSale(1, "2026-11-20", listOf(line(null, "1", "1")), { 9 }))
    }

    @Test
    fun `rechaza cantidades valores e IVA fuera de rango`() {
        assertEquals("Las cantidades deben ser mayores a 0", validateSale(1, "d", listOf(line(1, "0", "100")), { 9 }))
        assertEquals("El valor unitario debe ser mayor a 0", validateSale(1, "d", listOf(line(1, "1", "0")), { 9 }))
        assertEquals("El IVA debe estar entre 0 y 100 %", validateSale(1, "d", listOf(line(1, "1", "100", iva = "101")), { 9 }))
    }

    @Test
    fun `suma las lineas del mismo lote contra el stock`() {
        val lines = listOf(line(7, "3", "100"), line(7, "3", "100"))

        assertEquals("Stock insuficiente (disponible: 5)", validateSale(1, "d", lines, available = { 5 }))
        assertNull(validateSale(1, "d", lines, available = { 6 }))
    }
}
