package com.sobrou.app.ui.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import com.sobrou.app.util.MoneyFormatter
import com.sobrou.app.util.money
import java.util.Locale

internal fun centsInput(onTooLong: (Boolean) -> Unit) =
    InputTransformation {
        val digits = asCharSequence()
        onTooLong(length > 19)
        if ((length > 19) || digits.any { character -> character !in ('0'..'9') }) {
            revertAllChanges()
        } else if (length > 1) {
            val zeros = digits.takeWhile { it == '0' }.length
            if (zeros > 0) replace(0, minOf(zeros, length - 1), "")
        }
    }

internal data class BankInput(
    val locale: Locale,
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (length == 0) return
        val amount = MoneyFormatter.parseDigits(asCharSequence().toString()) ?: return
        val formatted = money(amount, locale)
        // Insere apenas a máscara para o Compose preservar a posição do cursor.
        val positions = formatted.indices.filter { formatted[it].isDigit() }.takeLast(length)
        var end = formatted.length
        for (index in positions.indices.reversed()) {
            val start = positions[index] + 1
            if (start < end) replace(index + 1, index + 1, formatted.substring(start, end))
            end = positions[index]
        }
        if (end > 0) replace(0, 0, formatted.substring(0, end))
    }
}
