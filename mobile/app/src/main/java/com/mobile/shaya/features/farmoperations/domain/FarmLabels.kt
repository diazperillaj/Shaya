package com.mobile.shaya.features.farmoperations.domain

/** Textos de los valores del backend (≈ `farm_operations/models/labels.ts`). */
object FarmLabels {
    val PAYMENT_TYPES = linkedMapOf("per_kg" to "Al peso", "per_day" to "Por jornal")

    val LABOR_ACTIVITIES = linkedMapOf(
        "weeding" to "Deshierba o plateo",
        "pruning" to "Poda",
        "fertilization" to "Fertilización",
        "phytosanitary" to "Fumigación",
        "irrigation" to "Riego",
        "shade_regulation" to "Regulación de sombrío",
        "maintenance" to "Mantenimiento",
        "other" to "Otra",
    )

    fun paymentType(value: String) = PAYMENT_TYPES[value] ?: value

    fun activity(value: String, otherDetail: String? = null) =
        if (value == "other" && !otherDetail.isNullOrBlank()) otherDetail else LABOR_ACTIVITIES[value] ?: value
}
