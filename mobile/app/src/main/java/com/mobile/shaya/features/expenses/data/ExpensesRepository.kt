package com.mobile.shaya.features.expenses.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.crud.int
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.sync.OutboxRepository
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.expenses.data.dto.ExpenseCreateDto
import com.mobile.shaya.features.expenses.data.dto.ExpenseDto
import com.mobile.shaya.features.expenses.data.dto.ExpenseUpdateDto
import com.mobile.shaya.features.expenses.data.dto.NameDto
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import java.math.BigDecimal

/** Gastos generales: registrar funciona sin conexión; editar y eliminar, en línea. */
class ExpensesRepository(
    private val api: ExpensesApi,
    cache: ResponseCache,
    private val catalog: CatalogRepository,
    private val outbox: OutboxRepository,
) : CrudRepository<ExpenseDto> {

    override val list: CachedQuery<List<ExpenseDto>> =
        cache.query("general-expenses", ListSerializer(ExpenseDto.serializer())) {
            api.list().sortedWith(compareByDescending<ExpenseDto> { it.expenseDate }.thenByDescending { it.id })
        }

    override val queuesCreate = true

    override fun idOf(item: ExpenseDto) = item.id

    override fun toValues(item: ExpenseDto): FormValues = mapOf(
        "expense_date" to item.expenseDate,
        "amount" to item.amount.stripTrailingZeros().toPlainString(),
        "category" to item.categoryId.toString(),
        "payment_method" to item.paymentMethodId?.toString().orEmpty(),
        "description" to item.description,
    )

    override suspend fun create(values: FormValues): ApiResult<Unit> {
        val body = ExpenseCreateDto(
            expenseDate = values.text("expense_date"),
            amount = values.decimal("amount") ?: BigDecimal.ZERO,
            categoryId = values.int("category") ?: 0,
            paymentMethodId = values.int("payment_method"),
            description = values.text("description"),
        )
        val category = catalog.expenseCategories.data.first()?.data?.firstOrNull { it.id == body.categoryId }?.name ?: "Gasto"
        outbox.enqueue(
            FEATURE, "$category · ${Format.cop(body.amount)} · ${body.description}",
            "POST", "general-expenses/create", body, ExpenseCreateDto.serializer(),
        )
        return ApiResult.Success(Unit)
    }

    override suspend fun update(id: Int, values: FormValues): ApiResult<Unit> = write {
        val method = values.int("payment_method")
        api.update(
            id,
            ExpenseUpdateDto(
                expenseDate = values.text("expense_date"),
                amount = values.decimal("amount") ?: BigDecimal.ZERO,
                categoryId = values.int("category") ?: 0,
                paymentMethodId = method,
                description = values.text("description"),
                clearPaymentMethod = method == null,
            ),
        )
    }

    override suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    /** Catálogo de solo nombre (categorías o métodos de pago), sobre la caché del núcleo */
    private fun namedCatalog(
        query: CachedQuery<List<NamedOption>>,
        create: suspend (NameDto) -> Any,
        update: suspend (Int, NameDto) -> Any,
        remove: suspend (Int) -> Any,
    ) = object : CrudRepository<NamedOption> {
        override val list = query
        override fun idOf(item: NamedOption) = item.id
        override fun toValues(item: NamedOption): FormValues = mapOf("name" to item.name)
        override suspend fun create(values: FormValues) = write { create(NameDto(values.text("name"))) }
        override suspend fun update(id: Int, values: FormValues) = write { update(id, NameDto(values.text("name"))) }
        override suspend fun delete(id: Int) = write { remove(id) }
    }

    val categories: CrudRepository<NamedOption> =
        namedCatalog(catalog.expenseCategories, api::createCategory, api::updateCategory, api::deleteCategory)

    val paymentMethods: CrudRepository<NamedOption> =
        namedCatalog(catalog.paymentMethods, api::createPaymentMethod, api::updatePaymentMethod, api::deletePaymentMethod)

    companion object {
        const val FEATURE = "general-expenses"
    }
}
