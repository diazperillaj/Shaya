package com.mobile.shaya.features.fairs.ui.list

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.crud.DynamicForm
import com.mobile.shaya.core.designsystem.components.DataList
import com.mobile.shaya.core.designsystem.components.FormSheet
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import java.math.BigDecimal

@Composable
fun FairsScreen(isAdmin: Boolean, onOpen: (Int) -> Unit, onOpenProducts: () -> Unit) {
    val vm = appViewModel { FairsViewModel(it.fairsRepository, it.syncEvents) }
    val state by vm.state.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    ShayaScreen(
        title = "Ferias",
        subtitle = "Ventas en punto móvil",
        snackbarHostState = snackbar,
        actions = {
            IconButton(onClick = onOpenProducts) { Icon(Icons.Default.LocalCafe, contentDescription = "Productos de feria") }
        },
        floatingActionButton = {
            if (isAdmin && online) {
                ExtendedFloatingActionButton(
                    onClick = vm::openCreate,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nueva feria") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        DataList(
            state = state.data,
            items = state.items,
            onRefresh = vm::refresh,
            key = { it.id },
            query = state.query,
            onQueryChange = vm::onQuery,
            searchPlaceholder = "Buscar feria…",
            emptyText = "No hay ferias",
            contentPadding = padding,
        ) { fair ->
            val sales = fair.fairSales.fold(BigDecimal.ZERO) { acc, s -> acc + s.total }
            ListCard(
                title = fair.name,
                subtitle = listOfNotNull(fair.location, Format.date(fair.startDatetime)).joinToString(" · "),
                trailing = Format.cop(sales),
                lines = listOf(
                    "${fair.fairSales.size} ventas · ${fair.expenses.size} gastos · ${fair.inventory.sumOf { it.remainingQuantity }} bolsas en feria",
                ),
                onClick = { onOpen(fair.id) },
            ) {
                StatusChip(if (fair.isOpen) "Abierta" else "Cerrada", if (fair.isOpen) Tone.Success else Tone.Neutral)
            }
        }
    }

    state.form?.let { form ->
        FormSheet(
            title = if (form.isEditing) "Editar feria" else "Nueva feria",
            onDismiss = vm::closeForm,
            onSubmit = vm::submit,
            submitting = form.submitting,
            submitEnabled = online,
            error = form.error,
            notice = if (!online) "Sin conexión: abrir o editar una feria requiere red." else null,
        ) {
            DynamicForm(FairFields, form.values, form.errors, vm::onField)
        }
    }
}
