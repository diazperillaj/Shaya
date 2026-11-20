package com.mobile.shaya.features.farmers.data.dto

import com.mobile.shaya.core.model.PersonCreateDto
import com.mobile.shaya.core.model.PersonDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `api_v1/farmers/schema.py` */
@Serializable
data class FarmerDto(
    val id: Int,
    @SerialName("farm_name") val farmName: String,
    val village: String,
    val municipality: String,
    val person: PersonDto,
)

@Serializable
data class FarmerCreateDto(
    @SerialName("farm_name") val farmName: String,
    val village: String,
    val municipality: String,
    val person: PersonCreateDto,
)
