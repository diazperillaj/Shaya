package com.mobile.shaya.features.users.data.dto

import com.mobile.shaya.core.model.PersonCreateDto
import com.mobile.shaya.core.model.PersonDto
import kotlinx.serialization.Serializable

/** `app/schemas/user.py` */
@Serializable
data class UserDto(
    val id: Int,
    val username: String,
    val role: String? = null,
    val person: PersonDto,
)

/** Crear y editar: al editar, la contraseña vacía no se envía (no cambia). */
@Serializable
data class UserWriteDto(
    val username: String,
    val password: String? = null,
    val role: String,
    val person: PersonCreateDto,
)
