package com.sobrou.app.data.backup

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.withTransaction
import com.sobrou.app.SobrouApplication
import com.sobrou.app.util.money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

internal fun csvCell(raw: String): String {
    val text = raw.replace(Regex("[\\r\\n\\t]"), " ")
    val prefix = if (text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'" else ""
    return "\"" + prefix + text.replace("\"", "\"\"") + "\""
}

internal suspend fun export(app: SobrouApplication, uri: Uri, csv: Boolean, locale: Locale,
    labels: List<String>, month: YearMonth) {
    require(uri.scheme == "content")
    val db = app.database
    val dao = db.dao()
    val fallback = app.preferences.currency.first()
    val (currency, names, items) = db.withTransaction {
        Triple(dao.currency() ?: fallback, dao.categories().first().associate { category ->
            category.id to (if (category.id in 1L..8L) labels[category.id.toInt() - 1] else category.name)
        }, if (csv) dao.ledger() else dao.expenses(month.atDay(1).toEpochDay(), month.plusMonths(1).atDay(1).toEpochDay()).first())
    }
    val date = DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.SHORT).withLocale(locale)
    requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { output ->
        if (csv) {
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write(labels.drop(8).joinToString(";") { csvCell(it) } + "\r\n")
                val number = java.text.NumberFormat.getNumberInstance(locale).apply {
                    isGroupingUsed = false
                    minimumFractionDigits = 2
                    maximumFractionDigits = 2
                }
                for (item in items) {
                    val cells = listOf(LocalDate.ofEpochDay(item.dateEpochDay).toString(), names.getValue(item.categoryId),
                        number.format(java.math.BigDecimal.valueOf(item.amountCents, 2)), currency, item.note.orEmpty())
                    writer.write(cells.joinToString(";") { csvCell(it) } + "\r\n")
                }
            }
        } else {
            val total = items.fold(0L) { sum, row -> Math.addExact(sum, row.amountCents) }
            val pdf = PdfDocument()
            try {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (index in 0..maxOf(0, (items.size - 1) / 28)) {
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
                    try {
                        paint.textSize = 20f
                        page.canvas.drawText("Sobrou · $month · $currency", 30f, 50f, paint)
                        page.canvas.drawText(money(total, locale, currency), 30f, 83f, paint)
                        paint.textSize = 11f
                        items.subList(index * 28, minOf(items.size, (index + 1) * 28)).forEachIndexed { i, row ->
                            val y = 124f + i * 24f
                            page.canvas.drawText(date.format(LocalDate.ofEpochDay(row.dateEpochDay)), 30f, y, paint)
                            val text = names.getValue(row.categoryId) + " · " + row.note.orEmpty().replace('\n', ' ')
                            page.canvas.drawText(text.take(paint.breakText(text, true, 236f, null)), 116f, y, paint)
                            paint.textAlign = Paint.Align.RIGHT
                            page.canvas.drawText(money(row.amountCents, locale, currency), 565f, y, paint)
                            paint.textAlign = Paint.Align.LEFT
                        }
                    } finally { pdf.finishPage(page) }
                }
                pdf.writeTo(output)
            } finally { pdf.close() }
        }
    }
}
