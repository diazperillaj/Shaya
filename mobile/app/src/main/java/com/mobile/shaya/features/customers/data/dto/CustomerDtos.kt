package com.mobile.shaya.features.customers.data.dto

import com.mobile.shaya.core.model.PersonCreateDto
import com.mobile.shaya.core.model.PersonDto
import kotlinx.serialization.Serializable

/** `api_v1/customers/schema.py` */
@Serializable
data class CustomerDto(
    val id: Int,
    val customerType: String,
    val address: String? = null,
    val city: String,
    val person: PersonDto,
)

@Serializable
data class CustomerCreateDto(
    val customerType: String,
    val address: String? = null,
    val city: String,
    val person: PersonCreateDto,
)
