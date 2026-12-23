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
