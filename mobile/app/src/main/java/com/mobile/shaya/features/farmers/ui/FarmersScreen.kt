package com.mobile.shaya.features.farmers.ui

import androidx.compose.runtime.Composable
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.model.PersonFields
import com.mobile.shaya.core.model.formatPhone
import com.mobile.shaya.features.farmers.data.dto.FarmerDto

/** ≈ `farmers/models/fields.ts` (el backend exige 4 caracteres en finca, vereda y municipio) */
val FarmerFields = listOf(
    PersonFields.name,
    PersonFields.document,
    FieldSpec("farm_name", "Finca", required = true, minLength = 4),
    FieldSpec("village", "Vereda", required = true, minLength = 4),
    FieldSpec("municipality", "Municipio", required = true, minLength = 4),
    PersonFields.email,
    PersonFields.phone,
    PersonFields.observation,
)

/** ≈ `FarmersPage.tsx` */
@Composable
fun FarmersScreen(isAdmin: Boolean) {
    val vm = appViewModel {
        CrudViewModel(
            repository = it.farmersRepository,
            fields = FarmerFields,
            searchText = { f: FarmerDto ->
                listOfNotNull(f.person.fullName, f.person.document, f.farmName, f.village, f.municipality).joinToString(" ")
            },
        )
    }
    CrudScreen(
        title = "Caficultores",
        entityName = "caficultor",
        vm = vm,
        fields = FarmerFields,
        canWrite = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar por nombre, finca, vereda…",
        emptyText = "No hay caficultores",
    ) { farmer, onEdit ->
        ListCard(
            title = farmer.person.fullName,
            subtitle = "Finca ${farmer.farmName}",
            lines = listOfNotNull(
                "${farmer.village} · ${farmer.municipality}",
                farmer.person.document?.let { "Doc. $it" },
                farmer.person.phone?.let { "Tel. ${formatPhone(it)}" },
                farmer.person.email,
            ),
            onClick = onEdit,
        )
    }
}
