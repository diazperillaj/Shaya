package com.mobile.shaya.features.fairs.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.features.fairs.data.dto.FairDto
import com.mobile.shaya.features.fairs.data.dto.FairExpenseCreateDto
import com.mobile.shaya.features.fairs.data.dto.FairInventoryWriteDto
import com.mobile.shaya.features.fairs.data.dto.FairProductDto
import com.mobile.shaya.features.fairs.data.dto.FairProductWriteDto
import com.mobile.shaya.features.fairs.data.dto.FairReportDto
import com.mobile.shaya.features.fairs.data.dto.FairSaleCreateDto
import com.mobile.shaya.features.fairs.data.dto.FairWriteDto
import kotlinx.serialization.builtins.ListSerializer
import java.math.BigDecimal

/**
 * Ferias. Las ventas rápidas y los gastos se encolan (funcionan sin señal en
 * el evento); abrir, asignar inventario, cerrar y eliminar requieren conexión.
 */
class FairsRepository(
    private val api: FairsApi,
    private val cache: ResponseCache,
    private val outbox: OutboxRepository,
) {
    /** Todas las ferias con su inventario, ventas y gastos: el detalle se lee de aquí sin conexión */
    val list: CachedQuery<List<FairDto>> =
        cache.query("fairs", ListSerializer(FairDto.serializer())) {
            api.list().sortedWith(compareByDescending<FairDto> { it.isOpen }.thenByDescending { it.startDatetime })
        }

    val products: CachedQuery<List<FairProductDto>> =
        cache.query("fair-products", ListSerializer(FairProductDto.serializer())) { api.products() }

    fun report(id: Int): CachedQuery<FairReportDto> =
        cache.query("fairs/$id/report", FairReportDto.serializer()) { api.report(id) }

    // ─── Sin conexión ───────────────────────────────────────────────────────

    suspend fun queueSale(fairId: Int, body: FairSaleCreateDto, label: String) =
        outbox.enqueue(FEATURE, label, "POST", "fairs/$fairId/sales/create", body, FairSaleCreateDto.serializer())

    suspend fun queueExpense(fairId: Int, body: FairExpenseCreateDto, label: String) =
        outbox.enqueue(FEATURE, label, "POST", "fairs/$fairId/expenses/create", body, FairExpenseCreateDto.serializer())

    // ─── En línea ───────────────────────────────────────────────────────────

    suspend fun create(body: FairWriteDto): ApiResult<Unit> = write { api.create(body) }
    suspend fun update(id: Int, body: FairWriteDto): ApiResult<Unit> = write { api.update(id, body) }
    suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }
    suspend fun close(id: Int): ApiResult<Unit> = write { api.close(id) }
    suspend fun addInventory(id: Int, body: FairInventoryWriteDto): ApiResult<Unit> = write { api.addInventory(id, body) }
    suspend fun updateInventory(id: Int, inventoryId: Int, body: FairInventoryWriteDto): ApiResult<Unit> =
        write { api.updateInventory(id, inventoryId, body) }
    suspend fun deleteInventory(id: Int, inventoryId: Int): ApiResult<Unit> = write { api.deleteInventory(id, inventoryId) }
    suspend fun deleteSale(id: Int, saleId: Int): ApiResult<Unit> = write { api.deleteSale(id, saleId) }
    suspend fun deleteExpense(id: Int, expenseId: Int): ApiResult<Unit> = write { api.deleteExpense(id, expenseId) }

    /** Productos de feria como catálogo CRUD (≈ el modal "Productos de feria" de la web) */
    val productsCrud: CrudRepository<FairProductDto> = object : CrudRepository<FairProductDto> {
        override val list = products
        override fun idOf(item: FairProductDto) = item.id
        override fun toValues(item: FairProductDto): FormValues =
            mapOf("name" to item.name, "default_price" to item.defaultPrice.stripTrailingZeros().toPlainString())
        override suspend fun create(values: FormValues) = write { api.createProduct(product(values)) }
        override suspend fun update(id: Int, values: FormValues) = write { api.updateProduct(id, product(values)) }
        override suspend fun delete(id: Int) = write { api.deleteProduct(id) }
        private fun product(values: FormValues) =
            FairProductWriteDto(values.text("name"), values.decimal("default_price") ?: BigDecimal.ZERO)
    }

    companion object {
        const val FEATURE = "fairs"
    }
}
