package com.mobile.shaya.features.customers.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.textOrNull
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.model.PersonFields
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.customers.data.dto.CustomerCreateDto
import com.mobile.shaya.features.customers.data.dto.CustomerDto
import kotlinx.serialization.builtins.ListSerializer

class CustomersRepository(private val api: CustomersApi, cache: ResponseCache) : CrudRepository<CustomerDto> {

    override val list: CachedQuery<List<CustomerDto>> =
        cache.query("customers", ListSerializer(CustomerDto.serializer())) { api.list() }

    override fun idOf(item: CustomerDto) = item.id

    override fun toValues(item: CustomerDto): FormValues = PersonFields.toValues(item.person) + mapOf(
        "customerType" to item.customerType,
        "address" to item.address.orEmpty(),
        "city" to item.city,
    )

    override suspend fun create(values: FormValues): ApiResult<Unit> = write { api.create(payload(values)) }
    override suspend fun update(id: Int, values: FormValues): ApiResult<Unit> = write { api.update(id, payload(values)) }
    override suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    private fun payload(values: FormValues) = CustomerCreateDto(
        customerType = values.text("customerType"),
        address = values.textOrNull("address"),
        city = values.text("city"),
        person = PersonFields.fromValues(values),
    )
}
