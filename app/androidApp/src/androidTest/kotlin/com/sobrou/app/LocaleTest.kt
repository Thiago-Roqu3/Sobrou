package com.sobrou.app

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sobrou.app.navigation.Destination
import com.sobrou.app.ui.components.SobrouBottomBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sobrou.app.data.local.CategoryEntity
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.ui.expenses.ExpenseDay
import com.sobrou.app.ui.expenses.ExpensesScreen
import com.sobrou.app.ui.expenses.History
import com.sobrou.app.ui.expenses.HistoryFilters
import com.sobrou.app.ui.expenses.Period
import com.sobrou.app.ui.theme.SobrouTheme
import com.sobrou.app.util.money
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LocaleTest {
    @get:Rule val compose = createComposeRule()

    @Test fun currencyForEveryLanguageOption() {
        for (tag in languages.keys) {
            val locale = Locale.forLanguageTag(tag)
            for (cents in listOf(0L, 1L, 125099L, -125099L, Long.MAX_VALUE)) {
                val text = money(cents, locale)
                val digits = cents.toString().removePrefix("-").padStart(3, '0')
                assertTrue("$tag $text", text.contains("R$") || text.contains("BRL"))
                assertEquals("$tag $text", digits, text.filter { it.isDigit() })
                val separator = java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
                assertTrue("$tag $text", text.contains("$separator${digits.takeLast(2)}"))
                if (cents < 0) assertNotEquals(text, money(-cents, locale))
            }
        }
    }

    @Test fun compactNavigationInTenLanguages() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val selection = mutableStateOf("pt-BR")
        val page = mutableStateOf(Destination.Home)
        compose.setContent {
            val config = Configuration(base.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(selection.value))
            }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalContext provides base.createConfigurationContext(config),
                LocalDensity provides Density(LocalDensity.current.density, 1.5f),
            ) {
                SobrouTheme {
                    Box(Modifier.width(320.dp)) {
                        SobrouBottomBar(page.value, { page.value = it }) {}
                    }
                }
            }
        }
        for (tag in languages.keys) {
            compose.runOnIdle { selection.value = tag }
            val config = Configuration(base.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(tag))
            }
            val context = base.createConfigurationContext(config)
            val add = compose.onNodeWithContentDescription(context.getString(R.string.add_expense))
                .assertIsDisplayed().assertHeightIsAtLeast(48.dp).fetchSemanticsNode().boundsInRoot
            for (destination in Destination.entries) {
                val title = context.getString(destination.title)
                val tab = compose.onNode(hasText(title) or hasContentDescription(title))
                tab.assertIsDisplayed().assertWidthIsAtLeast(48.dp).performClick().assertIsSelected()
                assertFalse(tag, tab.fetchSemanticsNode().boundsInRoot.overlaps(add))
            }
        }
    }

    @Test fun historyInTenLanguages() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val month = YearMonth.of(2024, 3)
        val day = month.atDay(21).toEpochDay()
        val expense = ExpenseEntity(125099, 1, day, "Nota original", id = 1)
        val history =
            History(
                listOf(CategoryEntity(1, "Alimentação", "restaurant", "orange", 1)),
                listOf(ExpenseDay(day, expense.amountCents, listOf(expense))),
                expense.amountCents,
            )
        val selection = mutableStateOf("pt-BR")
        compose.setContent {
            val config =
                Configuration(base.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(selection.value))
                }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalContext provides base.createConfigurationContext(config),
            ) {
                SobrouTheme { ExpensesScreen(history, month, null, {}, {}) }
            }
        }
        data class LocaleCase(
            val tag: String,
            val title: String,
            val category: String,
            val date: String,
            val monthName: String,
        )

        val cases =
            listOf(
                LocaleCase("pt-BR", "Gastos", "Alimentação", "21/03/2024", "março"),
                LocaleCase("pt-PT", "Despesas", "Alimentação", "21/03/2024", "março"),
                LocaleCase("ja-JP", "支出", "食事", "2024/03/21", "3月"),
                LocaleCase("ko-KR", "지출", "식비", "2024. 03. 21.", "3월"),
                LocaleCase("zh-Hans", "支出", "餐饮", "2024/03/21", "3月"),
                LocaleCase("en-US", "Expenses", "Dining", "03/21/2024", "March"),
                LocaleCase("es-ES", "Gastos", "Comidas", "21/03/2024", "marzo"),
                LocaleCase("fr-FR", "Dépenses", "Repas", "21/03/2024", "mars"),
                LocaleCase("it-IT", "Spese", "Pasti", "21/03/2024", "marzo"),
                LocaleCase("de-DE", "Ausgaben", "Essen", "21.03.2024", "März"),
            )
        for ((tag, title, category, date, monthName) in cases) {
            compose.runOnIdle { selection.value = tag }
            val list = compose.onAllNodes(hasScrollToIndexAction()).onFirst()
            list.performScrollToIndex(0)
            compose.onNodeWithText(title).assertExists()
            compose.onNodeWithText(monthName, substring = true).assertExists()
            compose.onAllNodesWithText(category).onFirst().assertExists()
            list.performScrollToNode(hasText("Nota original"))
            compose.onNodeWithText(date).assertExists()
            compose.onNodeWithText("Nota original").assertExists()
            val value = money(expense.amountCents, Locale.forLanguageTag(tag))
            assertTrue(value.contains("R$") || value.contains("BRL"))
            assertEquals("125099", value.filter { it.isDigit() })
            compose.onAllNodesWithText(value).onFirst().assertExists()
        }
    }

    @Test fun searchPeriodAndReset() {
        val filters = HistoryFilters()
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val month = YearMonth.now()
        compose.setContent {
            SobrouTheme {
                ExpensesScreen(History(emptyList(), emptyList(), 0L), month, null, {}, {}, filters = filters)
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("Café")
        compose.runOnIdle { assertEquals("Café", filters.query) }
        compose.onNodeWithText(base.getString(R.string.choose_period)).performClick()
        compose.onNodeWithText(base.getString(R.string.last_week_days)).performClick()
        compose.runOnIdle { assertEquals(Period.Week, filters.period) }
        compose.onNodeWithText(base.getString(R.string.last_week_days)).performClick()
        compose.onNodeWithText(base.getString(R.string.custom_period)).performClick()
        compose.onNodeWithText(base.getString(R.string.apply_range)).assertIsNotEnabled()
        compose.onNodeWithText(base.getString(R.string.cancel_edit)).performClick()
        compose.onNodeWithText(base.getString(R.string.clear_filters)).performClick()
        compose.runOnIdle {
            assertEquals("", filters.query)
            assertEquals(Period.Month, filters.period)
        }
    }
}
