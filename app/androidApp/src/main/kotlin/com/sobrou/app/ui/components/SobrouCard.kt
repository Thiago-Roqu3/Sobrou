package com.sobrou.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sobrou.app.R
import com.sobrou.app.domain.BudgetStatus

@Composable
fun SobrouCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

private class BadgeStyle(
    val background: Color,
    val foreground: Color,
    val label: Int,
)

@Composable
fun BudgetBadge(status: BudgetStatus) {
    val colors = MaterialTheme.colorScheme
    val badge =
        when (status) {
            BudgetStatus.Within -> BadgeStyle(colors.primaryContainer, colors.onPrimaryContainer, R.string.within_budget)
            BudgetStatus.Near -> BadgeStyle(colors.tertiaryContainer, colors.onTertiaryContainer, R.string.near_limit)
            BudgetStatus.Over -> BadgeStyle(colors.errorContainer, colors.onErrorContainer, R.string.over_limit)
        }
    Surface(shape = CircleShape, color = badge.background, contentColor = badge.foreground) {
        Text(
            text = stringResource(badge.label),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
internal fun BudgetProgress(
    fraction: Float,
    tint: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val corner = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = corner)
        val width = size.width * fraction.coerceIn(0f, 1f)
        if (width > 0f) {
            drawRoundRect(tint, size = Size(width, size.height), cornerRadius = corner)
        }
    }
}
