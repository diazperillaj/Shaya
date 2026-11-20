package com.mobile.shaya.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobile.shaya.core.util.Format

/** Colores de series de la web (`SERIES_COLORS`), validados para daltonismo. */
val SeriesColors = listOf(
    Color(0xFF059669), Color(0xFFEA580C), Color(0xFF2A78D6),
    Color(0xFFC98500), Color(0xFF9085E9), Color(0xFFE11D48),
)

/** Tarjeta de gráfica (≈ `ChartCard` de la web). */
@Composable
fun ChartCard(title: String, subtitle: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SurfaceCard(modifier) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.padding(top = 8.dp)) { content() }
    }
}

data class BarRow(val label: String, val value: Double, val color: Color = SeriesColors[0], val valueLabel: String? = null)

/** Barras horizontales: una fila por categoría con su valor. */
@Composable
fun HorizontalBars(rows: List<BarRow>, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) {
        Text("Sin datos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val max = rows.maxOf { it.value }.takeIf { it > 0 } ?: 1.0
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(row.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.valueLabel ?: Format.number(row.value), style = MaterialTheme.typography.bodySmall)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((row.value / max).toFloat().coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(row.color, RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

data class BarSeries(val name: String, val color: Color, val values: List<Double>)

/** Columnas agrupadas por periodo (p. ej. entradas y salidas por mes), con leyenda. */
@Composable
fun GroupedColumns(labels: List<String>, series: List<BarSeries>, modifier: Modifier = Modifier, height: Int = 160) {
    if (labels.isEmpty()) {
        Text("Sin datos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val max = series.flatMap { it.values }.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height.dp)) {
            val groupWidth = size.width / labels.size
            val barWidth = (groupWidth * 0.7f) / series.size.coerceAtLeast(1)
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
            labels.indices.forEach { i ->
                series.forEachIndexed { s, serie ->
                    val value = serie.values.getOrElse(i) { 0.0 }
                    val barHeight = (value / max * size.height).toFloat()
                    val x = i * groupWidth + groupWidth * 0.15f + s * barWidth
                    drawRoundRect(
                        color = serie.color,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth * 0.9f, barHeight),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            series.forEach { Legend(it.name, it.color) }
        }
    }
}

@Composable
fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** Barra de progreso de una existencia (lo que queda frente a lo que entró). */
@Composable
fun StockBar(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Box(modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(3.dp))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color, RoundedCornerShape(3.dp)))
    }
}
