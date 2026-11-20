package com.mobile.shaya.features.products.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.features.products.data.dto.ProductDto

val ProductTypes = listOf(
    SelectOption("processed", "Procesado"),
    SelectOption("parchment", "Pergamino"),
    SelectOption("other", "Otro"),
)

fun productTypeLabel(type: String) = ProductTypes.firstOrNull { it.value == type }?.label ?: type

/** ≈ `products/models/fields.ts` */
val ProductFields = listOf(
    FieldSpec("name", "Nombre", required = true, minLength = 4),
    FieldSpec("quantity", "Cantidad (gramos)", FieldType.Number, required = true),
    FieldSpec("type", "Tipo", FieldType.Select, ProductTypes, required = true),
    FieldSpec("description", "Descripción", FieldType.TextArea),
    FieldSpec(
        "generates_inventory", "Genera inventario", FieldType.Checkbox,
        hint = "Al procesarse crea un lote de café tostado",
    ),
)

/** ≈ `ProductsPage.tsx`: catálogo de presentaciones y sus costos por bolsa. */
@Composable
fun ProductsScreen(isAdmin: Boolean, onOpenCosts: (ProductDto) -> Unit) {
    val vm = appViewModel {
        CrudViewModel(
            repository = it.productsRepository,
            fields = ProductFields,
            searchText = { p: ProductDto -> "${p.name} ${p.description.orEmpty()} ${productTypeLabel(p.type)}" },
            defaults = mapOf("type" to "processed", "generates_inventory" to "true"),
        )
    }
    CrudScreen(
        title = "Productos",
        entityName = "producto",
        vm = vm,
        fields = ProductFields,
        canWrite = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar producto",
        emptyText = "No hay productos",
    ) { product, onEdit ->
        ListCard(
            title = product.name,
            trailing = "${product.quantity} g",
            lines = listOfNotNull(product.description?.takeIf { it.isNotBlank() }),
            onClick = onEdit,
        ) {
            StatusChip(productTypeLabel(product.type), if (product.type == "processed") Tone.Success else Tone.Neutral)
            if (product.generatesInventory != false) StatusChip("Genera inventario", Tone.Info)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onOpenCosts(product) }) {
                Icon(Icons.Default.RequestQuote, contentDescription = null)
                Text(" Costos")
            }
        }
    }
}
