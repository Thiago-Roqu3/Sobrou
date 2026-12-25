package com.sobrou.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sobrou.app.ui.components.HistoryHeader
import com.sobrou.app.ui.components.MonthSelector
import com.sobrou.app.ui.components.SobrouBottomBar
import com.sobrou.app.navigation.Destination
import com.sobrou.app.ui.summary.MonthlySummary
import com.sobrou.app.ui.summary.SummaryScreen
import com.sobrou.app.ui.theme.SobrouTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR", application = TestApplication::class)
class LayoutReviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun calendarShowsBothStatesAndAllowsClearingSelection() {
        val month = YearMonth.of(2028, 2)
        val day = month.atDay(1).toEpochDay()
        val selection = mutableStateOf<Long?>(null)
        var label = ""
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.8f)) {
                SobrouTheme {
                    val date = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)
                        .withLocale(com.sobrou.app.util.displayLocale()).format(month.atDay(1))
                    val resources = androidx.compose.ui.platform.LocalResources.current
                    label = "$date, " + resources.getString(R.string.posted) + ", " + resources.getString(R.string.pending)
                    Box(Modifier.width(320.dp)) {
                        com.sobrou.app.ui.calendar.CalendarGrid(month, setOf(day), setOf(day), selection.value) {
                            selection.value = if (selection.value == it) null else it
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        val cell = compose.onNodeWithContentDescription(label)
        cell.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertIsOff().performClick()
        cell.assertIsOn().performClick()
        cell.assertIsOff()
    }

    @Test fun largeTextKeepsHeaderAndNavigationUsable() {
        var cleared = false
        var destination = Destination.Home
        var added = false
        val month = mutableStateOf(YearMonth.of(2026, 12))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.8f)) {
                SobrouTheme {
                    Column(Modifier.width(320.dp)) {
                        HistoryHeader("Gastos", "Limpar filtros", true) { cleared = true }
                        MonthSelector(month.value) { month.value = it }
                        SobrouBottomBar(destination, { destination = it }) { added = true }
                    }
                }
            }
        }
        val title = compose.onNode(hasText("Gastos") and !hasClickAction()).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val action = compose.onNodeWithText("Limpar filtros").assertIsDisplayed()
        assertFalse(title.overlaps(action.fetchSemanticsNode().boundsInRoot))
        action.performClick()
        compose.onNodeWithContentDescription("Próximo mês").performClick()
        compose.onNodeWithContentDescription("Adicionar gasto").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNode(hasText("Resumo") or hasContentDescription("Resumo")).performClick()
        compose.runOnIdle {
            assertTrue(cleared && added)
            assertEquals(Destination.Summary, destination)
            assertEquals(YearMonth.of(2027, 1), month.value)
        }
    }

    @Test fun categoryDetailsIncludePreviousOnlyAndNewExpenses() {
        val month = YearMonth.of(2027, 1)
        val values = listOf(420L to 500L, 250L to 200L, 150L to 150L, 0L to 50L, 30L to 0L)
        val groups = values.mapIndexed { index, (now, previous) ->
            com.sobrou.app.data.local.CategoryComparison(
                com.sobrou.app.data.local.CategoryTotal(index + 1L, "", now), previous,
            )
        }
        compose.setContent {
            SobrouTheme {
                val totals = groups.map { it.category }.filter { it.cents > 0 }
                SummaryScreen(month, com.sobrou.app.ui.summary.summarize(totals).copy(previous = 900, comparisons = groups)) {}
            }
        }
        for (label in listOf("0,80 a menos (16%)", "0,50 a mais (25%)", "Mesmo total", "Sem gastos no mês selecionado", "Sem gastos no mês anterior")) {
            compose.onNodeWithText(label, substring = true, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun comparisonShowsDirectionAndEmptyState() {
        val previous = mutableStateOf(0L)
        compose.setContent {
            SobrouTheme {
                SummaryScreen(YearMonth.of(2027, 1), MonthlySummary(1000L, emptyList(), previous.value)) {}
            }
        }
        compose.onNodeWithText("Sem gastos registrados no mês anterior").assertExists()
        for ((value, text) in listOf(500L to "5,00 a mais", 1500L to "5,00 a menos", 1000L to "Mesmo total")) {
            compose.runOnIdle { previous.value = value }
            compose.onNodeWithText(text, substring = true).assertExists()
        }
    }
}
