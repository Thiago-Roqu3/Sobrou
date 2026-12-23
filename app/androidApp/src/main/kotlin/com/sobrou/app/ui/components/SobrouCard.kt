package com.sobrou.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sobrou.app.R
import com.sobrou.app.domain.BudgetStatus

@Composable
fun SobrouCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun BudgetBadge(status: BudgetStatus) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground, label) = when (status) {
        BudgetStatus.Within -> Triple(colors.primaryContainer, colors.onPrimaryContainer, R.string.within_budget)
        BudgetStatus.Near -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, R.string.near_limit)
        BudgetStatus.Over -> Triple(colors.errorContainer, colors.onErrorContainer, R.string.over_limit)
    }
    Surface(shape = CircleShape, color = background, contentColor = foreground) {
        Text(
            text = stringResource(label),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}
