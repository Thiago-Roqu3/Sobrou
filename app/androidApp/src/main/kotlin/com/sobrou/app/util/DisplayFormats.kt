package com.sobrou.app.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.sobrou.app.R
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

private val supported = setOf("pt", "en", "es", "fr", "it", "de", "ja", "ko", "zh")

@Composable
fun displayLocale(): Locale {
    val locales = LocalConfiguration.current.locales
    for (index in 0 until locales.size()) {
        val locale = locales[index]
        if (locale.language == "pt") return Locale.forLanguageTag(if (locale.country == "PT") "pt-PT" else "pt-BR")
        if (locale.language in supported) return locale
    }
    return Locale.forLanguageTag("pt-BR")
}

@Composable
fun categoryName(id: Long): String =
    com.sobrou.app.ui.LocalCategories.current[id]?.takeIf { id > 8 }?.name ?:
    stringResource(
        when (id) {
            1L -> R.string.cat_food
            2L -> R.string.cat_grocery
            3L -> R.string.cat_transport
            4L -> R.string.cat_fun
            5L -> R.string.cat_health
            6L -> R.string.cat_bills
            7L -> R.string.cat_shopping
            else -> R.string.cat_other
        },
    )

val LocalCurrency = androidx.compose.runtime.compositionLocalOf { "BRL" }
val LocalCurrencyChange = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

fun money(
    cents: Long,
    locale: Locale,
    code: String = "BRL",
): String = money(cents.toBigInteger(), locale, code)

fun money(cents: java.math.BigInteger, locale: Locale, code: String = "BRL"): String {
    val formatter = NumberFormat.getCurrencyInstance(locale)
    formatter.currency = Currency.getInstance(code)
    formatter.minimumFractionDigits = 2
    formatter.maximumFractionDigits = 2
    return formatter.format(java.math.BigDecimal(cents, 2))
}

@Composable
fun format(cents: Long) = money(cents, displayLocale(), LocalCurrency.current)

@Composable
fun monthLabel(month: YearMonth): String {
    val locale = displayLocale()
    val pattern =
        android.text.format.DateFormat
            .getBestDateTimePattern(locale, "yMMMM")
    return month.atDay(1).format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
fun dateLabel(day: Long): String {
    val locale = displayLocale()
    val pattern =
        android.text.format.DateFormat
            .getBestDateTimePattern(locale, "yyyyMMdd")
    return LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern(pattern, locale))
}

fun percentage(
    value: String,
    locale: Locale,
): String {
    val decimal = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    val space = if (locale.language in setOf("fr", "de", "es")) "\u00a0" else ""
    return value.removeSuffix("%").replace(',', decimal) + space + "%"
}
