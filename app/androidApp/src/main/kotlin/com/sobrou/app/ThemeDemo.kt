package com.sobrou.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sobrou.app.domain.BudgetStatus
import com.sobrou.app.ui.components.BudgetBadge
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.ui.theme.CardGap
import com.sobrou.app.ui.theme.ScreenPadding

@androidx.compose.ui.tooling.preview.Preview
@Composable
internal fun ThemeDemo() {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background, contentColor = colors.onBackground) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(CardGap),
        ) {
            Text(stringResource(R.string.app_name), style = type.titleLarge)
            Text(stringResource(R.string.demo), color = colors.onSurfaceVariant)
            SobrouCard {
                Text(stringResource(R.string.remaining), color = colors.onSurfaceVariant)
                Text(stringResource(R.string.demo_balance), style = type.displaySmall)
                Spacer(Modifier.height(4.dp))
                BudgetBadge(BudgetStatus.Within)
            }
            SobrouCard {
                Text(stringResource(R.string.other_states), style = type.titleMedium)
                BudgetBadge(BudgetStatus.Near)
                BudgetBadge(BudgetStatus.Over)
            }
        }
    }
}
