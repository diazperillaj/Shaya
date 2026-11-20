package com.mobile.shaya.features.processes.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.cache.DataState
import com.mobile.shaya.core.cache.Loader
import com.mobile.shaya.core.catalog.CatalogRepository
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.FormValues
import com.mobile.shaya.core.crud.decimal
import com.mobile.shaya.core.crud.int
import com.mobile.shaya.core.crud.text
import com.mobile.shaya.core.crud.validate
import com.mobile.shaya.core.network.ApiResult
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.processes.data.ProcessesRepository
import com.mobile.shaya.features.processes.data.dto.ProcessCostsDto
import com.mobile.shaya.features.processes.data.dto.ProcessDto
import com.mobile.shaya.features.processes.data.dto.ProcessExpenseCreateDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal

/** Formulario de gasto del proceso (transporte, mano de obra…) */
data class ExpenseFormState(
    val values: FormValues = mapOf("expense_date" to Format.todayIso()),
    val errors: Map<String, String> = emptyMap(),
    val saving: Boolean = false,
    val error: String? = null,
)

data class ProcessDetailUiState(
    val process: ProcessDto? = null,
    val processes: DataState<List<ProcessDto>> = DataState(),
    val costs: DataState<ProcessCostsDto> = DataState(),
    val confirmDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
    val expenseForm: ExpenseFormState? = null,
    val message: String? = null,
)

/** ≈ `ProcessModal.tsx`: datos del proceso, resumen financiero, costos y gastos */
class ProcessDetailViewModel(
    private val repository: ProcessesRepository,
    private val catalog: CatalogRepository,
    private val id: Int,
) : ViewModel() {

    private val processes = Loader(viewModelScope, repository.list)
    private val costs = Loader(viewModelScope, repository.costs(id))
    private val local = MutableStateFlow(ProcessDetailUiState())

    val state: StateFlow<ProcessDetailUiState> = combine(processes.state, costs.state, local) { list, c, l ->
        l.copy(processes = list, process = list.data?.firstOrNull { it.id == id }, costs = c)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProcessDetailUiState())

    fun refresh() {
        processes.refresh()
        costs.refresh()
        viewModelScope.launch { catalog.expenseCategories.refresh() }
        viewModelScope.launch { catalog.paymentMethods.refresh() }
    }

    fun askDelete(ask: Boolean) = local.update { it.copy(confirmDelete = ask) }
    fun consumeMessage() = local.update { it.copy(message = null) }

    fun delete() {
        local.update { it.copy(confirmDelete = false, deleting = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.delete(id)) {
                is ApiResult.Success -> {
                    repository.list.refresh()
                    local.update { it.copy(deleting = false, deleted = true) }
                }
                is ApiResult.Failure -> local.update { it.copy(deleting = false, error = result.error.message) }
            }
        }
    }

    fun openExpense() = local.update { it.copy(expenseForm = ExpenseFormState()) }
    fun closeExpense() = local.update { it.copy(expenseForm = null) }
    fun onExpenseField(key: String, value: String) = local.update {
        it.copy(expenseForm = it.expenseForm?.copy(values = it.expenseForm.values + (key to value), errors = it.expenseForm.errors - key, error = null))
    }

    fun saveExpense(fields: List<FieldSpec>) {
        val form = local.value.expenseForm ?: return
        val errors = validate(fields, form.values, creating = true).toMutableMap()
        form.values.decimal("amount")?.let { if (it <= BigDecimal.ZERO) errors["amount"] = "Debe ser mayor a 0" }
        if (errors.isNotEmpty()) {
            local.update { it.copy(expenseForm = form.copy(errors = errors)) }
            return
        }
        local.update { it.copy(expenseForm = form.copy(saving = true)) }
        viewModelScope.launch {
            val body = ProcessExpenseCreateDto(
                expenseDate = form.values.text("expense_date"),
                amount = form.values.decimal("amount")!!,
                categoryId = form.values.int("category")!!,
                paymentMethodId = form.values.int("payment_method"),
                description = form.values.text("description"),
            )
            when (val result = repository.addExpense(id, body)) {
                is ApiResult.Success -> {
                    costs.refresh()
                    catalog.roastedLots.refresh()
                    local.update { it.copy(expenseForm = null, message = "Gasto agregado: el costo de los lotes se recalculó") }
                }
                is ApiResult.Failure -> local.update { it.copy(expenseForm = form.copy(saving = false, error = result.error.message)) }
            }
        }
    }

    companion object {
        fun expenseFields(categories: List<com.mobile.shaya.core.crud.SelectOption>, methods: List<com.mobile.shaya.core.crud.SelectOption>) = listOf(
            FieldSpec("expense_date", "Fecha", FieldType.Date, required = true),
            FieldSpec("amount", "Valor", FieldType.Money, required = true),
            FieldSpec("category", "Categoría", FieldType.Select, categories, required = true),
            FieldSpec("payment_method", "Método de pago", FieldType.Select, methods),
            FieldSpec("description", "Motivo", FieldType.TextArea, required = true),
        )
    }
}
