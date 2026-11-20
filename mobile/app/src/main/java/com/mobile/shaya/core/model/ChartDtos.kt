package com.mobile.shaya.core.model

import kotlinx.serialization.Serializable

/**
 * Formato de gráficas que comparte el backend (≈ `components/charts/chartData` de la web):
 * etiquetas en el eje y una o varias series con un valor por etiqueta.
 */
@Serializable
data class ChartSeriesDto(val name: String, val data: List<Double>)

@Serializable
data class BarChartDto(val labels: List<String> = emptyList(), val series: List<ChartSeriesDto> = emptyList()) {
    /** Serie por nombre (o por prefijo, p. ej. «Ingresos» encuentra «Ingresos ($)») */
    fun series(prefix: String): List<Double> = series.firstOrNull { it.name.startsWith(prefix) }?.data.orEmpty()

    fun value(series: List<Double>, index: Int): Double = series.getOrElse(index) { 0.0 }
}

@Serializable
data class PieChartDto(val labels: List<String> = emptyList(), val data: List<Double> = emptyList())
