package com.sobrou.app.util

object MoneyFormatter {
    fun format(cents: Long): String {
        val digits = cents.toString().removePrefix("-").padStart(3, '0')
        val reais =
            digits
                .dropLast(2)
                .reversed()
                .chunked(3)
                .joinToString(".")
                .reversed()
        val sign = if (cents < 0) "-" else ""
        return "${sign}R$ $reais,${digits.takeLast(2)}"
    }

    // O teclado entrega somente dígitos. Limpar o campo retorna zero.
    fun parseDigits(input: String): Long? =
        when {
            input.isEmpty() -> 0L
            input.any { it !in ('0'..'9') } -> null
            else -> input.toLongOrNull()
        }
}
