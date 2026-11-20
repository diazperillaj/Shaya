package com.mobile.shaya.features.fairs

import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.network.ShayaJson
import com.mobile.shaya.core.sync.OutboxState
import com.mobile.shaya.features.fairs.data.dto.FairExpenseCreateDto
import com.mobile.shaya.features.fairs.data.dto.FairSaleCreateDto
import com.mobile.shaya.features.fairs.domain.pendingFor
import com.mobile.shaya.features.fairs.domain.validateFairSale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class FairMathTest {

    private var seq = 0

    private fun entry(path: String, body: String, state: String = OutboxState.PENDING) = OutboxEntry(
        id = "e${++seq}", userId = 1, feature = "fairs", label = "x", method = "POST",
        path = path, body = body, state = state, createdAt = seq.toLong(), updatedAt = seq.toLong(),
    )

    private fun sale(fairId: Int, inventoryId: Int?, qty: Int, value: String, state: String = OutboxState.PENDING) = entry(
        "fairs/$fairId/sales/create",
        ShayaJson.encodeToString(
            FairSaleCreateDto.serializer(),
            FairSaleCreateDto(inventoryId, null, 1, qty, BigDecimal(value), "2026-11-20T10:00:00-05:00"),
        ),
        state,
    )

    private fun expense(fairId: Int, amount: String) = entry(
        "fairs/$fairId/expenses/create",
        ShayaJson.encodeToString(
            FairExpenseCreateDto.serializer(),
            FairExpenseCreateDto("food", "Almuerzo", BigDecimal(amount), "2026-11-20T12:00:00-05:00"),
        ),
    )

    @Test
    fun `lo pendiente de la feria descuenta bolsas y suma a los totales`() {
        val pending = pendingFor(
            9,
            listOf(sale(9, 3, 2, "25000"), sale(9, 3, 1, "25000"), sale(9, null, 4, "2500"), expense(9, "18000")),
            ShayaJson,
        )

        assertEquals(mapOf(3 to 3), pending.bagsByInventory)
        assertEquals(0, BigDecimal("85000").compareTo(pending.salesTotal))
        assertEquals(0, BigDecimal("18000").compareTo(pending.expensesTotal))
    }

    @Test
    fun `ignora otras ferias y lo rechazado o ya enviado`() {
        val pending = pendingFor(
            9,
            listOf(
                sale(8, 3, 5, "1000"),
                sale(9, 3, 5, "1000", OutboxState.FAILED),
                sale(9, 3, 5, "1000", OutboxState.DONE),
                sale(9, 3, 1, "1000", OutboxState.SENDING),
            ),
            ShayaJson,
        )

        assertEquals(mapOf(3 to 1), pending.bagsByInventory)
    }

    @Test
    fun `venta rapida no supera lo que queda en la feria`() {
        assertEquals("Solo quedan 2 en la feria", validateFairSale(3, BigDecimal.TEN, 1, available = 2))
        assertNull(validateFairSale(2, BigDecimal.TEN, 1, available = 2))
        // Productos de feria (café preparado): sin tope de inventario
        assertNull(validateFairSale(50, BigDecimal.TEN, 1, available = null))
    }

    @Test
    fun `venta rapida exige cantidad precio y pago`() {
        assertEquals("La cantidad debe ser mayor a 0", validateFairSale(0, BigDecimal.TEN, 1, null))
        assertEquals("El precio debe ser mayor a 0", validateFairSale(1, BigDecimal.ZERO, 1, null))
        assertEquals("Selecciona con qué pagaron", validateFairSale(1, BigDecimal.TEN, null, null))
    }
}
