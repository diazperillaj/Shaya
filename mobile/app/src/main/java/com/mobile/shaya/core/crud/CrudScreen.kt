package com.mobile.shaya.core.crud

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.ConfirmDialog
import com.mobile.shaya.core.designsystem.components.DataList
import com.mobile.shaya.core.designsystem.components.FormSheet
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.OutboxCard
import androidx.compose.foundation.lazy.items
import com.mobile.shaya.core.designsystem.components.ShayaScreen


/**
 * Pantalla completa de un catálogo: lista con buscador, botón para crear y
 * hoja de formulario para crear, editar y eliminar (solo si [canWrite]).
 */
@Composable
fun <T> CrudScreen(
    title: String,
    vm: CrudViewModel<T>,
    fields: List<FieldSpec>,
    canWrite: Boolean,
    itemKey: (T) -> Any,
    modifier: Modifier = Modifier,
    /** Algunos módulos dejan editar a todo el personal pero eliminar solo al administrador */
    canDelete: Boolean = canWrite,
    entityName: String = title,
    isRoot: Boolean = true,
    subtitle: String? = null,
    searchPlaceholder: String = "Buscar",
    emptyText: String = "No hay registros",
    actions: @Composable RowScope.() -> Unit = {},
    filters: (@Composable () -> Unit)? = null,
    /** Campos según el modo (p. ej. la contraseña solo al crear) */
    fieldsFor: (editing: Boolean) -> List<FieldSpec> = { fields },
    itemContent: @Composable (item: T, onEdit: (() -> Unit)?) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val form by vm.form.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }

    // Cada vez que se abre la pantalla: muestra la copia local y la actualiza
    LaunchedEffect(Unit) { vm.refresh() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    ShayaScreen(
        title = title,
        subtitle = subtitle,
        isRoot = isRoot,
        actions = actions,
        snackbarHostState = snackbar,
        floatingActionButton = {
            if (canWrite) {
                ExtendedFloatingActionButton(
                    onClick = vm::openCreate,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nuevo") },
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
            key = itemKey,
            query = state.query,
            onQueryChange = vm::onQuery,
            searchPlaceholder = searchPlaceholder,
            emptyText = emptyText,
            contentPadding = padding,
            modifier = modifier,
            header = {
                if (filters != null) item(key = "filters") { filters() }
                items(pending, key = { "pending-" + it.id }) { entry ->
                    OutboxCard(entry, onRetry = { vm.retryPending(entry.id) }, onDiscard = { vm.discardPending(entry.id) })
                }
            },
        ) { item ->
            itemContent(item, if (canWrite) ({ vm.openEdit(item) }) else null)
        }
    }

    form?.let { current ->
        FormSheet(
            title = if (current.isEditing) "Editar $entityName" else "Nuevo $entityName",
            onDismiss = vm::closeForm,
            onSubmit = { vm.submit(online) },
            submitting = current.submitting,
            submitEnabled = online || (!current.isEditing && vm.queuesCreate),
            error = current.error,
            notice = when {
                online -> null
                !current.isEditing && vm.queuesCreate -> "Sin conexión: se guardará en el celular y se enviará cuando vuelva la red."
                else -> "Sin conexión: esta operación requiere red."
            },
        ) {
            DynamicForm(fieldsFor(current.isEditing), current.values, current.errors, vm::onFieldChange)
            if (current.isEditing && canDelete) {
                Row(Modifier.fillMaxWidth()) {
                    TextButton(onClick = vm::askDelete, enabled = online && !current.submitting) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (current.confirmDelete) {
            ConfirmDialog(
                title = "Eliminar $entityName",
                text = "Esta acción no se puede deshacer.",
                onConfirm = vm::delete,
                onDismiss = vm::cancelDelete,
            )
        }
    }
}
