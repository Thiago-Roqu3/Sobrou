package com.sobrou.app.ui.summary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.data.local.CategoryComparison
import com.sobrou.app.ui.components.BudgetProgress
import com.sobrou.app.ui.components.CategoryLabel
import com.sobrou.app.ui.components.HistoryHeader
import com.sobrou.app.ui.components.MonthSelector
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
        val result = model.snapshot.observe(month, query)
        val data = result?.getOrNull()
        when {
            data != null -> SummaryScreen(month, data, select, model)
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
internal fun SummaryScreen(month: YearMonth, data: MonthlySummary, select: (YearMonth) -> Unit) =
    SummaryScreen(month, data, select, null)

@Composable
private fun SummaryScreen(
    month: YearMonth,
    data: MonthlySummary,
    select: (YearMonth) -> Unit,
    planner: SummaryViewModel?,
) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val period = monthLabel(month)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        HistoryHeader(
            stringResource(R.string.summary),
            stringResource(R.string.current_month),
            month != YearMonth.now(),
        ) { select(YearMonth.now()) }
        MonthSelector(month, select)
        com.sobrou.app.ui.finance.CashFlow(month)
        SobrouCard {
            Text(stringResource(R.string.spent_total), color = colors.onSurfaceVariant)
            Text(format(data.total), style = type.displaySmall)
        }
        planner?.let { MonthlyPlan(month, data, it) }
        SobrouCard {
            Text(stringResource(R.string.compare_month, monthLabel(month.minusMonths(1))), style = type.titleMedium)
            val difference = data.total - data.previous
            if (data.previous > 0) Text(format(data.previous))
            Text(
                when {
                    data.previous == 0L -> stringResource(R.string.no_previous)
                    difference > 0 -> stringResource(R.string.spent_more, format(difference))
                    difference < 0 -> stringResource(R.string.spent_less, format(-difference))
                    else -> stringResource(R.string.equal_total)
                },
                style = type.bodyLarge,
            )
            if (month == YearMonth.now()) Text(stringResource(R.string.ongoing_month), style = type.bodySmall)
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
        if (data.comparisons.isNotEmpty()) {
            SobrouCard {
                Text(stringResource(R.string.category_change), style = type.titleMedium)
                data.comparisons.forEachIndexed { index, comparison ->
                    if (index > 0) HorizontalDivider()
                    CategoryChange(comparison, month)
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
            BudgetProgress(fraction, colors.primary, colors.primaryContainer, Modifier.weight(1f).height(10.dp))
            Text(percentage(row.percentage, displayLocale()), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CategoryChange(row: CategoryComparison, month: YearMonth) {
    val current = row.category.cents
    val before = row.previousCents
    val delta = current - before
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CategoryLabel(row.category.id, categoryName(row.category.id))
        val peak = maxOf(before, current)
        MonthBar(month.minusMonths(1), before, peak, selected = false)
        MonthBar(month, current, peak, selected = true)
        val change = when {
            before == 0L -> stringResource(R.string.new_spending)
            delta == 0L -> stringResource(R.string.equal_total)
            else -> {
                val amount = format(kotlin.math.abs(delta))
                val label = if (delta > 0) R.string.spent_more else R.string.spent_less
                val percent = percentage(requireNotNull(changePercent(current, before)), displayLocale())
                val arrow = if (delta > 0) "↑" else "↓"
                val detail = "$arrow ${stringResource(label, amount)} ($percent)"
                if (current == 0L) stringResource(R.string.no_spending) + " · " + detail else detail
            }
        }
        Text(change, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MonthBar(month: YearMonth, cents: Long, peak: Long, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    // Only the visual proportion is converted to a float.
    val ratio = if (peak == 0L) 0f else ((cents.toBigInteger() * 1000.toBigInteger()) / peak.toBigInteger()).toInt() / 1000f
    val progress by animateFloatAsState(ratio, tween(250), label = "Month")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(monthLabel(month), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Text(format(cents), style = MaterialTheme.typography.titleSmall)
    }
    BudgetProgress(
        progress,
        if (selected) colors.primary else colors.outline,
        colors.surfaceContainerHighest,
        Modifier.fillMaxWidth().height(8.dp),
    )
}
