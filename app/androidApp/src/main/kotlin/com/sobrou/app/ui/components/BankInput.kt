package com.sobrou.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*
import com.sobrou.app.util.MoneyFormatter

internal object BankInput : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val amount = MoneyFormatter.parseDigits(text.text)
            ?: return TransformedText(text, OffsetMapping.Identity)
        val formatted = MoneyFormatter.format(amount)
        // Posiciona o cursor junto ao dígito correspondente, ignorando R$, pontos e vírgula.
        val positions = formatted.indices.filter { formatted[it].isDigit() }.takeLast(text.length)
        val offsets = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = positions.getOrNull(offset) ?: formatted.length
            override fun transformedToOriginal(offset: Int) = positions.count { it < offset }
        }
        return TransformedText(AnnotatedString(formatted), offsets)
    }
}

