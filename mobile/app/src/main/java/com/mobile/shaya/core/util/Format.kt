package com.mobile.shaya.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formatos de la web (es-CO): pesos sin decimales, fechas dd/mm/aaaa, hora de Bogotá. */
object Format {
    val LOCALE: Locale = Locale.forLanguageTag("es-CO")
    val BOGOTA: ZoneId = ZoneId.of("America/Bogota")

    private val integer = NumberFormat.getIntegerInstance(LOCALE)
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE)
    private val dateTimeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", LOCALE)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", LOCALE)

    /** $ 40.000 */
    fun cop(value: BigDecimal?): String =
        "$ " + integer.format((value ?: BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP))

    fun cop(value: Number?): String = cop(value?.let { BigDecimal(it.toString()) })

    /** 1.234,5 (máx. 3 decimales, como las cantidades de café) */
    fun number(value: BigDecimal?, maxDecimals: Int = 3): String {
        val format = NumberFormat.getNumberInstance(LOCALE).apply {
            maximumFractionDigits = maxDecimals
        }
        return format.format(value ?: BigDecimal.ZERO)
    }

    fun number(value: Number?, maxDecimals: Int = 3): String =
        number(value?.let { BigDecimal(it.toString()) }, maxDecimals)

    fun kg(value: BigDecimal?): String = number(value) + " kg"

    fun percent(value: BigDecimal?, decimals: Int = 1): String = number(value, decimals) + " %"

    /** Fecha del backend (`2026-11-20` o ISO con hora) → 20/11/2026 */
    fun date(iso: String?): String = parse(iso)?.format(dateFormat) ?: iso.orEmpty()

    fun dateTime(iso: String?): String = parse(iso)?.format(dateTimeFormat) ?: iso.orEmpty()

    fun time(iso: String?): String = parse(iso)?.format(timeFormat) ?: iso.orEmpty()

    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val minutes = (now - millis) / 60_000
        return when {
            minutes < 1 -> "hace un momento"
            minutes < 60 -> "hace $minutes min"
            minutes < 24 * 60 -> "hace ${minutes / 60} h"
            else -> Instant.ofEpochMilli(millis).atZone(BOGOTA).format(dateTimeFormat)
        }
    }

    /** Ahora, en ISO con zona: la hora real de un registro hecho sin conexión */
    fun nowIso(): String = OffsetDateTime.now(BOGOTA).withNano(0).toString()

    fun todayIso(): String = LocalDate.now(BOGOTA).toString()

    fun daysAgoIso(days: Long): String = LocalDate.now(BOGOTA).minusDays(days).toString()

    /** Interpreta fechas del backend; las fechas sin zona se toman como UTC, igual que la web */
    fun parse(iso: String?): ZonedDateTime? {
        if (iso.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(BOGOTA) }
            .recoverCatching { LocalDateTime.parse(iso).atZone(ZoneId.of("UTC")).withZoneSameInstant(BOGOTA) }
            .recoverCatching { LocalDate.parse(iso.take(10)).atStartOfDay(BOGOTA) }
            .getOrNull()
    }
}
