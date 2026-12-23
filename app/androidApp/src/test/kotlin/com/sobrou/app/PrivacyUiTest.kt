package com.sobrou.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.domain.*
import com.sobrou.app.ui.LocalPrivacy
import com.sobrou.app.ui.Privacy
import com.sobrou.app.ui.home.HomeScreen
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
        compose.onNode(hasSetTextAction()).performTextReplacement("2590")
        compose.onNodeWithText("Começar").assertIsEnabled()
    }
}
