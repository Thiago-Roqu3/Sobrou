package com.sobrou.app.ui.expenses

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sobrou.app.R
import com.sobrou.app.util.dateLabel
import java.time.YearMonth

@Stable
internal class HistoryFilters {
    var query by mutableStateOf("")
    var period by mutableStateOf(Period.Month)
    var custom by mutableStateOf<DayRange?>(null)

    fun reset() {
        query = ""
        period = Period.Month
        custom = null
    }
}

@Composable
internal fun NoteSearch(filters: HistoryFilters) {
    OutlinedTextField(
        value = filters.query,
        onValueChange = { filters.query = it },
        label = { Text(stringResource(R.string.search_notes)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        trailingIcon = {
            if (filters.query.isNotEmpty()) {
                IconButton(onClick = { filters.query = "" }) {
                    Icon(Icons.Default.Close, stringResource(R.string.clear_search))
                }
            }
        },
    )
}

internal const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodSelector(
    filters: HistoryFilters,
    month: YearMonth,
    changeMonth: (YearMonth) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val label = when (filters.period) {
        Period.Month -> stringResource(R.string.choose_period)
        Period.Today -> stringResource(R.string.today)
        Period.Week -> stringResource(R.string.last_week_days)
        Period.ThirtyDays -> stringResource(R.string.last_thirty_days)
        Period.Custom -> filters.custom!!.let { dateLabel(it.first) + " – " + dateLabel(it.last) }
    }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val choices = listOf(
                R.string.today to Period.Today,
                R.string.last_week_days to Period.Week,
                R.string.last_thirty_days to Period.ThirtyDays,
                R.string.current_month to Period.Month,
                R.string.previous_month to Period.Month,
                R.string.custom_period to Period.Custom,
            )
            choices.forEach { (title, option) ->
                DropdownMenuItem(
                    text = { Text(stringResource(title)) },
                    onClick = {
                        expanded = false
                        when (option) {
                            Period.Custom -> picking = true
                            Period.Month -> {
                                filters.period = option
                                val now = YearMonth.now()
                                changeMonth(if (title == R.string.current_month) now else now.minusMonths(1))
                            }
                            else -> filters.period = option
                        }
                    },
                )
            }
        }
    }
    if (picking) {
        // O calendário do Material representa cada data à meia-noite UTC.
        val picker = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filters.custom?.first?.times(MILLIS_PER_DAY),
            initialSelectedEndDateMillis = filters.custom?.last?.times(MILLIS_PER_DAY),
            initialDisplayedMonthMillis = (filters.custom?.first ?: month.atDay(1).toEpochDay())
                .coerceIn(YearMonth.of(1900, 1).atDay(1).toEpochDay(), YearMonth.of(2100, 12).atDay(1).toEpochDay()) * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    enabled = picker.selectedStartDateMillis != null && picker.selectedEndDateMillis != null,
                    onClick = {
                        val first = requireNotNull(picker.selectedStartDateMillis) / MILLIS_PER_DAY
                        val last = requireNotNull(picker.selectedEndDateMillis) / MILLIS_PER_DAY
                        filters.custom = DayRange(first, last)
                        filters.period = Period.Custom
                        picking = false
                    },
                ) { Text(stringResource(R.string.apply_range)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel_edit)) }
            },
        ) {
            DateRangePicker(state = picker, modifier = Modifier.weight(1f))
        }
    }
}
