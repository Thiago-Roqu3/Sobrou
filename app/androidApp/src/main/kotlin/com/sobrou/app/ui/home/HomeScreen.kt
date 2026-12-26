package com.sobrou.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.domain.BudgetStatus
import com.sobrou.app.ui.LocalPrivacy
import com.sobrou.app.ui.components.BudgetBadge
import com.sobrou.app.ui.components.BudgetProgress
import com.sobrou.app.ui.components.CategoryLabel
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.ui.theme.CardGap
import com.sobrou.app.ui.theme.ScreenPadding
import com.sobrou.app.util.*

@Composable
internal fun HomeRoute(
    model: HomeViewModel = viewModel(),
    edit: (ExpenseEntity) -> Unit,
    openCategory: (Long) -> Unit = {},
    seeAll: () -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    when (val result = state) {
        is HomeState.Ready -> HomeScreen(result, edit, openCategory, seeAll)
        HomeState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        HomeState.Failed ->
            Column(Modifier.padding(ScreenPadding)) {
                Text(stringResource(R.string.home_failure))
                Button(onClick = model::retry) { Text(stringResource(R.string.retry)) }
            }
    }
}

@Composable
internal fun HomeScreen(
    data: HomeState.Ready,
    edit: (ExpenseEntity) -> Unit = {},
    openCategory: (Long) -> Unit = {},
    seeAll: () -> Unit,
) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val privacy = LocalPrivacy.current
    val summary = data.summary
    val status = requireNotNull(summary.status)
    val period = monthLabel(java.time.YearMonth.from(data.month.today))
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.app_name), Modifier.padding(end = 12.dp), style = type.titleLarge)
            Text(period, color = colors.onSurfaceVariant, style = type.bodyMedium)
        }
        com.sobrou.app.ui.finance.AccountCard(top = true)
        SobrouCard {
            RemainingHeader(requireNotNull(summary.remainingCents))
            if (!privacy.hidden && (data.limit > 0)) {
                val tenths = (summary.spentCents.toBigInteger() * 1000.toBigInteger()) / data.limit.toBigInteger()
                val percent =
                    tenths.toString().padStart(2, '0').let {
                        if (it.last() == '0') it.dropLast(1) else it.dropLast(1) + "," + it.last()
                    }
                val usage = percentage(
                    if ((summary.spentCents > 0) && (tenths.signum() == 0)) "< 0,1" else percent,
                    displayLocale(),
                )
                if (data.chart != null) {
                    LimitRing(data.chart, usage, requireNotNull(summary.remainingCents))
                } else {
                    val progress by animateFloatAsState(
                        tenths.min(1000.toBigInteger()).toInt() / 1000f,
                        tween(250),
                        label = "Consumo",
                    )
                    val tint =
                        when (status) {
                            BudgetStatus.Within -> colors.primary
                            BudgetStatus.Near -> colors.onTertiaryContainer
                            BudgetStatus.Over -> colors.error
                        }
                    BudgetProgress(
                        progress,
                        tint,
                        colors.onSurface.copy(alpha = 0.1f),
                        Modifier.fillMaxWidth().height(8.dp),
                    )
                }
                Text(
                    stringResource(R.string.budget_usage, usage, format(data.limit)),
                    style = type.bodyMedium,
                )
            }
            if (!privacy.hidden) BudgetBadge(status)
        }
        SobrouCard {
            Metric(stringResource(R.string.spent_total), summary.spentCents)
            HorizontalDivider()
            Metric(stringResource(R.string.daily_amount), requireNotNull(summary.dailyCents))
            Text(stringResource(R.string.days_hint), style = type.bodySmall, color = colors.onSurfaceVariant)
        }
        if (!privacy.hidden && (data.chart != null) && data.chart.slices.isNotEmpty()) {
            ChartLegend(data.chart, openCategory, edit)
        }
        com.sobrou.app.ui.FavoriteRow()
        com.sobrou.app.ui.finance.AccountCard(top = false)
        if (data.recent.isEmpty()) {
            SobrouCard {
                Text(stringResource(R.string.empty_month), style = type.titleMedium)
                Text(stringResource(R.string.empty_hint), color = colors.onSurfaceVariant)
            }
        } else {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.recent_expenses), style = type.titleMedium)
                TextButton(onClick = seeAll, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.see_all))
                }
            }
            SobrouCard {
                data.recent.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider()
                    if (index == 0 || data.recent[index - 1].day != item.day) {
                        Text(
                            dateLabel(item.day),
                            Modifier.semantics { heading() },
                            style = type.labelLarge,
                            color = colors.primary,
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(enabled = !privacy.hidden, onClickLabel = stringResource(R.string.edit_expense)) { edit(item.expense) },
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Metric(categoryName(item.expense.categoryId), item.cents, item.expense.categoryId)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RemainingHeader(cents: Long) {
    val privacy = LocalPrivacy.current
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.remaining),
        Modifier.semantics { heading() },
        style = type.titleMedium,
        color = colors.onSurfaceVariant,
    )
    val amount = if (privacy.hidden) "••••••" else format(cents)
    Text(
        amount,
        style = if (amount.length > 14) type.headlineMedium else type.displaySmall,
        fontWeight = FontWeight.Bold,
        color = if (!privacy.hidden && cents < 0) colors.error else colors.onSurface,
    )
    FilledTonalButton(
        onClick = { privacy.changeHidden(!privacy.hidden) },
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Text(stringResource(if (privacy.hidden) R.string.show_balance else R.string.hide_balance))
    }
}

@Composable
private fun Metric(
    label: String,
    cents: Long,
    categoryId: Long? = null,
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (categoryId != null) {
            CategoryLabel(categoryId, label)
        } else {
            Text(label, Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(if (LocalPrivacy.current.hidden) "••••" else format(cents), style = MaterialTheme.typography.titleMedium)
    }
}
