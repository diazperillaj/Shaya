package com.mobile.shaya.features.expenses.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.OfflineSupport
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.designsystem.components.DateField
import com.mobile.shaya.core.designsystem.components.DropdownField
import com.mobile.shaya.core.designsystem.components.KpiCard
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appContainer
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.expenses.data.ExpensesRepository
import com.mobile.shaya.features.expenses.data.dto.ExpenseDto
import java.math.BigDecimal

/** ≈ `ExpenseFormModal.tsx` */
private fun expenseFields(categories: List<SelectOption>, methods: List<SelectOption>) = listOf(
    FieldSpec("expense_date", "Fecha", FieldType.Date, required = true),
    FieldSpec("amount", "Valor", FieldType.Money, required = true),
    FieldSpec("category", "Categoría", FieldType.Select, categories, required = true),
    FieldSpec("payment_method", "Método de pago", FieldType.Select, methods),
    FieldSpec("description", "Motivo", FieldType.TextArea, required = true),
)

private fun validateExpense(values: FormValues, @Suppress("UNUSED_PARAMETER") creating: Boolean): Map<String, String> =
    values.decimal("amount")?.takeIf { it <= BigDecimal.ZERO }?.let { mapOf("amount" to "Debe ser mayor a 0") } ?: emptyMap()

/**
 * ≈ `ExpensesPage.tsx`: gastos generales con filtros por categoría y fechas.
 * Registrar un gasto funciona sin conexión; editar y eliminar son del administrador.
 */
@Composable
fun ExpensesScreen(isAdmin: Boolean, onOpenCategories: () -> Unit, onOpenPaymentMethods: () -> Unit) {
    val container = appContainer()
    val categories by container.catalog.expenseCategories.data.collectAsState(initial = null)
    val methods by container.catalog.paymentMethods.data.collectAsState(initial = null)
    LaunchedEffect(Unit) {
        container.catalog.expenseCategories.refresh()
        container.catalog.paymentMethods.refresh()
    }
    val categoryOptions = categories?.data.orEmpty().map { SelectOption(it.id.toString(), it.name) }
    val methodOptions = methods?.data.orEmpty().map { SelectOption(it.id.toString(), it.name) }

    val vm = appViewModel {
        CrudViewModel(
            repository = it.expensesRepository,
            fields = expenseFields(emptyList(), emptyList()),
            searchText = { e: ExpenseDto -> "${e.description} ${e.category?.name.orEmpty()} ${e.process?.invoiceNumber.orEmpty()}" },
            defaults = mapOf("expense_date" to Format.todayIso()),
            offline = OfflineSupport(it.outbox, it.syncEvents, ExpensesRepository.FEATURE),
            extraValidation = ::validateExpense,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var categoryFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(categoryFilter, from, to) {
        vm.setFilter { e: ExpenseDto ->
            (categoryFilter == null || e.categoryId == categoryFilter) &&
                (from.isBlank() || e.expenseDate >= from) && (to.isBlank() || e.expenseDate <= to)
        }
    }
    val total = state.items.fold(BigDecimal.ZERO) { acc, e -> acc + e.amount }

    CrudScreen(
        title = "Gastos",
        entityName = "gasto",
        vm = vm,
        fields = expenseFields(categoryOptions, methodOptions),
        canWrite = true,
        canDelete = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar motivo…",
        emptyText = "No hay gastos con estos filtros",
        actions = {
            IconButton(onClick = onOpenCategories) { Icon(Icons.Default.Category, contentDescription = "Categorías de gastos") }
            IconButton(onClick = onOpenPaymentMethods) { Icon(Icons.Default.CreditCard, contentDescription = "Métodos de pago") }
        },
        filters = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiCard("Total", Format.cop(total), hint = "${state.items.size} gasto${if (state.items.size == 1) "" else "s"}")
                val allCategories = listOf(SelectOption("", "Todas las categorías")) + categoryOptions
                DropdownField(
                    "Categoría", allCategories,
                    allCategories.firstOrNull { it.value == (categoryFilter?.toString() ?: "") },
                    { it.label }, { categoryFilter = it.value.toIntOrNull() },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField("Desde", from, { from = it }, Modifier.weight(1f), clearable = true)
                    DateField("Hasta", to, { to = it }, Modifier.weight(1f), clearable = true)
                }
            }
        },
    ) { expense, onEdit ->
        ListCard(
            title = expense.description,
            subtitle = Format.date(expense.expenseDate),
            trailing = Format.cop(expense.amount),
            lines = listOfNotNull(expense.paymentMethod?.name?.let { "Pago: $it" }),
            // Editar es del administrador; el resto del personal solo registra
            onClick = onEdit.takeIf { isAdmin },
        ) {
            StatusChip(expense.category?.name ?: "Sin categoría", Tone.Neutral)
            expense.process?.let { StatusChip("Proceso ${it.invoiceNumber}", Tone.Info) }
        }
    }
}
