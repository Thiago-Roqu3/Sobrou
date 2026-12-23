package com.sobrou.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.domain.BudgetCalculator
import com.sobrou.app.domain.MonthWindow
import com.sobrou.app.navigation.Destination
import com.sobrou.app.ui.home.HomeScreen
import com.sobrou.app.ui.home.HomeState
import com.sobrou.app.ui.theme.SobrouTheme
import java.time.LocalDate

@Preview(widthDp = 320, heightDp = 640, fontScale = 1.6f)
@Preview(widthDp = 390, heightDp = 820)
@Composable
private fun AccessibilityPreview() {
    val month = MonthWindow(LocalDate.of(2027, 3, 12))
    val budget = BudgetCalculator.calculate(month, 200000L, emptyList())
    SobrouTheme(darkTheme = false) {
        Scaffold(bottomBar = { SobrouBottomBar(Destination.Home, {}, {}) }) { insets ->
            Box(Modifier.padding(insets)) {
                HomeScreen(HomeState.Ready(month, 200000L, budget, emptyList())) {}
            }
        }
    }
}
