package com.mobile.shaya.core.crud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mobile.shaya.core.designsystem.components.DateField
import com.mobile.shaya.core.designsystem.components.DropdownField
import com.mobile.shaya.core.designsystem.components.MoneyInput
import com.mobile.shaya.core.designsystem.components.NumberInput
import com.mobile.shaya.core.designsystem.components.SwitchField
import com.mobile.shaya.core.designsystem.components.TextInput

/** Formulario a partir de [FieldSpec] (≈ el `Modal` genérico de la web). */
@Composable
fun DynamicForm(
    fields: List<FieldSpec>,
    values: FormValues,
    errors: Map<String, String>,
    onChange: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        fields.forEach { field ->
            val value = values[field.key].orEmpty()
            val error = errors[field.key]
            val change: (String) -> Unit = { onChange(field.key, it) }
            when (field.type) {
                FieldType.Select -> {
                    // Un valor guardado que no está entre las opciones (datos históricos) se conserva
                    val options = if (value.isNotBlank() && field.options.none { it.value == value })
                        field.options + SelectOption(value, value) else field.options
                    DropdownField(
                    label = field.label,
                    options = options,
                    selected = options.firstOrNull { it.value == value },
                    optionLabel = { it.label },
                    onSelect = { change(it.value) },
                    error = error,
                    )
                }
                FieldType.Checkbox -> SwitchField(
                    label = field.label,
                    checked = value == "true",
                    onCheckedChange = { change(it.toString()) },
                    description = field.hint,
                )
                FieldType.Date -> DateField(field.label, value, change, error = error)
                FieldType.Money -> MoneyInput(field.label, value, change, error = error)
                FieldType.Number -> NumberInput(field.label, value, change, error = error, decimals = false, supportingText = field.hint)
                FieldType.Decimal -> NumberInput(field.label, value, change, error = error, supportingText = field.hint)
                else -> TextInput(
                    label = field.label,
                    value = value,
                    onValueChange = change,
                    error = error,
                    supportingText = field.hint,
                    singleLine = field.type != FieldType.TextArea,
                    password = field.type == FieldType.Password,
                    keyboardType = when (field.type) {
                        FieldType.Digits, FieldType.Phone -> KeyboardType.Number
                        FieldType.Email -> KeyboardType.Email
                        FieldType.Password -> KeyboardType.Password
                        else -> KeyboardType.Text
                    },
                )
            }
        }
    }
}
