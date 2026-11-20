package com.mobile.shaya.features.dashboard

import com.mobile.shaya.features.dashboard.data.dto.DashboardKpisDto
import com.mobile.shaya.features.dashboard.domain.DashboardMetrics
import com.mobile.shaya.features.dashboard.domain.shares
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardMetricsTest {

    private fun kpis(
        salesMonth: Double = 300_000.0, salesCount: Int = 4,
        expensesMonth: Double = 120_000.0, expensesCount: Int = 3, expensesPrev: Double = 100_000.0,
        netMonth: Double = 180_000.0, available: Int = 58, total: Int = 270,
    ) = DashboardKpisDto(
        salesTotalMonth = salesMonth, salesCountMonth = salesCount,
        salesTotalAllTime = 7_079_500.0, salesCountAllTime = 80,
        expensesTotalMonth = expensesMonth, expensesCountMonth = expensesCount,
        expensesTotalPrevMonth = expensesPrev, expensesTotalAllTime = 6_074_500.0,
        netMonth = netMonth, netAllTime = 1_005_000.0,
        parchmentAvailableKg = 30_873.1, roastedBagsAvailable = available, roastedBagsTotal = total,
        coffeePriceRaw = "$ 2.150.000,00",
    )

    @Test
    fun `indicadores calculados como en la web`() {
        val m = DashboardMetrics.from(kpis())

        assertEquals(21, m.roastedAvailablePct) // 58 / 270
        assertEquals(212, m.roastedSold)
        assertEquals("+20% vs mes anterior", m.expenseHint)
        assertEquals(75_000.0, m.avgTicket, 0.001)
        assertEquals(60.0, m.marginMonthPct!!, 0.001)
    }

    @Test
    fun `sin mes anterior ni ventas no divide por cero`() {
        val m = DashboardMetrics.from(kpis(salesMonth = 0.0, salesCount = 0, expensesPrev = 0.0, expensesCount = 1, total = 0, available = 0))

        assertEquals("1 gasto este mes", m.expenseHint)
        assertEquals(0.0, m.avgTicket, 0.0)
        assertNull(m.marginMonthPct)
        assertEquals(0, m.roastedAvailablePct)
    }

    @Test
    fun `participacion suma cien`() {
        assertEquals(listOf(75.0, 25.0), shares(listOf(300.0, 100.0)))
        assertEquals(listOf(0.0, 0.0), shares(listOf(0.0, 0.0)))
    }
}
