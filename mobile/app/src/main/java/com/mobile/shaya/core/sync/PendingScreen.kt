package com.mobile.shaya.core.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.designsystem.components.EmptyState
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.OutboxCard
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PendingViewModel(private val outbox: OutboxRepository) : ViewModel() {
    val entries: StateFlow<List<OutboxEntry>> =
        outbox.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun retry(id: String) = viewModelScope.launch { outbox.retry(id) }
    fun discard(id: String) = viewModelScope.launch { outbox.discard(id) }
    fun clearDone() = viewModelScope.launch { outbox.clearDone() }
    fun syncNow() = outbox.syncNow()
}

/** Cola de envíos: lo registrado sin conexión y su estado. */
@Composable
fun PendingScreen() {
    val vm = appViewModel { PendingViewModel(it.outbox) }
    val entries by vm.entries.collectAsStateWithLifecycle()
    val status = LocalSyncStatus.current

    ShayaScreen(
        title = "Envíos pendientes",
        isRoot = false,
        actions = {
            IconButton(onClick = vm::syncNow) { Icon(Icons.Default.Sync, contentDescription = "Sincronizar ahora") }
            IconButton(onClick = { vm.clearDone() }) { Icon(Icons.Default.ClearAll, contentDescription = "Quitar enviados") }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Notice(
                    when {
                        !status.online -> "Sin conexión. Lo pendiente se enviará solo cuando vuelva la red."
                        status.pending > 0 -> "Enviando lo pendiente…"
                        status.failed > 0 ->
                            "El servidor rechazó ${if (status.failed == 1) "un registro" else "${status.failed} registros"}: revisa el motivo y reinténtalo o descártalo."
                        else -> "Todo lo registrado sin conexión ya se envió."
                    },
                    when {
                        !status.online || status.failed > 0 -> Tone.Warning
                        else -> Tone.Info
                    },
                )
            }
            if (entries.isEmpty()) item { EmptyState("No hay envíos en la cola") }
            items(entries, key = { it.id }) { entry ->
                OutboxCard(entry, onRetry = { vm.retry(entry.id) }, onDiscard = { vm.discard(entry.id) })
            }
        }
    }
}
