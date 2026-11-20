package com.mobile.shaya.features.inventory.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.crud.int
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.textOrNull
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.inventory.data.dto.ParchmentCreateDto
import com.mobile.shaya.features.inventory.data.dto.ParchmentDto
import com.mobile.shaya.features.inventory.data.dto.ParchmentUpdateDto
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import java.math.BigDecimal

class InventoryRepository(
    private val api: InventoryApi,
    cache: ResponseCache,
    private val catalog: CatalogRepository,
    private val outbox: OutboxRepository,
) : CrudRepository<ParchmentDto> {

    override val list: CachedQuery<List<ParchmentDto>> =
        cache.query("inventory", ListSerializer(ParchmentDto.serializer())) { api.list() }

    /** La compra funciona sin conexión */
    override val queuesCreate = true

    override fun idOf(item: ParchmentDto) = item.id

    override fun toValues(item: ParchmentDto): FormValues = mapOf(
        "farmer" to item.farmer.id.toString(),
        "variety" to item.variety.orEmpty(),
        "altitude" to item.altitude.plain(),
        "humidity" to item.humidity.plain(),
        "full_price" to item.fullPrice.plain(),
        "remaining_quantity" to item.remainingQuantity.plain(),
        "date" to item.purchaseDate,
        "observation" to item.inventory?.observations.orEmpty(),
    )

    override suspend fun create(values: FormValues): ApiResult<Unit> {
        val farmerName = catalog.farmers.data.first()?.data
            ?.firstOrNull { it.id == values.int("farmer") }?.person?.fullName ?: "caficultor"
        val body = ParchmentCreateDto(
            farmerId = values.int("farmer") ?: 0,
            productId = parchmentProductId(),
            variety = values.textOrNull("variety"),
            altitude = values.decimal("altitude"),
            humidity = values.decimal("humidity"),
            fullPrice = values.decimal("full_price") ?: BigDecimal.ZERO,
            initialQuantity = values.decimal("quantity") ?: BigDecimal.ZERO,
            purchaseDate = values.text("date"),
            observations = values.textOrNull("observation"),
        )
        outbox.enqueue(
            feature = FEATURE,
            label = "Compra de pergamino · $farmerName · ${Format.kg(body.initialQuantity)}",
            method = "POST",
            path = "inventory/create",
            body = body,
            serializer = ParchmentCreateDto.serializer(),
        )
        return ApiResult.Success(Unit)
    }

    override suspend fun update(id: Int, values: FormValues): ApiResult<Unit> = write {
        api.update(
            id,
            ParchmentUpdateDto(
                farmerId = values.int("farmer") ?: 0,
                variety = values.textOrNull("variety"),
                altitude = values.decimal("altitude"),
                humidity = values.decimal("humidity"),
                fullPrice = values.decimal("full_price") ?: BigDecimal.ZERO,
                remainingQuantity = values.decimal("remaining_quantity") ?: BigDecimal.ZERO,
                purchaseDate = values.text("date"),
                observations = values.textOrNull("observation"),
            ),
        )
    }

    override suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    /**
     * Producto de catálogo del pergamino: el de tipo `parchment` (la web usa
     * un id fijo). Sin catálogo en caché, el 1 como la web.
     */
    private suspend fun parchmentProductId(): Int {
        val products = catalog.products.data.first()?.data.orEmpty().filter { it.type == "parchment" }
        return (products.firstOrNull { it.name.contains("pergamino", ignoreCase = true) } ?: products.firstOrNull())?.id ?: 1
    }

    companion object {
        const val FEATURE = "inventory"
    }
}

private fun BigDecimal?.plain(): String = this?.stripTrailingZeros()?.toPlainString().orEmpty()
