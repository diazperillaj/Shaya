package com.mobile.shaya.features.customers.ui

import androidx.compose.runtime.Composable
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.model.PersonFields
import com.mobile.shaya.core.model.formatPhone
import com.mobile.shaya.features.customers.data.dto.CustomerDto

/** Campos del formulario (≈ `customers/models/fields.ts`). */
val CustomerFields = listOf(
    PersonFields.name,
    PersonFields.document,
    FieldSpec(
        "customerType", "Tipo de cliente", FieldType.Select, required = true,
        options = listOf(SelectOption("Minorista", "Minorista"), SelectOption("Mayorista", "Mayorista")),
    ),
    FieldSpec("address", "Dirección", minLength = 2),
    FieldSpec("city", "Ciudad", required = true, minLength = 2),
    PersonFields.email,
    PersonFields.phone,
    PersonFields.observation,
)

/** ≈ `CustomersPage.tsx`: todos los consultan, solo el administrador los edita. */
@Composable
fun CustomersScreen(isAdmin: Boolean) {
    val vm = appViewModel {
        CrudViewModel(
            repository = it.customersRepository,
            fields = CustomerFields,
            searchText = { c: CustomerDto ->
                listOfNotNull(c.person.fullName, c.person.document, c.person.email, c.city, c.address).joinToString(" ")
            },
            defaults = mapOf("customerType" to "Minorista"),
        )
    }
    CrudScreen(
        title = "Clientes",
        entityName = "cliente",
        vm = vm,
        fields = CustomerFields,
        canWrite = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar por nombre, documento, ciudad…",
        emptyText = "No hay clientes",
    ) { customer, onEdit ->
        ListCard(
            title = customer.person.fullName,
            subtitle = listOfNotNull(customer.person.document?.let { "Doc. $it" }, customer.city).joinToString(" · "),
            lines = listOfNotNull(
                customer.person.phone?.let { "Tel. ${formatPhone(it)}" },
                customer.person.email,
                customer.address,
                customer.person.observation?.takeIf { it.isNotBlank() },
            ),
            onClick = onEdit,
        ) {
            StatusChip(customer.customerType, if (customer.customerType == "Mayorista") Tone.Info else Tone.Neutral)
        }
    }
}
