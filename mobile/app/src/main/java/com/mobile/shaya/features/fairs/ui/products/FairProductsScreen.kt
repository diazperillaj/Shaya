package com.mobile.shaya.features.fairs.ui.products

import androidx.compose.runtime.Composable
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.fairs.data.dto.FairProductDto

private val FairProductFields = listOf(
    FieldSpec("name", "Nombre", required = true),
    FieldSpec("default_price", "Precio por defecto", FieldType.Money, required = true),
)

/** Productos propios de las ferias (café preparado, galletas…), con su precio por defecto. */
@Composable
fun FairProductsScreen(isAdmin: Boolean) {
    val vm = appViewModel(key = "fair-products") {
        CrudViewModel(it.fairsRepository.productsCrud, FairProductFields, { p: FairProductDto -> p.name })
    }
    CrudScreen(
        title = "Productos de feria",
        entityName = "producto",
        isRoot = false,
        vm = vm,
        fields = FairProductFields,
        canWrite = true,
        canDelete = isAdmin,
        itemKey = { it.id },
        emptyText = "No hay productos de feria",
    ) { product, onEdit ->
        ListCard(title = product.name, trailing = Format.cop(product.defaultPrice), onClick = onEdit)
    }
}
