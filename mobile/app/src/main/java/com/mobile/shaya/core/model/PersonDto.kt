package com.mobile.shaya.core.model

import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.textOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Datos de persona compartidos por clientes, caficultores y usuarios
 * (`app/schemas/person.py` del backend).
 */
@Serializable
data class PersonDto(
    val id: Int,
    @SerialName("full_name") val fullName: String,
    val document: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val observation: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class PersonCreateDto(
    @SerialName("full_name") val fullName: String,
    val document: String? = null,
    val email: String? = null,
    val phone: String,
    val observation: String? = null,
)

/** Campos de persona en los formularios (claves iguales a las de la web). */
object PersonFields {
    val name = FieldSpec("name", "Nombre", required = true)
    val document = FieldSpec("document", "Documento", FieldType.Digits)
    val email = FieldSpec("email", "Correo", FieldType.Email)
    val phone = FieldSpec("phone", "Teléfono", FieldType.Phone, required = true, hint = "10 dígitos")
    val observation = FieldSpec("observation", "Observación", FieldType.TextArea)

    fun toValues(person: PersonDto): FormValues = mapOf(
        "name" to person.fullName,
        "document" to person.document.orEmpty(),
        "email" to person.email.orEmpty(),
        "phone" to person.phone.orEmpty(),
        "observation" to person.observation.orEmpty(),
    )

    fun fromValues(values: FormValues) = PersonCreateDto(
        fullName = values.text("name"),
        document = values.textOrNull("document"),
        email = values.textOrNull("email"),
        phone = values.text("phone"),
        observation = values.textOrNull("observation"),
    )
}

/** Teléfono como en la web: 312 456 7890 */
fun formatPhone(phone: String?): String =
    phone?.takeIf { it.length == 10 }?.let { "${it.take(3)} ${it.substring(3, 6)} ${it.substring(6)}" } ?: phone.orEmpty()
