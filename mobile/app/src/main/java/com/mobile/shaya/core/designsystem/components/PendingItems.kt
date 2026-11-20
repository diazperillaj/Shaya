package com.mobile.shaya.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobile.shaya.core.database.OutboxEntry
import com.mobile.shaya.core.sync.OutboxState
import com.mobile.shaya.core.util.Format

/** Envío de la cola, como tarjeta: pendiente, enviando, enviado o con error. */
@Composable
fun OutboxCard(
    entry: OutboxEntry,
    onRetry: (() -> Unit)? = null,
    onDiscard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(entry.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            OutboxChip(entry.state)
        }
        Text(
            "Registrado ${Format.relative(entry.createdAt)}" +
                if (entry.attempts > 0) " · ${entry.attempts} intento(s)" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (entry.lastError != null && entry.state != OutboxState.DONE) {
            Text(entry.lastError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (entry.state == OutboxState.FAILED && (onRetry != null || onDiscard != null)) {
            Row {
                if (onRetry != null) TextButton(onClick = onRetry) { Text("Reintentar") }
                if (onDiscard != null) {
                    TextButton(onClick = onDiscard) { Text("Descartar", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
fun OutboxChip(state: String) {
    when (state) {
        OutboxState.PENDING -> StatusChip("Pendiente", Tone.Warning)
        OutboxState.SENDING -> StatusChip("Enviando", Tone.Info)
        OutboxState.DONE -> StatusChip("Enviado", Tone.Success)
        OutboxState.FAILED -> StatusChip("Error", Tone.Danger)
    }
}
