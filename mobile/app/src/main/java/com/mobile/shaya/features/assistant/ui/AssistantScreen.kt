package com.mobile.shaya.features.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.ConfirmDialog
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.LocalSyncStatus
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.ShayaScreen
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.SurfaceCard
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.util.Format
import com.mobile.shaya.features.assistant.data.dto.ConversationDto
import com.mobile.shaya.features.assistant.domain.ChatMessage
import com.mobile.shaya.features.assistant.domain.Suggestions

/** ≈ `ChatPage.tsx`: historial en una hoja inferior (como el drawer móvil de la web) e hilo con streaming. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen() {
    val vm = appViewModel { AssistantViewModel(it.assistantRepository) }
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val thread by vm.thread.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val online = LocalSyncStatus.current.online
    val snackbar = remember { SnackbarHostState() }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<ConversationDto?>(null) }
    var input by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    ShayaScreen(
        // El servicio pone el título tras el primer turno: llega con la lista
        title = conversations.data?.firstOrNull { it.id == thread.conversationId }?.title ?: thread.title ?: "Asistente",
        subtitle = if (thread.streaming) "Analizando datos…" else "Analítica del negocio en tiempo real",
        snackbarHostState = snackbar,
        actions = {
            IconButton(onClick = { showHistory = true }) { Icon(Icons.Default.History, contentDescription = "Conversaciones") }
            IconButton(onClick = vm::newConversation) { Icon(Icons.Default.Add, contentDescription = "Nueva conversación") }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    thread.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    thread.messages.isEmpty() && thread.notice != null ->
                        Notice(thread.notice!!, Tone.Warning, Modifier.align(Alignment.TopCenter).padding(16.dp))
                    thread.messages.isEmpty() -> EmptyThread(enabled = online && !thread.streaming, onPick = vm::send)
                    else -> Thread(thread.messages, thread.notice)
                }
            }
            if (!online) Notice("Sin conexión: el asistente responde con los datos del servidor. Puedes releer las conversaciones guardadas.", Tone.Warning, Modifier.padding(horizontal = 16.dp))
            Composer(
                value = input,
                onValueChange = { input = it },
                streaming = thread.streaming,
                enabled = online,
                onSend = { vm.send(input); input = "" },
                onStop = vm::stop,
            )
        }
    }

    if (showHistory) {
        ModalBottomSheet(onDismissRequest = { showHistory = false }) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Conversaciones", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.newConversation(); showHistory = false }) { Text("Nueva") }
                }
                val list = conversations.data.orEmpty()
                if (list.isEmpty()) {
                    Text(
                        if (conversations.isLoading) "Cargando…" else "Aún no hay conversaciones",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ListCard(
                                title = c.title ?: "Conversación sin título",
                                subtitle = Format.relative(Format.parse(c.updatedAt)?.toInstant()?.toEpochMilli() ?: 0),
                                lines = listOfNotNull(c.preview?.replace("**", "")?.replace("`", "")?.replace(Regex("\\s+"), " ")),
                                modifier = Modifier.weight(1f),
                                onClick = { vm.select(c); showHistory = false },
                            ) { if (c.id == thread.conversationId) StatusChip("Abierta", Tone.Success) }
                            if (online) {
                                IconButton(onClick = { toDelete = c }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar") }
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { c ->
        ConfirmDialog(
            title = "Eliminar conversación",
            text = "Se elimina «${c.title ?: "Conversación sin título"}» con todos sus mensajes. No se puede deshacer.",
            onConfirm = { vm.delete(c); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun EmptyThread(enabled: Boolean, onPick: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.SmartToy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
        Text("¿Qué quieres saber del negocio?", style = MaterialTheme.typography.titleMedium)
        Text(
            "Pregunta por ventas, clientes, inventario, procesos o gastos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Suggestions.forEach { q ->
            SurfaceCard(onClick = if (enabled) ({ onPick(q) }) else null) {
                Text(q, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Thread(messages: List<ChatMessage>, notice: String?) {
    val state = rememberLazyListState()
    // Sigue el final mientras llega la respuesta
    val last = messages.lastOrNull()
    LaunchedEffect(messages.size, last?.text?.length) { state.animateScrollToItem(messages.size) }
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (notice != null) item { Notice(notice, Tone.Warning) }
        items(messages, key = { it.key }) { Bubble(it) }
        item { Box(Modifier.size(1.dp)) }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        if (m.fromUser) {
            Text(
                m.text,
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        } else {
            SurfaceCard {
                m.steps.forEach { step ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (step.done) Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        else CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp)
                        Text(step.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                when {
                    m.text.isNotEmpty() -> Markdown(m.text)
                    m.streaming && m.steps.isEmpty() -> Text("Pensando…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                m.error?.let { Notice(it, Tone.Danger) }
                if (m.stopped) Text("Respuesta detenida", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    streaming: Boolean,
    enabled: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(if (enabled) "Pregunta sobre el negocio…" else "Sin conexión") },
            enabled = enabled && !streaming,
            maxLines = 4,
            shape = RoundedCornerShape(20.dp),
        )
        if (streaming) {
            IconButton(onClick = onStop) { Icon(Icons.Default.Stop, contentDescription = "Detener") }
        } else {
            IconButton(onClick = onSend, enabled = enabled && value.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
            }
        }
    }
}
