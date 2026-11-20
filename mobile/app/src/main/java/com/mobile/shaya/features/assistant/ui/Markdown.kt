package com.mobile.shaya.features.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * Markdown ligero de las respuestas (≈ `Markdown.tsx`): lo que el prompt del
 * asistente permite emitir — negrilla, código, listas, títulos y tablas.
 * Todo se dibuja como texto.
 */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    val lines = text.lines()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                isTableRow(trimmed) -> {
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && isTableRow(lines[i].trim())) {
                        if (!isTableSeparator(lines[i])) rows += splitRow(lines[i])
                        i++
                    }
                    Table(rows)
                    continue
                }
                trimmed.startsWith("#") -> Text(
                    inline(trimmed.trimStart('#').trim()),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Regex("^[-*•] ").containsMatchIn(trimmed) -> Row {
                    Text("•  ", style = MaterialTheme.typography.bodyMedium)
                    Text(inline(trimmed.drop(2)), style = MaterialTheme.typography.bodyMedium)
                }
                Regex("^\\d+[.)] ").containsMatchIn(trimmed) -> {
                    val number = trimmed.substringBefore(' ')
                    Row {
                        Text("$number ", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(inline(trimmed.substringAfter(' ')), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                trimmed.isNotEmpty() -> Text(inline(trimmed), style = MaterialTheme.typography.bodyMedium)
            }
            i++
        }
    }
}

@Composable
private fun Table(rows: List<List<String>>) {
    if (rows.isEmpty()) return
    Column(
        Modifier
            .horizontalScroll(rememberScrollState())
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(8.dp),
    ) {
        rows.forEachIndexed { r, cells ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 3.dp)) {
                cells.forEach { cell ->
                    Text(
                        inline(cell),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.width(110.dp),
                    )
                }
            }
            if (r == 0) HorizontalDivider()
        }
    }
}

/** **negrilla** y `código` dentro de una línea */
private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    Regex("\\*\\*([^*]+)\\*\\*|`([^`]+)`").findAll(text).forEach { m ->
        append(text.substring(last, m.range.first))
        val bold = m.groups[1]?.value
        if (bold != null) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
        else withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(m.groups[2]?.value.orEmpty()) }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

private fun isTableRow(line: String) = line.startsWith("|")
private fun isTableSeparator(line: String) = line.contains('-') && Regex("^\\s*\\|?[\\s:-]+\\|[\\s|:-]*$").matches(line)
private fun splitRow(line: String) = line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }
