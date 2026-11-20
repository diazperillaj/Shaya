package com.mobile.shaya.features.expenses.ui.catalogs

import androidx.compose.runtime.Composable
import com.mobile.shaya.core.catalog.NamedOption
import com.mobile.shaya.core.crud.CrudRepository
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.di.AppContainer
import com.mobile.shaya.core.di.appViewModel

private val NameField = listOf(FieldSpec("name", "Nombre", required = true))

/**
 * ≈ `CatalogModal.tsx`: categorías de gastos o métodos de pago. Todo el
 * personal crea y edita; eliminar es del administrador.
 */
@Composable
fun NamedCatalogScreen(
    title: String,
    entityName: String,
    key: String,
    isAdmin: Boolean,
    repository: (AppContainer) -> CrudRepository<NamedOption>,
) {
    val vm = appViewModel(key = key) {
        CrudViewModel(repository = repository(it), fields = NameField, searchText = { o: NamedOption -> o.name })
    }
    CrudScreen(
        title = title,
        entityName = entityName,
        isRoot = false,
        vm = vm,
        fields = NameField,
        canWrite = true,
        canDelete = isAdmin,
        itemKey = { it.id },
        emptyText = "No hay registros",
    ) { option, onEdit ->
        ListCard(title = option.name, onClick = onEdit)
    }
}
