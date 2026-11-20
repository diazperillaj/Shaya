package com.mobile.shaya.features.products.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.crud.flag
import com.mobile.shaya.core.crud.int
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.textOrNull
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.products.data.dto.ProductCreateDto
import com.mobile.shaya.features.products.data.dto.ProductDto
import com.mobile.shaya.features.products.data.dto.ProductExpenseCreateDto
import com.mobile.shaya.features.products.data.dto.ProductExpenseDto
import kotlinx.serialization.builtins.ListSerializer

class ProductsRepository(private val api: ProductsApi, private val cache: ResponseCache) : CrudRepository<ProductDto> {

    override val list: CachedQuery<List<ProductDto>> =
        cache.query("products", ListSerializer(ProductDto.serializer())) { api.list() }

    override fun idOf(item: ProductDto) = item.id

    override fun toValues(item: ProductDto): FormValues = mapOf(
        "name" to item.name,
        "quantity" to item.quantity.toString(),
        "type" to item.type,
        "description" to item.description.orEmpty(),
        "generates_inventory" to (item.generatesInventory ?: true).toString(),
    )

    override suspend fun create(values: FormValues): ApiResult<Unit> = write { api.create(payload(values)) }
    override suspend fun update(id: Int, values: FormValues): ApiResult<Unit> = write { api.update(id, payload(values)) }
    override suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    private fun payload(values: FormValues) = ProductCreateDto(
        name = values.text("name"),
        quantity = values.int("quantity") ?: 0,
        type = values.text("type"),
        description = values.textOrNull("description"),
        generatesInventory = values.flag("generates_inventory"),
    )

    /** Costos fijos por bolsa de un producto (≈ `ProductExpensesModal.tsx`). */
    fun expenses(productId: Int): CrudRepository<ProductExpenseDto> = object : CrudRepository<ProductExpenseDto> {
        override val list: CachedQuery<List<ProductExpenseDto>> =
            cache.query("products/$productId/expenses", ListSerializer(ProductExpenseDto.serializer())) {
                api.expenses(productId)
            }

        override fun idOf(item: ProductExpenseDto) = item.id

        override fun toValues(item: ProductExpenseDto): FormValues = mapOf(
            "category" to item.category,
            "amount" to item.amount.stripTrailingZeros().toPlainString(),
            "observations" to item.observations.orEmpty(),
        )

        override suspend fun create(values: FormValues) = write { api.createExpense(expense(values)) }
        override suspend fun update(id: Int, values: FormValues) = write { api.updateExpense(id, expense(values)) }
        override suspend fun delete(id: Int) = write { api.deleteExpense(id) }

        private fun expense(values: FormValues) = ProductExpenseCreateDto(
            productId = productId,
            category = values.text("category"),
            amount = values.decimal("amount") ?: java.math.BigDecimal.ZERO,
            observations = values.textOrNull("observations"),
        )
    }
}
