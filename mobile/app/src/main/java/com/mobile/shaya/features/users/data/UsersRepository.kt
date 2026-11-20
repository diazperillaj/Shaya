package com.mobile.shaya.features.users.data

import com.mobile.shaya.core.cache.CachedQuery
import com.mobile.shaya.core.cache.ResponseCache
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.textOrNull
import com.mobile.shaya.core.crud.write
import com.mobile.shaya.core.model.PersonFields
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.features.users.data.dto.UserDto
import com.mobile.shaya.features.users.data.dto.UserWriteDto
import kotlinx.serialization.builtins.ListSerializer

class UsersRepository(private val api: UsersApi, cache: ResponseCache) : CrudRepository<UserDto> {

    override val list: CachedQuery<List<UserDto>> =
        cache.query("users", ListSerializer(UserDto.serializer())) { api.list() }

    override fun idOf(item: UserDto) = item.id

    override fun toValues(item: UserDto): FormValues = PersonFields.toValues(item.person) + mapOf(
        "username" to item.username,
        "role" to item.role.orEmpty(),
    )

    override suspend fun create(values: FormValues): ApiResult<Unit> = write { api.create(payload(values)) }
    override suspend fun update(id: Int, values: FormValues): ApiResult<Unit> = write { api.update(id, payload(values)) }
    override suspend fun delete(id: Int): ApiResult<Unit> = write { api.delete(id) }

    private fun payload(values: FormValues) = UserWriteDto(
        username = values.text("username"),
        password = values.textOrNull("password"),
        role = values.text("role"),
        person = PersonFields.fromValues(values),
    )
}
