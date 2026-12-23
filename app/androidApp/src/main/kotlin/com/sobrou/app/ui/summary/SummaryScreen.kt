package com.sobrou.app.ui.summary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.ui.components.CategoryLabel
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.ui.theme.CardGap
import com.sobrou.app.ui.theme.ScreenPadding
import com.sobrou.app.util.*
import java.time.YearMonth

@Composable
internal fun SummaryRoute(
    month: YearMonth,
    model: SummaryViewModel = viewModel(),
    select: (YearMonth) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    key(month, attempt) {
        val query = remember(model) { model.summary(month) }
        val result by query.collectAsStateWithLifecycle(null)
        val data = result?.getOrNull()
        when {
            data != null -> SummaryScreen(month, data, select)
            result == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            else ->
                Column(Modifier.padding(ScreenPadding)) {
                    Text(stringResource(R.string.summary_failure))
                    Button(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
                }
        }
    }
}

@Composable
internal fun SummaryScreen(
    month: YearMonth,
    data: MonthlySummary,
    select: (YearMonth) -> Unit,
) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val period = monthLabel(month)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.summary), Modifier.weight(1f), style = type.titleLarge)
            if (month != YearMonth.now()) {
                TextButton(onClick = { select(YearMonth.now()) }) { Text(stringResource(R.string.current_month)) }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconButton(onClick = { select(month.minusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.previous_month))
            }
            Text(period, Modifier.weight(1f, fill = false), style = type.titleMedium)
            IconButton(onClick = { select(month.plusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.next_month))
            }
        }
        SobrouCard {
            Text(stringResource(R.string.spent_total), color = colors.onSurfaceVariant)
            Text(format(data.total), style = type.displaySmall)
        }
        if (data.rows.isEmpty()) {
            SobrouCard { Text(stringResource(R.string.summary_empty, period)) }
        } else {
            Text(stringResource(R.string.summary_categories), style = type.titleMedium)
            SobrouCard {
                data.rows.forEach { row ->
                    key(row.category.id) { CategoryBar(row) }
                }
            }
        }
    }
}

@Composable
private fun CategoryBar(row: CategorySummary) {
    val colors = MaterialTheme.colorScheme
    val fraction by animateFloatAsState(row.tenths / 1000f, tween(250), label = "Participação")
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            CategoryLabel(row.category.id, categoryName(row.category.id))
            Text(format(row.category.cents), style = MaterialTheme.typography.titleMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.primary),
                )
            }
            Text(percentage(row.percentage, displayLocale()), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
}
