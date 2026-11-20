package com.mobile.shaya.core.crud

/**
 * Campo de un formulario declarativo (≈ `TableField` de `models/common.ts` en
 * la web): cada módulo describe sus campos y el formulario se arma solo.
 */
enum class FieldType { Text, TextArea, Digits, Phone, Email, Number, Decimal, Money, Password, Select, Checkbox, Date }

data class SelectOption(val value: String, val label: String)

data class FieldSpec(
    val key: String,
    val label: String,
    val type: FieldType = FieldType.Text,
    val options: List<SelectOption> = emptyList(),
    val required: Boolean = false,
    val minLength: Int? = null,
    /** Solo al crear (p. ej. la contraseña obligatoria) */
    val requiredOnCreate: Boolean = false,
    val hint: String? = null,
)

/** Valores del formulario como texto, igual que los inputs de la web. */
typealias FormValues = Map<String, String>

fun FormValues.text(key: String): String = this[key].orEmpty().trim()
fun FormValues.textOrNull(key: String): String? = text(key).ifBlank { null }
fun FormValues.flag(key: String): Boolean = this[key] == "true"
fun FormValues.int(key: String): Int? = text(key).toBigDecimalOrNull()?.toInt()
fun FormValues.decimal(key: String): java.math.BigDecimal? = text(key).toBigDecimalOrNull()

private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/**
 * Valida con las mismas reglas de los esquemas del backend (`schemas/person.py`,
 * longitudes mínimas), para avisar antes de enviar.
 */
fun validate(fields: List<FieldSpec>, values: FormValues, creating: Boolean): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    for (field in fields) {
        val value = values.text(field.key)
        val required = field.required || (creating && field.requiredOnCreate)
        if (value.isEmpty()) {
            if (required && field.type != FieldType.Checkbox) errors[field.key] = "Campo obligatorio"
            continue
        }
        val minLength = field.minLength
        val error = when {
            minLength != null && value.length < minLength -> "Debe tener al menos $minLength caracteres"
            field.type == FieldType.Digits && !value.all(Char::isDigit) -> "Solo números"
            field.type == FieldType.Phone && !Regex("^\\d{10}$").matches(value) -> "Debe tener 10 dígitos"
            field.type == FieldType.Email && !EMAIL.matches(value) -> "Correo inválido"
            field.type in setOf(FieldType.Number, FieldType.Decimal, FieldType.Money) &&
                value.toBigDecimalOrNull() == null -> "Número inválido"
            else -> null
        }
        if (error != null) errors[field.key] = error
    }
    return errors
}
