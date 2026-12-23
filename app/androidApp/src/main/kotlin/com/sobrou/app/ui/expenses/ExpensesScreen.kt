package com.sobrou.app.ui.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.ui.components.CategoryLabel
import com.sobrou.app.ui.components.SobrouCard
import com.sobrou.app.ui.theme.ScreenPadding
import com.sobrou.app.util.*
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration.Companion.minutes

@Composable
internal fun ExpensesRoute(
    month: YearMonth,
    category: Long?,
    changeMonth: (YearMonth) -> Unit,
    filter: (Long?) -> Unit,
    edit: (ExpenseEntity) -> Unit,
    filters: HistoryFilters,
    model: ExpensesViewModel = viewModel(),
) {
    var attempt by remember { mutableIntStateOf(0) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            kotlinx.coroutines.delay(1.minutes)
        }
    }
    val range = periodRange(filters.period, month, today, filters.custom)
    key(range, category, attempt) {
        val query = remember(model, filters) { model.history(range, category, snapshotFlow { filters.query }) }
        val result by query.collectAsStateWithLifecycle(null)
        val history = result?.getOrNull()
        when {
            history != null -> ExpensesScreen(history, month, category, changeMonth, filter, edit, filters)
            result == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            else ->
                Column(Modifier.padding(ScreenPadding)) {
                    Text(stringResource(R.string.history_error))
                    Button(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
                }
        }
    }
}

@Composable
internal fun ExpensesScreen(
    history: History,
    month: YearMonth,
    category: Long?,
    changeMonth: (YearMonth) -> Unit,
    filter: (Long?) -> Unit,
    edit: (ExpenseEntity) -> Unit = {},
    filters: HistoryFilters = remember { HistoryFilters() },
) {
    val type = MaterialTheme.typography
    val period = monthLabel(month)
    val today = LocalDate.now().toEpochDay()
    val filtered = category != null || filters.query.isNotEmpty() || filters.period != Period.Month
    val selected = history.categories.indexOfFirst { it.id == category } + 1
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.expenses), Modifier.weight(1f), style = type.titleLarge)
                if (filtered || month != YearMonth.now()) {
                    TextButton(onClick = {
                        filters.reset()
                        filter(null)
                        changeMonth(YearMonth.now())
                    }) { Text(stringResource(R.string.clear_filters)) }
                }
            }
        }
        item { NoteSearch(filters) }
        item { PeriodSelector(filters, month, changeMonth) }
        if (filters.period == Period.Month) item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton(onClick = { changeMonth(month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.previous_month))
                }
                Text(period, Modifier.weight(1f, fill = false), style = type.titleMedium)
                IconButton(onClick = { changeMonth(month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.next_month))
                }
            }
        }
        item {
            LazyRow(
                state = rememberLazyListState(initialFirstVisibleItemIndex = selected),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        category == null,
                        { filter(null) },
                        { Text(stringResource(R.string.all_categories)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                items(history.categories, key = { it.id }) { entry ->
                    FilterChip(
                        category == entry.id,
                        { filter(if (category == entry.id) null else entry.id) },
                        { Text(categoryName(entry.id)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        item {
            SobrouCard {
                Text(stringResource(if (filtered) R.string.result_total else R.string.history_total))
                Text(money(history.exactTotal, displayLocale()), style = type.headlineMedium)
                Text(stringResource(R.string.result_count, history.count))
            }
        }
        if (history.days.isEmpty()) {
            item {
                Text(if (filtered) stringResource(R.string.empty_filters) else stringResource(R.string.history_empty, period))
            }
        }
        history.days.forEach { group ->
            item(key = "day-${group.day}") {
                val date =
                    when (group.day) {
                        today -> stringResource(R.string.today)
                        today - 1 -> stringResource(R.string.yesterday)
                        else -> dateLabel(group.day)
                    }
                HistoryLine(date, group.total)
            }
            items(group.entries, key = { it.id }) { entry ->
                SobrouCard(Modifier.clickable(onClickLabel = stringResource(R.string.edit_expense)) { edit(entry) }) {
                    HistoryLine(categoryName(entry.categoryId), entry.amountCents, entry.categoryId)
                    entry.note?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryLine(
    title: String,
    cents: Long,
    categoryId: Long? = null,
) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (categoryId != null) {
            CategoryLabel(categoryId, title)
        } else {
            Text(title, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium)
        }
        Text(format(cents), style = MaterialTheme.typography.titleMedium)
    }
}
