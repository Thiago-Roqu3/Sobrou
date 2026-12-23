package com.sobrou.app.ui.summary

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.data.local.CategoryTotal
import com.sobrou.app.ui.theme.SobrouTheme
import java.time.YearMonth

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun ChartPreview() = Example(dark = false)

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun DarkChartPreview() = Example(dark = true)

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun EmptyPreview() = Example(dark = false, empty = true)

@Composable
private fun Example(
    dark: Boolean,
    empty: Boolean = false,
) {
    val totals =
        if (empty) {
            emptyList()
        } else {
            listOf(
                CategoryTotal(1, "Alimentação", 30000),
                CategoryTotal(2, "Mercado", 22500),
                CategoryTotal(3, "Transporte", 15000),
                CategoryTotal(4, "Lazer", 7500),
            )
        }
    SobrouTheme(darkTheme = dark) {
        Surface(Modifier.safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
            SummaryScreen(YearMonth.of(2027, 3), summarize(totals).copy(previous = 96000)) {}
        }
    }
}
