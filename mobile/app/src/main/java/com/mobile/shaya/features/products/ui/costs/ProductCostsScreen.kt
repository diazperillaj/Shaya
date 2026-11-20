package com.mobile.shaya.features.products.ui.costs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.InfoRow
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.products.data.dto.ProductExpenseDto
import java.math.BigDecimal

/** `PRODUCT_EXPENSE_CATEGORY_LABELS` de la web */
val ExpenseCategories = listOf(
    SelectOption("packaging", "Empaque"),
    SelectOption("label", "Etiqueta"),
    SelectOption("supplies", "Insumos"),
    SelectOption("other", "Otro"),
)

private fun categoryLabel(value: String) = ExpenseCategories.firstOrNull { it.value == value }?.label ?: value

/** ≈ `ProductExpenseFields` */
val ProductExpenseFields = listOf(
    FieldSpec("category", "Categoría", FieldType.Select, ExpenseCategories, required = true),
    FieldSpec("amount", "Valor por bolsa", FieldType.Money, required = true),
    FieldSpec("observations", "Observaciones", FieldType.TextArea),
)

/**
 * Costos fijos por bolsa de un producto (bolsa, etiqueta, válvula…), que
 * entran al costo unitario de cada lote (≈ `ProductExpensesModal.tsx`).
 */
@Composable
fun ProductCostsScreen(productId: Int, productName: String, isAdmin: Boolean) {
    val vm = appViewModel(key = "product-costs-$productId") {
        CrudViewModel(
            repository = it.productsRepository.expenses(productId),
            fields = ProductExpenseFields,
            searchText = { e: ProductExpenseDto -> "${categoryLabel(e.category)} ${e.observations.orEmpty()}" },
            defaults = mapOf("category" to "packaging"),
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val total = state.data.data.orEmpty().fold(BigDecimal.ZERO) { acc, e -> acc + e.amount }

    CrudScreen(
        title = "Costos por bolsa",
        subtitle = productName,
        entityName = "costo",
        isRoot = false,
        vm = vm,
        fields = ProductExpenseFields,
        canWrite = true,
        canDelete = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar costo",
        emptyText = "Este producto no tiene costos registrados",
        filters = {
            SurfaceCard {
                InfoRow("Total por bolsa", Format.cop(total), emphasize = true)
            }
        },
    ) { expense, onEdit ->
        ListCard(
            title = categoryLabel(expense.category),
            trailing = Format.cop(expense.amount),
            lines = listOfNotNull(expense.observations?.takeIf { it.isNotBlank() }),
            onClick = onEdit,
        )
    }
}
