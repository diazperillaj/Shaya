package com.mobile.shaya.features.farmers.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.model.PersonFields
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.farmers.data.dto.FarmerCreateDto
import com.mobile.shaya.features.farmers.data.dto.FarmerDto
import kotlinx.serialization.builtins.ListSerializer

class FarmersRepository(private val api: FarmersApi, cache: ResponseCache) : CrudRepository<FarmerDto> {

    override val list: CachedQuery<List<FarmerDto>> =
        cache.query("farmers", ListSerializer(FarmerDto.serializer())) { api.list() }

    override fun idOf(item: FarmerDto) = item.id

    override fun toValues(item: FarmerDto): FormValues = PersonFields.toValues(item.person) + mapOf(
        "farm_name" to item.farmName,
        "village" to item.village,
        "municipality" to item.municipality,
    )

    override suspend fun create(values: FormValues): ApiResult<Unit> = write { api.create(payload(values)) }
    override suspend fun update(id: Int, values: FormValues): ApiResult<Unit> = write { api.update(id, payload(values)) }
    override suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    private fun payload(values: FormValues) = FarmerCreateDto(
        farmName = values.text("farm_name"),
        village = values.text("village"),
        municipality = values.text("municipality"),
        person = PersonFields.fromValues(values),
    )
}
