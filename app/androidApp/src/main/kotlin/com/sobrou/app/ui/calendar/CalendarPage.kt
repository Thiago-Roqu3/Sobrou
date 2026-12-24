package com.sobrou.app.ui.calendar

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sobrou.app.R
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.*
import com.sobrou.app.data.repository.*
import com.sobrou.app.ui.components.*
import com.sobrou.app.util.*
import java.time.*
import java.time.temporal.WeekFields
import java.time.format.TextStyle
import kotlinx.coroutines.*

private val modes = listOf(R.string.once, R.string.daily, R.string.weekly, R.string.monthly, R.string.yearly, R.string.installments)

@Composable
internal fun PlanOptions(mode: Int, choose: (Int) -> Unit, count: String, change: (String) -> Unit,
    day: Long, end: Long?, until: (Long?) -> Unit, editing: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text(stringResource(modes[mode])) }
        DropdownMenu(expanded, { expanded = false }) {
            modes.forEachIndexed { index, label ->
                if (!editing || index in 1..4) DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = { expanded = false; choose(index) },
                )
            }
        }
    }
    if (mode == 5) {
        OutlinedTextField(count, { if (it.length <= 3 && it.all(Char::isDigit)) change(it) },
            label = { Text(stringResource(R.string.installments) + " (2–360)") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    } else if (mode != 0) {
        Text(stringResource(R.string.pending_hint))
        TextButton(onClick = {
            val dt = LocalDate.ofEpochDay(end ?: day)
            DatePickerDialog(context, { _, y, m, d -> until(LocalDate.of(y, m + 1, d).toEpochDay()) },
                dt.year, dt.monthValue - 1, dt.dayOfMonth).show()
        }) { Text(stringResource(R.string.end_plan) + (end?.let { " · " + dateLabel(it) } ?: "")) }
        if (end != null) TextButton(onClick = { until(null) }) { Text("∞") }
    }
}

@Composable
internal fun CalendarPage(month: YearMonth, change: (YearMonth) -> Unit, edit: (ExpenseEntity) -> Unit, close: () -> Unit) {
    BackHandler(onBack = close)
    val ctx = LocalContext.current
    val db = (ctx.applicationContext as SobrouApplication).database
    val dao = db.dao()
    val repo = remember { Plans(db) }
    val scope = rememberCoroutineScope()
    val rules by remember { dao.plans() }.collectAsStateWithLifecycle(emptyList())
    val rows by remember(month) {
        dao.expenses(month.atDay(1).toEpochDay(), month.plusMonths(1).atDay(1).toEpochDay())
    }.collectAsStateWithLifecycle(emptyList())
    val locale = displayLocale()
    val first = WeekFields.of(locale).firstDayOfWeek
    val offset = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    var selected by remember(month) { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<Schedule?>(null) }
    val today = LocalDate.now()
    val due = remember(month, rules) { rules.flatMap { rule -> rule.days(month).map { it to rule } } }
    val dates = rows.groupBy { it.dateEpochDay }
    val planned = due.fold(java.math.BigInteger.ZERO) { sum, pair -> sum + pair.second.cents.toBigInteger() }
    val actual = rows.fold(java.math.BigInteger.ZERO) { sum, row -> sum + row.amountCents.toBigInteger() }
    fun submit(action: suspend () -> Unit) {
        scope.launch {
            try { action() } catch (e: CancellationException) { throw e }
            catch (_: Exception) { Toast.makeText(ctx, R.string.save_failed, Toast.LENGTH_LONG).show() }
        }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TextButton(onClick = close) { Text("← " + stringResource(R.string.expenses)) }
            MonthSelector(month, change)
            Text(stringResource(R.string.posted) + " · " + money(actual, locale, LocalCurrency.current))
            Text(stringResource(R.string.pending) + " · " + money(planned, locale, LocalCurrency.current))
            Row { repeat(7) { Text(first.plus(it.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale), Modifier.weight(1f)) } }
            repeat((month.lengthOfMonth() + offset + 6) / 7) { week ->
                Row {
                    repeat(7) { col ->
                        val number = week * 7 + col - offset + 1
                        if (number !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                        else {
                            val day = month.atDay(number).toEpochDay()
                            val mark = if (due.any { it.first == day }) " ◷" else if (day in dates) " •" else ""
                            TextButton(onClick = { selected = if (selected == day) null else day },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
                                Text(if (selected == day) "[$number]" else "$number$mark")
                            }
                        }
                    }
                }
            }
            Text("• " + stringResource(R.string.posted) + "    ◷ " + stringResource(R.string.pending))
            Text(stringResource(R.string.recurring), style = MaterialTheme.typography.titleLarge)
            if (rules.isEmpty()) Text(stringResource(R.string.pending_hint))
        }
        items(rules.filter { selected == null || it.days(month).contains(selected ?: 0L) }, key = { "plan-${it.id}" }) { plan ->
            SobrouCard {
                CategoryLabel(plan.category, categoryName(plan.category))
                Text(format(plan.cents) + " · " + stringResource(modes[plan.frequency]))
                plan.note?.let { Text(it) }
                Text(dateLabel(plan.date().toEpochDay()) + " · " + stringResource(if (plan.paused) R.string.paused else R.string.pending))
                FlowRow {
                    if (!plan.paused && plan.date() <= today) Button(onClick = { submit { repo.confirm(plan) } }) {
                        Text(stringResource(R.string.confirm_payment))
                    }
                    TextButton(onClick = { editing = plan }) { Text(stringResource(R.string.edit_expense)) }
                    TextButton(onClick = { submit { repo.change(plan, plan.copy(paused = !plan.paused)) } }) {
                        Text(stringResource(if (plan.paused) R.string.resume_plan else R.string.pause_plan))
                    }
                    TextButton(onClick = { submit { repo.change(plan, null) } }) { Text(stringResource(R.string.cancel_plan)) }
                }
            }
        }
        items((dates.keys + due.map { it.first }).sorted().filter { selected == null || it == selected }) { day ->
            SobrouCard {
                Text(dateLabel(day), style = MaterialTheme.typography.titleMedium)
                due.filter { it.first == day }.forEach { (_, rule) ->
                    Text("◷ " + categoryName(rule.category) + " · " + format(rule.cents))
                }
                dates[day].orEmpty().forEach { row ->
                    TextButton(onClick = { edit(row) }) { Text("• " + (row.note ?: categoryName(row.categoryId)) + " · " + format(row.amountCents)) }
                }
            }
        }
    }
    editing?.let { plan ->
        var frequency by remember { mutableIntStateOf(plan.frequency) }
        var end by remember { mutableStateOf(plan.untilDay) }
        var note by remember { mutableStateOf(plan.note.orEmpty()) }
        val amount = remember { androidx.compose.foundation.text.input.TextFieldState(plan.cents.toString()) }
        val value = amount.text.toString().toLongOrNull() ?: 0L
        val day = plan.date().toEpochDay()
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(categoryName(plan.category)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(state = amount, inputTransformation = centsInput {},
                        outputTransformation = BankInput(locale, LocalCurrency.current),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(note, { if (it.length <= 500) note = it }, maxLines = 2)
                    PlanOptions(frequency, { frequency = it }, "", {}, day, end, { end = it }, true)
                }
            },
            confirmButton = {
                TextButton(enabled = value > 0 && (end ?: day) >= day, onClick = {
                    val updated = plan.copy(cents = value, note = note.ifBlank { null }, untilDay = end)
                    submit { repo.change(plan, if (frequency == plan.frequency) updated else updated.copy(
                        frequency = frequency, anchor = day, occurrence = 0)) }
                    editing = null
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}
