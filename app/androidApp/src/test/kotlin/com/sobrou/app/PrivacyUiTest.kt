package com.sobrou.app

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.domain.*
import com.sobrou.app.ui.LocalPrivacy
import com.sobrou.app.ui.Privacy
import com.sobrou.app.ui.expenses.ExpensesRoute
import com.sobrou.app.ui.expenses.HistoryFilters
import com.sobrou.app.ui.home.HomeScreen
import com.sobrou.app.ui.home.buildChart
import com.sobrou.app.data.preferences.LimitView
import com.sobrou.app.data.preferences.Palette
import com.sobrou.app.ui.theme.paletteScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import org.robolectric.RuntimeEnvironment
import java.time.YearMonth
import com.sobrou.app.ui.home.HomeState
import com.sobrou.app.ui.home.RecentExpense
import com.sobrou.app.ui.onboarding.OnboardingScreen
import com.sobrou.app.ui.onboarding.SetupState
import com.sobrou.app.ui.theme.SobrouTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR", application = TestApplication::class)
class PrivacyUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun hideAndRevealBalance() {
        val month = MonthWindow(LocalDate.of(2027, 3, 12))
        val summary = BudgetCalculator.calculate(month, 10000, listOf(2500L))
        compose.setContent {
            var hidden by remember { mutableStateOf(value = false) }
            SobrouTheme {
                CompositionLocalProvider(LocalPrivacy provides Privacy(hidden = hidden) { hidden = it }) {
                    val row = RecentExpense("Mercado", ExpenseEntity(2500, 2, month.today.toEpochDay(), "Nota privada"))
                    HomeScreen(HomeState.Ready(month, 10000, summary, listOf(row))) {}
                }
            }
        }
        compose.onNode(hasText("75,00", substring = true)).assertExists()
        compose.onNodeWithText("Ocultar valores no Início").performClick()
        compose.onAllNodes(hasText("R$", substring = true), useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodes(hasText("%", substring = true), useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodes(hasText("Nota privada", substring = true), useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Mostrar valores no Início").performClick()
        compose.onNode(hasText("75,00", substring = true)).assertExists()
    }

    @Test fun amountIsSubmittedInCentsAfterEditing() {
        var saved: Long? = null
        compose.setContent {
            SobrouTheme { OnboardingScreen(SetupState(loading = false)) { saved = it } }
        }
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("0000")
        compose.onNodeWithText("Começar").assertIsNotEnabled()
        field.performTextReplacement("0001")
        field.performTextInput("25")
        compose.onNodeWithText("Começar").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(125L, saved) }
    }

    @Test fun oversizedAmountCannotBeSubmitted() {
        compose.setContent {
            SobrouTheme { OnboardingScreen(SetupState(loading = false)) { error("Envio inesperado") } }
        }
        compose.onNode(hasSetTextAction()).performTextReplacement("9".repeat(30))
        compose.onNodeWithText("Começar").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("9223372036854775808")
        compose.onNodeWithText("Começar").assertIsNotEnabled()
        compose.onNodeWithText("O valor é muito grande.", substring = true).assertExists()
        compose.onNode(hasSetTextAction()).performTextReplacement(Long.MAX_VALUE.toString())
        compose.onNodeWithText("Começar").assertIsEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("2590")
        compose.onNodeWithText("Começar").assertIsEnabled()
    }

    @Test fun historyUpdatesWhileTypingAndClearing() {
        val app = RuntimeEnvironment.getApplication() as TestApplication
        val dao = app.database.dao()
        val day = LocalDate.now().toEpochDay()
        runBlocking {
            dao.insert(ExpenseEntity(1234, 1, day, "Café da manhã"))
            dao.insert(ExpenseEntity(4567, 2, day, "Frutas"))
        }
        compose.setContent {
            val filters = remember { HistoryFilters() }
            var category by remember { mutableStateOf<Long?>(null) }
            SobrouTheme {
                ExpensesRoute(YearMonth.now(), category, {}, { category = it }, {}, filters)
            }
        }
        fun expectCount(count: Int) {
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Gastos: $count").fetchSemanticsNodes().size == 1
            }
        }
        expectCount(2)
        val search = compose.onNode(hasSetTextAction())
        search.performTextInput("CAFE")
        expectCount(1)
        compose.onAllNodes(hasText("12,34", substring = true)).onFirst().assertExists()
        search.performTextInput("xyz")
        expectCount(0)
        compose.onNodeWithContentDescription("Limpar busca").performClick()
        expectCount(2)
        compose.onAllNodesWithText("Alimentação").onFirst().performClick()
        expectCount(1)
        compose.onNodeWithText("Limpar filtros").performClick()
        expectCount(2)
    }

    @Test fun hideBothChartsAndTheirAccessibilityLabels() {
        val month = MonthWindow(LocalDate.of(2027, 3, 12))
        val row = ExpenseEntity(12345, 1, month.startDay, "Nota secreta", id = 7)
        val summary = BudgetCalculator.calculate(month, 10000, listOf(row.amountCents))
        val mode = mutableStateOf(LimitView.CATEGORY)
        compose.setContent {
            var hidden by remember { mutableStateOf(value = false) }
            SobrouTheme(darkTheme = true, palette = Palette.VIOLET) {
                CompositionLocalProvider(LocalPrivacy provides Privacy(hidden = hidden) { hidden = it }) {
                    val chart = buildChart(mode.value, listOf(row), 10000, row.amountCents)
                    HomeScreen(HomeState.Ready(month, 10000, summary, emptyList(), chart)) {}
                }
            }
        }
        for (option in listOf(LimitView.CATEGORY, LimitView.EXPENSE)) {
            compose.runOnIdle { mode.value = option }
            compose.onNodeWithText("Acima do limite em", substring = true).assertExists()
            compose.onAllNodes(hasText("Nota secreta", substring = true), useUnmergedTree = true).assertCountEquals(0)
            compose.onNodeWithText("Ocultar valores no Início").performClick()
            for (token in listOf("R$", "%", "Círculo", "Acima do limite", "Nota secreta", "Alimentação")) {
                compose.onAllNodes(hasText(token, substring = true), useUnmergedTree = true).assertCountEquals(0)
            }
            compose.onNodeWithText("Mostrar valores no Início").performClick()
        }
    }

    @Test fun legendOpensCategoryAndExactExpenseOnSecondPage() {
        val month = MonthWindow(LocalDate.of(2027, 3, 12))
        val entries = List(6) { ExpenseEntity(100, 1, month.startDay, id = it + 1L) }
        val summary = BudgetCalculator.calculate(month, 10000, entries.map { it.amountCents })
        val mode = mutableStateOf(LimitView.CATEGORY)
        var category: Long? = null
        var edited: ExpenseEntity? = null
        compose.setContent {
            SobrouTheme {
                val chart = buildChart(mode.value, entries, 10000, 600)
                HomeScreen(
                    HomeState.Ready(month, 10000, summary, emptyList(), chart),
                    edit = { edited = it },
                    openCategory = { category = it },
                ) {}
            }
        }
        compose.onNodeWithText("Alimentação").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1L, category)
            mode.value = LimitView.EXPENSE
        }
        compose.onNodeWithContentDescription("Próximos itens").performScrollTo().performClick()
        compose.onNodeWithText("#6 ·", substring = true).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(entries.last(), edited) }
    }

    @Test fun paletteTextHasContrastInBothModes() {
        for (dark in listOf(false, true)) {
            val schemes = Palette.entries.map { paletteScheme(it, dark) }
            assertEquals(4, schemes.map { it.primary }.distinct().size)
            for (scheme in schemes) {
                val a = scheme.primary.luminance()
                val b = scheme.onPrimary.luminance()
                assertTrue((maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f) >= 4.5f)
            }
        }
    }
}
