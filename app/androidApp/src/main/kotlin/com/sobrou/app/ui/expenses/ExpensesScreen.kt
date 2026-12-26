package com.sobrou.app.ui.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.R
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.ui.components.CategoryLabel
import com.sobrou.app.ui.components.HistoryHeader
import com.sobrou.app.ui.components.MonthSelector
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
    duplicate: (ExpenseEntity) -> Unit = {},
) {
    var attempt by remember { mutableIntStateOf(0) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            kotlinx.coroutines.delay(1.minutes)
        }
    }
    var calendar by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(value = false) }
    if (calendar) {
        com.sobrou.app.ui.calendar.CalendarPage(month, changeMonth, edit) { calendar = false }
        return
    }
    val range = periodRange(filters.period, month, today, filters.custom)
    key(range, category, attempt) {
        val query = remember(model, filters) { model.history(range, category, snapshotFlow { filters.query }) }
        val result = model.snapshot.observe(Triple(range, category, filters.query), query)
        val history = result?.getOrNull()
        when {
            history != null -> ExpensesScreen(history, month, category, changeMonth, filter, edit, filters, duplicate) { calendar = true }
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
    duplicate: (ExpenseEntity) -> Unit = {},
    showCalendar: (() -> Unit)? = null,
) {
    val type = MaterialTheme.typography
    val period = monthLabel(month)
    val today = LocalDate.now().toEpochDay()
    val customSearch = filters.query.isNotEmpty() || (filters.period != Period.Month)
    val filtered = (category != null) || customSearch
    val favorites = com.sobrou.app.ui.LocalFavorites.current
    val favoriteIds = remember(favorites) { favorites.mapTo(hashSetOf()) { it.id } }
    val selected = history.categories.indexOfFirst { it.id == category } + 1
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            HistoryHeader(
                stringResource(R.string.expenses),
                stringResource(R.string.clear_filters),
                filtered || (month != YearMonth.now()),
                calendar = showCalendar,
            ) {
                filters.reset()
                filter(null)
                changeMonth(YearMonth.now())
            }
        }
        item { NoteSearch(filters) }
        item { PeriodSelector(filters, month, changeMonth) }
        if (filters.period == Period.Month) {
            item { MonthSelector(month, changeMonth) }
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
                Text(money(history.exactTotal, displayLocale(), LocalCurrency.current), style = type.headlineMedium)
                Text(stringResource(R.string.result_count, history.count), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        HistoryLine(date, group.total)
                    }
                }
            }
            items(group.entries, key = { it.id }) { entry ->
                SobrouCard {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable(onClickLabel = stringResource(R.string.edit_expense)) { edit(entry) },
                    ) {
                        HistoryLine(categoryName(entry.categoryId), entry.amountCents, entry.categoryId)
                        entry.note?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider()
                    val toggle = com.sobrou.app.ui.LocalToggle.current
                    val selectedFavorite = entry.id in favoriteIds
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FilledTonalIconToggleButton(
                            checked = selectedFavorite,
                            onCheckedChange = { toggle(entry.id) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            val label = stringResource(if (selectedFavorite) R.string.fav_remove else R.string.fav_add)
                            Text(
                                if (selectedFavorite) "★" else "☆",
                                Modifier.semantics { contentDescription = label },
                                style = type.headlineSmall,
                            )
                        }
                        TextButton(
                            onClick = { duplicate(entry) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.duplicate_today)) }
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
