package com.sobrou.app.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

object DateFormatter {
    private val brazilian =
        DateTimeFormatter
            .ofPattern("dd/MM/uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)

    fun format(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(brazilian)

    fun parse(text: String): Long? =
        try {
            LocalDate.parse(text, brazilian).toEpochDay()
        } catch (_: java.time.format.DateTimeParseException) {
            null
        }
}
